# WORKVAYA Central Backend (Phase 3 — Milestone 1 Foundation)

Modular **NestJS + TypeScript + Prisma + PostgreSQL/PostGIS + Redis** backend serving `/api/v1/` for Android, future Website, iOS, and Platform Staff.

> **Environment Note**: This Android build container cannot execute Docker, PostgreSQL, or a long-lived Node/NestJS server. Run this backend on your local machine or cloud host using the steps below.

## Quick Start (External Host)
```bash
cd backend
cp .env.example .env            # Fill in real server-side secrets
docker compose up -d            # Starts PostgreSQL/PostGIS 16 + Redis 7
npm install
npm run prisma:generate
npm run prisma:migrate
npm run start:dev               # API: http://localhost:3000/api/v1  |  Swagger: /api/v1/docs
```

## Milestone 1 Endpoints Included
- `GET /api/v1/health` — Checks live PostgreSQL connectivity (`SELECT 1`).
- `POST /api/v1/auth/login` — Issues hashed database-backed session tokens for the 3 account types (`CUSTOMER`, `PARTNER`, `PLATFORM_STAFF`).
- `GET /api/v1/categories` — Lists active canonical categories from PostgreSQL.

## Security Rules
- Never store `DATABASE_URL`, `JWT_SECRET`, or payment webhook secrets in the Android APK.
- Next milestone: add real OTP/password verification, RBAC guard, `Idempotency-Key` middleware, checkout/bookings modules, and Razorpay HMAC webhook endpoint.
