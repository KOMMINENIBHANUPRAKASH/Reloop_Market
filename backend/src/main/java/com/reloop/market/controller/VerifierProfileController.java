package com.reloop.market.controller;

import com.reloop.market.dto.auth.BusinessProfileDto;
import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.enums.VerificationStatus;
import com.reloop.market.exception.BusinessRuleException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.repository.BusinessProfileRepository;
import com.reloop.market.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/verifier/profiles")
@PreAuthorize("hasRole('VERIFIER')")
@Tag(name = "Verifier Profile Moderation", description = "Verifier-only business profile verification endpoints")
public class VerifierProfileController {

    private final BusinessProfileRepository businessProfileRepository;

    public VerifierProfileController(BusinessProfileRepository businessProfileRepository) {
        this.businessProfileRepository = businessProfileRepository;
    }

    public record VerifyBusinessProfileRequest(
        @NotNull(message = "Verification status is required")
        VerificationStatus status
    ) {}

    @GetMapping("/pending")
    @Transactional(readOnly = true)
    @Operation(summary = "List pending business profiles awaiting verifier approval")
    public ResponseEntity<List<BusinessProfileDto>> listPending() {
        List<BusinessProfileDto> profiles = businessProfileRepository
            .findByVerificationStatusOrderByCreatedAtAsc(VerificationStatus.PENDING)
            .stream()
            .map(AuthService::toProfileDto)
            .toList();
        return ResponseEntity.ok(profiles);
    }

    @PatchMapping("/{id}/verify")
    @Transactional
    @Operation(summary = "Approve or reject a business profile verification status")
    public ResponseEntity<BusinessProfileDto> verifyProfile(
        @PathVariable Long id,
        @Valid @RequestBody VerifyBusinessProfileRequest request
    ) {
        if (request.status() == VerificationStatus.PENDING) {
            throw new BusinessRuleException("Target verification status must be VERIFIED or REJECTED");
        }
        BusinessProfile profile = businessProfileRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found: " + id));
        profile.setVerificationStatus(request.status());
        BusinessProfile saved = businessProfileRepository.save(profile);
        return ResponseEntity.ok(AuthService.toProfileDto(saved));
    }
}
