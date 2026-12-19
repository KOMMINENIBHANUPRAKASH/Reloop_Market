package com.reloop.market.dto.auth;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateProfileRequest(
    @NotBlank(message = "Name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    String name,

    @NotBlank(message = "Organization name is required")
    @Size(max = 160, message = "Organization name must be at most 160 characters")
    String organizationName,

    @NotBlank(message = "Business type is required")
    @Size(max = 80, message = "Business type must be at most 80 characters")
    String businessType,

    @NotBlank(message = "Service area is required")
    @Size(max = 160, message = "Service area must be at most 160 characters")
    String serviceArea,

    @Size(max = 20, message = "Area code must be at most 20 characters")
    String areaCode,

    @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
    @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
    BigDecimal latitude,

    @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
    @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
    BigDecimal longitude
) {}
