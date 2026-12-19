package com.reloop.market.dto.listing;

import com.reloop.market.entity.enums.ConditionGrade;
import com.reloop.market.entity.enums.MaterialCategory;
import com.reloop.market.entity.enums.MaterialUnit;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MaterialListingRequest(
    @NotBlank(message = "Title is required")
    @Size(max = 180, message = "Title must be at most 180 characters")
    String title,

    @NotNull(message = "Material category is required")
    MaterialCategory category,

    @NotBlank(message = "Description is required")
    @Size(max = 4000, message = "Description must be at most 4000 characters")
    String description,

    @NotBlank(message = "Material composition is required")
    @Size(max = 255, message = "Composition must be at most 255 characters")
    String composition,

    @Size(max = 120, message = "Dimensions must be at most 120 characters")
    String dimensions,

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.001", message = "Quantity must be positive")
    @Digits(integer = 9, fraction = 3, message = "Quantity can have up to 9 integer digits and 3 decimals")
    BigDecimal quantity,

    @NotNull(message = "Unit is required")
    MaterialUnit unit,

    @NotNull(message = "Condition grade is required")
    ConditionGrade conditionGrade,

    @NotBlank(message = "Location is required")
    @Size(max = 180, message = "Location must be at most 180 characters")
    String location,

    @Size(max = 20, message = "Area code must be at most 20 characters")
    String areaCode,

    @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
    @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
    BigDecimal latitude,

    @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
    @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
    BigDecimal longitude,

    @NotBlank(message = "Pickup terms are required")
    @Size(max = 500, message = "Pickup terms must be at most 500 characters")
    String pickupTerms,

    @NotNull(message = "Pickup window start is required")
    LocalDateTime pickupWindowStart,

    @NotNull(message = "Pickup window end is required")
    LocalDateTime pickupWindowEnd
) {
    @AssertTrue(message = "Pickup window end must be on or after pickup window start")
    public boolean isValidPickupWindow() {
        if (pickupWindowStart == null || pickupWindowEnd == null) {
            return true;
        }
        return !pickupWindowEnd.isBefore(pickupWindowStart);
    }
}
