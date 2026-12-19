package com.reloop.market.service;

import com.reloop.market.entity.MaterialListing;
import com.reloop.market.entity.enums.ConditionGrade;
import com.reloop.market.entity.enums.ListingStatus;
import com.reloop.market.entity.enums.MaterialCategory;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MaterialListingSpecifications {

    private MaterialListingSpecifications() {}

    public static Specification<MaterialListing> filterBy(
        MaterialCategory category,
        ConditionGrade condition,
        BigDecimal minQty,
        BigDecimal maxQty,
        String q,
        String location,
        String areaCode,
        LocalDateTime pickupFrom,
        LocalDateTime pickupTo,
        ListingStatus status,
        Long supplierProfileId
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (category != null) {
                predicates.add(cb.equal(root.get("category"), category));
            }
            if (condition != null) {
                predicates.add(cb.equal(root.get("conditionGrade"), condition));
            }
            if (minQty != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("availableQuantity"), minQty));
            }
            if (maxQty != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("availableQuantity"), maxQty));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern),
                    cb.like(cb.lower(root.get("composition")), pattern),
                    cb.like(cb.lower(root.get("location")), pattern)
                ));
            }
            if (location != null && !location.isBlank()) {
                String locPattern = "%" + location.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("location")), locPattern));
            }
            if (areaCode != null && !areaCode.isBlank()) {
                predicates.add(cb.equal(root.get("areaCode"), areaCode.trim()));
            }
            if (pickupFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("pickupWindowEnd"), pickupFrom));
            }
            if (pickupTo != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("pickupWindowStart"), pickupTo));
            }
            if (supplierProfileId != null) {
                predicates.add(cb.equal(root.get("supplier").get("id"), supplierProfileId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            } else if (supplierProfileId == null) {
                predicates.add(cb.equal(root.get("status"), ListingStatus.ACTIVE));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
