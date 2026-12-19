package com.reloop.market.controller;

import com.reloop.market.dto.exchange.ExchangeDto;
import com.reloop.market.dto.exchange.HandoverConfirmationRequest;
import com.reloop.market.dto.exchange.ScheduleExchangeRequest;
import com.reloop.market.entity.enums.ExchangeStatus;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.ExchangeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/exchanges")
@Tag(name = "Exchanges & Handover", description = "Pickup scheduling, two-party handover confirmation, proof uploads, and discrepancy detection")
public class ExchangeController {

    private final ExchangeService exchangeService;

    public ExchangeController(ExchangeService exchangeService) {
        this.exchangeService = exchangeService;
    }

    @GetMapping
    @Operation(summary = "List exchanges for the authenticated participant (or all for Verifier)")
    public ResponseEntity<List<ExchangeDto>> listExchanges(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(required = false) ExchangeStatus status
    ) {
        return ResponseEntity.ok(exchangeService.listExchanges(principal, status));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details and handover proof status for an exchange")
    public ResponseEntity<ExchangeDto> getExchange(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(exchangeService.getExchange(id, principal));
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Schedule or update the collection pickup slot (Participating Buyer or Supplier organization)")
    public ResponseEntity<ExchangeDto> schedulePickup(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody ScheduleExchangeRequest request
    ) {
        return ResponseEntity.ok(exchangeService.schedulePickup(id, principal, request));
    }

    @PostMapping("/{id}/handover")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Confirm exchanged material quantity as participating Supplier or Buyer organization")
    public ResponseEntity<ExchangeDto> confirmHandover(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody HandoverConfirmationRequest request
    ) {
        ExchangeDto result = exchangeService.confirmHandover(id, principal, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping(value = "/{id}/handover/proof", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Upload handover proof photo for an exchange")
    public ResponseEntity<ExchangeDto> uploadProof(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(exchangeService.uploadHandoverProofImage(id, principal, file));
    }
}
