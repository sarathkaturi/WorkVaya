# WORKVAYA 2.0 — Requirements Traceability Matrix

**Status**: Android client foundation complete (in-memory sandbox state); live backend, payment gateway webhooks, SMS/Email gateways, and web/iOS apps require external hosting.  
**Canonical Catalogue**: Strictly **14 categories** (`SuperAppCatalog`), zero duplicate categories, zero duplicate user accounts.

## 1. Traceability Matrix

| Feature | Android Screen / Component | Roles | Target Backend API | PostgreSQL Table(s) | Notifications | Payment / Tax | Automated Test |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Unified Identity & Role Switching | `WelcomeScreen`, `LoginScreen`, `RegisterScreen`, `RoleSwitcherDialog` | All | `POST /api/v1/auth/*`, `POST /api/v1/users/roles` | `users`, `user_roles`, `auth_identities` | Security email, OTP | N/A | `duplicateEmailRegistration_isRejected`, `unifiedAccount_switchesAndAttachesRolesWithoutNewAccount` |
| 14 Canonical Categories + Merged Subcategories (Automotive, Relocation, Pet/Laundry, Wedding Photo/Studio, Agriculture) | `HomeScreen`, `ExploreScreen`, `CategoryDetailScreen` | All | `GET /api/v1/categories`, `GET /api/v1/search` | `categories`, `services`, `service_synonyms` | Opportunity Radar | N/A | `superAppCatalog_has14UniqueCategories_andMatchesIntent`, `mergedSubcategories_resolveIntoExisting14Categories` |
| Universal Compatible Cart (Shopping & Grocery ONLY) | `UniversalCartDialog`, `CategoryDetailScreen` | Customer | `POST /api/v1/cart/items`, `POST /api/v1/cart/checkout` | `carts`, `cart_items`, `orders`, `order_items` | Order confirmed | Server-verified gateway, 5%/18% GST, coupons, idempotency | `universalCart_enforcesCompatibility_andComputesGstAndCoupons`, `idempotencyGuard_preventsDuplicateCheckoutAndBooking` |
| Separate Service Transactions (Ride, Food, Travel, Home Service, Delivery) | `CategoryDetailScreen`, `OperationsCenterDialog` | Customer, Provider | `POST /api/v1/rides`, `POST /api/v1/bookings`, `POST /api/v1/orders/food` | `bookings`, `ride_trips`, `travel_reservations`, `unified_transactions` | Driver/partner match, ETA updates | Separate transaction ID, GST breakdown, idempotency | `bookingLifecycle_andOneTapRebook_workCleanly`, `idempotencyGuard_preventsDuplicateCheckoutAndBooking` |
| Saved Addresses & PIN Serviceability | `OperationsCenterDialog` (Addresses tab), `UniversalCartDialog` | Customer | `GET/POST /api/v1/addresses`, `GET /api/v1/serviceability` | `user_addresses`, `service_zones` | Zone alerts | Delivery fee rules | `pinServiceability_validatesIndianPinCodes` |
| Coupons, Loyalty Points & Referrals | `OperationsCenterDialog` (Rewards tab), `UniversalCartDialog` | Customer | `POST /api/v1/coupons/validate`, `GET /api/v1/rewards` | `coupons`, `coupon_redemptions`, `loyalty_ledger`, `referrals` | Promo email (opt-in) | Promotional discount only (not a cash wallet) | `universalCart_enforcesCompatibility_andComputesGstAndCoupons` |
| Cancellation, Returns, Refunds & Disputes | `OperationsCenterDialog` (Orders tab), `WorkScreen` | Customer, Support, Admin | `POST /api/v1/transactions/:id/cancel`, `POST /api/v1/disputes` | `disputes`, `refunds`, `evidence_attachments` | Refund status push/email | Service-specific cancellation rules + refund retry | `cancellationAndReturn_createDisputeAndUpdateStatus` |
| Partner Branches, Operating Hours & Inventory | `OperationsCenterDialog` (Partner Ops tab) | Provider, Business | `PATCH /api/v1/branches/:id`, `PATCH /api/v1/inventory/:id` | `business_branches`, `inventory_items`, `stock_reservations` | Low-stock alert | SKU / variant stock validation | `inventory_lowStockAndBranchToggle_updateState` |
| Admin Governance: Feature Flags, Fraud Signals & Audit Log | `AdminOverviewScreen`, `AdminUsersScreen`, `AdminProvidersScreen`, `AdminFinanceScreen` | Admin, Finance, Support, Super Admin | `PATCH /api/v1/admin/flags`, `GET /api/v1/admin/audit-logs` | `feature_flags`, `fraud_alerts`, `audit_logs`, `staff_permissions` | Incident alert | Least-privilege RBAC | `adminFeatureFlags_andAuditLogs_recordChanges` |
| Jobs, Applications & Freelance Proposals | `ExploreScreen`, `WorkScreen` | Worker, Employer, Freelancer | `POST /api/v1/jobs/:id/apply`, `POST /api/v1/projects/:id/proposals` | `jobs`, `job_applications`, `freelance_projects`, `proposals` | Shortlist & interview alerts | Milestone/escrow ready (external) | `duplicateJobApplication_andProposal_arePrevented` |

## 2. Critical Edge-Case Operational Rules

| Scenario | Required Production Behaviour | Current Android Handling |
| --- | --- | --- |
| Customer taps Pay / Checkout twice | Single charge enforced via backend `idempotency_key` unique index | Enforced via `processedIdempotencyKeys` in `SuperAppOperations` |
| Incompatible items (Ride + Grocery) | Separate transactions linked inside unified activity feed | `addToCart()` rejects non-`SHOPPING`/`GROCERY` workflows |
| Stock drops during checkout | Server revalidates & reserves stock before capturing payment | Inventory `stockQty` + `isLowStock` threshold tracked |
| Internet drops during payment | Verify server transaction status before allowing retry | Retry-safe idempotency key shown in checkout summary |
| Provider rejects booking / no-show | Reassign next eligible provider or auto-offer cancellation | Service-specific cancellation policy attached to every record |
| Staff leaves a business | Immediately revoke RBAC session & branch permissions | Multi-branch `staffCount` and least-privilege role separation documented |
| External API unavailable | Graceful fallback with clear user retry option | Local state fallback; no fake payment confirmations |

## 3. Compliance & Deployment Notes (India-First)
- Loyalty points represent promotional benefits only — **never** a regulated stored-value customer wallet.
- Healthcare discovery connects users to qualified clinics; WORKVAYA does **not** perform automated medical diagnosis.
- Production requires legal review for DPDP Act privacy/consent, GST invoicing, consumer grievance redressal, recruitment compliance, and authorized third-party integrations (Razorpay/Stripe, Maps/Geocoding, SMS/OTP, Email, Cloud Object Storage, Redis, PostgreSQL + PostGIS).
