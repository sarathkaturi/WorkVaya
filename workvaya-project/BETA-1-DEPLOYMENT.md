# WorkVaya Beta-1 — repaired source and deployment guide

## Read this first
This is a conservative marketplace beta source repair, not a signed APK or a confirmed production release. Keep your original ZIP. Do not delete Firebase or existing accounts. Continue using Firebase project `workvaya2028` and Android application ID `com.aistudio.workvaya.app`. The included app configuration is from the supplied archive. Confirm that its SHA-1/SHA-256 fingerprints correspond to the certificate signing the actual installed APK (debug and release certificates can differ).

### What changed
- Firebase supplies Google and email/password identities; email verification and password reset use Firebase email links. The marketplace backend accepts only Firebase ID tokens and checks the verified account with Google's Identity Toolkit API before associating it with a PostgreSQL profile.
- Three account choices: Customer, Worker / Service Provider, Both. Provider activation does not grant any admin permissions.
- Published services, customer requirements and responses, bookings and booking status transitions are backed by PostgreSQL. No fake marketplace listings or simulated successful payments in the repaired paths. Categories can remain as navigation, even when no services are published.
- A customer books an actual published listing with date, time and address; the provider and price come from the server. Customers and the booked provider alone can view or change their bookings, and status changes are restricted.
- Public provider details are limited to public fields. Personal contact information is not included in the public profile API. Work proof photo upload/display is disabled until durable storage and public-photo consent are implemented.
- Booking notifications are persisted in PostgreSQL and fetched when the app is running. They are not push notifications or transactional emails. Read/unread state is currently local to the app session.
- Payment order/verification are disabled on the server. Unpaid bookings do not count as earned income. No real collection, settlement, payout or payment test is claimed.
- GPS, maps and address selection code remain from the previous project; the marketplace does not claim calculated proximity or verified travel distance. The provider requirement feed matches area text. GPS and PIN/district/mandal accuracy still need device testing.
- Legacy controllers for password, OTP, private media, messaging and email are retained in source for later work, but are not registered in the Beta-1 backend. Do not re-expose them without reviewing authorization and delivery configuration.

## 1. Source setup
1. Extract this ZIP into a **new** folder (do not overwrite your original).
2. Create a private GitHub repository or a separate beta branch. Push the extracted files with `backend/` and `app/` at the repository root. The archive contains source, not compiled dependencies. Do not commit real `.env` files, private credentials, keystores or database URLs.
3. Do not upload the backend PostgreSQL URL or payment secrets into AI Studio's Android secrets panel. That panel's `WORKVAYA_API_BASE_URL` is ONLY the public HTTPS endpoint of your backend.

## 2. Render
Your existing `workvaya-db` PostgreSQL instance in Singapore can be used **if it is empty and intended for this new beta**. The initial Prisma migration is intended for a clean database. If tables/data already exist, back them up and plan a baseline/migration instead of deploying destructively. Do not run the older SQL scripts under `database/migrations` for this setup.

In Render Dashboard choose **New > Web Service** and connect the private GitHub repository.

| Field | Value |
|---|---|
| Name | workvaya-api (or any available name) |
| Runtime | Node |
| Region | Singapore (same region as database) |
| Root Directory | backend (if the repo root contains backend/) |
| Build Command | `npm ci --include=dev && npm run prisma:generate && npm run build` |
| Start Command | `npx prisma migrate deploy && npm run start:prod` |
| Health Check Path | /api/v1/health |

Choose an instance appropriate for your budget. Free instances can sleep; the first request after inactivity can be slow. Your earlier screenshot says your free database expires January 25, 2027 — check Render for the actual current expiry and upgrade or migrate before expiry if you need to retain it.

Set these **server-side** environment variables directly on the Render web service:

| Variable | Value |
|---|---|
| DATABASE_URL | Copy **Internal Database URL** from workvaya-db (same region). |
| NODE_ENV | production |
| FIREBASE_PROJECT_ID | workvaya2028 |
| FIREBASE_WEB_API_KEY | Firebase Web API Key from the same project's settings, using a key permitted to call Identity Toolkit from the backend. |
| PORT | Render supplies this automatically; leave it automatic or use 10000 if needed. |

Use the actual project's Web API key/configuration, not an OAuth client ID, not a Maps key, and not a made-up key. If the key is Android-app restricted, use an appropriately restricted server-compatible key for Identity Toolkit. Never share the internal PostgreSQL URL or credentials in public messages/screenshots. No Razorpay secrets are needed for this disabled-payment beta.

Deploy. Check these URLs using the actual assigned Render service address:
- `https://YOUR-SERVICE.onrender.com/api/v1/health` should return `status: ok` and `database: connected`.
- `https://YOUR-SERVICE.onrender.com/api/v1/health/ready` should indicate database connected, Firebase config present, payments disabled. This checks config presence, not a live Firebase login.
- `https://YOUR-SERVICE.onrender.com/api/v1/payments/status` should report disabled.

If the migration or health request fails, inspect the Render logs; do not reset/delete the database as a shortcut.

## 3. Connect the Android app
The actual value for `WORKVAYA_API_BASE_URL` is:
```
https://YOUR-SERVICE.onrender.com/api/v1/
```
Replace YOUR-SERVICE with your actual service hostname. The database is never accessed directly from the APK.

Set this value in Google AI Studio's environment variable prompt if using a compatible imported project, or in a local root (not backend) `.env`:
```
WORKVAYA_API_BASE_URL=https://YOUR-SERVICE.onrender.com/api/v1/
```
The provided Gradle config reads the root .env or environment. Rebuild the app after updating it.

If building locally, open the extracted project in Android Studio or your existing Antigravity workflow with the required Android SDK and Gradle version from the source. The original project specifies compile/target SDK 37 and Gradle 9.3.1. This repair preserves them; if unavailable in your environment, use a compatible SDK/build tool combination and verify the build. AI Studio's preview environment may restrict native Firebase email/password sign-in. If so, test a locally built APK instead. Enable Google and Email/Password providers, and ensure your newly signed APK's fingerprint is registered. Re-download app/google-services.json if you change Firebase settings.

## 4. Acceptance checklist — two actual test accounts/devices
- Sign in to Google using a real test account you control; restart and verify login persists.
- Register a different test email/password account using an inbox you control, follow the Firebase verification link, and sign in. Try duplicate email registration: must not create a distinct identity or allow bypass; link providers only after verifying ownership.
- Select Worker / Service Provider, fill the public profile and publish AC maintenance, ₹450, 45 minutes.
- On the second customer's account, find the listing, open the provider public profile and book with date/time/address.
- Confirm exactly ₹450 and the correct worker, and confirm the worker can accept, update and complete it. A third account cannot view or update the booking.
- Restart/reinstall both apps and verify published listings and bookings reappear from the server. Test switching roles for Both. Unpaid bookings must not appear as real earnings.
- Check the in-app booking notifications. Check empty states with no listings. Verify GPS permissions and actual location/address options on a physical Android device.
- Payment controls must say unavailable, not successful. Do not accept real customer money.

## 5. Verification performed
- Installed backend lockfile dependencies via npm ci, generated Prisma client, validated schema, and compiled NestJS backend successfully.
- Applied the new migration to a disposable local PostgreSQL database (version 19). Executed real HTTP integration tests against NestJS and Prisma using simulated Firebase lookup responses for test identities. Validated access control, public profile data, cross-account discovery, server-controlled price/provider, booking idempotency and transitions, requirements/responses, persisted notifications and disabled payments (zero transactions).
- Test source: `backend/test/marketplace-beta-e2e.cjs`. To repeat with your own disposable, EMPTY PostgreSQL test database: set DATABASE_URL in a separate test shell, run npm ci, npm run prisma:generate, npm run build, npx prisma migrate deploy, then set WORKVAYA_TEST_DB=1 and run node test/marketplace-beta-e2e.cjs. Never run this on your normal database.
- Attempted Android debug build, but the build environment could not download Gradle 9.3.1 (network unreachable). It did not reach Android compilation. No APK was generated or verified. Firebase login on the physical device and the live Render deployment have not been tested here.

## 6. Before public release
Test the Android build and real Firebase / Render integration first. Implement and verify Razorpay TEST mode with server-controlled orders, signature verification, webhooks, reconciliation and provider payout handling before any live payments. Add secure six-digit email OTP delivery (currently Firebase link verification), push/email booking notifications, durable public work-proof photo storage, and verify maps/location coverage. Review security, rate limits, data retention, private access and backups before collecting real customer data. Keep the app a limited test beta until these release checks pass.

References:
- Firebase Android Google sign-in: https://firebase.google.com/docs/auth/android/google-signin
- Firebase Android password authentication: https://firebase.google.com/docs/auth/android/password-auth
- Firebase ID tokens: https://firebase.google.com/docs/auth/admin/verify-id-tokens
- Identity Toolkit accounts:lookup: https://cloud.google.com/identity-platform/docs/reference/rest/v1/accounts/lookup
- Render PostgreSQL connection: https://render.com/docs/postgresql-creating-connecting
- Render web services: https://render.com/docs/web-services
