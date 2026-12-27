import test from 'node:test';
import assert from 'node:assert/strict';
import {
  DigitalIdController,
  computeProfileCompleted,
  computeVerificationBadges,
  escapeHtml,
} from '../dist/digital-id/digital-id.controller.js';
import { formatWorkVayaDisplayId, newPublicVerifyToken } from '../dist/marketplace/marketplace-auth.js';
import { HealthController } from '../dist/health/health.controller.js';
import { MediaController } from '../dist/media/media.controller.js';
import { MediaService } from '../dist/media/media.service.js';
import { PrivateStorageService } from '../dist/media/storage.service.js';
import { ServicesController } from '../dist/services/services.controller.js';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';

function mockRes() {
  const res = {
    statusCode: 200,
    headers: {},
    body: null,
    setHeader(k, v) {
      this.headers[k.toLowerCase()] = v;
    },
    status(code) {
      this.statusCode = code;
      return this;
    },
    json(payload) {
      this.body = payload;
      return this;
    },
    send(payload) {
      this.body = payload;
      return this;
    },
  };
  return res;
}

test('formatWorkVayaDisplayId generates sequential human-readable IDs and unique tokens', () => {
  assert.equal(formatWorkVayaDisplayId(1, 2026), 'WVY-IN-2026-000001');
  assert.equal(formatWorkVayaDisplayId(2n, 2026), 'WVY-IN-2026-000002');
  const tokens = new Set(Array.from({ length: 20 }, () => newPublicVerifyToken()));
  assert.equal(tokens.size, 20);
});

test('verification badges never falsely infer identityVerified from email, phone, photo, or completion', () => {
  const worker = {
    name: 'Ramesh Kumar',
    emailVerifiedAt: new Date(),
    phoneVerifiedAt: new Date(),
    identityVerifiedAt: null,
    isSuspended: false,
    providerEnabled: true,
    publicArea: 'Hyderabad, Telangana',
    publicSkills: ['Plumbing'],
    avatarMediaId: 'med_1',
    avatarUrl: '',
  };
  const badges = computeVerificationBadges(worker);
  assert.equal(badges.emailVerified, true);
  assert.equal(badges.mobileVerified, true);
  assert.equal(badges.profileCompleted, true);
  assert.equal(badges.accountActive, true);
  assert.equal(badges.identityVerified, false);

  const prevMediaEnabled = process.env.MEDIA_ENABLED;
  process.env.MEDIA_ENABLED = 'true';
  assert.equal(computeProfileCompleted({ ...worker, avatarMediaId: null }), false);
  assert.equal(computeProfileCompleted({ ...worker, publicSkills: [] }), false);
  process.env.MEDIA_ENABLED = prevMediaEnabled;
});

test('verifyPublicQr handles active worker, customer opt-in privacy, revoked, suspended, invalid, and HTML escaping', async () => {
  const workerRow = {
    id: 'u-worker-1',
    workVayaId: 'WVY-IN-2026-000001',
    name: 'Suresh <script>alert(1)</script>',
    email: 'private-email@example.com',
    phone: '+919999999999',
    providerEnabled: true,
    publicArea: 'Vijayawada, Andhra Pradesh',
    publicHeadline: 'Licensed Electrician',
    publicSkills: ['Wiring', 'Inverter Repair'],
    avatarMediaId: null,
    avatarUrl: '',
    emailVerifiedAt: new Date(),
    phoneVerifiedAt: null,
    identityVerifiedAt: null,
    isSuspended: false,
    publicVerifyToken: 'valid_worker_token_123456',
    publicVerifyRevokedAt: null,
    customerPublicOptIn: false,
    createdAt: new Date('2026-01-15T00:00:00.000Z'),
  };

  const customerPrivate = {
    ...workerRow,
    id: 'u-cust-1',
    workVayaId: 'WVY-IN-2026-000002',
    name: 'Private Customer Name',
    providerEnabled: false,
    publicVerifyToken: 'valid_cust_token_123456',
    customerPublicOptIn: false,
  };

  const revokedRow = {
    ...workerRow,
    publicVerifyToken: 'revoked_token_1234567890',
    publicVerifyRevokedAt: new Date(),
  };

  const suspendedRow = {
    ...workerRow,
    publicVerifyToken: 'suspended_token_12345678',
    isSuspended: true,
  };

  const byToken = new Map([
    [workerRow.publicVerifyToken, workerRow],
    [customerPrivate.publicVerifyToken, customerPrivate],
    [revokedRow.publicVerifyToken, revokedRow],
    [suspendedRow.publicVerifyToken, suspendedRow],
  ]);

  const prismaMock = {
    user: {
      findUnique: async ({ where }) => byToken.get(where.publicVerifyToken) ?? null,
    },
    booking: {
      count: async () => 7,
    },
    mediaAsset: {
      findMany: async () => [],
    },
  };

  const controller = new DigitalIdController(prismaMock, {}, new PrivateStorageService());
  const req = { ip: '127.0.0.10', socket: { remoteAddress: '127.0.0.10' } };

  // 1. Active worker JSON + privacy check
  const resWorkerJson = mockRes();
  await controller.verifyPublicQr(workerRow.publicVerifyToken, 'json', 'application/json', req, resWorkerJson);
  assert.equal(resWorkerJson.statusCode, 200);
  assert.equal(resWorkerJson.body.status, 'Active Account');
  assert.equal(resWorkerJson.body.completedJobs, 7);
  assert.equal(resWorkerJson.body.badges.identityVerified, false);
  assert.ok(!JSON.stringify(resWorkerJson.body).includes('private-email@example.com'));
  assert.ok(!JSON.stringify(resWorkerJson.body).includes('+919999999999'));

  // 2. Active worker HTML escapes XSS
  const resWorkerHtml = mockRes();
  await controller.verifyPublicQr(workerRow.publicVerifyToken, undefined, 'text/html', req, resWorkerHtml);
  assert.equal(resWorkerHtml.statusCode, 200);
  assert.ok(String(resWorkerHtml.body).includes('&lt;script&gt;alert(1)&lt;/script&gt;'));
  assert.ok(!String(resWorkerHtml.body).includes('<script>alert(1)</script>'));

  // 3. Customer without opt-in hides display name
  const resCustJson = mockRes();
  await controller.verifyPublicQr(customerPrivate.publicVerifyToken, 'json', 'application/json', req, resCustJson);
  assert.equal(resCustJson.statusCode, 200);
  assert.equal(resCustJson.body.displayName, 'WorkVaya Member');
  assert.equal(resCustJson.body.publicOptIn, false);

  // 4. Revoked token
  const resRevoked = mockRes();
  await controller.verifyPublicQr(revokedRow.publicVerifyToken, 'json', 'application/json', req, resRevoked);
  assert.equal(resRevoked.statusCode, 410);
  assert.equal(resRevoked.body.status, 'Revoked Digital ID');

  // 5. Suspended account
  const resSuspended = mockRes();
  await controller.verifyPublicQr(suspendedRow.publicVerifyToken, 'json', 'application/json', req, resSuspended);
  assert.equal(resSuspended.statusCode, 200);
  assert.equal(resSuspended.body.status, 'Suspended Account');

  // 6. Invalid / malformed token
  const resInvalid = mockRes();
  await controller.verifyPublicQr('bad!token', 'json', 'application/json', req, resInvalid);
  assert.equal(resInvalid.statusCode, 404);
  assert.equal(resInvalid.body.status, 'Invalid QR Code');

  assert.equal(escapeHtml('<b>ok</b>'), '&lt;b&gt;ok&lt;/b&gt;');
});

test('private or deleted avatar immediately blocks public download URLs, updates profiles/QR, and preserves owner access when MEDIA_ENABLED=true', async () => {
  const prevMediaEnabled = process.env.MEDIA_ENABLED;
  process.env.MEDIA_ENABLED = 'true';
  const tmpDir = await fs.mkdtemp(path.join(os.tmpdir(), 'wvy-avatar-privacy-'));
  process.env.MEDIA_STORAGE_ROOT = tmpDir;
  process.env.MEDIA_SIGNING_SECRET = '0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef';
  process.env.PUBLIC_API_BASE_URL = 'https://workvaya-api.onrender.com/api/v1';

  const storage = new PrivateStorageService();
  const asset = {
    id: 'med-avatar-1',
    ownerId: 'u-worker-1',
    purpose: 'PROFILE_AVATAR',
    visibility: 'PUBLIC_PROFILE',
    status: 'ACTIVE',
    storageKey: 'public_profile/u-worker-1/avatar.jpg',
    optimizedKey: 'public_profile/u-worker-1/avatar_opt.jpg',
    thumbnailKey: 'public_profile/u-worker-1/avatar_thumb.jpg',
    mimeType: 'image/jpeg',
  };
  await storage.putObject(asset.thumbnailKey, Buffer.from([0xff, 0xd8, 0xff, 0xd9]));

  const worker = {
    id: 'u-worker-1',
    workVayaId: 'WVY-IN-2026-000010',
    name: 'Meera Nair',
    providerEnabled: true,
    publicArea: 'Kochi, Kerala',
    publicHeadline: 'Electrician',
    publicExperience: '5 years',
    publicSkills: ['Wiring'],
    avatarMediaId: asset.id,
    emailVerifiedAt: new Date(),
    phoneVerifiedAt: null,
    identityVerifiedAt: null,
    isSuspended: false,
    publicVerifyToken: 'worker_privacy_token_123456',
    publicVerifyRevokedAt: null,
    customerPublicOptIn: false,
    createdAt: new Date('2026-01-15T00:00:00.000Z'),
  };

  const prismaMock = {
    user: {
      findUnique: async ({ where }) => {
        if (where.id === worker.id || where.publicVerifyToken === worker.publicVerifyToken) return { ...worker };
        return null;
      },
      updateMany: async ({ where, data }) => {
        if (where.id === worker.id) Object.assign(worker, data);
        return { count: 1 };
      },
    },
    mediaAsset: {
      findUnique: async ({ where }) => (where.id === asset.id ? { ...asset } : null),
      findFirst: async ({ where }) => {
        if (
          where.id === asset.id &&
          where.ownerId === asset.ownerId &&
          where.purpose === asset.purpose &&
          where.visibility === asset.visibility &&
          where.status === asset.status
        ) {
          return { ...asset };
        }
        return null;
      },
      findMany: async () => [],
      update: async ({ where, data }) => {
        if (where.id === asset.id) Object.assign(asset, data);
        return { ...asset };
      },
    },
    booking: { count: async () => 3 },
    auditLog: { create: async () => ({ id: 'audit-1' }) },
  };

  const mediaService = new MediaService(prismaMock, storage);
  const authMock = { user: async () => ({ ...worker }) };
  const digitalIdCtrl = new DigitalIdController(prismaMock, authMock, storage);
  const servicesCtrl = new ServicesController(prismaMock, authMock, storage);
  const req = { ip: '127.0.0.55', socket: { remoteAddress: '127.0.0.55' } };

  // 1. While PUBLIC_PROFILE: publicProfile & QR return avatarUrl, and previously issued URL works publicly
  const pub1 = await servicesCtrl.publicProfile('Bearer tok', worker.id);
  assert.ok(pub1.avatarUrl && pub1.avatarUrl.includes(asset.id));

  const qr1 = mockRes();
  await digitalIdCtrl.verifyPublicQr(worker.publicVerifyToken, 'json', 'application/json', req, qr1);
  assert.equal(qr1.statusCode, 200);
  assert.ok(qr1.body.avatarUrl);
  assert.equal(qr1.body.badges.profileCompleted, true);

  const parsed = new URL(pub1.avatarUrl);
  const exp = parsed.searchParams.get('exp');
  const sig = parsed.searchParams.get('sig');
  const publicDownload1 = await mediaService.readSignedBinary(asset.id, 'thumb', exp, sig);
  assert.equal(publicDownload1.mimeType, 'image/jpeg');

  // 2. Worker hides avatar (PRIVATE_EVIDENCE): eligibility recalculated, previously issued URL blocked publicly, owner access preserved
  await mediaService.updateVisibility({ userId: worker.id, accountType: 'CUSTOMER', staffProfile: null }, asset.id, false);
  assert.equal(worker.providerEnabled, false);

  await assert.rejects(
    () => mediaService.readSignedBinary(asset.id, 'thumb', exp, sig),
    (err) => err.status === 403,
  );
  const ownerDownload = await mediaService.readSignedBinary(
    asset.id,
    'thumb',
    exp,
    sig,
    { userId: worker.id, accountType: 'CUSTOMER', staffProfile: null },
  );
  assert.equal(ownerDownload.mimeType, 'image/jpeg');

  const qrHidden = mockRes();
  await digitalIdCtrl.verifyPublicQr(worker.publicVerifyToken, 'json', 'application/json', req, qrHidden);
  assert.equal(qrHidden.body.avatarUrl ?? null, null);
  assert.equal(qrHidden.body.role, 'Customer');

  // Restore visibility & worker eligibility, then delete avatar -> 404 on previously issued URL and providerEnabled=false
  await mediaService.updateVisibility({ userId: worker.id, accountType: 'CUSTOMER', staffProfile: null }, asset.id, true);
  worker.providerEnabled = true;
  await mediaService.deleteMedia({ userId: worker.id, accountType: 'CUSTOMER', staffProfile: null }, asset.id);
  assert.equal(worker.providerEnabled, false);
  assert.equal(worker.avatarMediaId, null);

  await assert.rejects(
    () => mediaService.readSignedBinary(asset.id, 'thumb', exp, sig),
    (err) => err.status === 404,
  );

  await fs.rm(tmpDir, { recursive: true, force: true });
  process.env.MEDIA_ENABLED = prevMediaEnabled;
});

test('V1 MEDIA_ENABLED=false activates worker without photos, disables media endpoints, and keeps health/QR working', async () => {
  const prevMediaEnabled = process.env.MEDIA_ENABLED;
  process.env.MEDIA_ENABLED = 'false';
  try {
    const workerRow = {
      id: 'u-v1-worker',
      workVayaId: 'WVY-IN-2026-000020',
      name: 'Karthik Rao',
      providerEnabled: false,
      publicArea: 'Guntur, Andhra Pradesh',
      publicHeadline: '',
      publicExperience: '',
      publicSkills: [],
      avatarMediaId: null,
      emailVerifiedAt: new Date(),
      phone: '+919876543210',
      phoneVerifiedAt: new Date(),
      bookingContactConsent: true,
      identityVerifiedAt: null,
      isSuspended: false,
      publicVerifyToken: 'v1_worker_qr_token_123456',
      publicVerifyRevokedAt: null,
      customerPublicOptIn: false,
      createdAt: new Date('2026-02-01T00:00:00.000Z'),
    };
    const prismaMock = {
      $queryRaw: async () => [{ '?column?': 1 }],
      user: {
        findUnique: async ({ where }) =>
          where.id === workerRow.id || where.publicVerifyToken === workerRow.publicVerifyToken ? { ...workerRow } : null,
        update: async ({ where, data }) => {
          if (where.id === workerRow.id) Object.assign(workerRow, data);
          return { ...workerRow };
        },
      },
      booking: { count: async () => 2 },
      mediaAsset: { findFirst: async () => null, findMany: async () => [] },
    };

    const healthCtrl = new HealthController(prismaMock, undefined);
    const ready = await healthCtrl.ready();
    assert.equal(ready.status, 'ready');
    assert.equal(ready.mediaEnabled, false);
    assert.equal(ready.paymentsEnabled, false);

    const servicesCtrl = new ServicesController(prismaMock, { user: async () => ({ ...workerRow }) }, new PrivateStorageService());
    const activated = await servicesCtrl.profile('Bearer tok', {
      enableProvider: true,
      area: 'Guntur, Andhra Pradesh',
      skills: ['Electrical'],
    });
    assert.equal(activated.providerEnabled, true);
    assert.equal(activated.workVayaId, 'WVY-IN-2026-000020');

    const mediaCtrl = new MediaController({}, prismaMock, undefined);
    await assert.rejects(() => mediaCtrl.list('Bearer tok'), (err) => err.status === 503);
    await assert.rejects(
      () => mediaCtrl.downloadSigned('med-1', 'thumb', '9999999999', 'a'.repeat(64), undefined, mockRes()),
      (err) => err.status === 503,
    );

    const digitalIdCtrl = new DigitalIdController(prismaMock, { user: async () => ({ ...workerRow }) }, new PrivateStorageService());
    const qrRes = mockRes();
    await digitalIdCtrl.verifyPublicQr(workerRow.publicVerifyToken, 'json', 'application/json', { ip: '127.0.0.99' }, qrRes);
    assert.equal(qrRes.statusCode, 200);
    assert.equal(qrRes.body.status, 'Active Account');
    assert.equal(qrRes.body.avatarUrl, null);
    assert.deepEqual(qrRes.body.publicWorkProofs, []);

    const regen = await digitalIdCtrl.regenerateToken('Bearer tok');
    assert.ok(regen.publicVerifyToken && regen.publicVerifyToken !== 'v1_worker_qr_token_123456');
    assert.ok(regen.verificationUrl.includes('/verify/' + regen.publicVerifyToken));
  } finally {
    process.env.MEDIA_ENABLED = prevMediaEnabled;
  }
});
