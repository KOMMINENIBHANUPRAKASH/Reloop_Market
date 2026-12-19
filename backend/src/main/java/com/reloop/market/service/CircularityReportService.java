package com.reloop.market.service;

import com.reloop.market.dto.report.*;
import com.reloop.market.entity.*;
import com.reloop.market.entity.enums.*;
import com.reloop.market.repository.ExchangeRepository;
import com.reloop.market.repository.ExchangeRequestRepository;
import com.reloop.market.repository.HandoverProofRepository;
import com.reloop.market.repository.MaterialListingRepository;
import com.reloop.market.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class CircularityReportService {

    private static final String METHODOLOGY_NOTE =
        "Measurement Rule (SDG 9 & SDG 12): Counts and quantities reflect only recorded platform database events. "
            + "Verified Exchanged Quantity includes strictly exchanges with status VERIFIED and confirmed handover proof, "
            + "reported separately from Listed, Requested, and Reserved quantities. No lifecycle emissions or societal "
            + "savings are inferred from application records alone.";

    private final MaterialListingRepository listingRepository;
    private final ExchangeRequestRepository requestRepository;
    private final ExchangeRepository exchangeRepository;
    private final HandoverProofRepository handoverProofRepository;

    public CircularityReportService(
        MaterialListingRepository listingRepository,
        ExchangeRequestRepository requestRepository,
        ExchangeRepository exchangeRepository,
        HandoverProofRepository handoverProofRepository
    ) {
        this.listingRepository = listingRepository;
        this.requestRepository = requestRepository;
        this.exchangeRepository = exchangeRepository;
        this.handoverProofRepository = handoverProofRepository;
    }

    @Transactional(readOnly = true)
    public CircularityReportDto generateReport(
        UserPrincipal principal,
        LocalDate fromDate,
        LocalDate toDate,
        MaterialCategory categoryFilter,
        ExchangeStatus statusFilter,
        boolean myOrgOnly
    ) {
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("toDate cannot be before fromDate");
        }

        boolean restrictToOrg = myOrgOnly && principal != null && principal.getRole() != Role.VERIFIER;
        Long orgId = principal != null ? principal.getBusinessProfileId() : null;

        List<MaterialListing> listings = listingRepository.findAll().stream()
            .filter(l -> l.getStatus() != ListingStatus.REMOVED)
            .filter(l -> categoryFilter == null || l.getCategory() == categoryFilter)
            .filter(l -> isWithinDateRange(l.getCreatedAt(), fromDate, toDate))
            .filter(l -> !restrictToOrg || (orgId != null && l.getSupplier().getId().equals(orgId)))
            .toList();

        List<ExchangeRequest> requests = requestRepository.findAll().stream()
            .filter(r -> categoryFilter == null || r.getListing().getCategory() == categoryFilter)
            .filter(r -> isWithinDateRange(r.getCreatedAt(), fromDate, toDate))
            .filter(r -> !restrictToOrg || (orgId != null
                && (r.getListing().getSupplier().getId().equals(orgId)
                    || r.getBuyer().getId().equals(orgId))))
            .toList();

        List<Exchange> exchanges = exchangeRepository.findAllByOrderByCreatedAtDesc().stream()
            .filter(e -> categoryFilter == null || e.getRequest().getListing().getCategory() == categoryFilter)
            .filter(e -> statusFilter == null || e.getStatus() == statusFilter)
            .filter(e -> isWithinDateRange(e.getCreatedAt(), fromDate, toDate))
            .filter(e -> !restrictToOrg || (orgId != null
                && (e.getRequest().getListing().getSupplier().getId().equals(orgId)
                    || e.getRequest().getBuyer().getId().equals(orgId))))
            .toList();

        Map<Long, HandoverProof> proofByExchangeId = new HashMap<>();
        for (HandoverProof hp : handoverProofRepository.findAll()) {
            proofByExchangeId.put(hp.getExchange().getId(), hp);
        }

        BigDecimal totalListed = BigDecimal.ZERO;
        BigDecimal totalAvailable = BigDecimal.ZERO;
        for (MaterialListing l : listings) {
            totalListed = totalListed.add(l.getQuantity());
            totalAvailable = totalAvailable.add(l.getAvailableQuantity());
        }

        BigDecimal totalRequested = BigDecimal.ZERO;
        long submittedEvents = requests.size();
        long approvedEvents = 0;
        for (ExchangeRequest r : requests) {
            totalRequested = totalRequested.add(r.getRequestedQty());
            if (r.getStatus() == ExchangeRequestStatus.ACCEPTED) {
                approvedEvents++;
            }
        }

        BigDecimal totalReserved = BigDecimal.ZERO;
        BigDecimal totalVerified = BigDecimal.ZERO;
        long verifiedEvents = 0;
        long disputedEvents = 0;

        Map<MaterialCategory, CategoryAccumulator> catMap = new EnumMap<>(MaterialCategory.class);
        Map<String, PeriodAccumulator> periodMap = new TreeMap<>();
        Map<ExchangeStatus, StatusAccumulator> statusMap = new EnumMap<>(ExchangeStatus.class);
        for (ExchangeStatus es : ExchangeStatus.values()) {
            statusMap.put(es, new StatusAccumulator());
        }

        for (MaterialListing l : listings) {
            catMap.computeIfAbsent(l.getCategory(), k -> new CategoryAccumulator())
                .listed = catMap.get(l.getCategory()).listed.add(l.getQuantity());
            String p = toDateString(l.getCreatedAt());
            periodMap.computeIfAbsent(p, k -> new PeriodAccumulator()).listed =
                periodMap.get(p).listed.add(l.getQuantity());
        }

        for (ExchangeRequest r : requests) {
            MaterialCategory cat = r.getListing().getCategory();
            CategoryAccumulator ca = catMap.computeIfAbsent(cat, k -> new CategoryAccumulator());
            ca.requested = ca.requested.add(r.getRequestedQty());
            ca.submittedCount++;
            if (r.getStatus() == ExchangeRequestStatus.ACCEPTED) {
                ca.approvedCount++;
            }

            String p = toDateString(r.getCreatedAt());
            PeriodAccumulator pa = periodMap.computeIfAbsent(p, k -> new PeriodAccumulator());
            pa.requested = pa.requested.add(r.getRequestedQty());
            pa.submittedCount++;
            if (r.getStatus() == ExchangeRequestStatus.ACCEPTED) {
                pa.approvedCount++;
            }
        }

        List<ExchangeReportRowDto> rows = new ArrayList<>();
        for (Exchange ex : exchanges) {
            MaterialListing listing = ex.getRequest().getListing();
            MaterialCategory cat = listing.getCategory();
            HandoverProof hp = proofByExchangeId.get(ex.getId());
            BigDecimal verifiedQty = (ex.getStatus() == ExchangeStatus.VERIFIED && hp != null && hp.getVerifiedQty() != null)
                ? hp.getVerifiedQty()
                : BigDecimal.ZERO;

            boolean isActiveReserved = ex.getStatus() == ExchangeStatus.RESERVED
                || ex.getStatus() == ExchangeStatus.SCHEDULED
                || ex.getStatus() == ExchangeStatus.IN_HANDOVER
                || ex.getStatus() == ExchangeStatus.DISPUTED;

            CategoryAccumulator ca = catMap.computeIfAbsent(cat, k -> new CategoryAccumulator());
            String p = toDateString(ex.getCreatedAt());
            PeriodAccumulator pa = periodMap.computeIfAbsent(p, k -> new PeriodAccumulator());

            if (isActiveReserved) {
                totalReserved = totalReserved.add(ex.getAgreedQty());
                ca.reserved = ca.reserved.add(ex.getAgreedQty());
                pa.reserved = pa.reserved.add(ex.getAgreedQty());
            }

            if (ex.getStatus() == ExchangeStatus.VERIFIED) {
                totalVerified = totalVerified.add(verifiedQty);
                verifiedEvents++;
                ca.verified = ca.verified.add(verifiedQty);
                ca.verifiedCount++;
                pa.verified = pa.verified.add(verifiedQty);
                pa.verifiedCount++;
            } else if (ex.getStatus() == ExchangeStatus.DISPUTED) {
                disputedEvents++;
                ca.disputedCount++;
            }

            StatusAccumulator sa = statusMap.get(ex.getStatus());
            sa.count++;
            sa.agreedQty = sa.agreedQty.add(ex.getAgreedQty());
            sa.verifiedQty = sa.verifiedQty.add(verifiedQty);

            rows.add(new ExchangeReportRowDto(
                ex.getId(),
                ex.getRequest().getId(),
                listing.getId(),
                listing.getTitle(),
                cat,
                listing.getUnit(),
                listing.getSupplier().getOrganizationName(),
                ex.getRequest().getBuyer().getOrganizationName(),
                ex.getAgreedQty(),
                ex.getStatus() == ExchangeStatus.VERIFIED ? verifiedQty : null,
                ex.getStatus(),
                ex.getPickupSlot(),
                hp != null ? hp.getConfirmedAt() : null,
                ex.getCreatedAt()
            ));
        }

        CircularitySummaryDto summary = new CircularitySummaryDto(
            totalListed,
            totalAvailable,
            totalRequested,
            totalReserved,
            totalVerified,
            listings.size(),
            submittedEvents,
            approvedEvents,
            verifiedEvents,
            disputedEvents
        );

        List<CategoryCircularityDto> byCategory = catMap.entrySet().stream()
            .map(e -> new CategoryCircularityDto(
                e.getKey(),
                e.getValue().listed,
                e.getValue().requested,
                e.getValue().reserved,
                e.getValue().verified,
                e.getValue().submittedCount,
                e.getValue().approvedCount,
                e.getValue().verifiedCount,
                e.getValue().disputedCount
            ))
            .toList();

        List<PeriodCircularityDto> byPeriod = periodMap.entrySet().stream()
            .map(e -> new PeriodCircularityDto(
                e.getKey(),
                e.getValue().listed,
                e.getValue().requested,
                e.getValue().reserved,
                e.getValue().verified,
                e.getValue().submittedCount,
                e.getValue().approvedCount,
                e.getValue().verifiedCount
            ))
            .toList();

        List<StatusCircularityDto> byStatus = statusMap.entrySet().stream()
            .map(e -> new StatusCircularityDto(
                e.getKey(),
                e.getValue().count,
                e.getValue().agreedQty,
                e.getValue().verifiedQty
            ))
            .toList();

        return new CircularityReportDto(summary, byCategory, byPeriod, byStatus, rows, METHODOLOGY_NOTE);
    }

    @Transactional(readOnly = true)
    public String exportCsv(
        UserPrincipal principal,
        LocalDate fromDate,
        LocalDate toDate,
        MaterialCategory categoryFilter,
        ExchangeStatus statusFilter,
        boolean myOrgOnly
    ) {
        CircularityReportDto report = generateReport(principal, fromDate, toDate, categoryFilter, statusFilter, myOrgOnly);
        StringBuilder sb = new StringBuilder();
        sb.append("Exchange ID,Request ID,Listing ID,Listing Title,Category,Unit,Supplier,Buyer,Agreed Qty,Verified Exchanged Qty,Status,Pickup Slot,Verified At,Created At\n");

        for (ExchangeReportRowDto row : report.records()) {
            sb.append(row.exchangeId()).append(',')
                .append(row.requestId()).append(',')
                .append(row.listingId()).append(',')
                .append(csvEscape(row.listingTitle())).append(',')
                .append(row.category()).append(',')
                .append(row.unit()).append(',')
                .append(csvEscape(row.supplierOrganization())).append(',')
                .append(csvEscape(row.buyerOrganization())).append(',')
                .append(row.agreedQty()).append(',')
                .append(row.verifiedQty() != null ? row.verifiedQty() : "").append(',')
                .append(row.status()).append(',')
                .append(csvEscape(row.pickupSlot() != null ? row.pickupSlot().toString() : "")).append(',')
                .append(csvEscape(row.confirmedAt() != null ? row.confirmedAt().toString() : "")).append(',')
                .append(csvEscape(row.createdAt() != null ? row.createdAt().toString() : ""))
                .append('\n');
        }
        return sb.toString();
    }

    private boolean isWithinDateRange(Instant timestamp, LocalDate fromDate, LocalDate toDate) {
        if (timestamp == null) return true;
        LocalDate d = LocalDate.ofInstant(timestamp, ZoneOffset.UTC);
        if (fromDate != null && d.isBefore(fromDate)) return false;
        if (toDate != null && d.isAfter(toDate)) return false;
        return true;
    }

    private String toDateString(Instant timestamp) {
        if (timestamp == null) return LocalDate.now(ZoneOffset.UTC).toString();
        return LocalDate.ofInstant(timestamp, ZoneOffset.UTC).toString();
    }

    private String csvEscape(String value) {
        if (value == null) return "";
        String sanitized = value;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                sanitized = "'" + sanitized;
            }
        }
        boolean needsQuotes = sanitized.contains(",") || sanitized.contains("\"")
            || sanitized.contains("\n") || sanitized.contains("\r");
        if (needsQuotes) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    private static class CategoryAccumulator {
        BigDecimal listed = BigDecimal.ZERO;
        BigDecimal requested = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        BigDecimal verified = BigDecimal.ZERO;
        long submittedCount = 0;
        long approvedCount = 0;
        long verifiedCount = 0;
        long disputedCount = 0;
    }

    private static class PeriodAccumulator {
        BigDecimal listed = BigDecimal.ZERO;
        BigDecimal requested = BigDecimal.ZERO;
        BigDecimal reserved = BigDecimal.ZERO;
        BigDecimal verified = BigDecimal.ZERO;
        long submittedCount = 0;
        long approvedCount = 0;
        long verifiedCount = 0;
    }

    private static class StatusAccumulator {
        long count = 0;
        BigDecimal agreedQty = BigDecimal.ZERO;
        BigDecimal verifiedQty = BigDecimal.ZERO;
    }
}
