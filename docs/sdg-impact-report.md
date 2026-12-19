# ReLoop Market – SDG Impact Report

**Project:** ReLoop Market – Reusable Materials Marketplace  
**Primary SDG Alignment:**  
- **SDG 12 – Responsible Consumption and Production** (Target 12.5: substantially reduce waste generation through prevention, reduction, recycling, and reuse)  
- **SDG 9 – Industry, Innovation and Infrastructure** (Target 9.4: upgrade infrastructure and retrofit industries to make them sustainable with greater resource-use efficiency)

---

## 1. Measurable Indicators & Metric Definitions

All metrics reported by `GET /api/reports/circularity` and the Circularity Dashboard are derived **directly from recorded database transactions**:

| Metric | Definition / Calculation | Source Table & Condition |
| :--- | :--- | :--- |
| **Listed Quantity** | Total volume of reusable material posted on the platform | `SUM(material_listings.quantity)` where `status <> 'REMOVED'` |
| **Available Quantity** | Uncommitted quantity currently open for new requests | `SUM(material_listings.available_quantity)` |
| **Requested Quantity** | Total volume requested in submitted buyer offers | `SUM(exchange_requests.requested_qty)` |
| **Reserved / In-Progress Quantity** | Accepted quantities currently awaiting pickup or handover confirmation | `SUM(exchanges.agreed_qty)` where `status IN ('RESERVED', 'SCHEDULED', 'IN_HANDOVER', 'DISPUTED')` |
| **Verified Exchanged Quantity** | Material volume confirmed as physically handed over by both parties or resolved by a network verifier | `SUM(handover_proofs.verified_qty)` where `exchanges.status = 'VERIFIED'` |
| **Submitted Events** | Count of material exchange requests initiated | `COUNT(exchange_requests.id)` |
| **Approved Events** | Count of requests accepted into reserved exchanges | `COUNT(exchange_requests.id)` where `status = 'ACCEPTED'` |
| **Verified Events** | Count of exchanges reaching verified handover completion | `COUNT(exchanges.id)` where `status = 'VERIFIED'` |

### Critical Separation Rule
- **Verified Exchanged Quantity** is **strictly separated** from **Listed**, **Requested**, and **Reserved** quantities.
- Accepted reservations (`RESERVED`, `SCHEDULED`, `IN_HANDOVER`) and unresolved mismatches (`DISPUTED`) **never** increment the verified reuse total until either both Supplier and Buyer confirm matching quantities or a Verifier resolves the dispute with a confirmed `verified_qty`.

---

## 2. Baseline Seed Dataset Metrics

Measured against the representative dataset in `database/seed.sql`:

| Indicator | Value | Notes |
| :--- | :--- | :--- |
| Listed Quantity (6 listings) | `829` (mixed units across categories) | Wood (`160`), Packaging (`500`), Textiles (`85`), Fixtures (`60`), Metal (`24`) |
| Requested Quantity (5 submitted requests) | `318` | 3 Accepted, 1 Counter-Offer active, 1 Pending |
| Reserved / In-Progress Quantity | `230` | `200` boxes (`SCHEDULED`, Exchange #2) + `30` kg (`DISPUTED`, Exchange #3) |
| **Verified Exchanged Quantity** | **`60`** | Strictly Exchange #1 (`60 UNITS` of steel shelving brackets confirmed by both parties) |
| Event Funnel (`Submitted -> Approved -> Verified`) | `5 -> 3 -> 1` | Plus `1` disputed exchange awaiting verifier review |

---

## 3. Measurement Boundaries, Assumptions & Limitations

1. **No Unverified Environmental Outcome Claims**: Consistent with the specification's measurement rule, ReLoop Market reports **verified transaction counts and physical material quantities** recorded on the platform. It does **not** claim avoided landfill tonnage, embodied carbon reductions ($\text{kg CO}_2\text{e}$), or lifecycle emissions savings without external lifecycle assessment (LCA) factors and disposal counterfactuals.
2. **Mixed Measurement Units**: Because reusable listings span heterogeneous B2B categories (`KG`, `UNITS`, `METERS`, `SQ_METERS`, `PALLETS`, `BOXES`, `LITERS_NON_HAZ`), aggregate KPI cards sum raw numeric quantities across selected filters; per-record CSV exports and category filters should be used when normalizing by a single unit (e.g., `KG` vs `UNITS`).
3. **Educational Prototype Scope**: This prototype does not process monetary payments or certify regulated hazardous waste transfers. Automated keyword screening (`HazardousContentValidator`) and human verifier moderation (`ListingFlag`) block hazardous, toxic, biomedical, or legally controlled materials before exchange.
4. **Trust & Auditability**: Two-party handover confirmation (`HandoverProof`) plus verifier dispute resolution ensures that damaged or short-shipped quantities (e.g., `26.5 kg` delivered vs `30 kg` reserved) are recorded accurately rather than overstating circular reuse volume.
