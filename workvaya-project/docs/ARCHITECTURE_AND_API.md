# WORKVAYA 2.0 – Architecture, API Contract & Deployment Guide

## Environment Honesty Notice
This AI Studio workspace compiles and previews the **Android Kotlin + Jetpack Compose** application (`app/`). It cannot run Flutter/Dart, Next.js, Node.js/NestJS, PostgreSQL, Redis, or local Ollama daemons inside this cloud container.
- **Working in this workspace:** Complete Android Compose UI with the Red (`#C8103D`), Deep Burgundy (`#35132F`), Dark Purple (`#32132F`), White (`#FFFFFF`), and Light Grey (`#F2F2F4`) design system, unified in-memory reactive repository (`WorkvayaRepository`), 5-tab navigation (`Home`, `Explore`, `Work`, `Chats`, `Profile`), RTL Urdu switching, bookings, applications, proposals, chats, and automated JVM unit tests.
- **Production assets ready to deploy externally:**
  - `database/migrations/001_workvaya_schema.sql` (PostgreSQL + PostGIS, 47 normalized tables)
  - `database/seeds/001_initial_seed.sql` (clearly labeled dev seed roles & categories)

## Brand Design Tokens
| Token | Hex | Usage |
|---|---|---|
| Primary Red | `#C8103D` | Primary actions, gradient start |
| Deep Burgundy | `#35132F` | Gradient end, high-contrast labels |
| Dark Purple | `#32132F` | Secondary deep accent |
| White | `#FFFFFF` | Rounded content panels, cards, gradient buttons text |
| Background Grey | `#F2F2F4` | Screen background |
| Primary Text | `#202027` | Headings and body text |
| Secondary Text | `#777780` | Hints, metadata |
| Borders | `#E5E5EA` | Dividers, outlined inputs |

## Modular NestJS Backend (`/api/v1/`)
All endpoints use `/api/v1/` versioning, DTO validation, rate limiting, and RBAC permission guards.

| Module | Key Endpoints |
|---|---|
| `auth` | `POST /auth/otp/request`, `POST /auth/otp/verify`, `POST /auth/login`, `POST /auth/google`, `POST /auth/link`, `POST /auth/logout`, `GET /auth/sessions` |
| `users` | `GET /users/me`, `PATCH /users/me`, `PATCH /users/me/availability`, `PATCH /users/me/preferences`, `POST /users/me/delete-request` |
| `roles` | `GET /roles`, `POST /roles/requests`, `PATCH /admin/roles/requests/:id` |
| `categories` | `GET /categories`, `POST /admin/categories`, `PATCH /admin/categories/:id` |
| `search` | `GET /search?q=&scope=&lat=&lng=&radiusKm=&remote=&verified=&urgent=` (PostGIS `ST_DWithin`) |
| `jobs` | `GET /jobs`, `POST /jobs`, `PATCH /jobs/:id`, `POST /jobs/:id/apply`, `GET /applications/me` |
| `employers` | `GET /employer/jobs`, `GET /employer/jobs/:id/applicants`, `PATCH /applications/:id/stage`, `POST /interviews`, `POST /offers` |
| `services` | `GET /services`, `POST /services` (eligibility guard), `GET /providers/:id`, `PATCH /providers/me/availability` |
| `bookings` | `POST /bookings`, `GET /bookings/me`, `PATCH /bookings/:id/status`, `POST /bookings/:id/rebook` |
| `projects` | `GET /projects`, `POST /projects`, `POST /projects/:id/proposals`, `PATCH /proposals/:id/status` |
| `chat` | `GET /conversations`, `GET /conversations/:id/messages`, `POST /conversations/:id/messages`, `POST /conversations/:id/block` |
| `payments` | `POST /payments/orders`, `POST /payments/verify`, `POST /webhooks/razorpay` (HMAC SHA-256), `POST /refunds`, `GET /payouts/me` |
| `notifications` | `GET /notifications`, `PATCH /notifications/read-all`, `PATCH /notifications/preferences` |
| `ai` | `POST /ai/search-intent`, `POST /ai/match`, `POST /ai/resume-assist` (Ollama adapter with rule-based fallback) |
| `localization` | `GET /localization/:locale` |
| `admin` | `GET /admin/overview`, `GET /admin/users`, `GET /admin/eligibility`, `GET /admin/disputes`, `GET /admin/audit-logs` |

## Real-Time WebSockets (Socket.IO)
- Authenticated via JWT handshake; rejected if token invalid or revoked.
- Private rooms: `user:{userId}`, `conversation:{conversationId}`, `booking:{bookingId}`.
- Events: `message.created`, `booking.updated`, `application.stage_changed`, `availability.changed`, `notification.created`, `payment.verified`.
- Emit via transactional outbox worker to guarantee zero lost updates or duplicate delivery.

## Payment Safety (India / Razorpay Adapter)
- Server creates orders (`gateway_order_id`) with unique `idempotency_key`.
- Client checkout never marks an order paid locally.
- Server verifies payment signature and HMAC-signed webhooks before updating `payments.status = 'VERIFIED_PAID'`.
- Card data is never stored on WORKVAYA servers; no unlicensed wallet or escrow holding.

## Local AI Adapter (Ollama-First)
- Configured via `OLLAMA_BASE_URL` and `OLLAMA_MODEL` env vars (never committed).
- Strictly advisory: AI never approves providers, publishes listings, or executes payments.
- Automatically falls back to deterministic keyword/rule matching if Ollama is offline.
