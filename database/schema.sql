-- ============================================================
-- ReLoop Market - Normalized MySQL 8.0 Schema
-- Reusable Materials Marketplace
-- ============================================================

CREATE DATABASE IF NOT EXISTS reloop_market
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE reloop_market;

-- Disable FK checks only during clean drop/rebuild of dev schema
SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS listing_flags;
DROP TABLE IF EXISTS handover_proofs;
DROP TABLE IF EXISTS exchanges;
DROP TABLE IF EXISTS exchange_request_history;
DROP TABLE IF EXISTS exchange_requests;
DROP TABLE IF EXISTS listing_images;
DROP TABLE IF EXISTS material_listings;
DROP TABLE IF EXISTS business_profiles;
DROP TABLE IF EXISTS users;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Users
CREATE TABLE users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(190) NOT NULL,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(30) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_users_email UNIQUE (email),
  CONSTRAINT chk_users_role CHECK (role IN ('ORGANIZATION', 'VERIFIER')),
  INDEX idx_users_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Business Profiles (1:1 with User)
CREATE TABLE business_profiles (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  organization_name VARCHAR(160) NOT NULL,
  business_type VARCHAR(80) NOT NULL,
  verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  service_area VARCHAR(160) NOT NULL,
  area_code VARCHAR(20) NULL,
  latitude DECIMAL(9, 6) NULL,
  longitude DECIMAL(9, 6) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_business_profiles_user_id UNIQUE (user_id),
  CONSTRAINT fk_business_profiles_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT chk_business_profiles_verification CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
  INDEX idx_bp_verification_status (verification_status),
  INDEX idx_bp_area_code (area_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Material Listings (BusinessProfile 1 -> many MaterialListing)
CREATE TABLE material_listings (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  supplier_id BIGINT NOT NULL,
  title VARCHAR(180) NOT NULL,
  category VARCHAR(40) NOT NULL,
  description TEXT NOT NULL,
  composition VARCHAR(255) NOT NULL,
  dimensions VARCHAR(120) NULL,
  quantity DECIMAL(12, 3) NOT NULL,
  available_quantity DECIMAL(12, 3) NOT NULL,
  reserved_quantity DECIMAL(12, 3) NOT NULL DEFAULT 0.000,
  unit VARCHAR(30) NOT NULL,
  condition_grade VARCHAR(30) NOT NULL,
  location VARCHAR(180) NOT NULL,
  area_code VARCHAR(20) NULL,
  latitude DECIMAL(9, 6) NULL,
  longitude DECIMAL(9, 6) NULL,
  pickup_terms VARCHAR(500) NOT NULL,
  pickup_window_start DATETIME NOT NULL,
  pickup_window_end DATETIME NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  version BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_listings_supplier FOREIGN KEY (supplier_id)
    REFERENCES business_profiles(id) ON DELETE RESTRICT,
  CONSTRAINT chk_listings_category CHECK (
    category IN (
      'WOOD', 'METAL', 'PACKAGING', 'TEXTILES', 'PLASTICS',
      'FIXTURES', 'EVENT_SUPPLIES', 'PAPER_CARDBOARD', 'GLASS', 'OTHER'
    )
  ),
  CONSTRAINT chk_listings_unit CHECK (
    unit IN ('KG', 'UNITS', 'METERS', 'SQ_METERS', 'LITERS_NON_HAZ', 'PALLETS', 'BOXES')
  ),
  CONSTRAINT chk_listings_condition CHECK (
    condition_grade IN ('LIKE_NEW', 'GOOD', 'FAIR', 'SALVAGE_REUSABLE')
  ),
  CONSTRAINT chk_listings_status CHECK (
    status IN ('ACTIVE', 'PAUSED', 'LOCKED', 'COMPLETED', 'FLAGGED', 'REMOVED')
  ),
  CONSTRAINT chk_listings_quantity_positive CHECK (quantity > 0),
  CONSTRAINT chk_listings_available_non_neg CHECK (available_quantity >= 0),
  CONSTRAINT chk_listings_reserved_non_neg CHECK (reserved_quantity >= 0),
  CONSTRAINT chk_listings_pickup_window CHECK (pickup_window_end >= pickup_window_start),
  INDEX idx_listings_supplier (supplier_id),
  INDEX idx_listings_cat_cond_status (category, condition_grade, status),
  INDEX idx_listings_status_created (status, created_at),
  INDEX idx_listings_area_code (area_code),
  INDEX idx_listings_pickup_window (pickup_window_start, pickup_window_end)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Listing Images (MaterialListing 1 -> many ListingImage)
CREATE TABLE listing_images (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  listing_id BIGINT NOT NULL,
  file_url VARCHAR(500) NOT NULL,
  original_filename VARCHAR(255) NULL,
  content_type VARCHAR(100) NULL,
  file_size BIGINT NULL,
  display_order INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_listing_images_listing FOREIGN KEY (listing_id)
    REFERENCES material_listings(id) ON DELETE CASCADE,
  INDEX idx_listing_images_listing (listing_id, display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 5. Exchange Requests (MaterialListing 1 -> many ExchangeRequest)
CREATE TABLE exchange_requests (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  listing_id BIGINT NOT NULL,
  buyer_id BIGINT NOT NULL,
  requested_qty DECIMAL(12, 3) NOT NULL,
  proposed_terms VARCHAR(1000) NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  pending_actor_role VARCHAR(20) NOT NULL DEFAULT 'SUPPLIER',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_requests_listing FOREIGN KEY (listing_id)
    REFERENCES material_listings(id) ON DELETE RESTRICT,
  CONSTRAINT fk_requests_buyer FOREIGN KEY (buyer_id)
    REFERENCES business_profiles(id) ON DELETE RESTRICT,
  CONSTRAINT chk_requests_qty_positive CHECK (requested_qty > 0),
  CONSTRAINT chk_requests_status CHECK (
    status IN ('PENDING', 'COUNTERED', 'ACCEPTED', 'REJECTED', 'CANCELLED')
  ),
  CONSTRAINT chk_requests_pending_actor CHECK (
    pending_actor_role IN ('SUPPLIER', 'BUYER', 'NONE')
  ),
  INDEX idx_requests_listing_status (listing_id, status),
  INDEX idx_requests_buyer_status (buyer_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Exchange Request History (Immutable counter-offer & negotiation log)
CREATE TABLE exchange_request_history (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  request_id BIGINT NOT NULL,
  actor_user_id BIGINT NOT NULL,
  actor_role VARCHAR(30) NOT NULL,
  action VARCHAR(30) NOT NULL,
  proposed_qty DECIMAL(12, 3) NOT NULL,
  proposed_terms VARCHAR(1000) NULL,
  note VARCHAR(500) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_req_history_request FOREIGN KEY (request_id)
    REFERENCES exchange_requests(id) ON DELETE CASCADE,
  CONSTRAINT fk_req_history_actor FOREIGN KEY (actor_user_id)
    REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT chk_req_history_action CHECK (
    action IN ('REQUESTED', 'COUNTERED', 'ACCEPTED', 'REJECTED', 'CANCELLED')
  ),
  CONSTRAINT chk_req_history_qty_positive CHECK (proposed_qty > 0),
  INDEX idx_req_history_request_created (request_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 7. Exchanges (ExchangeRequest 1 -> 0/1 Exchange)
CREATE TABLE exchanges (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  request_id BIGINT NOT NULL,
  agreed_qty DECIMAL(12, 3) NOT NULL,
  pickup_slot DATETIME NULL,
  pickup_notes VARCHAR(500) NULL,
  scheduled_by_user_id BIGINT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_exchanges_request_id UNIQUE (request_id),
  CONSTRAINT fk_exchanges_request FOREIGN KEY (request_id)
    REFERENCES exchange_requests(id) ON DELETE RESTRICT,
  CONSTRAINT fk_exchanges_scheduler FOREIGN KEY (scheduled_by_user_id)
    REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_exchanges_agreed_qty_positive CHECK (agreed_qty > 0),
  CONSTRAINT chk_exchanges_status CHECK (
    status IN ('RESERVED', 'SCHEDULED', 'IN_HANDOVER', 'DISPUTED', 'VERIFIED', 'CANCELLED')
  ),
  INDEX idx_exchanges_status_created (status, created_at),
  INDEX idx_exchanges_pickup_slot (pickup_slot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 8. Handover Proofs (Exchange 1 -> 0/1 HandoverProof)
CREATE TABLE handover_proofs (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  exchange_id BIGINT NOT NULL,
  supplier_qty DECIMAL(12, 3) NULL,
  buyer_qty DECIMAL(12, 3) NULL,
  supplier_confirmed_at DATETIME NULL,
  buyer_confirmed_at DATETIME NULL,
  supplier_notes VARCHAR(500) NULL,
  buyer_notes VARCHAR(500) NULL,
  proof_url VARCHAR(500) NULL,
  discrepancy_flag BOOLEAN NOT NULL DEFAULT FALSE,
  verifier_id BIGINT NULL,
  verified_qty DECIMAL(12, 3) NULL,
  resolution_notes VARCHAR(1000) NULL,
  confirmed_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT uq_handover_proofs_exchange_id UNIQUE (exchange_id),
  CONSTRAINT fk_handover_exchange FOREIGN KEY (exchange_id)
    REFERENCES exchanges(id) ON DELETE CASCADE,
  CONSTRAINT fk_handover_verifier FOREIGN KEY (verifier_id)
    REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_handover_supplier_qty CHECK (supplier_qty IS NULL OR supplier_qty >= 0),
  CONSTRAINT chk_handover_buyer_qty CHECK (buyer_qty IS NULL OR buyer_qty >= 0),
  CONSTRAINT chk_handover_verified_qty CHECK (verified_qty IS NULL OR verified_qty >= 0),
  INDEX idx_handover_discrepancy (discrepancy_flag, confirmed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Listing Flags (MaterialListing 1 -> many ListingFlag)
CREATE TABLE listing_flags (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  listing_id BIGINT NOT NULL,
  reporter_id BIGINT NOT NULL,
  reason VARCHAR(120) NOT NULL,
  details VARCHAR(1000) NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
  reviewer_id BIGINT NULL,
  resolution_notes VARCHAR(1000) NULL,
  reviewed_at DATETIME NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_flags_listing FOREIGN KEY (listing_id)
    REFERENCES material_listings(id) ON DELETE CASCADE,
  CONSTRAINT fk_flags_reporter FOREIGN KEY (reporter_id)
    REFERENCES users(id) ON DELETE RESTRICT,
  CONSTRAINT fk_flags_reviewer FOREIGN KEY (reviewer_id)
    REFERENCES users(id) ON DELETE SET NULL,
  CONSTRAINT chk_flags_status CHECK (
    status IN ('OPEN', 'UNDER_REVIEW', 'DISMISSED', 'RESOLVED_REMOVED')
  ),
  INDEX idx_flags_status_created (status, created_at),
  INDEX idx_flags_listing (listing_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Notifications (In-app alerts)
CREATE TABLE notifications (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  type VARCHAR(50) NOT NULL,
  title VARCHAR(180) NOT NULL,
  message VARCHAR(600) NOT NULL,
  reference_type VARCHAR(50) NULL,
  reference_id BIGINT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_notifications_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE,
  INDEX idx_notifications_user_read_created (user_id, is_read, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
