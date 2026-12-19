# ReLoop Market – Test Plan, Test Cases & Execution Evidence

## 1. Test Scope & Strategy
Testing covers all seven verification categories defined in Section J of the specification using the updated two-role model (**`ORGANIZATION`** and **`VERIFIER`**):
1. **Positive Workflow**: Public `ORGANIZATION` registration (without role picker), login (`200`), dual-role action flows (an organization creating listings as Supplier and requesting another organization's listings as Buyer), negotiation & counter-offer history preservation, scheduling, two-party handover, dispute resolution, and circularity reporting.
2. **Negative Validation**: Missing fields (`400` + `fieldErrors`), negative quantities (`400`), invalid date ranges (`400`), hazardous material keyword guard (`422`), requesting own organization's listing (`422`), over-quantity requests (`422`), premature handovers (`422`), duplicate email registration (`409`), and state conflicts (`409`).
3. **Authorization & RBAC**: Unauthenticated requests (`401`), wrong password / unknown email returning `"Invalid email or password"` (`401`, never `"Bad credentials"`), expired JWT rejection (`401`), blocked self-registration as `VERIFIER` (`403`), `ORGANIZATION` blocked from verifier-only endpoints (`403`), `VERIFIER` blocked from organization listing creation (`403`), and cross-organization ownership protection (`403`).
4. **Concurrency & Integrity**: Concurrent reservation attempts on the same remaining material quantity using a barrier latch; verifies zero overselling (`200` + `409`).
5. **Full-Stack Integration**: React UI -> Axios + JWT interceptor -> Spring Security (`ORGANIZATION` / `VERIFIER`) -> Controllers -> Services -> JPA/Hibernate -> MySQL 8.0 verified via headless Chrome.
6. **Reporting Accuracy**: Verification that `DISPUTED`, `RESERVED`, and `SCHEDULED` quantities are excluded from `verifiedExchangedQuantity` until verified by both parties or a `VERIFIER`.
7. **Security Controls**: BCrypt password hashing (`$2...`) verified against `DemoPass123!`, absence of `passwordHash` in API responses, JWT claims (`uid`, `orgId`, `role`, `sub`), magic-byte file header inspection for spoofed uploads (`400`), and environment-driven secret management (`.env` excluded via `.gitignore`).

---

## 2. Automated JUnit 5 & MockMvc Suite (`./mvnw test`)
Running against isolated MySQL schema `reloop_market_test` (`src/test/resources/application-test.yml`):

| Test Class | Test Cases | Coverage Focus | Result |
| :--- | :---: | :--- | :---: |
| `PositiveWorkflowIntegrationTest` | 1 | Register two `ORGANIZATION` accounts (omitting role / deriving name), login (`200`), dual supplier/buyer actions across listings, PNG upload, counter-offer (`30`), accept (`RESERVED`), schedule pickup, mismatched handover (`DISPUTED`), verifier resolution (`27.5` -> `VERIFIED`), circularity totals & CSV export | Passed |
| `NegativeValidationAndBusinessRulesTest` | 3 | `400` `fieldErrors` (negative qty, invalid pickup window, bad report dates), `422` hazardous listing ("Asbestos"), `422` requesting own listing, `422` over-quantity request, `409` locked listing edit after reservation, `422` handover before scheduling, `409` finalized request re-transition, magic-byte image inspection & spoof rejection (`400`) | Passed |
| `AuthorizationAndSecurityTest` | 4 | Register (`201`, `ORGANIZATION`), duplicate email (`409`), login (`200`) & JWT claims (`role`, `orgId`), wrong password / unknown email (`401` `"Invalid email or password"`), `401` unauthenticated & expired HS256 JWT, `403` `VERIFIER` self-registration block, `403` `VERIFIER` listing creation, `403` cross-organization edit, `403` `ORGANIZATION` accessing verifier queue (`/api/verifier/*`), `400` spoofed PNG header upload, BCrypt hash verification & zero password leakage | Passed |
| `ConcurrentReservationIntegrationTest` | 1 | Two concurrent threads (`ExecutorService` + `CountDownLatch`) racing to accept full `20` remaining units on the same listing -> yields `[200, 409]`, `availableQuantity=0`, `reservedQuantity=20`, `status=LOCKED`, exactly `1` `Exchange` row | Passed |

**Executed Command (`backend/`):** `.\mvnw.cmd -o test`  
**Observed Result:** `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS` in `23.709 s`).

---

## 3. Additional Verification Evidence

### A. Frontend Production Bundle & Browser Workflow Verification
- **Production Build:** `npm.cmd run build` inside `frontend/` compiled `527` modules cleanly (`vite build`).
- **End-to-End API + Headless Chrome CDP Verification:**
  - Verified all 5 seeded accounts (`timbercraft@reloop.local`, `metrostage@reloop.local`, `greenbuild@reloop.local`, `ecoship@reloop.local`, `verifier@reloop.local`) sign in (`200`) with valid JWT `role` and `orgId` claims.
  - Verified public registration creates `ORGANIZATION` without role selection radios, newly registered account logs in (`200`), duplicate email returns `409`, `VERIFIER` self-register returns `403`, wrong password shows `"Invalid email or password"` (`401`), organization hitting verifier endpoints returns `403`, and requesting own listing returns `422`.
  - Verified Organization Dashboard displays **"My listings (as supplier)"** and **"My requests (as buyer)"**, Listing detail switches dynamically between owner controls and buyer request form, Requests page displays both Incoming and Outgoing tabs, and Verifier Dashboard displays **Moderation Queue** and **Circularity Reports** with zero console errors.

### B. API Specification & Postman Collection
- **OpenAPI 3.1.0 Export:** `docs/openapi.json` (`33` documented API endpoints/paths exported live from `/v3/api-docs`).
- **Postman Collection:** `docs/ReLoop-Market.postman_collection.json` updated for `ORGANIZATION` and `VERIFIER` accounts, including `401` (`"Invalid email or password"`), `403`, `409`, and `422` test cases.
