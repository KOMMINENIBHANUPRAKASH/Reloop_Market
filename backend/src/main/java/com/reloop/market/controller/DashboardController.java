package com.reloop.market.controller;

import com.reloop.market.dto.report.CircularitySummaryDto;
import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.FlagStatus;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.VerificationStatus;
import com.reloop.market.repository.*;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.CircularityReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "Role-specific dashboard summary metrics")
public class DashboardController {

    private final MaterialListingRepository listingRepository;
    private final ExchangeRequestRepository requestRepository;
    private final ExchangeRepository exchangeRepository;
    private final ListingFlagRepository flagRepository;
    private final NotificationRepository notificationRepository;
    private final BusinessProfileRepository businessProfileRepository;
    private final CircularityReportService circularityReportService;

    public DashboardController(
        MaterialListingRepository listingRepository,
        ExchangeRequestRepository requestRepository,
        ExchangeRepository exchangeRepository,
        ListingFlagRepository flagRepository,
        NotificationRepository notificationRepository,
        BusinessProfileRepository businessProfileRepository,
        CircularityReportService circularityReportService
    ) {
        this.listingRepository = listingRepository;
        this.requestRepository = requestRepository;
        this.exchangeRepository = exchangeRepository;
        this.flagRepository = flagRepository;
        this.notificationRepository = notificationRepository;
        this.businessProfileRepository = businessProfileRepository;
        this.circularityReportService = circularityReportService;
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    @Operation(summary = "Get role-specific summary metrics for the authenticated user")
    public ResponseEntity<Map<String, Object>> summary(@AuthenticationPrincipal UserPrincipal principal) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("role", principal.getRole().name());
        result.put("unreadNotifications", notificationRepository.countByUserIdAndIsReadFalse(principal.getId()));

        Long profileId = principal.getBusinessProfileId();
        switch (principal.getRole()) {
            case ORGANIZATION -> {
                var allListings = listingRepository.findAll();
                long myListings = allListings.stream()
                    .filter(l -> l.getSupplier().getId().equals(profileId))
                    .count();
                long activeListings = allListings.stream()
                    .filter(l -> l.getSupplier().getId().equals(profileId) && l.getStatus() == ListingStatus.ACTIVE)
                    .count();
                long availableListings = allListings.stream()
                    .filter(l -> l.getStatus() == ListingStatus.ACTIVE && !l.getSupplier().getId().equals(profileId))
                    .count();
                long incomingRequests = requestRepository.findByListingSupplierIdOrderByUpdatedAtDesc(profileId).size();
                long outgoingRequests = requestRepository.findByBuyerIdOrderByUpdatedAtDesc(profileId).size();

                result.put("myListings", myListings);
                result.put("activeListings", activeListings);
                result.put("incomingRequests", incomingRequests);
                result.put("availableListings", availableListings);
                result.put("outgoingRequests", outgoingRequests);
            }
            case VERIFIER -> {
                long openFlags = flagRepository.findByStatusOrderByCreatedAtDesc(FlagStatus.OPEN).size();
                long disputedExchanges = exchangeRepository.findByStatusOrderByUpdatedAtDesc(ExchangeStatus.DISPUTED).size();
                long verifiedExchanges = exchangeRepository.findByStatusOrderByUpdatedAtDesc(ExchangeStatus.VERIFIED).size();
                long pendingProfiles = businessProfileRepository
                    .findByVerificationStatusOrderByCreatedAtAsc(VerificationStatus.PENDING)
                    .size();
                CircularitySummaryDto reportSummary = circularityReportService
                    .generateReport(principal, null, null, null, null, false)
                    .summary();

                result.put("openFlags", openFlags);
                result.put("disputedExchanges", disputedExchanges);
                result.put("verifiedExchanges", verifiedExchanges);
                result.put("pendingProfiles", pendingProfiles);
                result.put("listedQuantity", reportSummary.listedQuantity());
                result.put("reservedQuantity", reportSummary.reservedQuantity());
                result.put("verifiedExchangedQuantity", reportSummary.verifiedExchangedQuantity());
                result.put("submittedEventsCount", reportSummary.submittedEventsCount());
            }
        }
        return ResponseEntity.ok(result);
    }
}
