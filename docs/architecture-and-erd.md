# ReLoop Market – Architecture & Database ER Diagram

## 1. Logical System Architecture

```mermaid
flowchart LR
    UI["React 18 + Vite UI\n(Router, Hooks, Bootstrap 5, Recharts)\nAxios + JWT Interceptor"]
    SEC["Spring Security\nStateless JWT Filter\nBCrypt + RBAC Entry Points"]
    CTRL["REST Controllers + DTOs\nBean Validation (@Valid)\nGlobalExceptionHandler"]
    SVC["Service Layer (@Transactional)\nHazardous Guard, Counter-Offer History\nPessimistic Quantity Locking\nDiscrepancy & Circularity Rules"]
    ADAPTER["Backend Adapters\nFileStorageAdapter (Local)\nGeoDistanceAdapter (Haversine/Area)"]
    JPA["Spring Data JPA\nHibernate ORM\nJPA Specifications"]
    DB["MySQL 8.0\nNormalized Relational Schema\nPK/FK/UNIQUE/CHECK + Indexes"]

    UI -->|"HTTPS / JSON + Multipart"| SEC
    SEC --> CTRL
    CTRL --> SVC
    SVC --> ADAPTER
    SVC --> JPA
    JPA --> DB
```

### Architectural Principles
- **Two-Account Role Model & Action Ownership**: Users hold one of two system roles (`ORGANIZATION` or `VERIFIER`). Every `ORGANIZATION` uses a single login and `BusinessProfile` to act as both **Supplier** (on listings it owns) and **Buyer** (on listings owned by other organizations), enforced strictly on the server by comparing the logged-in organization (`orgId`) with the listing owner. Public registration creates `ORGANIZATION` accounts only.
- **Stateless Security Boundary**: The React client never reads database credentials or third-party secret keys. All API calls carry `Authorization: Bearer <JWT>` (with `uid`, `orgId`, `role`, `name`, `sub` claims) validated by `JwtAuthenticationFilter`.
- **Server-Derived Integrity**: Request DTOs accept only client-writable fields; `id`, owner IDs (`supplier`, `buyer`), `role`, initial `status`, `availableQuantity`, and audit timestamps (`createdAt`, `updatedAt`) are derived exclusively on the server.
- **Separation of Negotiation vs. Commitment**: `ExchangeRequest` + immutable `ExchangeRequestHistory` preserve full counter-offer history without polluting accepted terms. Only upon acceptance inside a pessimistic `SELECT ... FOR UPDATE` database lock is stock deducted and an `Exchange` (`RESERVED`) record created.
- **Adapter Pattern for External/Storage Concerns**: File uploads (`LocalFileStorageAdapter`) and distance calculations (`GeoDistanceAdapter`) sit behind Spring service abstractions so storage backends or geocoders can be swapped without modifying domain logic.

---

## 2. Database Entity-Relationship Diagram (ERD)

```mermaid
erDiagram
    USERS ||--|| BUSINESS_PROFILES : "has 1:1"
    BUSINESS_PROFILES ||--o{ MATERIAL_LISTINGS : "supplies 1:N"
    MATERIAL_LISTINGS ||--o{ LISTING_IMAGES : "has 1:N"
    MATERIAL_LISTINGS ||--o{ LISTING_FLAGS : "flagged via 1:N"
    USERS ||--o{ LISTING_FLAGS : "reports 1:N"
    MATERIAL_LISTINGS ||--o{ EXCHANGE_REQUESTS : "receives 1:N"
    BUSINESS_PROFILES ||--o{ EXCHANGE_REQUESTS : "requests as buyer 1:N"
    EXCHANGE_REQUESTS ||--o{ EXCHANGE_REQUEST_HISTORY : "logs 1:N"
    USERS ||--o{ EXCHANGE_REQUEST_HISTORY : "acts 1:N"
    EXCHANGE_REQUESTS ||--o| EXCHANGES : "converts to 1:0..1"
    EXCHANGES ||--o| HANDOVER_PROOFS : "verified by 1:0..1"
    USERS ||--o{ NOTIFICATIONS : "receives 1:N"

    USERS {
        bigint id PK
        varchar name
        varchar email UK
        varchar password_hash
        varchar role
        timestamp created_at
        timestamp updated_at
    }

    BUSINESS_PROFILES {
        bigint id PK
        bigint user_id FK,UK
        varchar organization_name
        varchar business_type
        varchar verification_status
        varchar service_area
        varchar area_code
        decimal latitude
        decimal longitude
        timestamp created_at
        timestamp updated_at
    }

    MATERIAL_LISTINGS {
        bigint id PK
        bigint supplier_id FK
        varchar title
        varchar category
        text description
        varchar composition
        varchar dimensions
        decimal quantity
        decimal available_quantity
        decimal reserved_quantity
        varchar unit
        varchar condition_grade
        varchar location
        varchar area_code
        decimal latitude
        decimal longitude
        varchar pickup_terms
        datetime pickup_window_start
        datetime pickup_window_end
        varchar status
        bigint version
        timestamp created_at
        timestamp updated_at
    }

    LISTING_IMAGES {
        bigint id PK
        bigint listing_id FK
        varchar file_url
        varchar original_filename
        varchar content_type
        bigint file_size
        int display_order
        timestamp created_at
        timestamp updated_at
    }

    EXCHANGE_REQUESTS {
        bigint id PK
        bigint listing_id FK
        bigint buyer_id FK
        decimal requested_qty
        varchar proposed_terms
        varchar status
        varchar pending_actor_role
        timestamp created_at
        timestamp updated_at
    }

    EXCHANGE_REQUEST_HISTORY {
        bigint id PK
        bigint request_id FK
        bigint actor_user_id FK
        varchar actor_role
        varchar action
        decimal proposed_qty
        varchar proposed_terms
        varchar note
        timestamp created_at
    }

    EXCHANGES {
        bigint id PK
        bigint request_id FK,UK
        decimal agreed_qty
        datetime pickup_slot
        varchar pickup_notes
        bigint scheduled_by_user_id FK
        varchar status
        timestamp created_at
        timestamp updated_at
    }

    HANDOVER_PROOFS {
        bigint id PK
        bigint exchange_id FK,UK
        decimal supplier_qty
        decimal buyer_qty
        datetime supplier_confirmed_at
        datetime buyer_confirmed_at
        varchar supplier_notes
        varchar buyer_notes
        varchar proof_url
        boolean discrepancy_flag
        bigint verifier_id FK
        decimal verified_qty
        varchar resolution_notes
        datetime confirmed_at
        timestamp created_at
        timestamp updated_at
    }

    LISTING_FLAGS {
        bigint id PK
        bigint listing_id FK
        bigint reporter_id FK
        varchar reason
        varchar details
        varchar status
        bigint reviewer_id FK
        varchar resolution_notes
        datetime reviewed_at
        timestamp created_at
        timestamp updated_at
    }

    NOTIFICATIONS {
        bigint id PK
        bigint user_id FK
        varchar type
        varchar title
        varchar message
        varchar reference_type
        bigint reference_id
        boolean is_read
        timestamp created_at
        timestamp updated_at
    }
```

## 3. State Lifecycle Summary
- **Listing Status**: `ACTIVE` / `PAUSED` (editable only while `reserved_quantity = 0`) -> `LOCKED` (when `available_quantity = 0`) -> `COMPLETED` (all exchanges verified) | `REMOVED` (verifier moderation).
- **ExchangeRequest Status**: `PENDING` (`SUPPLIER` turn) <-> `COUNTERED` (turn flips between `BUYER` & `SUPPLIER`) -> `ACCEPTED` (creates `Exchange`) | `REJECTED` | `CANCELLED`.
- **Exchange Status**: `RESERVED` -> `SCHEDULED` -> `IN_HANDOVER` -> (`VERIFIED` when supplier & buyer quantities match, or `DISPUTED` -> Verifier resolves to `VERIFIED` or `CANCELLED`).
