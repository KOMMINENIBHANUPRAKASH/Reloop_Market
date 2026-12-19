package com.reloop.market.controller;

import com.reloop.market.dto.report.CircularityReportDto;
import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.entity.enums.MaterialCategory;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.CircularityReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports/circularity")
@PreAuthorize("hasAnyRole('ORGANIZATION', 'VERIFIER')")
@Tag(name = "Circularity Reports", description = "Verified circularity metrics, category/period/status breakdowns, and CSV export")
public class CircularityReportController {

    private final CircularityReportService reportService;

    public CircularityReportController(CircularityReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    @Operation(summary = "Get circularity report distinguishing listed, requested, reserved, and verified exchanged quantities")
    public ResponseEntity<CircularityReportDto> getReport(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
        @RequestParam(required = false) MaterialCategory category,
        @RequestParam(required = false) ExchangeStatus status,
        @RequestParam(defaultValue = "false") boolean myOrgOnly
    ) {
        return ResponseEntity.ok(
            reportService.generateReport(principal, fromDate, toDate, category, status, myOrgOnly)
        );
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export filtered circularity exchange records as CSV")
    public ResponseEntity<byte[]> exportCsv(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
        @RequestParam(required = false) MaterialCategory category,
        @RequestParam(required = false) ExchangeStatus status,
        @RequestParam(defaultValue = "false") boolean myOrgOnly
    ) {
        String csv = reportService.exportCsv(principal, fromDate, toDate, category, status, myOrgOnly);
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"reloop-circularity-report.csv\"")
            .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
