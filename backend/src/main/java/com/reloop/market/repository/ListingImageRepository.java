package com.reloop.market.repository;

import com.reloop.market.entity.ListingImage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ListingImageRepository extends JpaRepository<ListingImage, Long> {
    List<ListingImage> findByListingIdOrderByDisplayOrderAsc(Long listingId);
    long countByListingId(Long listingId);
}
