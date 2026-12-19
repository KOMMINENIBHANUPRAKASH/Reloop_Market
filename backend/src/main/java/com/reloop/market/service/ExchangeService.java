package com.reloop.market.service;

import com.reloop.market.adapter.FileStorageAdapter;
import com.reloop.market.dto.exchange.*;
import com.reloop.market.entity.*;
import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.exception.BusinessRuleException;
import com.reloop.market.exception.ConflictException;
import com.reloop.market.exception.ForbiddenException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.ExchangeRepository;
import com.reloop.market.repository.HandoverProofRepository;
import com.reloop.market.repository.MaterialListingRepository;
import com.reloop.market.repository.UserRepository;
import com.reloop.market.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ExchangeService {

    private final ExchangeRepository exchangeRepository;
    private final HandoverProofRepository handoverProofRepository;
    private final MaterialListingRepository listingRepository;
    private final UserRepository userRepository;
    private final NotificationHelperService notificationHelper;
    private final FileStorageAdapter fileStorageAdapter;

    public ExchangeService(
        ExchangeRepository exchangeRepository,
        HandoverProofRepository handoverProofRepository,
        MaterialListingRepository listingRepository,
        UserRepository userRepository,
        NotificationHelperService notificationHelper,
        FileStorageAdapter fileStorageAdapter
    ) {
        this.exchangeRepository = exchangeRepository;
        this.handoverProofRepository = handoverProofRepository;
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
        this.notificationHelper = notificationHelper;
        this.fileStorageAdapter = fileStorageAdapter;
    }

    @Transactional
    public ExchangeDto schedulePickup(
        Long exchangeId,
        UserPrincipal principal,
        ScheduleExchangeRequest dto
    ) {
        Exchange exchange = exchangeRepository.findByIdForUpdate(exchangeId)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange not found: " + exchangeId));

        ParticipantContext participants = assertParticipant(exchange, principal);

        if (exchange.getStatus() != ExchangeStatus.RESERVED && exchange.getStatus() != ExchangeStatus.SCHEDULED) {
            throw new ConflictException(
                "Collection slot cannot be changed once exchange status is " + exchange.getStatus()
            );
        }

        MaterialListing listing = exchange.getRequest().getListing();
        LocalDateTime slot = dto.pickupSlot();
        if (slot.isBefore(listing.getPickupWindowStart()) || slot.isAfter(listing.getPickupWindowEnd())) {
            throw new BusinessRuleException(
                "Pickup slot must fall within listing availability window ("
                    + listing.getPickupWindowStart() + " to " + listing.getPickupWindowEnd() + ")"
            );
        }

        User scheduler = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        exchange.setPickupSlot(slot);
        exchange.setPickupNotes(dto.pickupNotes() != null ? dto.pickupNotes().trim() : null);
        exchange.setScheduledByUser(scheduler);
        exchange.setStatus(ExchangeStatus.SCHEDULED);
        Exchange saved = exchangeRepository.save(exchange);

        User counterpart = participants.isSupplier() ? participants.buyerUser() : participants.supplierUser();
        notificationHelper.notifyUser(
            counterpart,
            "PICKUP_SCHEDULED",
            "Collection slot scheduled",
            scheduler.getName() + " scheduled pickup for Exchange #" + saved.getId()
                + " (" + listing.getTitle() + ") at " + slot + ".",
            "EXCHANGE",
            saved.getId()
        );

        return toDto(saved, "Collection slot scheduled");
    }

    @Transactional
    public ExchangeDto confirmHandover(
        Long exchangeId,
        UserPrincipal principal,
        HandoverConfirmationRequest dto
    ) {
        Exchange exchange = exchangeRepository.findByIdForUpdate(exchangeId)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange not found: " + exchangeId));

        ParticipantContext participants = assertParticipant(exchange, principal);

        if (exchange.getStatus() == ExchangeStatus.RESERVED) {
            throw new BusinessRuleException("Pickup slot must be scheduled before confirming handover");
        }
        if (exchange.getStatus() != ExchangeStatus.SCHEDULED && exchange.getStatus() != ExchangeStatus.IN_HANDOVER) {
            throw new BusinessRuleException(
                "Handover cannot be confirmed when exchange status is " + exchange.getStatus()
            );
        }

        MaterialListing listing = exchange.getRequest().getListing();
        if (dto.confirmedQty().compareTo(listing.getQuantity()) > 0) {
            throw new BusinessRuleException(
                "Confirmed quantity (" + dto.confirmedQty() + ") cannot exceed total listed quantity ("
                    + listing.getQuantity() + " " + listing.getUnit() + ")"
            );
        }

        HandoverProof proof = handoverProofRepository.findByExchangeId(exchange.getId())
            .orElseGet(() -> {
                HandoverProof hp = new HandoverProof();
                hp.setExchange(exchange);
                hp.setDiscrepancyFlag(Boolean.FALSE);
                return hp;
            });

        LocalDateTime now = LocalDateTime.now();
        if (participants.isSupplier()) {
            if (proof.getSupplierConfirmedAt() != null) {
                throw new BusinessRuleException("Supplier has already submitted handover confirmation for this exchange");
            }
            proof.setSupplierQty(dto.confirmedQty());
            proof.setSupplierConfirmedAt(now);
            proof.setSupplierNotes(dto.notes() != null ? dto.notes().trim() : null);
        } else {
            if (proof.getBuyerConfirmedAt() != null) {
                throw new BusinessRuleException("Buyer has already submitted handover confirmation for this exchange");
            }
            proof.setBuyerQty(dto.confirmedQty());
            proof.setBuyerConfirmedAt(now);
            proof.setBuyerNotes(dto.notes() != null ? dto.notes().trim() : null);
        }

        if (dto.proofUrl() != null && !dto.proofUrl().isBlank()) {
            proof.setProofUrl(dto.proofUrl().trim());
        }

        String responseMessage;
        boolean bothConfirmed = proof.getSupplierConfirmedAt() != null && proof.getBuyerConfirmedAt() != null;
        if (bothConfirmed) {
            if (proof.getSupplierQty().compareTo(proof.getBuyerQty()) == 0) {
                proof.setDiscrepancyFlag(Boolean.FALSE);
                proof.setVerifiedQty(proof.getSupplierQty());
                proof.setResolutionNotes("Two-party matched handover confirmation.");
                proof.setConfirmedAt(now);
                exchange.setStatus(ExchangeStatus.VERIFIED);
                responseMessage = "Two-party handover matched and verified";

                markListingCompletedIfFullyExchanged(listing, exchange.getId());

                notificationHelper.notifyUser(
                    participants.supplierUser(),
                    "EXCHANGE_VERIFIED",
                    "Exchange verified",
                    "Exchange #" + exchange.getId() + " (" + listing.getTitle() + ") verified at "
                        + proof.getVerifiedQty() + " " + listing.getUnit() + ".",
                    "EXCHANGE",
                    exchange.getId()
                );
                notificationHelper.notifyUser(
                    participants.buyerUser(),
                    "EXCHANGE_VERIFIED",
                    "Exchange verified",
                    "Exchange #" + exchange.getId() + " (" + listing.getTitle() + ") verified at "
                        + proof.getVerifiedQty() + " " + listing.getUnit() + ".",
                    "EXCHANGE",
                    exchange.getId()
                );
            } else {
                proof.setDiscrepancyFlag(Boolean.TRUE);
                exchange.setStatus(ExchangeStatus.DISPUTED);
                responseMessage = "Quantity discrepancy detected; escalated to verifier review";

                String alertMsg = "Exchange #" + exchange.getId() + " (" + listing.getTitle()
                    + ") has mismatched quantities: Supplier confirmed " + proof.getSupplierQty()
                    + ", Buyer confirmed " + proof.getBuyerQty() + " " + listing.getUnit() + ".";

                notificationHelper.notifyUser(
                    participants.supplierUser(),
                    "DISCREPANCY_ALERT",
                    "Handover quantity discrepancy",
                    alertMsg,
                    "EXCHANGE",
                    exchange.getId()
                );
                notificationHelper.notifyUser(
                    participants.buyerUser(),
                    "DISCREPANCY_ALERT",
                    "Handover quantity discrepancy",
                    alertMsg,
                    "EXCHANGE",
                    exchange.getId()
                );
                notificationHelper.notifyVerifiers(
                    "DISCREPANCY_ALERT",
                    "Handover discrepancy requires review",
                    alertMsg,
                    "EXCHANGE",
                    exchange.getId()
                );
            }
        } else {
            exchange.setStatus(ExchangeStatus.IN_HANDOVER);
            responseMessage = "Handover confirmation recorded; awaiting counterpart confirmation";
            User counterpart = participants.isSupplier() ? participants.buyerUser() : participants.supplierUser();
            notificationHelper.notifyUser(
                counterpart,
                "HANDOVER_PARTIAL",
                "Counterpart confirmed handover",
                (participants.isSupplier() ? "Supplier" : "Buyer") + " confirmed " + dto.confirmedQty()
                    + " " + listing.getUnit() + " for Exchange #" + exchange.getId() + ". Please confirm your count.",
                "EXCHANGE",
                exchange.getId()
            );
        }

        HandoverProof savedProof = handoverProofRepository.save(proof);
        exchange.setHandoverProof(savedProof);
        Exchange savedExchange = exchangeRepository.save(exchange);
        return toDto(savedExchange, responseMessage);
    }

    @Transactional
    public ExchangeDto uploadHandoverProofImage(
        Long exchangeId,
        UserPrincipal principal,
        MultipartFile file
    ) {
        Exchange exchange = exchangeRepository.findByIdForUpdate(exchangeId)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange not found: " + exchangeId));
        assertParticipant(exchange, principal);

        if (exchange.getStatus() == ExchangeStatus.CANCELLED || exchange.getStatus() == ExchangeStatus.VERIFIED) {
            throw new ConflictException("Cannot upload proof for an exchange with status " + exchange.getStatus());
        }

        FileStorageAdapter.StoredFile stored = fileStorageAdapter.storeImage(file);
        HandoverProof proof = handoverProofRepository.findByExchangeId(exchange.getId())
            .orElseGet(() -> {
                HandoverProof hp = new HandoverProof();
                hp.setExchange(exchange);
                hp.setDiscrepancyFlag(Boolean.FALSE);
                return hp;
            });
        proof.setProofUrl(stored.fileUrl());
        HandoverProof savedProof = handoverProofRepository.save(proof);
        exchange.setHandoverProof(savedProof);
        return toDto(exchange, "Handover proof image uploaded");
    }

    @Transactional(readOnly = true)
    public List<ExchangeDto> listExchanges(UserPrincipal principal, ExchangeStatus statusFilter) {
        List<Exchange> raw = principal.getRole() == Role.VERIFIER
            ? exchangeRepository.findAllByOrderByCreatedAtDesc()
            : exchangeRepository.findByParticipantUserId(principal.getId());

        return raw.stream()
            .filter(ex -> statusFilter == null || ex.getStatus() == statusFilter)
            .map(ex -> toDto(ex, null))
            .toList();
    }

    @Transactional(readOnly = true)
    public ExchangeDto getExchange(Long id, UserPrincipal principal) {
        Exchange exchange = exchangeRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Exchange not found: " + id));
        if (principal.getRole() != Role.VERIFIER) {
            assertParticipant(exchange, principal);
        }
        return toDto(exchange, null);
    }

    public void markListingCompletedIfFullyExchanged(MaterialListing listing, Long currentVerifiedExchangeId) {
        if (listing.getAvailableQuantity().compareTo(BigDecimal.ZERO) > 0) {
            return;
        }
        List<Exchange> exchanges = exchangeRepository.findByListingId(listing.getId());
        boolean allFinished = exchanges.stream().allMatch(ex ->
            ex.getId().equals(currentVerifiedExchangeId)
                || ex.getStatus() == ExchangeStatus.VERIFIED
                || ex.getStatus() == ExchangeStatus.CANCELLED
        );
        if (allFinished) {
            listing.setStatus(ListingStatus.COMPLETED);
            listingRepository.save(listing);
        }
    }

    private ParticipantContext assertParticipant(Exchange exchange, UserPrincipal principal) {
        if (principal.getRole() != Role.ORGANIZATION || principal.getBusinessProfileId() == null) {
            throw new ForbiddenException("Only participating organizations can perform this action");
        }
        BusinessProfile supplierOrg = exchange.getRequest().getListing().getSupplier();
        BusinessProfile buyerOrg = exchange.getRequest().getBuyer();
        boolean isSupplier = supplierOrg.getId().equals(principal.getBusinessProfileId());
        boolean isBuyer = buyerOrg.getId().equals(principal.getBusinessProfileId());
        if (!isSupplier && !isBuyer) {
            throw new ForbiddenException("Only the participating supplier or buyer organization can perform this action");
        }
        return new ParticipantContext(isSupplier, supplierOrg.getUser(), buyerOrg.getUser());
    }

    public ExchangeDto toDto(Exchange ex, String message) {
        ExchangeRequest req = ex.getRequest();
        MaterialListing listing = req.getListing();
        BusinessProfile supplier = listing.getSupplier();
        BusinessProfile buyer = req.getBuyer();
        HandoverProof hp = ex.getHandoverProof() != null
            ? ex.getHandoverProof()
            : handoverProofRepository.findByExchangeId(ex.getId()).orElse(null);

        HandoverProofDto proofDto = hp == null ? null : new HandoverProofDto(
            hp.getId(),
            hp.getSupplierQty(),
            hp.getBuyerQty(),
            hp.getSupplierConfirmedAt(),
            hp.getBuyerConfirmedAt(),
            hp.getSupplierNotes(),
            hp.getBuyerNotes(),
            hp.getProofUrl(),
            hp.getDiscrepancyFlag(),
            hp.getVerifier() != null ? hp.getVerifier().getId() : null,
            hp.getVerifier() != null ? hp.getVerifier().getName() : null,
            hp.getVerifiedQty(),
            hp.getResolutionNotes(),
            hp.getConfirmedAt()
        );

        return new ExchangeDto(
            ex.getId(),
            req.getId(),
            listing.getId(),
            listing.getTitle(),
            listing.getCategory(),
            listing.getUnit(),
            listing.getLocation(),
            listing.getPickupWindowStart(),
            listing.getPickupWindowEnd(),
            supplier.getUser().getId(),
            supplier.getOrganizationName(),
            buyer.getUser().getId(),
            buyer.getOrganizationName(),
            ex.getAgreedQty(),
            ex.getPickupSlot(),
            ex.getPickupNotes(),
            ex.getScheduledByUser() != null ? ex.getScheduledByUser().getId() : null,
            ex.getStatus(),
            proofDto,
            ex.getCreatedAt(),
            ex.getUpdatedAt(),
            message
        );
    }

    private record ParticipantContext(boolean isSupplier, User supplierUser, User buyerUser) {}
}
