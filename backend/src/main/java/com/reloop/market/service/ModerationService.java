package com.reloop.market.service;

import com.reloop.market.dto.exchange.ExchangeDto;
import com.reloop.market.dto.moderation.*;
import com.reloop.market.entity.*;
import com.reloop.market.entity.enums.*;
import com.reloop.market.exception.BusinessRuleException;
import com.reloop.market.exception.ConflictException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.*;
import com.reloop.market.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ModerationService {

    private final ListingFlagRepository flagRepository;
    private final MaterialListingRepository listingRepository;
    private final ExchangeRequestRepository exchangeRequestRepository;
    private final ExchangeRequestHistoryRepository historyRepository;
    private final ExchangeRepository exchangeRepository;
    private final HandoverProofRepository handoverProofRepository;
    private final UserRepository userRepository;
    private final ExchangeService exchangeService;
    private final NotificationHelperService notificationHelper;

    public ModerationService(
        ListingFlagRepository flagRepository,
        MaterialListingRepository listingRepository,
        ExchangeRequestRepository exchangeRequestRepository,
        ExchangeRequestHistoryRepository historyRepository,
        ExchangeRepository exchangeRepository,
        HandoverProofRepository handoverProofRepository,
        UserRepository userRepository,
        ExchangeService exchangeService,
        NotificationHelperService notificationHelper
    ) {
        this.flagRepository = flagRepository;
        this.listingRepository = listingRepository;
        this.exchangeRequestRepository = exchangeRequestRepository;
        this.historyRepository = historyRepository;
        this.exchangeRepository = exchangeRepository;
        this.handoverProofRepository = handoverProofRepository;
        this.userRepository = userRepository;
        this.exchangeService = exchangeService;
        this.notificationHelper = notificationHelper;
    }

    @Transactional
    public ListingFlagDto flagListing(
        Long listingId,
        UserPrincipal principal,
        CreateFlagRequest dto
    ) {
        MaterialListing listing = listingRepository.findById(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + listingId));

        if (listing.getStatus() == ListingStatus.REMOVED) {
            throw new ConflictException("Listing has already been removed");
        }
        if (flagRepository.existsByListingIdAndReporterIdAndStatusIn(
            listingId, principal.getId(), List.of(FlagStatus.OPEN, FlagStatus.UNDER_REVIEW)
        )) {
            throw new ConflictException("You have already submitted an active flag for this listing");
        }

        User reporter = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Reporter user not found"));

        ListingFlag flag = new ListingFlag();
        flag.setListing(listing);
        flag.setReporter(reporter);
        flag.setReason(dto.reason().trim());
        flag.setDetails(dto.details() != null ? dto.details().trim() : null);
        flag.setStatus(FlagStatus.OPEN);
        ListingFlag saved = flagRepository.save(flag);

        notificationHelper.notifyVerifiers(
            "LISTING_FLAG",
            "New listing flag submitted",
            "Listing #" + listing.getId() + " (" + listing.getTitle() + ") was flagged: " + saved.getReason(),
            "LISTING_FLAG",
            saved.getId()
        );

        return toDto(saved, "Listing flagged for verifier review");
    }

    @Transactional(readOnly = true)
    public List<ListingFlagDto> listFlags(FlagStatus statusFilter) {
        List<ListingFlag> flags = statusFilter == null
            ? flagRepository.findAllByOrderByCreatedAtDesc()
            : flagRepository.findByStatusOrderByCreatedAtDesc(statusFilter);
        return flags.stream().map(f -> toDto(f, null)).toList();
    }

    @Transactional
    public ListingFlagDto reviewFlag(
        Long flagId,
        UserPrincipal principal,
        ReviewFlagRequest dto
    ) {
        ListingFlag flag = flagRepository.findById(flagId)
            .orElseThrow(() -> new ResourceNotFoundException("Listing flag not found: " + flagId));

        if (flag.getStatus() == FlagStatus.DISMISSED || flag.getStatus() == FlagStatus.RESOLVED_REMOVED) {
            throw new ConflictException("Flag #" + flagId + " has already been resolved with status " + flag.getStatus());
        }

        User reviewer = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Verifier user not found"));
        MaterialListing listing = listingRepository.findByIdForUpdate(flag.getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found"));

        flag.setReviewer(reviewer);
        flag.setReviewedAt(LocalDateTime.now());
        flag.setResolutionNotes(dto.resolutionNotes() != null ? dto.resolutionNotes().trim() : null);

        if (dto.decision() == ReviewFlagRequest.FlagDecision.REMOVE_LISTING) {
            flag.setStatus(FlagStatus.RESOLVED_REMOVED);
            listing.setStatus(ListingStatus.REMOVED);
            listingRepository.save(listing);

            // Safely cancel any open pending/countered requests on the removed listing
            List<ExchangeRequest> openRequests = exchangeRequestRepository.findByListingIdAndStatusIn(
                listing.getId(),
                List.of(ExchangeRequestStatus.PENDING, ExchangeRequestStatus.COUNTERED)
            );
            for (ExchangeRequest req : openRequests) {
                req.setStatus(ExchangeRequestStatus.CANCELLED);
                req.setPendingActorRole(PendingActorRole.NONE);
                exchangeRequestRepository.save(req);

                ExchangeRequestHistory hist = new ExchangeRequestHistory();
                hist.setRequest(req);
                hist.setActorUser(reviewer);
                hist.setActorRole(Role.VERIFIER);
                hist.setAction(NegotiationAction.CANCELLED);
                hist.setProposedQty(req.getRequestedQty());
                hist.setProposedTerms(req.getProposedTerms());
                hist.setNote("Listing removed by verifier moderation: " + flag.getReason());
                historyRepository.save(hist);

                notificationHelper.notifyUser(
                    req.getBuyer().getUser(),
                    "LISTING_REMOVED",
                    "Requested listing removed",
                    "Listing #" + listing.getId() + " (" + listing.getTitle() + ") was removed after moderation review.",
                    "MATERIAL_LISTING",
                    listing.getId()
                );
            }

            // Close any sibling open flags for the same listing as resolved
            List<ListingFlag> siblingFlags = flagRepository.findByListingIdOrderByCreatedAtDesc(listing.getId());
            for (ListingFlag sibling : siblingFlags) {
                if (!sibling.getId().equals(flag.getId())
                    && (sibling.getStatus() == FlagStatus.OPEN || sibling.getStatus() == FlagStatus.UNDER_REVIEW)) {
                    sibling.setStatus(FlagStatus.RESOLVED_REMOVED);
                    sibling.setReviewer(reviewer);
                    sibling.setReviewedAt(flag.getReviewedAt());
                    sibling.setResolutionNotes("Resolved alongside Flag #" + flag.getId());
                    flagRepository.save(sibling);
                }
            }

            notificationHelper.notifyUser(
                listing.getSupplier().getUser(),
                "LISTING_REMOVED",
                "Material listing removed by verifier",
                "Your listing \"" + listing.getTitle() + "\" was removed after moderation review. Reason: "
                    + (flag.getResolutionNotes() != null ? flag.getResolutionNotes() : flag.getReason()),
                "MATERIAL_LISTING",
                listing.getId()
            );
            notificationHelper.notifyUser(
                flag.getReporter(),
                "FLAG_RESOLVED",
                "Flag resolved – listing removed",
                "Thank you. Listing \"" + listing.getTitle() + "\" has been removed following verifier review.",
                "LISTING_FLAG",
                flag.getId()
            );
        } else {
            flag.setStatus(FlagStatus.DISMISSED);
            if (listing.getStatus() == ListingStatus.FLAGGED) {
                listing.setStatus(listing.getAvailableQuantity().compareTo(BigDecimal.ZERO) > 0
                    ? ListingStatus.ACTIVE
                    : ListingStatus.LOCKED);
                listingRepository.save(listing);
            }
            notificationHelper.notifyUser(
                flag.getReporter(),
                "FLAG_DISMISSED",
                "Flag reviewed and dismissed",
                "Verifier reviewed Flag #" + flag.getId() + " on \"" + listing.getTitle() + "\" and cleared the listing.",
                "LISTING_FLAG",
                flag.getId()
            );
        }

        ListingFlag saved = flagRepository.save(flag);
        return toDto(saved, "Flag reviewed (" + saved.getStatus() + ")");
    }

    @Transactional(readOnly = true)
    public List<ExchangeDto> listDisputedExchanges() {
        return exchangeRepository.findByStatusOrderByUpdatedAtDesc(ExchangeStatus.DISPUTED)
            .stream()
            .map(ex -> exchangeService.toDto(ex, null))
            .toList();
    }

    @Transactional
    public ExchangeDto resolveDispute(
        Long exchangeId,
        UserPrincipal principal,
        ResolveDisputeRequest dto
    ) {
        Exchange exchange = exchangeRepository.findByIdForUpdate(exchangeId)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange not found: " + exchangeId));

        if (exchange.getStatus() != ExchangeStatus.DISPUTED) {
            throw new ConflictException("Only DISPUTED exchanges can be resolved (current status: "
                + exchange.getStatus() + ")");
        }

        User verifier = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Verifier not found"));

        MaterialListing listing = listingRepository.findByIdForUpdate(exchange.getRequest().getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found"));
        User supplierUser = listing.getSupplier().getUser();
        User buyerUser = exchange.getRequest().getBuyer().getUser();

        HandoverProof proof = handoverProofRepository.findByExchangeId(exchange.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Handover proof not found for exchange: " + exchangeId));

        LocalDateTime now = LocalDateTime.now();
        proof.setVerifier(verifier);
        proof.setResolutionNotes(dto.resolutionNotes().trim());
        proof.setConfirmedAt(now);

        String message;
        if (dto.action() == ResolveDisputeRequest.DisputeAction.VERIFY) {
            if (dto.verifiedQty() == null || dto.verifiedQty().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessRuleException("Verified quantity must be positive when resolving a dispute as VERIFY");
            }
            if (dto.verifiedQty().compareTo(listing.getQuantity()) > 0) {
                throw new BusinessRuleException("Verified quantity (" + dto.verifiedQty()
                    + ") cannot exceed listed quantity (" + listing.getQuantity() + " " + listing.getUnit() + ")");
            }
            proof.setVerifiedQty(dto.verifiedQty());
            exchange.setStatus(ExchangeStatus.VERIFIED);
            exchangeService.markListingCompletedIfFullyExchanged(listing, exchange.getId());
            message = "Dispute resolved and exchange verified at " + dto.verifiedQty() + " " + listing.getUnit();

            String msgBody = "Verifier resolved Exchange #" + exchange.getId() + " (" + listing.getTitle()
                + ") with verified quantity " + dto.verifiedQty() + " " + listing.getUnit()
                + ". Notes: " + dto.resolutionNotes().trim();
            notificationHelper.notifyUser(supplierUser, "DISPUTE_RESOLVED", "Dispute resolved – exchange verified",
                msgBody, "EXCHANGE", exchange.getId());
            notificationHelper.notifyUser(buyerUser, "DISPUTE_RESOLVED", "Dispute resolved – exchange verified",
                msgBody, "EXCHANGE", exchange.getId());
        } else {
            // Cancel disputed exchange and release reserved quantity back to available stock
            proof.setVerifiedQty(BigDecimal.ZERO);
            exchange.setStatus(ExchangeStatus.CANCELLED);

            BigDecimal newReserved = listing.getReservedQuantity().subtract(exchange.getAgreedQty());
            if (newReserved.compareTo(BigDecimal.ZERO) < 0) newReserved = BigDecimal.ZERO;
            BigDecimal newAvailable = listing.getAvailableQuantity().add(exchange.getAgreedQty());
            if (newAvailable.compareTo(listing.getQuantity()) > 0) newAvailable = listing.getQuantity();
            listing.setReservedQuantity(newReserved);
            listing.setAvailableQuantity(newAvailable);
            if (listing.getStatus() == ListingStatus.LOCKED && newAvailable.compareTo(BigDecimal.ZERO) > 0) {
                listing.setStatus(ListingStatus.ACTIVE);
            }
            listingRepository.save(listing);
            message = "Disputed exchange cancelled and reserved quantity released back to listing";

            String msgBody = "Verifier cancelled Exchange #" + exchange.getId() + " (" + listing.getTitle()
                + "). Notes: " + dto.resolutionNotes().trim();
            notificationHelper.notifyUser(supplierUser, "DISPUTE_CANCELLED", "Disputed exchange cancelled",
                msgBody, "EXCHANGE", exchange.getId());
            notificationHelper.notifyUser(buyerUser, "DISPUTE_CANCELLED", "Disputed exchange cancelled",
                msgBody, "EXCHANGE", exchange.getId());
        }

        handoverProofRepository.save(proof);
        Exchange saved = exchangeRepository.save(exchange);
        return exchangeService.toDto(saved, message);
    }

    private ListingFlagDto toDto(ListingFlag flag, String message) {
        MaterialListing listing = flag.getListing();
        return new ListingFlagDto(
            flag.getId(),
            listing.getId(),
            listing.getTitle(),
            listing.getCategory(),
            listing.getStatus(),
            listing.getSupplier().getOrganizationName(),
            flag.getReporter().getId(),
            flag.getReporter().getName(),
            flag.getReason(),
            flag.getDetails(),
            flag.getStatus(),
            flag.getReviewer() != null ? flag.getReviewer().getId() : null,
            flag.getReviewer() != null ? flag.getReviewer().getName() : null,
            flag.getResolutionNotes(),
            flag.getReviewedAt(),
            flag.getCreatedAt(),
            message
        );
    }
}
