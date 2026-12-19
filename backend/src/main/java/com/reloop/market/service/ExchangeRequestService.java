package com.reloop.market.service;

import com.reloop.market.dto.request.*;
import com.reloop.market.entity.*;
import com.reloop.market.entity.enums.*;
import com.reloop.market.exception.BusinessRuleException;
import com.reloop.market.exception.ConflictException;
import com.reloop.market.exception.ForbiddenException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.*;
import com.reloop.market.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class ExchangeRequestService {

    private final ExchangeRequestRepository requestRepository;
    private final ExchangeRequestHistoryRepository historyRepository;
    private final MaterialListingRepository listingRepository;
    private final BusinessProfileRepository businessProfileRepository;
    private final UserRepository userRepository;
    private final ExchangeRepository exchangeRepository;
    private final NotificationHelperService notificationHelper;

    public ExchangeRequestService(
        ExchangeRequestRepository requestRepository,
        ExchangeRequestHistoryRepository historyRepository,
        MaterialListingRepository listingRepository,
        BusinessProfileRepository businessProfileRepository,
        UserRepository userRepository,
        ExchangeRepository exchangeRepository,
        NotificationHelperService notificationHelper
    ) {
        this.requestRepository = requestRepository;
        this.historyRepository = historyRepository;
        this.listingRepository = listingRepository;
        this.businessProfileRepository = businessProfileRepository;
        this.userRepository = userRepository;
        this.exchangeRepository = exchangeRepository;
        this.notificationHelper = notificationHelper;
    }

    @Transactional
    public ExchangeRequestDto createRequest(
        Long listingId,
        UserPrincipal principal,
        CreateExchangeRequestDto dto
    ) {
        if (principal.getRole() != Role.ORGANIZATION) {
            throw new ForbiddenException("Only organization accounts can submit material exchange requests");
        }

        MaterialListing listing = listingRepository.findById(listingId)
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found: " + listingId));

        BusinessProfile buyerProfile = businessProfileRepository.findByUserId(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Organization business profile not found"));

        if (listing.getSupplier().getId().equals(buyerProfile.getId())) {
            throw new BusinessRuleException("Your organization cannot request material from its own listing");
        }
        if (listing.getStatus() != ListingStatus.ACTIVE
            || listing.getAvailableQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ConflictException("Material listing is not currently available for new requests (status: "
                + listing.getStatus() + ")");
        }
        if (dto.requestedQty().compareTo(listing.getAvailableQuantity()) > 0) {
            throw new BusinessRuleException("Requested quantity (" + dto.requestedQty()
                + ") exceeds available quantity (" + listing.getAvailableQuantity() + " " + listing.getUnit() + ")");
        }

        User actor = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ExchangeRequest request = new ExchangeRequest();
        request.setListing(listing);
        request.setBuyer(buyerProfile);
        request.setRequestedQty(dto.requestedQty());
        request.setProposedTerms(dto.proposedTerms() != null ? dto.proposedTerms().trim() : null);
        request.setStatus(ExchangeRequestStatus.PENDING);
        request.setPendingActorRole(PendingActorRole.SUPPLIER);
        ExchangeRequest savedRequest = requestRepository.save(request);

        recordHistory(
            savedRequest,
            actor,
            dto.requestedQty(),
            savedRequest.getProposedTerms(),
            NegotiationAction.REQUESTED,
            "Initial buyer request submitted"
        );

        notificationHelper.notifyUser(
            listing.getSupplier().getUser(),
            "EXCHANGE_REQUEST",
            "New material request received",
            buyerProfile.getOrganizationName() + " requested " + dto.requestedQty() + " "
                + listing.getUnit() + " of " + listing.getTitle() + ".",
            "EXCHANGE_REQUEST",
            savedRequest.getId()
        );

        return toDto(savedRequest, "Exchange request submitted");
    }

    @Transactional
    public ExchangeRequestDto decideOnRequest(
        Long requestId,
        UserPrincipal principal,
        NegotiationDecisionRequest dto
    ) {
        ExchangeRequest request = requestRepository.findByIdForUpdate(requestId)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found: " + requestId));

        if (principal.getRole() != Role.ORGANIZATION || principal.getBusinessProfileId() == null) {
            throw new ForbiddenException("Only participating organizations can respond to exchange requests");
        }
        Long supplierOrgId = request.getListing().getSupplier().getId();
        Long buyerOrgId = request.getBuyer().getId();
        boolean isSupplier = supplierOrgId.equals(principal.getBusinessProfileId());
        boolean isBuyer = buyerOrgId.equals(principal.getBusinessProfileId());

        if (!isSupplier && !isBuyer) {
            throw new ForbiddenException("You are not a participant in this exchange request");
        }

        if (request.getStatus() == ExchangeRequestStatus.ACCEPTED
            || request.getStatus() == ExchangeRequestStatus.REJECTED
            || request.getStatus() == ExchangeRequestStatus.CANCELLED) {
            throw new ConflictException("Exchange request is already finalized with status " + request.getStatus());
        }

        User actor = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (dto.action() == NegotiationDecisionRequest.RequestDecisionAction.CANCEL) {
            if (!isBuyer) {
                throw new ForbiddenException("Only the requesting buyer can cancel a pending exchange request");
            }
            request.setStatus(ExchangeRequestStatus.CANCELLED);
            request.setPendingActorRole(PendingActorRole.NONE);
            ExchangeRequest saved = requestRepository.save(request);
            recordHistory(saved, actor, saved.getRequestedQty(), saved.getProposedTerms(),
                NegotiationAction.CANCELLED, dto.note() != null ? dto.note().trim() : "Cancelled by buyer");

            notificationHelper.notifyUser(
                request.getListing().getSupplier().getUser(),
                "REQUEST_CANCELLED",
                "Exchange request cancelled",
                request.getBuyer().getOrganizationName() + " cancelled their request for " + request.getListing().getTitle() + ".",
                "EXCHANGE_REQUEST",
                saved.getId()
            );
            return toDto(saved, "Exchange request cancelled");
        }

        // Turn-based authorization check for ACCEPT, REJECT, COUNTER
        PendingActorRole expectedTurn = isSupplier ? PendingActorRole.SUPPLIER : PendingActorRole.BUYER;
        if (request.getPendingActorRole() != expectedTurn) {
            throw new ForbiddenException(
                "Action not permitted out of turn; currently awaiting response from " + request.getPendingActorRole()
            );
        }

        User counterpart = isSupplier ? request.getBuyer().getUser() : request.getListing().getSupplier().getUser();
        MaterialListing listing = listingRepository.findByIdForUpdate(request.getListing().getId())
            .orElseThrow(() -> new ResourceNotFoundException("Material listing not found"));

        return switch (dto.action()) {
            case REJECT -> {
                request.setStatus(ExchangeRequestStatus.REJECTED);
                request.setPendingActorRole(PendingActorRole.NONE);
                ExchangeRequest saved = requestRepository.save(request);
                recordHistory(saved, actor, saved.getRequestedQty(), saved.getProposedTerms(),
                    NegotiationAction.REJECTED, dto.note() != null ? dto.note().trim() : "Rejected");

                notificationHelper.notifyUser(
                    counterpart,
                    "REQUEST_REJECTED",
                    "Exchange request rejected",
                    actor.getName() + " declined the request for " + listing.getTitle() + ".",
                    "EXCHANGE_REQUEST",
                    saved.getId()
                );
                yield toDto(saved, "Exchange request rejected");
            }
            case COUNTER -> {
                if (listing.getStatus() != ListingStatus.ACTIVE) {
                    throw new ConflictException("Listing is not active (status: " + listing.getStatus() + ")");
                }
                if (dto.revisedQty() == null) {
                    throw new IllegalArgumentException("revisedQty is required when making a counter-offer");
                }
                if (dto.revisedQty().compareTo(listing.getAvailableQuantity()) > 0) {
                    throw new BusinessRuleException("Counter-offer quantity (" + dto.revisedQty()
                        + ") exceeds available quantity (" + listing.getAvailableQuantity() + " " + listing.getUnit() + ")");
                }

                request.setRequestedQty(dto.revisedQty());
                if (dto.proposedTerms() != null && !dto.proposedTerms().isBlank()) {
                    request.setProposedTerms(dto.proposedTerms().trim());
                }
                request.setStatus(ExchangeRequestStatus.COUNTERED);
                request.setPendingActorRole(isSupplier ? PendingActorRole.BUYER : PendingActorRole.SUPPLIER);
                ExchangeRequest saved = requestRepository.save(request);

                recordHistory(
                    saved,
                    actor,
                    saved.getRequestedQty(),
                    saved.getProposedTerms(),
                    NegotiationAction.COUNTERED,
                    dto.note() != null ? dto.note().trim() : "Counter-offer proposed"
                );

                notificationHelper.notifyUser(
                    counterpart,
                    "COUNTER_OFFER",
                    "Counter-offer received",
                    actor.getName() + " proposed " + saved.getRequestedQty() + " " + listing.getUnit()
                        + " for " + listing.getTitle() + ".",
                    "EXCHANGE_REQUEST",
                    saved.getId()
                );
                yield toDto(saved, "Counter-offer submitted");
            }
            case ACCEPT -> {
                if (listing.getStatus() != ListingStatus.ACTIVE) {
                    throw new ConflictException("Listing cannot be reserved because its status is " + listing.getStatus());
                }
                BigDecimal agreedQty = request.getRequestedQty();
                if (listing.getAvailableQuantity().compareTo(agreedQty) < 0) {
                    throw new ConflictException(
                        "Insufficient remaining quantity to reserve " + agreedQty + " " + listing.getUnit()
                            + " (remaining: " + listing.getAvailableQuantity() + ")"
                    );
                }

                BigDecimal updatedAvailable = listing.getAvailableQuantity().subtract(agreedQty);
                BigDecimal updatedReserved = listing.getReservedQuantity().add(agreedQty);
                listing.setAvailableQuantity(updatedAvailable);
                listing.setReservedQuantity(updatedReserved);
                if (updatedAvailable.compareTo(BigDecimal.ZERO) == 0) {
                    listing.setStatus(ListingStatus.LOCKED);
                }
                listingRepository.save(listing);

                request.setStatus(ExchangeRequestStatus.ACCEPTED);
                request.setPendingActorRole(PendingActorRole.NONE);
                ExchangeRequest savedRequest = requestRepository.save(request);

                recordHistory(
                    savedRequest,
                    actor,
                    agreedQty,
                    savedRequest.getProposedTerms(),
                    NegotiationAction.ACCEPTED,
                    dto.note() != null ? dto.note().trim() : "Accepted and quantity reserved"
                );

                Exchange exchange = new Exchange();
                exchange.setRequest(savedRequest);
                exchange.setAgreedQty(agreedQty);
                exchange.setStatus(ExchangeStatus.RESERVED);
                Exchange savedExchange = exchangeRepository.save(exchange);

                notificationHelper.notifyUser(
                    counterpart,
                    "REQUEST_ACCEPTED",
                    "Exchange request accepted & reserved",
                    actor.getName() + " accepted " + agreedQty + " " + listing.getUnit()
                        + " of " + listing.getTitle() + ". Exchange #" + savedExchange.getId() + " is ready for pickup scheduling.",
                    "EXCHANGE",
                    savedExchange.getId()
                );
                yield toDto(savedRequest, "Request accepted and quantity reserved");
            }
            default -> throw new IllegalArgumentException("Unsupported action: " + dto.action());
        };
    }

    @Transactional(readOnly = true)
    public List<ExchangeRequestDto> listIncoming(UserPrincipal principal) {
        if (principal.getRole() != Role.ORGANIZATION) {
            throw new ForbiddenException("Only organizations can view incoming material requests");
        }
        BusinessProfile profile = businessProfileRepository.findByUserId(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));
        return requestRepository.findByListingSupplierIdOrderByUpdatedAtDesc(profile.getId()).stream()
            .map(req -> toDto(req, null))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ExchangeRequestDto> listOutgoing(UserPrincipal principal) {
        if (principal.getRole() != Role.ORGANIZATION) {
            throw new ForbiddenException("Only organizations can view outgoing material requests");
        }
        BusinessProfile profile = businessProfileRepository.findByUserId(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));
        return requestRepository.findByBuyerIdOrderByUpdatedAtDesc(profile.getId()).stream()
            .map(req -> toDto(req, null))
            .toList();
    }

    @Transactional(readOnly = true)
    public ExchangeRequestDto getRequest(Long id, UserPrincipal principal) {
        ExchangeRequest request = requestRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange request not found: " + id));

        Long orgId = principal.getBusinessProfileId();
        boolean isSupplier = orgId != null && request.getListing().getSupplier().getId().equals(orgId);
        boolean isBuyer = orgId != null && request.getBuyer().getId().equals(orgId);
        boolean isVerifier = principal.getRole() == Role.VERIFIER;

        if (!isSupplier && !isBuyer && !isVerifier) {
            throw new ForbiddenException("You do not have permission to view this exchange request");
        }
        return toDto(request, null);
    }

    private void recordHistory(
        ExchangeRequest request,
        User actor,
        BigDecimal qty,
        String terms,
        NegotiationAction action,
        String note
    ) {
        ExchangeRequestHistory entry = new ExchangeRequestHistory();
        entry.setRequest(request);
        entry.setActorUser(actor);
        entry.setActorRole(actor.getRole());
        entry.setAction(action);
        entry.setProposedQty(qty);
        entry.setProposedTerms(terms);
        entry.setNote(note);
        ExchangeRequestHistory saved = historyRepository.save(entry);
        request.getHistory().add(saved);
    }

    public ExchangeRequestDto toDto(ExchangeRequest request, String message) {
        MaterialListing listing = request.getListing();
        BusinessProfile supplier = listing.getSupplier();
        BusinessProfile buyer = request.getBuyer();
        Optional<Exchange> exchange = exchangeRepository.findByRequestId(request.getId());

        List<ExchangeRequestHistoryDto> historyDtos = historyRepository
            .findByRequestIdOrderByCreatedAtAsc(request.getId())
            .stream()
            .map(h -> new ExchangeRequestHistoryDto(
                h.getId(),
                h.getActorUser().getId(),
                h.getActorUser().getName(),
                h.getActorRole(),
                h.getAction(),
                h.getProposedQty(),
                h.getProposedTerms(),
                h.getNote(),
                h.getCreatedAt()
            ))
            .toList();

        return new ExchangeRequestDto(
            request.getId(),
            listing.getId(),
            listing.getTitle(),
            listing.getAvailableQuantity(),
            listing.getUnit(),
            supplier.getId(),
            supplier.getUser().getId(),
            supplier.getOrganizationName(),
            buyer.getId(),
            buyer.getUser().getId(),
            buyer.getOrganizationName(),
            request.getRequestedQty(),
            request.getProposedTerms(),
            request.getStatus(),
            request.getPendingActorRole(),
            exchange.map(Exchange::getId).orElse(null),
            exchange.map(Exchange::getStatus).orElse(null),
            historyDtos,
            request.getCreatedAt(),
            request.getUpdatedAt(),
            message
        );
    }
}
