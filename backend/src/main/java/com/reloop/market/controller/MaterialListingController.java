package com.reloop.market.controller;

import com.reloop.market.dto.listing.*;
import com.reloop.market.entity.enums.ConditionGrade;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.MaterialCategory;
import com.reloop.market.security.UserPrincipal;
import com.reloop.market.service.MaterialListingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/material-listings")
@Tag(name = "Material Listings", description = "Create, edit, search, filter, and upload images for reusable material listings")
public class MaterialListingController {

    private final MaterialListingService listingService;

    public MaterialListingController(MaterialListingService listingService) {
        this.listingService = listingService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Create a new reusable material listing (Organization as supplier)")
    public ResponseEntity<MaterialListingDto> createListing(
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody MaterialListingRequest request
    ) {
        MaterialListingDto created = listingService.createListing(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "Search and filter material listings with server-side pagination")
    public ResponseEntity<PagedResponse<MaterialListingDto>> searchListings(
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam(required = false) MaterialCategory category,
        @RequestParam(required = false) ConditionGrade condition,
        @RequestParam(required = false) BigDecimal minQty,
        @RequestParam(required = false) BigDecimal maxQty,
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String location,
        @RequestParam(required = false) String areaCode,
        @RequestParam(required = false) Double maxDistanceKm,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime pickupFrom,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime pickupTo,
        @RequestParam(required = false) ListingStatus status,
        @RequestParam(defaultValue = "false") boolean mineOnly,
        @RequestParam(defaultValue = "newest") String sort,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "9") int size
    ) {
        PagedResponse<MaterialListingDto> result = listingService.searchListings(
            principal, category, condition, minQty, maxQty, q, location, areaCode,
            maxDistanceKm, pickupFrom, pickupTo, status, mineOnly, sort, page, size
        );
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get full details of a material listing")
    public ResponseEntity<MaterialListingDto> getListing(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(listingService.getById(id, principal));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Update an uncommitted listing owned by the logged-in organization")
    public ResponseEntity<MaterialListingDto> updateListing(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody MaterialListingRequest request
    ) {
        return ResponseEntity.ok(listingService.updateListing(id, principal, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Pause or reactivate an uncommitted listing owned by the logged-in organization")
    public ResponseEntity<MaterialListingDto> updateStatus(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @Valid @RequestBody UpdateListingStatusRequest request
    ) {
        return ResponseEntity.ok(listingService.updateStatus(id, principal, request));
    }

    @PostMapping(value = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Upload one or more photos for an organization-owned listing")
    public ResponseEntity<List<ListingImageDto>> uploadImages(
        @PathVariable Long id,
        @AuthenticationPrincipal UserPrincipal principal,
        @RequestParam("files") List<MultipartFile> files
    ) {
        List<ListingImageDto> uploaded = listingService.uploadImages(id, principal, files);
        return ResponseEntity.status(HttpStatus.CREATED).body(uploaded);
    }

    @DeleteMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasRole('ORGANIZATION')")
    @Operation(summary = "Delete an image from an uncommitted listing")
    public ResponseEntity<Map<String, String>> deleteImage(
        @PathVariable Long id,
        @PathVariable Long imageId,
        @AuthenticationPrincipal UserPrincipal principal
    ) {
        listingService.deleteImage(id, imageId, principal);
        return ResponseEntity.ok(Map.of("message", "Image deleted"));
    }
}
