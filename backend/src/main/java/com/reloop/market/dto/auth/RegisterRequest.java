package com.reloop.market.dto.auth;

import com.reloop.market.entity.enums.Role;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record RegisterRequest(
    @Size(max = 120, message = "Name must be at most 120 characters")
    String name,

    @NotBlank(message = "Email is required")
    @Email(message = "Email must be valid")
    @Size(max = 190, message = "Email must be at most 190 characters")
    String email,

    @NotBlank(message = "Password is required")
    @Size(min = 8, max = 100, message = "Password must be between 8 and 100 characters")
    String password,

    Role role,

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
