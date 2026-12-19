# ReLoop Market – Reusable Materials Marketplace

**Tagline:** *Give reusable materials a second life through trusted local exchange.*  
**Domain:** Circular economy • B2B reuse marketplace (SDG 9 & SDG 12)

---

## Project Overview

ReLoop Market enables small manufacturers, repair businesses, event organizers, and community partners to list reusable offcuts, packaging, fixtures, textiles, and equipment, negotiate quantities with preserved counter-offer history, reserve stock safely, coordinate scheduled pickups with two-party handover confirmation, moderate questionable content, and export verified circularity reports.

> **Scope & Measurement Note:** This is an educational circular-economy prototype — not a payment gateway or regulated hazardous waste-disposal service. Hazardous, restricted, or legally controlled materials are strictly prohibited. Circularity reports count only recorded database events and strictly separate **Verified Exchanged** quantities from **Listed**, **Requested**, and **Reserved** quantities without claiming unverified lifecycle emissions savings.

---

## Tech Stack

- **Backend:** Java 17 target (`--release 17`), Spring Boot `3.5.16`, Maven Wrapper (`mvnw` / `mvnw.cmd`), Spring Web, Spring Data JPA, Hibernate `6.6`, Spring Security + stateless JWT (`jjwt`), Bean Validation, DTOs, Global Exception Handling, Pessimistic Transactional Locking
- **Database:** MySQL `8.0` (10 normalized tables, PK/FK/UNIQUE/CHECK constraints, indexes, `created_at`/`updated_at` audit timestamps)
- **Frontend:** React 18 + Vite 6, functional components & Hooks, React Router v6, Axios (JWT + 401 interceptors), Bootstrap 5 + Bootstrap Icons, Recharts
- **Docs & QA:** OpenAPI / Swagger UI (`/swagger-ui.html`, `/docs/openapi.json`), Postman Collection (`/docs/ReLoop-Market.postman_collection.json`), JUnit 5 + MockMvc integration & concurrency suite

---

## Repository Structure

```text
reloop-market/
├── backend/                     # Spring Boot 3.5 REST API, JPA entities, Security/JWT, JUnit 5 tests
├── frontend/                    # React + Vite SPA, Bootstrap UI, Recharts circularity visualizations
├── database/
│   ├── schema.sql               # Normalized MySQL 8.0 DDL (10 tables, constraints, indexes)
│   └── seed.sql                 # Representative users, profiles, listings, negotiation history, flags, notifications
├── docs/
│   ├── architecture-and-erd.md  # Logical system architecture & Mermaid ERD
│   ├── openapi.json             # Exported OpenAPI 3.1.0 specification (33 paths)
│   ├── ReLoop-Market.postman_collection.json
│   ├── sdg-impact-report.md     # SDG 9 & SDG 12 metric definitions and limitations
│   ├── test-plan.md             # Test cases & execution evidence (Section J)
│   └── screenshots/             # Screenshots of all key workflows & dashboards
├── .env.example                 # Environment variable template (never commit .env)
└── README.md
```

---

## Setup & Local Deployment

### 1. Environment Variables
Copy `.env.example` to `.env` in the repository root and set your MySQL credentials and a 32+ character `JWT_SECRET`:

```powershell
Copy-Item .env.example .env
```

Required variables:
- `DB_URL`, `DB_USER`, `DB_PASSWORD`
- `JWT_SECRET`, `JWT_EXPIRATION_MS`
- `CORS_ALLOWED_ORIGINS`, `UPLOAD_DIR`, `MAX_FILE_SIZE_MB`
- `VITE_API_BASE_URL`

### 2. Initialize MySQL Schema & Seed Data

```powershell
mysql -u root -p < database/schema.sql
mysql -u root -p reloop_market < database/seed.sql
```

Seeded demo accounts (password for all: `DemoPass123!`):
- **Organizations (`ORGANIZATION` — Supplier & Buyer):**
  - `timbercraft@reloop.local` (TimberCraft Millworks Ltd.)
  - `metrostage@reloop.local` (Metro Stage & Events Co.)
  - `greenbuild@reloop.local` (GreenBuild Community Workshop)
  - `ecoship@reloop.local` (EcoShip Fulfillment Partners)
- **Network Verifier (`VERIFIER` — Reviewer):**
  - `verifier@reloop.local` (ReLoop Network Assurance)

### 3. Run the Backend API (`http://localhost:8080`)

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

### 4. Run the Frontend App (`http://localhost:5173`)

```powershell
cd frontend
npm install
npm run dev
```

Production build:
```powershell
cd frontend
npm run build
```

---

## Running Automated Tests

The integration and concurrency test suite runs against an isolated `reloop_market_test` schema using credentials from `.env`:

```powershell
cd backend
.\mvnw.cmd test
```

Includes:
- [`PositiveWorkflowIntegrationTest`](backend/src/test/java/com/reloop/market/PositiveWorkflowIntegrationTest.java)
- [`NegativeValidationAndBusinessRulesTest`](backend/src/test/java/com/reloop/market/NegativeValidationAndBusinessRulesTest.java)
- [`AuthorizationAndSecurityTest`](backend/src/test/java/com/reloop/market/AuthorizationAndSecurityTest.java)
- [`ConcurrentReservationIntegrationTest`](backend/src/test/java/com/reloop/market/ConcurrentReservationIntegrationTest.java)

---

## API Summary & Documentation

| Method | Endpoint | Allowed Role(s) | Purpose | Status Codes |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Public (`ORGANIZATION` only) | Register organization + business profile | `201`, `400`, `403`, `409` |
| `POST` | `/api/auth/login` | Public | Authenticate and issue JWT | `200`, `400`, `401` |
| `GET` | `/api/auth/me` | Authenticated | Current user + organization profile | `200`, `401` |
| `PUT` | `/api/auth/profile` | Authenticated | Update name and writable profile details | `200`, `400`, `401` |
| `PUT` | `/api/auth/credentials` | Authenticated | Change login email and/or password (re-issues JWT) | `200`, `400`, `401`, `409` |
| `POST` | `/api/material-listings` | `ORGANIZATION` | Create material listing (non-hazardous) | `201`, `400`, `403`, `422` |
| `GET` | `/api/material-listings` | Authenticated | Filtered & paginated listing discovery | `200`, `400`, `401` |
| `PUT` | `/api/material-listings/{id}` | `ORGANIZATION` (Owner) | Edit uncommitted listing | `200`, `403`, `404`, `409` |
| `POST` | `/api/material-listings/{id}/images` | `ORGANIZATION` (Owner) | Upload JPEG/PNG/WEBP/GIF photos | `201`, `400`, `403`, `409` |
| `POST` | `/api/material-listings/{id}/requests` | `ORGANIZATION` (Non-owner) | Request quantity & proposed terms (`422` on own) | `201`, `403`, `409`, `422` |
| `PATCH` | `/api/exchange-requests/{id}` | `ORGANIZATION` (Turn) | Accept (reserves qty), Counter, Reject, Cancel | `200`, `403`, `409`, `422` |
| `POST` | `/api/exchanges/{id}/schedule` | `ORGANIZATION` (Party) | Set collection pickup slot | `200`, `403`, `409`, `422` |
| `POST` | `/api/exchanges/{id}/handover` | `ORGANIZATION` (Parties) | Confirm delivered/received quantity | `201`, `403`, `422` |
| `POST` | `/api/material-listings/{id}/flags` | Authenticated | Flag unsafe/miscategorized listing | `201`, `404`, `409` |
| `GET` / `PATCH` | `/api/verifier/flags` | `VERIFIER` | Review & dismiss or remove listings | `200`, `403`, `404`, `409` |
| `GET` / `POST` | `/api/verifier/disputes` | `VERIFIER` | Resolve disputed handover quantities | `200`, `403`, `404`, `409`, `422` |
| `GET` | `/api/reports/circularity` | `ORGANIZATION` / `VERIFIER` | View verified exchange & funnel totals | `200`, `400`, `401`, `403` |
| `GET` | `/api/reports/circularity/export` | `ORGANIZATION` / `VERIFIER` | Download filtered CSV report | `200`, `400`, `401`, `403` |

For full documentation and request samples, see [docs/architecture-and-erd.md](docs/architecture-and-erd.md), [docs/test-plan.md](docs/test-plan.md), [docs/sdg-impact-report.md](docs/sdg-impact-report.md), [docs/openapi.json](docs/openapi.json), and [docs/ReLoop-Market.postman_collection.json](docs/ReLoop-Market.postman_collection.json).
