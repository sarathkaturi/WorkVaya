# WORKVAYA Universal Camera, Profile Photo & Media Coverage Matrix

## 1. Shared Platform Architecture
- **Android shared layer**: `WorkvayaMediaModels.kt` + `WorkvayaMediaManager.kt` + `WorkvayaMediaPicker.kt` + `ImageEditorDialog.kt` + `WorkvayaAvatar.kt`.
- **Capture & Selection**:
  - Real device camera via `ActivityResultContracts.TakePicture()` + private `FileProvider` URIs (`camera_captures/`).
  - Runtime `CAMERA` permission requested **only** when the user taps **Take Photo**. Never activated silently.
  - Gallery selection via Android's zero-permission Photo Picker (`PickVisualMedia` / `PickMultipleVisualMedia`).
  - Real-bitmap **Crop (1:1 / Full), Rotate Left/Right 90°, Preview, Retake, Replace, Remove** via `ImageEditorDialog`.
  - Optimized JPEG + 256px thumbnail saved to private app storage (`filesDir/workvaya_media/<visibility>/`), SHA-256 duplicate prevention, persistent metadata JSON across logout/login.
- **NestJS Central Media Module (`/backend/src/media/`)**:
  - Prisma `MediaAsset` metadata table (PostgreSQL) — **never stores image binaries in DB**.
  - Private object storage abstraction (`PrivateStorageService`) with strict `path.resolve` + `path.sep` confinement and S3/GCS/MinIO env config placeholders.
  - Server-side magic-byte sniffing (`image/jpeg`, `image/png`, `image/webp`), size caps per purpose, SHA-256 checksum check, idempotency, retention policies, `AuditLog`, and short-lived HMAC-SHA256 signed download URLs.
  - Optional `sharp` resize/thumbnail pipeline with graceful dev fallback.
- **AI Separation**: AI image analysis is strictly optional (`aiAnalysisRequested` / `aiAnalysisOptIn = false` by default) and separated from normal photo capture.

## 2. Screen-by-Screen Coverage Matrix

| Screen / Flow | Media Purpose(s) | Capture & Gallery | Crop / Rotate / Replace / Remove | Multi-Photo | Privacy Visibility |
| --- | --- | --- | --- | --- | --- |
| `ProfileScreen` (Customer / Partner / Staff) | `PROFILE_AVATAR`, `PORTFOLIO_ITEM`, `VERIFICATION_DOC` | Yes (Take Photo + Photo Picker) | Yes | Portfolio (6), Docs (2) | Avatar & Portfolio: `PUBLIC_PROFILE`; Docs: `RESTRICTED_DOCUMENT` |
| `ProviderProfileScreen` (Business Owner / Team) | `PROFILE_AVATAR`, `BUSINESS_LOGO`, `VERIFICATION_DOC` | Yes | Yes | Business (6), Docs (2) | Gallery: `PUBLIC_PROFILE`; Docs: `RESTRICTED_DOCUMENT` |
| `AdminOverviewScreen` (Platform Staff) | `PROFILE_AVATAR` + Governance KPI Card | Yes | Yes | Single avatar | `PUBLIC_PROFILE` + isolated private count |
| `HomeScreen` & `DigitalIdDialog` | Display `PROFILE_AVATAR` | Live sync via `WorkvayaAvatar` | Edit via Profile | Single | `PUBLIC_PROFILE` |
| `ChatsScreen` | `CHAT_ATTACHMENT` | Yes (replaces static button) | Yes | Up to 4 | `SCOPED_TRANSACTION` |
| `BookingsListScreen` | `BOOKING_REFERENCE` | Yes | Yes | Up to 4 | `SCOPED_TRANSACTION` |
| `ProviderOrdersScreen` | `SERVICE_BEFORE`, `SERVICE_AFTER`, `WORK_COMPLETION`, `DELIVERY_PICKUP`, `DELIVERY_DROPOFF` | Yes | Yes | Up to 4 each | Service: `SCOPED_TRANSACTION`; Delivery proof: `PRIVATE_EVIDENCE` |
| `ProviderServicesScreen` | `PRODUCT_LISTING` | Yes (Add Listing dialog) | Yes | Up to 6 | `PUBLIC_PROFILE` |
| `ReportDialog` (`SmartSearchDialogs.kt`) | `INCIDENT_REPORT` | Yes (via upgraded `IncidentPhotoCapture`) | Yes | Up to 4 | `PRIVATE_EVIDENCE` |
| `OperationsCenterDialog` (Cancel / Return) | `INCIDENT_REPORT`, `RETURN_DISPUTE` | Yes (scoped by `txn.id`) | Yes | Up to 4 | `PRIVATE_EVIDENCE` |
| `CameraSearchDialog` (`SmartSearchDialogs.kt`) | `BOOKING_REFERENCE` | Yes (optional, separate from AI) | Yes | Up to 2 | `SCOPED_TRANSACTION` |
| `CategoryDetailScreen` (All 14 categories) | Mapped via `MediaValidationRules.purposeForCategory` | Yes | Yes | Up to 4 | Category-enforced (see below) |

## 3. All 14 Canonical Categories Media Mapping

| Category | Mapped Purpose | Visibility |
| --- | --- | --- |
| Transport & Mobility | `VEHICLE_CONDITION` | `SCOPED_TRANSACTION` |
| Food & Dining | `PRODUCT_LISTING` | `PUBLIC_PROFILE` |
| Grocery & Daily Needs | `PRODUCT_LISTING` | `PUBLIC_PROFILE` |
| Delivery, Logistics & Relocation | `DELIVERY_PICKUP` | `PRIVATE_EVIDENCE` |
| Shopping & Retail | `PRODUCT_LISTING` | `PUBLIC_PROFILE` |
| Home Services & Repairs | `SERVICE_BEFORE` | `SCOPED_TRANSACTION` |
| Wellness, Laundry & Pet Care | `BOOKING_REFERENCE` | `SCOPED_TRANSACTION` |
| Travel, Stays & Experiences | `PROPERTY_TRAVEL` | `PUBLIC_PROFILE` |
| Jobs, Hiring & Careers | `WORKPLACE_JOB` | `PUBLIC_PROFILE` |
| Freelance & Creative Projects | `PORTFOLIO_ITEM` | `PUBLIC_PROFILE` |
| Education, Tutoring & Skills | `COURSE_MATERIAL` | `PUBLIC_PROFILE` |
| Healthcare & Wellness Clinics | `HEALTHCARE_PRIVATE` | `RESTRICTED_HEALTHCARE` |
| Events, Venues & Weddings | `VENUE_EVENT` | `PUBLIC_PROFILE` |
| Business, Rentals & Agriculture | `BUSINESS_LOGO` | `PUBLIC_PROFILE` |

## 4. Verification Status (Honest Distinction)
- **Verified locally in this container**: Android Gradle compilation, existing 15 tests (`WorkvayaCoreRulesTest` + `WorkvayaApiContractTest`), and new `WorkvayaMediaRulesTest` JVM unit tests.
- **Requires physical device / external runtime outside this Android-only container**:
  - Live physical camera sensor shutter, front/rear lens switching, and flash toggle behavior.
  - Real Android Photo Picker gallery UX & cross-restart storage on physical hardware.
  - Running the NestJS server (`npm run start:dev`), PostgreSQL Prisma migration (`npx prisma migrate dev`), `sharp` binary processing, S3/GCS bucket upload, and live HMAC signed-URL downloads.
