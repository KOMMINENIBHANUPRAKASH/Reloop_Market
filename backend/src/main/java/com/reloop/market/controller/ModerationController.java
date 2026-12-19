package com.reloop.market.controller;

import com.reloop.market.dto.exchange.ExchangeDto;
import com.reloop.market.dto.moderation.*;
import com.reloop.market.entity.enums.FlagStatus;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.ModerationService;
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
@Tag(name = "Moderation & Verifier Queue", description = "Flag questionable listings, review moderation queue, and resolve handover disputes")
public class ModerationController {

    private final ModerationService moderationService;

    public ModerationController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    @PostMapping("/material-listings/{id}/flags")
    @Operation(summary = "Flag a questionable, unsafe, or miscategorized listing (Authenticated)")
    public ResponseEntity<ListingFlagDto> flagListing(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody CreateFlagRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(moderationService.flagListing(id, principal, request));
    }

    @GetMapping("/verifier/flags")
    @PreAuthorize("hasRole('VERIFIER')")
    @Operation(summary = "List listing flags in the verifier moderation queue")
    public ResponseEntity<List<ListingFlagDto>> listFlags(
        @RequestParam(required = false) FlagStatus status
    ) {
        return ResponseEntity.ok(moderationService.listFlags(status));
    }

    @PatchMapping("/verifier/flags/{id}")
    @PreAuthorize("hasRole('VERIFIER')")
    @Operation(summary = "Dismiss a listing flag or remove the flagged listing (Verifier only)")
    public ResponseEntity<ListingFlagDto> reviewFlag(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody ReviewFlagRequest request
    ) {
        return ResponseEntity.ok(moderationService.reviewFlag(id, principal, request));
    }

    @GetMapping("/verifier/disputes")
    @PreAuthorize("hasRole('VERIFIER')")
    @Operation(summary = "List disputed exchanges with handover quantity mismatches (Verifier only)")
    public ResponseEntity<List<ExchangeDto>> listDisputes() {
        return ResponseEntity.ok(moderationService.listDisputedExchanges());
    }

    @PostMapping("/verifier/exchanges/{id}/resolve")
    @PreAuthorize("hasRole('VERIFIER')")
    @Operation(summary = "Resolve a disputed handover by setting verified quantity or cancelling (Verifier only)")
    public ResponseEntity<ExchangeDto> resolveDispute(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody ResolveDisputeRequest request
    ) {
        return ResponseEntity.ok(moderationService.resolveDispute(id, principal, request));
    }
}
