# WORKVAYA — Phase 1 Architecture & Blueprint

**Environment Inspected**: Android Kotlin + Jetpack Compose (`com.aistudio.workvaya.app`, `compileSdk 37`, `minSdk 24`, Gradle Kotlin DSL).  
**Environment Boundary**: This AI Studio container compiles **Android Kotlin/Compose only**. It cannot run Flutter/Dart, Next.js/React, Node.js/NestJS, PostgreSQL/PostGIS, Redis, or Ollama directly; those belong in external hosting repos.  
**Brand Tokens (Locked)**: Primary Red `#C8103D` · Deep Burgundy `#35132F` · Dark Purple `#32132F` · White `#FFFFFF` · Light Background `#F5F3F5` · Text `#202027` · Secondary Text `#777780` · Border `#E5E5EA` (**zero green theme**).

---

## Contradictions, Gaps & Duplications Found in Current Repo

| # | Finding (Verified on Disk) | Resolution Planned |
| --- | --- | --- |
| 1 | **Account-type mismatch**: `Models.kt` currently defines **6 `UserRole` enum entries** (`WORKER`, `EMPLOYER`, `SERVICE_PROVIDER`, `FREELANCER`, `CUSTOMER`, `ADMIN`). The frozen Master Prompt requires **EXACTLY 3 main account types**: `CUSTOMER`, `PARTNER`, `PLATFORM_STAFF`. | **Phase 3**: Map `WORKER`→`CUSTOMER` (job-seeker capability), `EMPLOYER`/`SERVICE_PROVIDER`/`FREELANCER`→`PARTNER` (approved capability flags), `ADMIN`→`PLATFORM_STAFF` (individual RBAC permission profiles). |
| 2 | **Legacy `ServiceCategory` enum duplication**: `Models.kt` still holds a 15-value `ServiceCategory` enum alongside the canonical 14-category `SuperAppCatalog`. | **Phase 2/3**: Deprecate legacy `ServiceCategory` mapping in favor of canonical `cat_*` foreign keys. |
| 3 | **Photography coverage gap**: `app/src/main/res/drawable/` has **8 unique generated category photos** (`transport`, `food`, `grocery`, `delivery`, `shopping`, `home`, `travel`, `jobs`) plus logo. The 6 secondary categories (`wellness`, `freelance`, `education`, `healthcare`, `events`, `business`) currently reuse those photos. | **Phase 4/9–12**: Generate 6 dedicated licensed photos so zero unrelated images are reused. |
| 4 | **In-memory state vs. PostgreSQL**: `WorkvayaRepository`, `SuperAppOperations`, and `AdvancedPlatformEngine` hold in-memory `MutableStateFlow` state. `database/migrations/001_workvaya_schema.sql` exists as SQL DDL (47 tables) but is not yet connected to a live PostgreSQL/NestJS server. | **Phase 2**: Deploy PostgreSQL/PostGIS + NestJS `/api/v1/` externally and connect Android via Retrofit/Ktor. |
| 5 | **Simulated integrations**: Payments (`CheckoutDialog`), OTP/Email (`AdminEmailLogsScreen`), Maps/ETA, and AI helper are **sandbox/local simulations** today—not live external providers. | **Phase 13–15**: Wire real server-verified adapters behind env credentials before production. |
| 6 | **Missing pricing-model selector**: `SuperAppCatalog` handles fixed/estimated checkout, while RFQ, hourly, per-km, subscription, and B2B contract pricing exist only in `AdvancedPlatformEngine` models and need category-gated selectors in UI. | **Phase 6–14**: Expose only operationally valid pricing models per category. |

---

## 1. Final System Architecture (Modular Monolith)

- **Central Identity Layer**: Single `users` table + `auth_identities` (phone OTP, email, Google) + `user_sessions`. One person = one `WORKVAYA` ID.
- **3-Account Access Model**: `CUSTOMER` | `PARTNER` (scoped capability grants + business/branch tenant isolation) | `PLATFORM_STAFF` (least-privilege RBAC + MFA + audit log).
- **Shared Platform Services**: Auth, RBAC, Canonical Catalogue, Search/Synonyms, Geo/Serviceability, Availability & Dispatch, Contextual Chat, Unified Notifications/Email, Payment Adapter (`idempotency_key`), Reviews/Trust, Support/Disputes, Promotions/Vouchers/Loyalty, Analytics, Audit Log, Object Storage, Local AI Adapter (with deterministic fallback).
- **Separated Transaction Domains**: Rides, Food Orders, Grocery/Shopping Compatible Cart Orders, Delivery/Relocation Jobs, Home/Wellness Service Bookings, Travel Reservations, Job Applications, Freelance Projects/Milestones, Healthcare Appointments, Event Bookings, B2B Enquiries. Coordinated via optional `multi_service_plans` parent records—**never** collapsed into one generic order table.
- **Clients**: Android (implemented foundation here), Web/Admin (Next.js/React external), iOS (Flutter external)—all targeting one versioned REST API (`/api/v1/`) + Socket.IO real-time rooms.

---

## 2. Final Merged Category & Service Catalogue (14 Canonical Categories)

1. `cat_transport` — **Transport & Mobility** (`RIDE`): Bike, Auto, Taxi/Cab, Outstation, Scheduled, Vehicle Rentals, Corporate, Airport, Vehicle Servicing, Inspection, Car Wash, Tyre Repair, Roadside Assistance, Towing.
2. `cat_food` — **Food & Dining** (`FOOD`): Ordering, Takeaway, Table Reservations, Catering, Group/Scheduled Food Orders.
3. `cat_grocery` — **Grocery & Daily Essentials** (`GROCERY`): Groceries, Produce, Dairy/Bakery, Household, Personal Care, Local Stores.
4. `cat_delivery` — **Delivery & Logistics** (`DELIVERY`): Parcel, Document, Courier, Business Delivery, Goods Transport, Packing/Moving, Loading/Unloading, Relocation, Storage, Permitted Waste Collection.
5. `cat_shopping` — **Shopping & Marketplace** (`SHOPPING`): Electronics, Fashion, Home/Furniture, Beauty, Sports, Books, Accessories, Local Retail.
6. `cat_home` — **Home & Maintenance** (`HOME_SERVICE`): Plumbing, Electrical, Cleaning, Deep Cleaning, Appliance/AC Repair, Carpentry, Painting, Pest Control, Renovation, Assembly, Gardening.
7. `cat_wellness` — **Personal Care & Wellness** (`WELLNESS`): Salon, Grooming, Beauty, Spa, Fitness/Yoga, Laundry, Dry Cleaning, Pet Grooming/Boarding/Sitting, Eligible Vet Appointments.
8. `cat_travel` — **Travel & Accommodation** (`TRAVEL`): Hotels, Homestays, Guest Houses, Experiences, Tours, Guides, Authorized Ticketing.
9. `cat_jobs` — **Jobs & Recruitment** (`JOBS`): Full-time, Part-time, Internships, Remote, Temp/Contract, Recruitment *(job seekers use `CUSTOMER`; employers use approved `PARTNER` capability)*.
10. `cat_freelance` — **Freelance & Professional** (`FREELANCE`): Web/Software, Design, Photo/Video Editing, Writing, Marketing, Photography, Accounting, Consulting, Eligible Legal.
11. `cat_education` — **Education & Learning** (`EDUCATION`): Home/Online Tutors, Coaching, Academic/Skill/Language Courses, Workshops.
12. `cat_healthcare` — **Healthcare Discovery & Appointments** (`HEALTHCARE`): Clinics, Hospitals, Eligible Professionals, Diagnostics/Labs, Dental, Physio *(strictly no AI medical diagnosis)*.
13. `cat_events` — **Events & Entertainment** (`EVENTS`): Events, Registrations, Ticketing, Wedding Photography, Videography, Planning, Decor, Venues.
14. `cat_business` — **Business & Commercial Services** (`BUSINESS`): Supplies, Bulk/RFQ, Commercial Cleaning/Logistics, Equipment & Agricultural Machinery Rental, B2B Contracts.

---

## 3. Three-Account Role & Permission Matrix

| Account Type | Sub-Profiles / Capabilities | Core Allowed Actions | Explicitly Forbidden |
| --- | --- | --- | --- |
| **CUSTOMER** | Shopper, Rider, Job Seeker, Learner, Traveller, Patient | Browse, search, cart (Shopping+Grocery only), book/order, track, apply for jobs, chat, review, support, vouchers, privacy export | Publish commercial listings, post jobs, access other users' orders, access admin |
| **PARTNER** | Driver, Delivery, Restaurant, Store, Service Pro, Host, Employer, Freelancer, Tutor, Clinic, Event/B2B *(each individually approved)* | Manage ONLY approved capability listings, branches, staff permissions, inventory, quotes, milestones, CRM, earnings/settlements, appeals | Cross-capability publishing (e.g., driver posting jobs), accessing another partner's inventory/financials, password sharing |
| **PLATFORM_STAFF** | Super Admin, Admin, Operations, Support, Finance, Moderation, Partner Approval, Technical Admin | Scoped RBAC dashboards with MFA, audit-logged moderation, chargebacks/partial refunds (Finance), feature flags, emergency suspension (Super Admin) | Public signup, self-promotion to Super Admin, unlogged sensitive actions |

---

## 4. Complete Screen Inventory

- **Auth & Identity (Shared)**: Splash, Welcome, Language Selection, Login, Phone OTP, Email Login, Google Sign-In, Register, Account Recovery, Password Reset, Terms/Privacy Consent, Active Sessions & Security, Data Export/Delete.
- **Customer (5 Fixed Bottom Tabs: `Home` | `Explore` | `Work` | `Chats` | `Profile`)**: Home Discovery, Universal Explore/Search, Category Detail (14 distinct workflows), Universal Cart (Shopping/Grocery only), Checkout, Operations Center (Orders/Tracking, Saved Addresses, Rewards/Referrals, Returns/Disputes), Advanced Platform Hub (Multi-Service Plans, Group Split Bookings, Quotes/Comparison, Digital Agreements/Milestones, Recurring/Waitlist, Vouchers/Protection, Platform Status), Chats, Notifications, Profile.
- **Partner (Capability-Gated)**: Partner Overview, Capability Applications & Approval Status, Branches & Hours, Team/Staff Permissions, Services/Listings, Inventory/Batches/Expiry, Availability/Service Areas, Orders/Dispatch, Quotations, Agreements/Milestones, CRM, Partner API Keys, Earnings/Settlements/Invoices, Reviews/Appeals.
- **Platform Staff (Protected RBAC + MFA)**: Admin Overview (KPIs, Feature Flags, Fraud Signals, Audit Trail, Emergency Suspension, Chargebacks), User Management, Partner/Capability Approvals, Category & Duplicate Listing Moderation, Dispatch/Orders Monitor, Finance/Reconciliation/Payouts, Email/Notification Delivery Logs, Support/Dispute Escalation, API/Webhooks/System Health.

---

## 5. Screen-to-Screen Connection Map

`Splash` → `Welcome` → (`Login` | `Register`) → `Onboarding` → `CustomerMainScreen` (or `AdminMainScreen` for Staff)  
- `Home` / `Explore` → Photo Category Card → `CategoryDetailScreen`  
  - `SHOPPING` / `GROCERY` → `Add` → `UniversalCartDialog` → Idempotent Checkout → `OperationsCenterDialog` (Orders & Tracking)  
  - `RIDE` / `FOOD` / `TRAVEL` / `HOME_SERVICE` / `DELIVERY` → `Book` → Independent Transaction → `OperationsCenterDialog`  
  - `JOBS` / `FREELANCE` → `Explore` filtered listings → `WorkScreen` (7-stage Applications / Proposals)  
- `OperationsCenterDialog` → `AdvancedHubDialog` (Parent Multi-Service Plans, Group Split Bookings, Quotes, Milestones, Recurring/Waitlist, Vouchers, CRM, API Keys, Platform Status, Sessions)  
- `RoleSwitcherDialog` switches active dashboard in-place without logout or duplicate accounts.

---

## 6. PostgreSQL Database Schema & ER Notes

- **Base DDL**: `/database/migrations/001_workvaya_schema.sql` (47 normalized tables, UUID PKs, unique email/phone constraints, PostGIS geo columns).
- **Phase 2 Migration (`002_workvaya_accounts_and_advanced.sql`)**: Enforce exact 3-account model (`account_type IN ('CUSTOMER','PARTNER','PLATFORM_STAFF')`), `partner_capabilities`, `business_branches`, `business_members`, `multi_service_plans`, `plan_linked_transactions`, `group_bookings`, `recurring_plans`, `waitlist_entries`, `quote_offers`, `digital_agreements`, `agreement_milestones`, `protection_cases`, `vouchers`, `crm_customers`, `partner_api_keys` (hashed only), `service_status_notices`, `chargebacks`, `feature_flags`, `fraud_alerts`, `audit_logs`, `webhook_events`, `inventory_movements`.

---

## 7. Backend API Inventory (`/api/v1/`)

- **Identity**: `POST /auth/otp`, `POST /auth/login`, `POST /auth/google`, `GET/DELETE /users/sessions`, `POST /users/export`, `DELETE /users/me`
- **Catalogue & Search**: `GET /categories`, `GET /search`, `GET /serviceability?pin=...`
- **Cart & Independent Transactions**: `GET/POST /cart/items`, `POST /cart/checkout` (Idempotency-Key), `POST /rides`, `POST /food-orders`, `POST /bookings`, `POST /deliveries`, `POST /reservations`, `GET/POST /plans`
- **Trust, Quotes & Advanced**: `GET/POST /quotes`, `POST /quotes/:id/accept`, `POST /agreements/:id/milestones/:mid/approve`, `GET/POST /recurring`, `GET/POST /waitlist`, `POST /vouchers/redeem`, `POST /disputes`, `POST /protection-cases`
- **Partner & Admin**: `GET/PATCH /branches`, `GET/PATCH /inventory`, `GET /crm`, `GET/POST/DELETE /partner-apis`, `GET/PATCH /admin/flags`, `POST /admin/status/suspend`, `POST /admin/chargebacks/:id/approve`, `GET /admin/audit-logs`, `GET /admin/emails`

---

## 8. External Integrations & Required Credentials

| Integration | Adapter Target | Required Credentials (Secrets / Env) | Current Status |
| --- | --- | --- | --- |
| Database + Geo | PostgreSQL + PostGIS | `DATABASE_URL` | DDL ready, **not hosted** |
| Queue / Cache | Redis | `REDIS_URL` | **Pending external host** |
| Payments (India) | Razorpay (server-verified + webhooks) | `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | **Simulated sandbox** |
| Maps & Geocoding | Google Maps / Mapbox | `MAPS_API_KEY` | **Simulated coordinates/ETA** |
| Email / SMS / OTP | SES / SendGrid / MSG91 | `SMTP_URL` or `SENDGRID_API_KEY`, `SMS_PROVIDER_KEY` | **Simulated logs** |
| Push | Firebase Cloud Messaging | `google-services.json` (project credentials) | **Not connected** |
| Object Storage | S3 / GCS signed uploads | `STORAGE_BUCKET`, `STORAGE_CREDENTIALS` | **Pending** |
| Local AI | Ollama-compatible adapter | `OLLAMA_BASE_URL`, `OLLAMA_MODEL` | **Deterministic fallback** |

---

## 9. Phased Execution Plan & Testing Strategy

- **Phase 1 (Current — Complete)**: Architecture Blueprint, 14-category lock, contradiction audit, Android foundation compiling & passing JVM unit tests (`WorkvayaCoreRulesTest`).
- **Phase 2 (Awaiting Approval)**: External PostgreSQL migrations (`001` + `002`), NestJS `/api/v1/` skeleton, Docker compose.
- **Phase 3**: Refactor `UserRole` enum to exact 3 account types (`CUSTOMER`, `PARTNER`, `PLATFORM_STAFF`) + capability approvals + MFA admin guards.
- **Phases 4–12**: Dedicated photos for remaining 6 categories, category-specific pricing-model selectors (RFQ/hourly/per-km/B2B), live category backend bindings.
- **Phases 13–17**: Real payment webhooks, email/SMS/push, maps/Socket.IO tracking, Ollama adapter, security penetration checks, backup/DR, legal compliance review (DPDP Act, GST, grievance officer), production rollout.
- **Test Strategy**: Keep expanding JVM unit tests (currently passing for duplicate registration, role switching, idempotency, cart compatibility, GST/coupons, merged subcategories, parent plans, group splits, quotes, vouchers, suspension, session revocation), plus external backend integration tests covering payment double-clicks, dropped networks, stock races, provider rejection, and RBAC tenant isolation.
