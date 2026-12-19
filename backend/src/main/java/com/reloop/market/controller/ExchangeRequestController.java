package com.reloop.market.controller;

import com.reloop.market.dto.request.CreateExchangeRequestDto;
import com.reloop.market.dto.request.ExchangeRequestDto;
import com.reloop.market.dto.request.NegotiationDecisionRequest;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.ExchangeRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Exchange Requests & Negotiation", description = "Request material quantities, negotiate counter-offers with full history, and reserve stock")
public class ExchangeRequestController {

    private final ExchangeRequestService exchangeRequestService;

    public ExchangeRequestController(ExchangeRequestService exchangeRequestService) {
        this.exchangeRequestService = exchangeRequestService;
    }

    @PostMapping("/material-listings/{id}/requests")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Submit a quantity request and optional proposed terms for another organization's listing")
    public ResponseEntity<ExchangeRequestDto> createRequest(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody CreateExchangeRequestDto request
    ) {
        ExchangeRequestDto created = exchangeRequestService.createRequest(id, principal, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/exchange-requests/{id}")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Accept, reject, counter, or cancel an exchange request based on turn ownership")
    public ResponseEntity<ExchangeRequestDto> decideOnRequest(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody NegotiationDecisionRequest request
    ) {
        return ResponseEntity.ok(exchangeRequestService.decideOnRequest(id, principal, request));
    }

    @GetMapping("/exchange-requests/incoming")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "List incoming exchange requests on the logged-in organization's listings")
    public ResponseEntity<List<ExchangeRequestDto>> listIncoming(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(exchangeRequestService.listIncoming(principal));
    }

    @GetMapping("/exchange-requests/outgoing")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "List outgoing exchange requests submitted by the logged-in organization")
    public ResponseEntity<List<ExchangeRequestDto>> listOutgoing(
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(exchangeRequestService.listOutgoing(principal));
    }

    @GetMapping("/exchange-requests/{id}")
    @Operation(summary = "Get exchange request details including full negotiation history")
    public ResponseEntity<ExchangeRequestDto> getRequest(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(exchangeRequestService.getRequest(id, principal));
    }
}
