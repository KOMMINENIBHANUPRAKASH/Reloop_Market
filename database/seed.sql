-- ============================================================
-- ReLoop Market - Representative Seed Data
-- Two account types: ORGANIZATION (Supplier & Buyer actions) and VERIFIER
-- Demo password for all seeded accounts: DemoPass123!
-- BCrypt hash generated with Spring Security BCryptPasswordEncoder
-- ============================================================

USE reloop_market;

-- Clean existing rows for idempotent dev reload
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE notifications;
TRUNCATE TABLE listing_flags;
TRUNCATE TABLE handover_proofs;
TRUNCATE TABLE exchanges;
TRUNCATE TABLE exchange_request_history;
TRUNCATE TABLE exchange_requests;
TRUNCATE TABLE listing_images;
TRUNCATE TABLE material_listings;
TRUNCATE TABLE business_profiles;
TRUNCATE TABLE users;
SET FOREIGN_KEY_CHECKS = 1;

-- 1. Users (4 ORGANIZATION accounts + 1 VERIFIER account; password: DemoPass123!)
INSERT INTO users (id, name, email, password_hash, role) VALUES
  (1, 'Alice Mercer', 'timbercraft@reloop.local', '$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja', 'ORGANIZATION'),
  (2, 'Brian OConnor', 'metrostage@reloop.local', '$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja', 'ORGANIZATION'),
  (3, 'Clara Patel', 'greenbuild@reloop.local', '$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja', 'ORGANIZATION'),
  (4, 'David Kim', 'ecoship@reloop.local', '$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja', 'ORGANIZATION'),
  (5, 'Elena Vance', 'verifier@reloop.local', '$2a$10$Gz27lU2.eksAsuPz/2ID4.Dx0DNWSDJpkLvHd92bRke7N8EAs9Tja', 'VERIFIER');

-- 2. Business Profiles
INSERT INTO business_profiles (id, user_id, organization_name, business_type, verification_status, service_area, area_code, latitude, longitude) VALUES
  (1, 1, 'TimberCraft Millworks Ltd.', 'Small Manufacturer', 'VERIFIED', 'North Industrial Park', '560001', 12.971600, 77.594600),
  (2, 2, 'Metro Stage & Events Co.', 'Event Organizer', 'VERIFIED', 'Central Civic District', '560002', 12.980000, 77.605000),
  (3, 3, 'GreenBuild Community Workshop', 'Community Makerspace', 'VERIFIED', 'East Commons', '560008', 12.975000, 77.630000),
  (4, 4, 'EcoShip Fulfillment Partners', 'Packaging & Repair Partner', 'VERIFIED', 'South Logistics Hub', '560029', 12.935000, 77.610000),
  (5, 5, 'ReLoop Network Assurance', 'Network Verifier', 'VERIFIED', 'Metro Region', '560001', 12.971600, 77.594600);

-- 3. Material Listings
INSERT INTO material_listings (
  id, supplier_id, title, category, description, composition, dimensions,
  quantity, available_quantity, reserved_quantity, unit, condition_grade,
  location, area_code, latitude, longitude, pickup_terms,
  pickup_window_start, pickup_window_end, status, version
) VALUES
  (
    1, 1,
    'Kiln-Dried Birch Plywood Offcuts',
    'WOOD',
    'Clean CNC-routed Baltic birch plywood offcuts from custom cabinetry runs. Stacked on dry racks indoors.',
    '100% Baltic Birch multi-ply wood (untreated)',
    '60cm x 40cm x 18mm average sheet',
    120.000, 90.000, 30.000, 'KG', 'GOOD',
    'North Industrial Park, Bay 4', '560001', 12.971600, 77.594600,
    'Weekdays 09:00-17:00; bring pallet jack or strap tie-downs.',
    '2026-12-18 09:00:00', '2026-12-30 17:00:00', 'ACTIVE', 0
  ),
  (
    2, 1,
    'Heat-Treated Euro Wooden Pallets',
    'WOOD',
    'Standard dry wooden shipping pallets free of chemical spills or broken stringers.',
    'Heat-treated pine timber',
    '120cm x 80cm x 14.4cm',
    40.000, 40.000, 0.000, 'PALLETS', 'FAIR',
    'North Industrial Park, Loading Dock B', '560001', 12.972100, 77.595200,
    'Forklift loading available Mon-Fri before 16:00.',
    '2026-12-18 08:00:00', '2027-01-10 16:00:00', 'ACTIVE', 0
  ),
  (
    3, 2,
    'Double-Wall Corrugated Shipping Cartons',
    'PACKAGING',
    'Unused surplus shipping boxes from seasonal expo booth setup, stored flat in bundles of 25.',
    'Recycled Kraft corrugated cardboard',
    '50cm x 40cm x 35cm',
    500.000, 300.000, 200.000, 'BOXES', 'LIKE_NEW',
    'Central Civic District, Warehouse 2', '560002', 12.980000, 77.605000,
    'Buyer arranges van/truck; ground-floor dock access.',
    '2026-12-18 10:00:00', '2027-01-05 18:00:00', 'ACTIVE', 0
  ),
  (
    4, 2,
    'Brushed Aluminum Display Truss Segments',
    'METAL',
    'Lightweight modular exhibition truss bars with standard conical couplers, ready for booth or studio reuse.',
    '6082-T6 aluminum alloy',
    '200cm x 29cm x 29cm',
    24.000, 24.000, 0.000, 'UNITS', 'LIKE_NEW',
    'Central Civic District, Warehouse 2', '560002', 12.980000, 77.605000,
    'Appointments required 24h in advance.',
    '2026-12-19 09:00:00', '2027-01-15 17:00:00', 'ACTIVE', 0
  ),
  (
    5, 3,
    'Heavyweight Cotton Canvas Backdrop Panels',
    'TEXTILES',
    'Clean unprinted stage backdrop panels with brass grommets; minor fold creases only.',
    '100% unbleached cotton duck canvas',
    '300cm x 250cm per panel',
    85.000, 85.000, 0.000, 'SQ_METERS', 'GOOD',
    'East Commons, Studio Annex C', '560008', 12.975000, 77.630000,
    'Folded in breathable storage totes; easy hatchback pickup.',
    '2026-12-18 11:00:00', '2027-01-12 16:00:00', 'ACTIVE', 0
  ),
  (
    6, 1,
    'Powder-Coated Steel Shelving Brackets',
    'FIXTURES',
    'Slotted upright retail shelving brackets from showroom remodel.',
    'Powder-coated mild steel',
    '45cm depth x 3mm gauge',
    60.000, 0.000, 60.000, 'UNITS', 'GOOD',
    'North Industrial Park, Bay 1', '560001', 12.971600, 77.594600,
    'Crated in two bins; pickup by scheduled appointment.',
    '2026-12-18 09:00:00', '2026-12-28 17:00:00', 'LOCKED', 0
  );

-- 4. Listing Images
INSERT INTO listing_images (id, listing_id, file_url, original_filename, content_type, file_size, display_order) VALUES
  (1, 1, '/seed-images/birch-plywood.svg', 'birch-plywood.svg', 'image/svg+xml', 1024, 0),
  (2, 2, '/seed-images/wooden-pallets.svg', 'wooden-pallets.svg', 'image/svg+xml', 1024, 0),
  (3, 3, '/seed-images/shipping-cartons.svg', 'shipping-cartons.svg', 'image/svg+xml', 1024, 0),
  (4, 4, '/seed-images/aluminum-truss.svg', 'aluminum-truss.svg', 'image/svg+xml', 1024, 0);

-- 5. Exchange Requests (Organizations acting as both Suppliers and Buyers across listings)
INSERT INTO exchange_requests (id, listing_id, buyer_id, requested_qty, proposed_terms, status, pending_actor_role) VALUES
  (1, 6, 3, 60.000, 'Can collect full lot of 60 brackets Friday morning with flat-bed van.', 'ACCEPTED', 'NONE'),
  (2, 3, 4, 200.000, 'Counter-accepted 200 flat-packed boxes; pickup next Tuesday afternoon.', 'ACCEPTED', 'NONE'),
  (3, 1, 3, 30.000, 'Revised from 40 kg to 30 kg per supplier stack inventory.', 'ACCEPTED', 'NONE'),
  (4, 4, 3, 8.000, 'Supplier countered with 8 truss units instead of 10 due to inspection check.', 'COUNTERED', 'BUYER'),
  (5, 5, 1, 20.000, 'Requesting 20 sq meters of canvas panels for protective furniture wraps.', 'PENDING', 'SUPPLIER');

-- 6. Exchange Request History (Full immutable counter-offer trail)
INSERT INTO exchange_request_history (id, request_id, actor_user_id, actor_role, action, proposed_qty, proposed_terms, note) VALUES
  (1, 1, 3, 'ORGANIZATION', 'REQUESTED', 60.000, 'Can collect full lot of 60 brackets Friday morning with flat-bed van.', 'Initial request'),
  (2, 1, 1, 'ORGANIZATION', 'ACCEPTED', 60.000, 'Can collect full lot of 60 brackets Friday morning with flat-bed van.', 'Approved full lot'),
  (3, 2, 4, 'ORGANIZATION', 'REQUESTED', 250.000, 'Requesting 250 corrugated boxes for December shipments.', 'Initial buyer request'),
  (4, 2, 2, 'ORGANIZATION', 'COUNTERED', 200.000, 'Can release 200 boxes immediately; keeping 50 for event tear-down.', 'Supplier partial counter-offer'),
  (5, 2, 4, 'ORGANIZATION', 'ACCEPTED', 200.000, 'Counter-accepted 200 flat-packed boxes; pickup next Tuesday afternoon.', 'Buyer accepted counter-offer'),
  (6, 3, 3, 'ORGANIZATION', 'REQUESTED', 40.000, 'Need 40 kg birch offcuts for community workbench project.', 'Initial request'),
  (7, 3, 1, 'ORGANIZATION', 'COUNTERED', 30.000, 'Revised from 40 kg to 30 kg per supplier stack inventory.', 'Supplier counter'),
  (8, 3, 3, 'ORGANIZATION', 'ACCEPTED', 30.000, 'Revised from 40 kg to 30 kg per supplier stack inventory.', 'Accepted 30 kg'),
  (9, 4, 3, 'ORGANIZATION', 'REQUESTED', 10.000, 'Requesting 10 aluminum truss bars for community pavilion frame.', 'Initial request'),
  (10, 4, 2, 'ORGANIZATION', 'COUNTERED', 8.000, 'Supplier countered with 8 truss units instead of 10 due to inspection check.', 'Two units reserved for internal repair'),
  (11, 5, 1, 'ORGANIZATION', 'REQUESTED', 20.000, 'Requesting 20 sq meters of canvas panels for protective furniture wraps.', 'Initial request');

-- 7. Exchanges (1:0/1 with accepted ExchangeRequests)
INSERT INTO exchanges (id, request_id, agreed_qty, pickup_slot, pickup_notes, scheduled_by_user_id, status) VALUES
  (1, 1, 60.000, '2026-12-10 10:00:00', 'Collected at Bay 1 loading gate.', 3, 'VERIFIED'),
  (2, 2, 200.000, '2026-12-22 14:30:00', 'Dock 2 pallet bay reserved for EcoShip van.', 4, 'SCHEDULED'),
  (3, 3, 30.000, '2026-12-15 11:00:00', 'Picked up at Bay 4.', 3, 'DISPUTED');

-- 8. Handover Proofs
INSERT INTO handover_proofs (
  id, exchange_id, supplier_qty, buyer_qty, supplier_confirmed_at, buyer_confirmed_at,
  supplier_notes, buyer_notes, proof_url, discrepancy_flag, verifier_id, verified_qty,
  resolution_notes, confirmed_at
) VALUES
  (
    1, 1, 60.000, 60.000, '2026-12-10 10:25:00', '2026-12-10 10:30:00',
    'Counted 60 brackets into 2 crates.', 'Received all 60 brackets in good condition.',
    NULL, FALSE, NULL, 60.000,
    'Two-party matched confirmation.', '2026-12-10 10:30:00'
  ),
  (
    2, 3, 30.000, 26.500, '2026-12-15 11:15:00', '2026-12-15 11:20:00',
    'Weighed 30 kg on warehouse floor scale.', 'Workshop scale measured 26.5 kg due to damp corner scrap removed.',
    NULL, TRUE, NULL, NULL,
    NULL, NULL
  );

-- 9. Listing Flags (Sample open flag for verifier queue)
INSERT INTO listing_flags (id, listing_id, reporter_id, reason, details, status) VALUES
  (1, 2, 4, 'Condition verification requested', 'Please confirm pallet heat-treatment stamps (ISPM-15) are clearly visible before bulk dispatch.', 'OPEN');

-- 10. Notifications
INSERT INTO notifications (id, user_id, type, title, message, reference_type, reference_id, is_read) VALUES
  (1, 3, 'COUNTER_OFFER', 'Counter-offer received', 'Metro Stage & Events Co. proposed 8.000 UNITS for Brushed Aluminum Display Truss Segments.', 'EXCHANGE_REQUEST', 4, FALSE),
  (2, 3, 'EXCHANGE_REQUEST', 'New material request received', 'TimberCraft Millworks Ltd. requested 20.000 SQ_METERS of Heavyweight Cotton Canvas Backdrop Panels.', 'EXCHANGE_REQUEST', 5, FALSE),
  (3, 5, 'DISCREPANCY_ALERT', 'Handover quantity discrepancy', 'Exchange #3 has mismatched supplier (30.000) vs buyer (26.500) quantities awaiting verifier review.', 'EXCHANGE', 3, FALSE),
  (4, 5, 'LISTING_FLAG', 'New listing flag submitted', 'Listing #2 (Heat-Treated Euro Wooden Pallets) was flagged for verification.', 'LISTING_FLAG', 1, FALSE);
