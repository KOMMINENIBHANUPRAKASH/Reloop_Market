package com.reloop.market.repository;

import com.reloop.market.entity.MaterialListing;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface MaterialListingRepository extends JpaRepository<MaterialListing, Long>, JpaSpecificationExecutor<MaterialListing> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM MaterialListing m WHERE m.id = :id")
    Optional<MaterialListing> findByIdForUpdate(@Param("id") Long id);
}
