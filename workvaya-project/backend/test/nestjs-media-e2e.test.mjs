import { test } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
const { Test } = require('@nestjs/testing');
const { ValidationPipe } = require('@nestjs/common');
const { PrismaService } = require('../dist/prisma/prisma.service');
const { HealthController } = require('../dist/health/health.controller');
const { AuthController } = require('../dist/auth/auth.controller');
const { CategoriesController } = require('../dist/categories/categories.controller');
const { MediaModule } = require('../dist/media/media.module');
const { hashPasswordScrypt } = require('../dist/common/auth-session.util');

/**
 * In-memory Prisma substitute used ONLY because Docker/PostgreSQL are not installed
 * in this Android build container. Exercises the ACTUAL compiled NestJS controllers,
 * pipes, services, Multer interceptor, PrivateStorageService on real disk, and HTTP stack.
 */
async function createInMemoryPrisma() {
  const fixturePasswordHash = await hashPasswordScrypt('TestFixturePass#2026');
  const users = new Map([
    [
      'cust_a',
      {
        id: 'cust_a',
        workVayaId: 'WVY-IN-2026-0001',
        name: 'Rahul Sharma',
        email: 'rahul.sharma@workvaya.in',
        phone: '+919876543210',
        accountType: 'CUSTOMER',
        partnerCapabilities: [],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        passwordHash: fixturePasswordHash,
      },
    ],
    [
      'cust_b',
      {
        id: 'cust_b',
        workVayaId: 'WVY-IN-2026-0002',
        name: 'Ananya Customer',
        email: 'ananya.cust@workvaya.in',
        phone: '+919845098450',
        accountType: 'CUSTOMER',
        partnerCapabilities: [],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        passwordHash: fixturePasswordHash,
      },
    ],
    [
      'biz_partner',
      {
        id: 'biz_partner',
        workVayaId: 'WVY-IN-2026-0003',
        name: 'Priya Verma Services',
        email: 'priya.verma@workvaya.in',
        phone: '+919123456789',
        accountType: 'PARTNER',
        partnerCapabilities: ['Service Provider'],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        passwordHash: fixturePasswordHash,
      },
    ],
    [
      'staff_support',
      {
        id: 'staff_support',
        workVayaId: 'WVY-IN-2026-9001',
        name: 'Support Ops',
        email: 'support@workvaya.in',
        phone: '+919000000001',
        accountType: 'PLATFORM_STAFF',
        partnerCapabilities: [],
        staffProfile: 'Support',
        isSuspended: false,
        avatarMediaId: null,
        passwordHash: fixturePasswordHash,
      },
    ],
    [
      'staff_admin',
      {
        id: 'staff_admin',
        workVayaId: 'WVY-IN-2026-9000',
        name: 'Super Admin',
        email: 'admin@workvaya.in',
        phone: '+919000000000',
        accountType: 'PLATFORM_STAFF',
        partnerCapabilities: [],
        staffProfile: 'Super Admin',
        isSuspended: false,
        avatarMediaId: null,
        passwordHash: fixturePasswordHash,
      },
    ],
  ]);
  const sessions = new Map();
  const mediaAssets = new Map();
  const auditLogs = [];

  return {
    $queryRaw: async () => [{ '?column?': 1 }],
    $connect: async () => undefined,
    $disconnect: async () => undefined,
    category: {
      findMany: async () => [
        { id: 'cat_transport', slug: 'transport-mobility', name: 'Transport & Mobility', workflowType: 'RIDE', active: true },
        { id: 'cat_home', slug: 'home-services', name: 'Home Services & Repairs', workflowType: 'HOME_SERVICE', active: true },
      ],
    },
    user: {
      findFirst: async ({ where }) => {
        const vals = Array.from(users.values());
        return vals.find((u) => where.OR.some((cond) => (cond.email && u.email === cond.email) || (cond.phone && u.phone === cond.phone))) || null;
      },
      findUnique: async ({ where, select }) => {
        const u = users.get(where.id) || null;
        if (!u || !select) return u;
        const out = {};
        for (const k of Object.keys(select)) if (select[k]) out[k] = u[k];
        return out;
      },
      update: async ({ where, data }) => {
        const u = users.get(where.id);
        Object.assign(u, data);
        return u;
      },
      updateMany: async ({ where, data }) => {
        let count = 0;
        for (const u of users.values()) {
          if (u.id === where.id && u.avatarMediaId === where.avatarMediaId) {
            Object.assign(u, data);
            count++;
          }
        }
        return { count };
      },
    },
    userSession: {
      create: async ({ data }) => {
        const rec = { id: crypto.randomUUID(), revokedAt: null, ...data };
        sessions.set(rec.tokenHash, rec);
        return rec;
      },
      findUnique: async ({ where, include }) => {
        const rec = sessions.get(where.tokenHash);
        if (!rec) return null;
        if (include?.user) return { ...rec, user: users.get(rec.userId) };
        return rec;
      },
      update: async ({ where, data }) => {
        for (const rec of sessions.values()) {
          if (rec.id === where.id) {
            Object.assign(rec, data);
            return rec;
          }
        }
        return null;
      },
    },
    mediaAsset: {
      create: async ({ data }) => {
        const now = new Date();
        const rec = { ...data, createdAt: now, updatedAt: now, deletedAt: null };
        mediaAssets.set(rec.id, rec);
        return rec;
      },
      findUnique: async ({ where }) => {
        if (where.id) return mediaAssets.get(where.id) || null;
        if (where.idempotencyKey) {
          return Array.from(mediaAssets.values()).find((m) => m.idempotencyKey === where.idempotencyKey) || null;
        }
        return null;
      },
      findFirst: async ({ where }) => {
        return (
          Array.from(mediaAssets.values()).find((m) => {
            return Object.entries(where).every(([k, v]) => m[k] === v);
          }) || null
        );
      },
      findMany: async ({ where }) => {
        return Array.from(mediaAssets.values()).filter((m) => {
          return Object.entries(where).every(([k, v]) => m[k] === v);
        });
      },
      update: async ({ where, data }) => {
        const rec = mediaAssets.get(where.id);
        Object.assign(rec, data, { updatedAt: new Date() });
        return rec;
      },
    },
    auditLog: {
      create: async ({ data }) => {
        const rec = { id: crypto.randomUUID(), createdAt: new Date(), ...data };
        auditLogs.push(rec);
        return rec;
      },
    },
    _debug: { mediaAssets, auditLogs, users, sessions },
  };
}

function makeJpegBytes(seed = 1) {
  return Buffer.from([
    0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01,
    seed, seed + 1, seed + 2, 0xff, 0xd9,
  ]);
}

async function login(baseUrl, email, password = 'TestFixturePass#2026') {
  const res = await fetch(`${baseUrl}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifier: email, channel: 'EMAIL', password }),
  });
  assert.equal(res.status, 201);
  return res.json();
}

async function uploadPhoto(baseUrl, token, bytes, filename, fields, idemKey) {
  const fd = new FormData();
  fd.append('file', new Blob([bytes], { type: 'image/jpeg' }), filename);
  for (const [k, v] of Object.entries(fields)) {
    if (v !== undefined) fd.append(k, String(v));
  }
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (idemKey) headers['Idempotency-Key'] = idemKey;
  return fetch(`${baseUrl}/media/upload`, { method: 'POST', headers, body: fd });
}

test('NestJS live HTTP end-to-end media & security contract (in-memory DB stub + real disk private storage)', async () => {
  const tmpStorage = await fs.mkdtemp(path.join(os.tmpdir(), 'wvy-nestjs-e2e-'));
  process.env.MEDIA_ENABLED = 'true';
  process.env.MEDIA_STORAGE_ROOT = tmpStorage;
  process.env.MEDIA_SIGNING_SECRET = crypto.randomBytes(32).toString('hex');
  process.env.MEDIA_SIGNED_URL_TTL_SEC = '120';

  const prismaStub = await createInMemoryPrisma();
  const moduleRef = await Test.createTestingModule({
    imports: [MediaModule],
    controllers: [HealthController, AuthController, CategoriesController],
    providers: [PrismaService],
  })
    .overrideProvider(PrismaService)
    .useValue(prismaStub)
    .compile();

  const app = moduleRef.createNestApplication();
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(new ValidationPipe({ whitelist: true, forbidNonWhitelisted: true, transform: true }));
  await app.listen(0, '127.0.0.1');

  try {
    const serverAddr = app.getHttpServer().address();
    const baseUrl = `http://127.0.0.1:${serverAddr.port}/api/v1`;
    process.env.PUBLIC_API_BASE_URL = baseUrl;

    // 1. Health & readiness endpoints
    const health = await (await fetch(`${baseUrl}/health`)).json();
    assert.equal(health.status, 'ok');
    const ready = await (await fetch(`${baseUrl}/health/ready`)).json();
    assert.equal(ready.status, 'ready');
    assert.equal(ready.storage.writable, true);

    // 2. Authenticate 4 distinct principals across exact 3 account types
    const custA = await login(baseUrl, 'rahul.sharma@workvaya.in');
    const custB = await login(baseUrl, 'ananya.cust@workvaya.in');
    const partner = await login(baseUrl, 'priya.verma@workvaya.in');
    const supportStaff = await login(baseUrl, 'support@workvaya.in');
    const superAdmin = await login(baseUrl, 'admin@workvaya.in');

    // 3. Acceptance flow: Customer A uploads profile avatar → logout → login → /auth/me loads signed photo!
    const avatarBytes = makeJpegBytes(10);
    const avatarSha = crypto.createHash('sha256').update(avatarBytes).digest('hex');
    const avatarResp = await uploadPhoto(
      baseUrl,
      custA.accessToken,
      avatarBytes,
      'rahul-avatar.jpg',
      {
        entityRef: 'avatar:cust_a',
        purpose: 'PROFILE_AVATAR',
        visibility: 'PUBLIC_PROFILE',
        sha256Hash: avatarSha,
      },
      'idem-avatar-1',
    );
    assert.equal(avatarResp.status, 201);
    const avatarMeta = await avatarResp.json();
    assert.equal(avatarMeta.visibility, 'PUBLIC_PROFILE');
    assert.equal(avatarMeta.sha256Hash, avatarSha);

    // Logout revokes token
    const logoutResp = await fetch(`${baseUrl}/auth/logout`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${custA.accessToken}` },
    });
    assert.equal(logoutResp.status, 201);
    const afterLogoutMe = await fetch(`${baseUrl}/auth/me`, {
      headers: { Authorization: `Bearer ${custA.accessToken}` },
    });
    assert.equal(afterLogoutMe.status, 401);

    // Re-login retrieves persisted avatar via signed URL
    const custARelogin = await login(baseUrl, 'rahul.sharma@workvaya.in');
    const meJson = await (
      await fetch(`${baseUrl}/auth/me`, {
        headers: { Authorization: `Bearer ${custARelogin.accessToken}` },
      })
    ).json();
    assert.equal(meJson.avatarMediaId, avatarMeta.id);
    assert.ok(meJson.avatarUrl.includes('/media/'));
    const downloadedAvatar = await fetch(meJson.avatarUrl);
    assert.equal(downloadedAvatar.status, 200);
    assert.deepEqual(Buffer.from(await downloadedAvatar.arrayBuffer()), avatarBytes);

    // 4. Duplicate upload prevention (same SHA-256 & same Idempotency-Key)
    const dupResp = await uploadPhoto(
      baseUrl,
      custARelogin.accessToken,
      avatarBytes,
      'rahul-avatar-copy.jpg',
      { entityRef: 'avatar:cust_a', purpose: 'PROFILE_AVATAR', visibility: 'PUBLIC_PROFILE' },
      'idem-avatar-1',
    );
    assert.equal(dupResp.status, 201);
    assert.equal((await dupResp.json()).id, avatarMeta.id);

    // 5. Private dispute photo forced PRIVATE_EVIDENCE even if client requests PUBLIC_PROFILE
    const disputeBytes = makeJpegBytes(42);
    const disputeResp = await uploadPhoto(
      baseUrl,
      custARelogin.accessToken,
      disputeBytes,
      'damaged-parcel.jpg',
      { entityRef: 'dispute:TXN-701:RETURN', purpose: 'RETURN_DISPUTE', visibility: 'PUBLIC_PROFILE' },
      'idem-dispute-1',
    );
    assert.equal(disputeResp.status, 201);
    const disputeMeta = await disputeResp.json();
    assert.equal(disputeMeta.visibility, 'PRIVATE_EVIDENCE');

    // Cross-user isolation: Customer B and unrelated Partner get 403 on dispute photo
    const custBUrlAttempt = await fetch(`${baseUrl}/media/${disputeMeta.id}/url`, {
      headers: { Authorization: `Bearer ${custB.accessToken}` },
    });
    assert.equal(custBUrlAttempt.status, 403);
    const partnerUrlAttempt = await fetch(`${baseUrl}/media/${disputeMeta.id}/url`, {
      headers: { Authorization: `Bearer ${partner.accessToken}` },
    });
    assert.equal(partnerUrlAttempt.status, 403);
    const custBDeleteAttempt = await fetch(`${baseUrl}/media/${disputeMeta.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${custB.accessToken}` },
    });
    assert.equal(custBDeleteAttempt.status, 403);

    // Retention policy prevents owner from deleting dispute evidence before retentionUntil
    const ownerDeleteDispute = await fetch(`${baseUrl}/media/${disputeMeta.id}`, {
      method: 'DELETE',
      headers: { Authorization: `Bearer ${custARelogin.accessToken}` },
    });
    assert.equal(ownerDeleteDispute.status, 403);

    // Customer A cannot bind private evidence as their public avatar
    const bindPrivateAvatar = await fetch(`${baseUrl}/users/me/avatar`, {
      method: 'PATCH',
      headers: {
        Authorization: `Bearer ${custARelogin.accessToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({ mediaId: disputeMeta.id }),
    });
    assert.equal(bindPrivateAvatar.status, 400);

    // 6. Healthcare & verification doc isolation
    const hcMeta = await (
      await uploadPhoto(
        baseUrl,
        custARelogin.accessToken,
        makeJpegBytes(77),
        'rx.jpg',
        { entityRef: 'booking:hc_1', purpose: 'HEALTHCARE_PRIVATE', visibility: 'PUBLIC_PROFILE' },
        'idem-hc-1',
      )
    ).json();
    assert.equal(hcMeta.visibility, 'RESTRICTED_HEALTHCARE');
    assert.equal(
      (await fetch(`${baseUrl}/media/${hcMeta.id}/url`, { headers: { Authorization: `Bearer ${superAdmin.accessToken}` } })).status,
      403,
    );

    const docMeta = await (
      await uploadPhoto(
        baseUrl,
        custARelogin.accessToken,
        makeJpegBytes(88),
        'license.jpg',
        { entityRef: 'verification:cust_a', purpose: 'VERIFICATION_DOC', visibility: 'PUBLIC_PROFILE' },
        'idem-doc-1',
      )
    ).json();
    assert.equal(docMeta.visibility, 'RESTRICTED_DOCUMENT');
    // Support staff cannot view verification docs; Super Admin can
    assert.equal(
      (await fetch(`${baseUrl}/media/${docMeta.id}/url`, { headers: { Authorization: `Bearer ${supportStaff.accessToken}` } })).status,
      403,
    );
    assert.equal(
      (await fetch(`${baseUrl}/media/${docMeta.id}/url`, { headers: { Authorization: `Bearer ${superAdmin.accessToken}` } })).status,
      200,
    );

    // 7. Public profile endpoint exposes ONLY avatarUrl — zero PII or private evidence
    const pubJson = await (await fetch(`${baseUrl}/users/cust_a/public-profile`)).json();
    assert.equal(pubJson.email, undefined);
    assert.equal(pubJson.phone, undefined);
    assert.ok(pubJson.avatarUrl && pubJson.avatarUrl.includes(avatarMeta.id));
    assert.equal(JSON.stringify(pubJson).includes(disputeMeta.id), false);
    assert.equal(JSON.stringify(pubJson).includes(hcMeta.id), false);
    assert.equal(JSON.stringify(pubJson).includes(docMeta.id), false);

    // 8. Unauthorized upload/list, invalid image content, path traversal, expired signed URL, oversized file
    assert.equal((await uploadPhoto(baseUrl, null, avatarBytes, 'unauth.jpg', { entityRef: 'a:1', purpose: 'PROFILE_AVATAR' })).status, 401);
    assert.equal((await fetch(`${baseUrl}/media`)).status, 401);

    const spoofedPdf = Buffer.from('%PDF-1.7\nnot-an-image', 'latin1');
    assert.equal(
      (await uploadPhoto(baseUrl, custARelogin.accessToken, spoofedPdf, 'evil.jpg', { entityRef: 'a:2', purpose: 'PROFILE_AVATAR' })).status,
      400,
    );
    assert.equal(
      (await uploadPhoto(baseUrl, custARelogin.accessToken, makeJpegBytes(99), 'trav.jpg', { entityRef: '../../etc/passwd', purpose: 'BOOKING_REFERENCE' })).status,
      400,
    );
    const oversizedAvatar = Buffer.concat([makeJpegBytes(1), Buffer.alloc(6 * 1024 * 1024)]);
    assert.equal(
      (await uploadPhoto(baseUrl, custARelogin.accessToken, oversizedAvatar, 'huge.jpg', { entityRef: 'avatar:cust_a', purpose: 'PROFILE_AVATAR' })).status,
      400,
    );

    // Expired signed URL must return 403
    const pastExp = Math.floor(Date.now() / 1000) - 60;
    const badSig = crypto
      .createHmac('sha256', process.env.MEDIA_SIGNING_SECRET)
      .update(`${avatarMeta.id}:optimized:${pastExp}`)
      .digest('hex');
    assert.equal(
      (await fetch(`${baseUrl}/media/${avatarMeta.id}/download?variant=optimized&exp=${pastExp}&sig=${badSig}`)).status,
      403,
    );

    // Audit log check
    assert.ok(prismaStub._debug.auditLogs.length >= 4);
  } finally {
    await app.close();
    await fs.rm(tmpStorage, { recursive: true, force: true });
  }
});
