# WORKVAYA 2.0 — Frozen Master Specification

**Brand Palette**: Primary Red `#C8103D` · Deep Burgundy `#35132F` · Dark Purple `#32132F` · White `#FFFFFF` · Light Background `#F5F3F5` (strictly NO green theme).  
**Identity Rule**: **One person = one account = one verified email/mobile = multiple approved roles** (`RoleSwitcherDialog`).  
**Catalogue Rule**: **Frozen at 14 canonical categories** (zero duplicate categories).  
**Transaction Rule**: Parent `MultiServicePlan` links separate independent transactions (`Ride`, `Food`, `Cart Order`, `Home Service`, `Travel`, `Delivery`). Only **Shopping & Grocery** combine in the Universal Cart.

---

## 1. Final 14 Canonical Categories & Merged Services

| # | Category ID | Name | Workflow Type | Merged Services Included |
| --- | --- | --- | --- | --- |
| 1 | `cat_transport` | Transport & Mobility | `RIDE` | Bike, Auto, Taxi/Cab, Outstation, Rentals, **Vehicle Servicing, Car Washing, Roadside Assistance, Tyre Repair, Inspection & Maintenance** |
| 2 | `cat_food` | Food & Dining | `FOOD` | Restaurants, Ordering, Takeaway, Table Reservations, Offers, Catering |
| 3 | `cat_grocery` | Grocery & Essentials | `GROCERY` | Fresh Produce, Dairy, Supermarkets, Household Essentials, Personal Care |
| 4 | `cat_delivery` | Delivery & Logistics | `DELIVERY` | Parcels, Courier, Documents, Goods, **House Relocation, Furniture Moving, Packing, Loading/Unloading, Storage, Permitted Waste Collection** |
| 5 | `cat_shopping` | Shopping & Marketplace | `SHOPPING` | Electronics, Fashion, Home & Kitchen, Beauty, Accessories, Local Shops |
| 6 | `cat_home` | Home & Maintenance | `HOME_SERVICE` | Cleaning, Plumbing, Electrical, Appliance Repair, Painting, Carpentry, Pest Control |
| 7 | `cat_travel` | Travel & Accommodation | `TRAVEL` | Hotels, Homestays, Experiences, Packages, Tickets |
| 8 | `cat_jobs` | Jobs & Recruitment | `JOBS` | Full-time, Part-time, Internships, Remote, Hiring, Interviews |
| 9 | `cat_wellness` | Personal Care & Wellness | `WELLNESS` | Salon, Beauty, Grooming, Fitness, **Laundry, Dry Cleaning, Pet Grooming, Pet Boarding, Pet Sitting, Eligible Vet Appointments** |
| 10 | `cat_freelance` | Freelance & Professional | `FREELANCE` | Design, Web/Software, Video Editing, Writing, Marketing, Consulting, Accounting, **Creative & Digital Production** |
| 11 | `cat_education` | Education & Learning | `EDUCATION` | Online/Local Tutors, Coaching, Skill Training, Courses |
| 12 | `cat_healthcare` | Healthcare | `HEALTHCARE` | Doctor & Clinic Discovery, Appointments, Diagnostics *(no AI medical diagnosis)* |
| 13 | `cat_events` | Events & Entertainment | `EVENTS` | Events, Tickets, Venues, **Wedding Photography, Videography, Studio Bookings** |
| 14 | `cat_business` | Business Services | `BUSINESS` | B2B Supplies, Bulk Orders, **Agricultural Equipment Rental, Farm Machinery, Commercial Equipment Rental, Storage Enquiries** |

---

## 2. Role-to-Screen Inventory (One Account, Multiple Approved Views)

| Role | Screens & Dialogs |
| --- | --- |
| Guest / Onboarding | `SplashScreen`, `WelcomeScreen`, `LoginScreen`, `RegisterScreen`, `OnboardingScreen` |
| Customer | `HomeScreen`, `ExploreScreen`, `CategoryDetailScreen`, `UniversalCartDialog`, `OperationsCenterDialog` (Orders/Addresses/Rewards), `AdvancedHubDialog` (Plans/Groups/Quotes/Agreements/Recurring/Waitlist/Vouchers/Status/Sessions), `ChatsScreen`, `ProfileScreen` |
| Worker / Job Seeker | `ExploreScreen`, `WorkScreen` (7-stage Applications, Skills & Learn, Attendance), `DigitalIdDialog`, `ProfileScreen` |
| Freelancer | `ExploreScreen` (Projects), `WorkScreen`, `AdvancedHubDialog` (Digital Agreements & Milestones), `ChatsScreen` |
| Service Provider / Delivery / Transport | `WorkScreen` (Bookings & Live Stages), `OperationsCenterDialog` (Partner Ops: Branches, Operating Hours, Inventory), `AdvancedHubDialog` (CRM, API Keys, Protection Cases) |
| Employer | `WorkScreen` (Employer Hub: Post Job, Shortlist, Interview, Hire), `ChatsScreen` |
| Admin / Support / Finance / Super Admin | `AdminOverviewScreen` (KPIs, Feature Flags, Fraud Signals, Audit Trail, Emergency Service Suspension, Chargebacks & Partial Refunds), `AdminUsersScreen`, `AdminProvidersScreen`, `AdminFinanceScreen`, `AdminEmailLogsScreen` |

---

## 3. Screen-to-Screen Navigation & Connection Map

- `Splash` → `Welcome` → (`Login` | `Register`) → `Onboarding` → `CustomerMainScreen` (or `AdminMainScreen` when `activeRole == ADMIN`)
- `CustomerMainScreen` bottom tabs: **Home** | **Explore** | **Work** | **Chats** | **Profile**
- **Home** / **Explore** → tap any of the 14 photo cards → `CategoryDetailScreen`
- `CategoryDetailScreen` (`SHOPPING`/`GROCERY`) → **Add** → `UniversalCartDialog` (floating pill) → idempotent checkout → `OperationsCenterDialog` (Orders & Tracking)
- `CategoryDetailScreen` (`RIDE`/`FOOD`/`TRAVEL`/`HOME_SERVICE`/`DELIVERY`) → **Book** → separate transaction recorded in `SuperAppOperations` → `OperationsCenterDialog`
- `OperationsCenterDialog` header icon → `AdvancedHubDialog` (Multi-service plans, Group split payments, Quotes, Milestones, Recurring/Waitlist, Vouchers, CRM, API keys, Status Centre, Sessions)
- `RoleSwitcherDialog` switches active dashboard in-place with zero logout or duplicate account creation.

---

## 4. Database Schema & API Inventory

**SQL Migration**: `/database/migrations/001_workvaya_schema.sql` (47 core PostgreSQL + PostGIS tables).  
**Additional Tables for Frozen Extension** (to append in `002_workvaya_advanced.sql` on external PostgreSQL host):
- `multi_service_plans`, `plan_linked_transactions` (parent plan → independent transaction UUID FK)
- `group_bookings`, `group_booking_participants`
- `recurring_plans`, `waitlist_entries`
- `quote_requests`, `quote_offers`
- `digital_agreements`, `agreement_milestones`
- `protection_cases`, `vouchers`, `voucher_redemptions`
- `crm_customers`, `partner_api_keys` (hashed secrets only)
- `service_status_notices`, `active_sessions`, `chargebacks`, `feature_flags`, `fraud_alerts`, `audit_logs`

**REST API Prefix**: `/api/v1/` (modular NestJS + Socket.IO real-time rooms):
- Auth & Identity: `/auth/*`, `/users/roles`, `/users/sessions`
- Discovery & Search: `/categories`, `/search`, `/serviceability`
- Cart & Independent Orders: `/cart/*`, `/rides`, `/bookings`, `/orders/*`, `/plans/*`
- Operations & Trust: `/quotes/*`, `/agreements/*`, `/recurring/*`, `/waitlist/*`, `/vouchers/redeem`, `/disputes`, `/protection-cases`
- Partner & Admin: `/branches/*`, `/inventory/*`, `/crm/*`, `/partner-apis/*`, `/admin/flags`, `/admin/status`, `/admin/chargebacks`, `/admin/audit-logs`

---

## 5. Payment, Email, Notification & AI Architecture

- **Payments**: Server-verified Razorpay/Stripe adapter with webhook signature check and unique `idempotency_key` preventing double charges. Loyalty points & vouchers are promotional benefits, never a regulated stored-value wallet.
- **Notifications & Email**: Unified event bus dispatching Push (FCM), Email (SES/SendGrid), SMS/OTP, and in-app alerts with user preferences and delivery/retry logs (`AdminEmailLogsScreen`).
- **Local AI Adapter (Optional)**: Intent recognition, smart routing, multilingual translation, duplicate detection, and fraud signals fall back safely to deterministic search/rules when AI is unavailable. AI never performs autonomous medical, legal, or financial decisions.

---

## 6. Security & Permission Matrix

| Capability | Customer | Provider / Business | Employer | Support / Finance | Admin / Super Admin |
| --- | --- | --- | --- | --- | --- |
| Read own orders / bookings | Yes | Assigned only | Own jobs | Scoped tickets | Audited |
| Modify another tenant's stock/payout | **No** | **No** | **No** | **No** | Super Admin only (logged) |
| Post jobs / hire | No | No | Yes | No | Moderate |
| Manage branches / inventory / CRM | No | Own business only | No | Read | Audited |
| Approve partial refunds / chargebacks | No | No | No | Finance staff | Yes (audited) |
| Toggle emergency service suspension | No | No | No | No | Super Admin (audited) |

---

## 7. Honest Status Matrix & Production Launch Checklist

| Area | Current Status | Notes |
| --- | --- | --- |
| Android UI (Red/Burgundy/Purple/White + real photos) | **Implemented** | Complete Kotlin/Compose client with 8 real bundled photographs & zero green theme |
| 14 canonical categories & merged subcategories | **Implemented** | Verified by unit tests (`size == 14`, unique IDs/slugs) |
| Universal cart compatibility, GST, coupons, idempotency | **Implemented (In-Memory)** | Logic & JVM tests pass; requires backend persistence |
| Advanced 15 areas (Plans, Groups, Quotes, Milestones, Subscriptions, Waitlist, Vouchers, CRM, API Keys, Status, Sessions, Chargebacks) | **Implemented (In-Memory)** | Full UI + state engine + JVM tests |
| Live PostgreSQL/PostGIS, NestJS API, WebSockets | **Pending (External Host)** | DDL migration & architecture documented in `/database` & `/docs` |
| Payment gateway webhooks, SMS/OTP, Email, Maps | **Simulated (Sandbox)** | Never mark simulated responses as production payments |
| Web (Next.js) & iOS (Flutter/Swift) clients | **Pending (External Build)** | This environment builds Android Kotlin/Compose only |
| Legal compliance (DPDP Act, GST, grievance officer, licensing) | **Pending Review** | Mandatory legal sign-off before public launch |
