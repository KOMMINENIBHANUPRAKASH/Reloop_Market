package com.reloop.market.service;

import com.reloop.market.adapter.FileStorageAdapter;
import com.reloop.market.adapter.GeoDistanceAdapter;
import com.reloop.market.dto.listing.*;
import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.ListingImage;
import com.reloop.market.entity.MaterialListing;
import com.reloop.market.entity.enums.*;
import com.reloop.market.exception.BusinessRuleException;
import com.reloop.market.exception.ConflictException;
import com.reloop.market.exception.ForbiddenException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.BusinessProfileRepository;
import com.reloop.market.repository.ExchangeRequestRepository;
import com.reloop.market.repository.ListingImageRepository;
import com.reloop.market.repository.MaterialListingRepository;
import com.reloop.market.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class MaterialListingService {

    private static final int MAX_IMAGES_PER_LISTING = 5;

    private final MaterialListingRepository listingRepository;
    private final ListingImageRepository imageRepository;
    private final BusinessProfileRepository businessProfileRepository;
    private final ExchangeRequestRepository exchangeRequestRepository;
    private final HazardousContentValidator hazardousContentValidator;
    private final FileStorageAdapter fileStorageAdapter;
    private final GeoDistanceAdapter geoDistanceAdapter;

    public MaterialListingService(
        MaterialListingRepository listingRepository,
        ListingImageRepository imageRepository,
        BusinessProfileRepository businessProfileRepository,
        ExchangeRequestRepository exchangeRequestRepository,
        HazardousContentValidator hazardousContentValidator,
        FileStorageAdapter fileStorageAdapter,
        GeoDistanceAdapter geoDistanceAdapter
    ) {
        this.listingRepository = listingRepository;
        this.imageRepository = imageRepository;
        this.businessProfileRepository = businessProfileRepository;
        this.exchangeRequestRepository = exchangeRequestRepository;
        this.hazardousContentValidator = hazardousContentValidator;
        this.fileStorageAdapter = fileStorageAdapter;
        this.geoDistanceAdapter = geoDistanceAdapter;
    }

    @Transactional
    public MaterialListingDto createListing(UserPrincipal principal, MaterialListingRequest request) {
        BusinessProfile supplier = businessProfileRepository.findByUserId(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Supplier business profile not found"));

        hazardousContentValidator.validateNonHazardous(
            request.title(),
            request.description(),
            request.composition(),
            request.pickupTerms()
        );

        MaterialListing listing = new MaterialListing();
        listing.setSupplier(supplier);
        applyWritableFields(listing, request, supplier);
        listing.setAvailableQuantity(request.quantity());
        listing.setReservedQuantity(BigDecimal.ZERO);
        listing.setStatus(ListingStatus.ACTIVE);

        MaterialListing saved = listingRepository.save(listing);
        return toDto(saved, null, "Listing created");
    }

    @Transactional
    public MaterialListingDto updateListing(Long id, UserPrincipal principal, MaterialListingRequest request) {
        MaterialListing listing = listingRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + id));

        assertSupplierOwnership(listing, principal);
        assertEditable(listing);

        hazardousContentValidator.validateNonHazardous(
            request.title(),
            request.description(),
            request.composition(),
            request.pickupTerms()
        );

        BusinessProfile supplier = listing.getSupplier();
        applyWritableFields(listing, request, supplier);
        listing.setAvailableQuantity(request.quantity());

        MaterialListing saved = listingRepository.save(listing);
        return toDto(saved, null, "Listing updated");
    }

    @Transactional
    public MaterialListingDto updateStatus(Long id, UserPrincipal principal, UpdateListingStatusRequest request) {
        MaterialListing listing = listingRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + id));
        assertSupplierOwnership(listing, principal);

        ListingStatus target = request.status();
        if (target != ListingStatus.ACTIVE && target != ListingStatus.PAUSED) {
            throw new BusinessRuleException("Supplier can only toggle status between ACTIVE and PAUSED");
        }
        if (listing.getStatus() != ListingStatus.ACTIVE && listing.getStatus() != ListingStatus.PAUSED) {
            throw new ConflictException("Listing status " + listing.getStatus() + " cannot be changed by supplier");
        }
        if (listing.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0 && target == ListingStatus.ACTIVE) {
            throw new ConflictException("Listing has no remaining available quantity to activate");
        }

        listing.setStatus(target);
        MaterialListing saved = listingRepository.save(listing);
        return toDto(saved, null, "Listing status updated to " + target);
    }

    @Transactional
    public List<ListingImageDto> uploadImages(Long listingId, UserPrincipal principal, List<MultipartFile> files) {
        if (files == null || files.isEmpty()) {
            throw new IllegalArgumentException("At least one image file must be provided");
        }
        MaterialListing listing = listingRepository.findById(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + listingId));
        assertSupplierOwnership(listing, principal);

        if (listing.getStatus() == ListingStatus.REMOVED || listing.getStatus() == ListingStatus.COMPLETED) {
            throw new ConflictException("Cannot upload images to a " + listing.getStatus() + " listing");
        }

        long existingCount = imageRepository.countByListingId(listingId);
        if (existingCount + files.size() > MAX_IMAGES_PER_LISTING) {
            throw new IllegalArgumentException("Maximum " + MAX_IMAGES_PER_LISTING + " images allowed per listing");
        }

        int nextOrder = (int) existingCount;
        List<ListingImageDto> uploaded = new ArrayList<>();
        for (MultipartFile file : files) {
            FileStorageAdapter.StoredFile stored = fileStorageAdapter.storeImage(file);
            ListingImage img = new ListingImage();
            img.setListing(listing);
            img.setFileUrl(stored.fileUrl());
            img.setOriginalFilename(stored.originalFilename());
            img.setContentType(stored.contentType());
            img.setFileSize(stored.size());
            img.setDisplayOrder(nextOrder++);
            ListingImage savedImg = imageRepository.save(img);
            uploaded.add(toImageDto(savedImg));
        }
        return uploaded;
    }

    @Transactional
    public void deleteImage(Long listingId, Long imageId, UserPrincipal principal) {
        MaterialListing listing = listingRepository.findById(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + listingId));
        assertSupplierOwnership(listing, principal);
        assertEditable(listing);

        ListingImage image = imageRepository.findById(imageId)
            .filter(img -> img.getListing().getId().equals(listingId))
            .orElseThrow(() -> new ResourceNotFoundException("Listing image not found: " + imageId));

        String fileUrl = image.getFileUrl();
        listing.getImages().remove(image);
        imageRepository.delete(image);
        fileStorageAdapter.deleteIfExists(fileUrl);
    }

    @Transactional(readOnly = true)
    public MaterialListingDto getById(Long id, UserPrincipal principal) {
        MaterialListing listing = listingRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + id));
        BusinessProfile viewerProfile = principal != null
            ? businessProfileRepository.findByUserId(principal.getId()).orElse(null)
            : null;
        Double distanceKm = computeViewerDistance(listing, viewerProfile);
        return toDto(listing, distanceKm, null);
    }

    @Transactional(readOnly = true)
    public PagedResponse<MaterialListingDto> searchListings(
        UserPrincipal principal,
        MaterialCategory category,
        ConditionGrade condition,
        BigDecimal minQty,
        BigDecimal maxQty,
        String q,
        String location,
        String areaCode,
        Double maxDistanceKm,
        LocalDateTime pickupFrom,
        LocalDateTime pickupTo,
        ListingStatus status,
        boolean mineOnly,
        String sort,
        int page,
        int size
    ) {
        if (page < 0) {
            throw new IllegalArgumentException("Page index must be >= 0");
        }
        if (size < 1 || size > 50) {
            throw new IllegalArgumentException("Page size must be between 1 and 50");
        }
        if (minQty != null && maxQty != null && minQty.compareTo(maxQty) > 0) {
            throw new IllegalArgumentException("minQty cannot exceed maxQty");
        }
        if (pickupFrom != null && pickupTo != null && pickupTo.isBefore(pickupFrom)) {
            throw new IllegalArgumentException("pickupTo cannot be before pickupFrom");
        }
        if (maxDistanceKm != null && maxDistanceKm < 0) {
            throw new IllegalArgumentException("maxDistanceKm must be non-negative");
        }

        BusinessProfile viewerProfile = principal != null
            ? businessProfileRepository.findByUserId(principal.getId()).orElse(null)
            : null;
        Long supplierProfileFilter = mineOnly && viewerProfile != null ? viewerProfile.getId() : null;

        Specification<MaterialListing> spec = MaterialListingSpecifications.filterBy(
            category,
            condition,
            minQty,
            maxQty,
            q,
            location,
            areaCode,
            pickupFrom,
            pickupTo,
            status,
            supplierProfileFilter
        );

        boolean useRelevance = "relevance".equalsIgnoreCase(sort);
        if (!useRelevance && maxDistanceKm == null) {
            PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
            Page<MaterialListing> resultPage = listingRepository.findAll(spec, pageable);
            List<MaterialListingDto> items = resultPage.getContent().stream()
                .map(listing -> toDto(listing, computeViewerDistance(listing, viewerProfile), null))
                .toList();
            return new PagedResponse<>(
                items,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.isFirst(),
                resultPage.isLast()
            );
        }

        List<MaterialListing> candidates = listingRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "createdAt"));
        List<ScoredListing> filtered = new ArrayList<>();
        for (MaterialListing listing : candidates) {
            Double dist = computeViewerDistance(listing, viewerProfile);
            if (maxDistanceKm != null && (dist == null || dist > maxDistanceKm)) {
                continue;
            }
            int score = useRelevance ? computeRelevanceScore(listing, q, dist) : 0;
            filtered.add(new ScoredListing(listing, dist, score));
        }

        if (useRelevance) {
            filtered.sort(
                Comparator.comparingInt(ScoredListing::score).reversed()
                    .thenComparing(s -> s.listing().getCreatedAt(), Comparator.reverseOrder())
            );
        }

        int total = filtered.size();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / size);
        int fromIndex = Math.min(page * size, total);
        int toIndex = Math.min(fromIndex + size, total);

        List<MaterialListingDto> pageContent = filtered.subList(fromIndex, toIndex).stream()
            .map(s -> toDto(s.listing(), s.distanceKm(), null))
            .toList();

        return new PagedResponse<>(
            pageContent,
            page,
            size,
            total,
            totalPages,
            page == 0,
            totalPages == 0 || page >= totalPages - 1
        );
    }

    private void applyWritableFields(MaterialListing listing, MaterialListingRequest req, BusinessProfile supplier) {
        listing.setTitle(req.title().trim());
        listing.setCategory(req.category());
        listing.setDescription(req.description().trim());
        listing.setComposition(req.composition().trim());
        listing.setDimensions(req.dimensions() != null ? req.dimensions().trim() : null);
        listing.setQuantity(req.quantity());
        listing.setUnit(req.unit());
        listing.setConditionGrade(req.conditionGrade());
        listing.setLocation(req.location().trim());
        listing.setAreaCode(req.areaCode() != null && !req.areaCode().isBlank()
            ? req.areaCode().trim()
            : supplier.getAreaCode());
        listing.setLatitude(req.latitude() != null ? req.latitude() : supplier.getLatitude());
        listing.setLongitude(req.longitude() != null ? req.longitude() : supplier.getLongitude());
        listing.setPickupTerms(req.pickupTerms().trim());
        listing.setPickupWindowStart(req.pickupWindowStart());
        listing.setPickupWindowEnd(req.pickupWindowEnd());
    }

    private void assertSupplierOwnership(MaterialListing listing, UserPrincipal principal) {
        if (principal.getRole() != Role.ORGANIZATION
            || principal.getBusinessProfileId() == null
            || !listing.getSupplier().getId().equals(principal.getBusinessProfileId())) {
            throw new ForbiddenException("Only the owning organization can modify this material listing");
        }
    }

    private void assertEditable(MaterialListing listing) {
        boolean hasCommittedQty = listing.getReservedQuantity() != null
            && listing.getReservedQuantity().compareTo(BigDecimal.ZERO) > 0;
        boolean hasAcceptedRequests = exchangeRequestRepository
            .existsByListingIdAndStatus(listing.getId(), ExchangeRequestStatus.ACCEPTED);

        if (hasCommittedQty || hasAcceptedRequests || listing.getStatus() == ListingStatus.LOCKED
            || listing.getStatus() == ListingStatus.COMPLETED || listing.getStatus() == ListingStatus.REMOVED
            || listing.getStatus() == ListingStatus.FLAGGED) {
            throw new ConflictException(
                "Listing cannot be modified because quantity is committed or status is " + listing.getStatus()
            );
        }
    }

    private Double computeViewerDistance(MaterialListing listing, BusinessProfile viewer) {
        if (viewer == null) {
            return null;
        }
        return geoDistanceAdapter.calculateDistanceKm(
            viewer.getLatitude(),
            viewer.getLongitude(),
            listing.getLatitude(),
            listing.getLongitude(),
            viewer.getAreaCode(),
            listing.getAreaCode()
        );
    }

    private int computeRelevanceScore(MaterialListing listing, String q, Double distanceKm) {
        int score = 0;
        if (q != null && !q.isBlank()) {
            String term = q.trim().toLowerCase(Locale.ROOT);
            if (listing.getTitle().toLowerCase(Locale.ROOT).contains(term)) score += 50;
            if (listing.getComposition().toLowerCase(Locale.ROOT).contains(term)) score += 30;
            if (listing.getDescription().toLowerCase(Locale.ROOT).contains(term)) score += 20;
            if (listing.getLocation().toLowerCase(Locale.ROOT).contains(term)) score += 10;
        }
        if (listing.getSupplier().getVerificationStatus() == VerificationStatus.VERIFIED) {
            score += 15;
        }
        if (listing.getConditionGrade() == ConditionGrade.LIKE_NEW) score += 8;
        else if (listing.getConditionGrade() == ConditionGrade.GOOD) score += 5;
        if (distanceKm != null) {
            score += Math.max(0, 20 - distanceKm.intValue());
        }
        return score;
    }

    public MaterialListingDto toDto(MaterialListing listing, Double distanceKm, String message) {
        BusinessProfile supplier = listing.getSupplier();
        boolean editable = (listing.getReservedQuantity() == null
            || listing.getReservedQuantity().compareTo(BigDecimal.ZERO) == 0)
            && (listing.getStatus() == ListingStatus.ACTIVE || listing.getStatus() == ListingStatus.PAUSED);

        List<ListingImageDto> imageDtos = listing.getImages().stream()
            .map(MaterialListingService::toImageDto)
            .toList();

        return new MaterialListingDto(
            listing.getId(),
            supplier.getId(),
            supplier.getUser().getId(),
            supplier.getOrganizationName(),
            supplier.getBusinessType(),
            supplier.getVerificationStatus(),
            listing.getTitle(),
            listing.getCategory(),
            listing.getDescription(),
            listing.getComposition(),
            listing.getDimensions(),
            listing.getQuantity(),
            listing.getAvailableQuantity(),
            listing.getReservedQuantity(),
            listing.getUnit(),
            listing.getConditionGrade(),
            listing.getLocation(),
            listing.getAreaCode(),
            listing.getLatitude(),
            listing.getLongitude(),
            distanceKm,
            listing.getPickupTerms(),
            listing.getPickupWindowStart(),
            listing.getPickupWindowEnd(),
            listing.getStatus(),
            editable,
            imageDtos,
            listing.getCreatedAt(),
            listing.getUpdatedAt(),
            message
        );
    }

    public static ListingImageDto toImageDto(ListingImage img) {
        return new ListingImageDto(
            img.getId(),
            img.getFileUrl(),
            img.getOriginalFilename(),
            img.getContentType(),
            img.getFileSize(),
            img.getDisplayOrder(),
            img.getCreatedAt()
        );
    }

    private record ScoredListing(MaterialListing listing, Double distanceKm, int score) {}
}
