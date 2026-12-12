# API and contract conventions (PR #1)

## Where things live
| Package | Purpose | Who may import it |
|---|---|---|
| `com.paylink.shared.contract` | Records and enums that cross module boundaries | everyone |
| `com.paylink.shared.port` | Ports: `WalletPort`, `FraudCheckPort`, `PricingPort`, `BillerPort`, `AuditPort` | everyone |
| `com.paylink.<module>.api` | REST request/response DTOs of that module | that module's controllers and clients only |

Biller-specific wire DTOs (ElectroCo JSON, AquaCo XML, TopUpNet callback payload) are **not** here. They live inside `billerintegration` and never leave it.

## Rules
1. Records only. Immutable.
2. Money is `BigDecimal` in EGP, scale 2 in the API, scale 4 in the DB (`DECIMAL(19,4)`). Piasters exist only inside the ElectroCo v2 adapter.
3. Never return a JPA entity from a controller.
4. `Idempotency-Key` is a header, not a body field.
5. Every error is an `ApiError`.
6. A DTO that needs a new field gets it in a PR reviewed by all three owners, since it is a contract.

## Proposed endpoints (agree before building controllers)
| # | Method and path | Request | Response | Owner |
|---|---|---|---|---|
| 1 | POST /api/v1/customers | RegisterCustomerRequest | UserResponse | Eyad |
| 2 | GET /api/v1/customers/{id} | | UserResponse | Eyad |
| 3 | PUT /api/v1/customers/{id}/verification | UpgradeVerificationRequest | UserResponse | Eyad |
| 4 | GET /api/v1/wallets/me | | WalletResponse | Eyad |
| 5 | GET /api/v1/wallets/me/transactions?page=&size= | | PageResponse<LedgerEntryResponse> | Eyad |
| 6 | POST /api/v1/wallets/me/topups | TopUpRequest | TopUpResponse | Eyad |
| 7 | POST /api/v1/support/accounts/{id}/block | BlockAccountRequest | AccountStatusResponse | Eyad |
| 8 | POST /api/v1/support/accounts/{id}/unblock | UnblockAccountRequest | AccountStatusResponse | Eyad |
| 9 | GET /api/v1/support/payments/{reference} | | PaymentTimelineResponse | Eyad |
| 10 | GET /api/v1/billers | | List<BillerResponse> | Mahmoud |
| 11 | POST /api/v1/admin/billers | BillerRequest | BillerResponse | Mahmoud |
| 12 | PUT /api/v1/admin/billers/{id} | BillerRequest | BillerResponse | Mahmoud |
| 13 | POST /api/v1/admin/billers/{id}/services | ServiceRequest | ServiceResponse | Mahmoud |
| 14 | PUT /api/v1/admin/services/{id} | ServiceRequest | ServiceResponse | Mahmoud |
| 15 | POST /api/v1/inquiries | BillInquiryRequest | BillInquiryResponse | Mahmoud |
| 16 | POST /api/v1/payments (Idempotency-Key header) | PayBillRequest | PaymentResponse | Ahmed |
| 17 | GET /api/v1/payments/{reference} | | PaymentResponse | Ahmed |
| 18 | GET /api/v1/payments?page=&size= | | PageResponse<PaymentResponse> | Ahmed |
| 19 | POST /api/v1/callbacks/topupnet | (biller-native payload) | 200 | Ahmed |
| 20 | GET/PUT /api/v1/admin/fee-rules | not yet defined | | Mahmoud |
| 21 | POST /api/v1/admin/reconciliation/settlements | not yet defined | | Mahmoud |
| 22 | GET /api/v1/admin/reconciliation/reports/{date} | not yet defined | | Mahmoud |

Rows 20 to 22 have no DTOs yet: they depend on decisions in the open issues below.

## Open issues found while writing the DTOs
- **ER vs requirements:** `USER` has no `full_name` or `national_id`, but US-01 says "identity details". Either add the columns or drop that from the story. `RegisterCustomerRequest` follows the ER for now.
- **ER vs catalog:** `BILLER_SERVICE` has no `category`, `min_amount` or `max_amount`, but FR-7 and the fee rules need them.
- **ER vs fee rules:** `FEE_RULE` (fixed, percentage, promo) cannot express the 1.00 EGP minimum for mobile or the 2/4 EGP tier at 200 EGP. Needs extra columns or a rule-type design.
- **Auth:** `/me` endpoints assume an authenticated principal. The brief has no auth module, so decide JWT or a simple header and record it as an ADR.
- **Dependencies:** the DTOs need `spring-boot-starter-validation`. The current `pom.xml` only holds plugin snippets, with no `<project>`, parent or dependencies yet.
