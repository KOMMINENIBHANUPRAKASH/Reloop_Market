package com.reloop.market.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCredentialsRequest(
    @NotBlank(message = "Current password is required")
    String currentPassword,

    @Email(message = "Email must be valid")
    @Size(max = 190, message = "Email must be at most 190 characters")
    String newEmail,

    @Size(min = 8, max = 100, message = "New password must be between 8 and 100 characters")
    String newPassword
) {}
