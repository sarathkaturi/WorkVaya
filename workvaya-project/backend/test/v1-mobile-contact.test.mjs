import test from 'node:test';
import assert from 'node:assert/strict';
import { ContactController } from '../dist/contact/contact.controller.js';
import { DigitalIdController } from '../dist/digital-id/digital-id.controller.js';
import { MediaService } from '../dist/media/media.service.js';
import { PrivateStorageService } from '../dist/media/storage.service.js';

function mockRes() {
  return {
    statusCode: 200,
    headers: {},
    body: null,
    setHeader(k, v) { this.headers[k.toLowerCase()] = v; },
    status(code) { this.statusCode = code; return this; },
    json(payload) { this.body = payload; return this; },
    send(payload) { this.body = payload; return this; },
  };
}

test('ContactController enforces booking status, consent, ownership, and withdrawal', async () => {
  const users = new Map([
    ['cust-1', { id: 'cust-1', name: 'Asha', phone: '+919876543210', phoneVerifiedAt: new Date(), bookingContactConsent: true, publicQrContactConsent: false, isSuspended: false }],
    ['work-1', { id: 'work-1', name: 'Ravi', phone: '+919876543211', phoneVerifiedAt: new Date(), bookingContactConsent: true, publicQrContactConsent: false, isSuspended: false }],
    ['other-1', { id: 'other-1', name: 'Other', phone: '+919876543212', phoneVerifiedAt: new Date(), bookingContactConsent: true, publicQrContactConsent: false, isSuspended: false }],
  ]);
  let bookingStatus = 'SCHEDULED';

  const prisma = {
    user: {
      findUnique: async ({ where }) => {
        for (const u of users.values()) {
          if (where.phone && u.phone === where.phone) return u;
          if (where.id && u.id === where.id) return u;
        }
        return null;
      },
      update: async ({ where, data }) => {
        const u = users.get(where.id);
        Object.assign(u, data);
        return u;
      },
    },
    booking: {
      findUnique: async ({ where }) => {
        if (where.id !== 'b-1') return null;
        return {
          id: 'b-1',
          userId: 'cust-1',
          providerId: 'work-1',
          status: bookingStatus,
          address: '12 MG Road, Chirala',
          user: users.get('cust-1'),
          provider: users.get('work-1'),
        };
      },
    },
  };

  let currentActorId = 'cust-1';
  const auth = { user: async () => users.get(currentActorId) };
  const ctrl = new ContactController(prisma, auth);

  // PATCH /me/contact updates consent independently
  const updated = await ctrl.updateMyContact('Bearer t', { bookingContactConsent: false, publicQrContactConsent: true });
  assert.equal(updated.bookingContactConsent, false);
  assert.equal(updated.publicQrContactConsent, true);
  await ctrl.updateMyContact('Bearer t', { bookingContactConsent: true });

  // SCHEDULED -> denied
  await assert.rejects(() => ctrl.getBookingContact('Bearer t', 'b-1'), /accepted or in progress/i);

  // ACCEPTED -> customer gets worker phone without address; worker gets customer phone + address
  bookingStatus = 'ACCEPTED';
  currentActorId = 'cust-1';
  const custView = await ctrl.getBookingContact('Bearer t', 'b-1');
  assert.equal(custView.phone, '+919876543211');
  assert.equal(custView.callUri, 'tel:+919876543211');
  assert.equal(custView.whatsappUri, undefined);
  assert.equal(custView.address, '');

  currentActorId = 'work-1';
  const workView = await ctrl.getBookingContact('Bearer t', 'b-1');
  assert.equal(workView.phone, '+919876543210');
  assert.equal(workView.address, '12 MG Road, Chirala');

  // Unauthorized third party -> denied
  currentActorId = 'other-1';
  await assert.rejects(() => ctrl.getBookingContact('Bearer t', 'b-1'), /not authorized/i);

  // Consent withdrawal -> immediately denied
  users.get('cust-1').bookingContactConsent = false;
  currentActorId = 'work-1';
  await assert.rejects(() => ctrl.getBookingContact('Bearer t', 'b-1'), /booking contact sharing/i);
  users.get('cust-1').bookingContactConsent = true;

  // COMPLETED and CANCELLED -> denied
  for (const closed of ['COMPLETED', 'CANCELLED']) {
    bookingStatus = closed;
    await assert.rejects(() => ctrl.getBookingContact('Bearer t', 'b-1'), /accepted or in progress/i);
  }
});

test('DigitalIdController public QR shows worker phone only with consent and never exposes customer phone or Identity Verified badges', async () => {
  const worker = {
    id: 'w-1',
    workVayaId: 'WVY-IN-2026-000010',
    name: 'Kiran Rao',
    phone: '+919876500001',
    phoneVerifiedAt: new Date(),
    emailVerifiedAt: new Date(),
    identityVerifiedAt: null,
    providerEnabled: true,
    isSuspended: false,
    publicArea: 'Guntur, AP',
    publicHeadline: 'Plumber',
    publicExperience: '5 years',
    publicSkills: ['Plumbing'],
    publicVerifyToken: 'worker_qr_token_123456',
    publicVerifyRevokedAt: null,
    customerPublicOptIn: true,
    publicQrContactConsent: false,
    avatarMediaId: null,
    createdAt: new Date('2026-01-01T00:00:00Z'),
  };
  const customer = {
    ...worker,
    id: 'c-1',
    workVayaId: 'WVY-IN-2026-000011',
    name: 'Meena',
    phone: '+919876500002',
    providerEnabled: false,
    publicVerifyToken: 'customer_qr_token_123456',
    customerPublicOptIn: true,
    publicQrContactConsent: true,
  };

  const prisma = {
    user: {
      findUnique: async ({ where }) => [worker, customer].find((u) => u.publicVerifyToken === where.publicVerifyToken) || null,
    },
    booking: { count: async () => 4 },
    mediaAsset: { findFirst: async () => null },
  };
  const ctrl = new DigitalIdController(prisma, {}, new PrivateStorageService());
  const req = { ip: '127.0.0.1' };

  // Consent OFF -> phone hidden, no Identity Verified/Not Verified badge
  const resOff = mockRes();
  await ctrl.verifyPublicQr(worker.publicVerifyToken, 'html', 'text/html', req, resOff);
  assert.equal(resOff.statusCode, 200);
  assert.ok(!resOff.body.includes('+919876500001'));
  assert.ok(!resOff.body.includes('Identity Verified'));
  assert.ok(!resOff.body.includes('Identity Not Verified'));

  // Consent ON -> phone + tel: shown, no WhatsApp
  worker.publicQrContactConsent = true;
  const resOn = mockRes();
  await ctrl.verifyPublicQr(worker.publicVerifyToken, 'html', 'text/html', req, resOn);
  assert.equal(resOn.statusCode, 200);
  assert.ok(resOn.body.includes('tel:+919876500001'));
  assert.ok(!resOn.body.includes('wa.me'));
  assert.ok(!resOn.body.includes('WhatsApp'));

  // Customer QR -> never exposes customer phone even with opt-in
  const resCust = mockRes();
  await ctrl.verifyPublicQr(customer.publicVerifyToken, 'html', 'text/html', req, resCust);
  assert.equal(resCust.statusCode, 200);
  assert.ok(!resCust.body.includes('+919876500002'));

  // Unverified worker phone -> hidden on public QR even with publicQrContactConsent=true
  worker.phoneVerifiedAt = null;
  const resUnverified = mockRes();
  await ctrl.verifyPublicQr(worker.publicVerifyToken, 'html', 'text/html', req, resUnverified);
  assert.equal(resUnverified.statusCode, 200);
  assert.ok(!resUnverified.body.includes('+919876500001'));
  assert.ok(!resUnverified.body.includes('tel:+919876500001'));
});

test('Manual mobile save validates 10-digit Indian number, never marks verified, and allows consented booking calls', async () => {
  const users = new Map([
    ['c-1', { id: 'c-1', name: 'Asha', phone: null, phoneVerifiedAt: new Date(), bookingContactConsent: true, publicQrContactConsent: false, isSuspended: false }],
    ['w-1', { id: 'w-1', name: 'Ravi', phone: '+919876543211', phoneVerifiedAt: null, bookingContactConsent: true, publicQrContactConsent: false, isSuspended: false }],
  ]);
  const prisma = {
    user: {
      findUnique: async ({ where }) => [...users.values()].find((u) => (where.phone ? u.phone === where.phone : u.id === where.id)) || null,
      update: async ({ where, data }) => {
        const u = users.get(where.id);
        Object.assign(u, data);
        return u;
      },
    },
    booking: {
      findUnique: async () => ({
        id: 'b-acc',
        userId: 'c-1',
        providerId: 'w-1',
        status: 'ACCEPTED',
        address: 'Chirala',
        user: users.get('c-1'),
        provider: users.get('w-1'),
      }),
    },
  };
  const ctrl = new ContactController(prisma, { user: async () => users.get('c-1') });

  await assert.rejects(() => ctrl.updateMyContact('Bearer t', { phone: '12345' }), /valid 10-digit Indian mobile/i);

  const saved = await ctrl.updateMyContact('Bearer t', { phone: '9876543219' });
  assert.equal(saved.phone, '+919876543219');
  assert.equal(saved.mobileVerified, false);

  const callInfo = await ctrl.getBookingContact('Bearer t', 'b-acc');
  assert.equal(callInfo.callUri, 'tel:+919876543211');
});

test('MediaService listAuthorized isolates PROFILE_AVATAR strictly by authenticated user avatarMediaId and ownerId', async () => {
  const users = new Map([
    ['u-a', { id: 'u-a', avatarMediaId: 'med-a' }],
    ['u-b', { id: 'u-b', avatarMediaId: 'med-b' }],
    ['u-c', { id: 'u-c', avatarMediaId: null }],
  ]);
  const assets = [
    { id: 'med-a', ownerId: 'u-a', purpose: 'PROFILE_AVATAR', status: 'ACTIVE', visibility: 'PUBLIC_PROFILE', createdAt: new Date('2026-12-27T10:00:00Z') },
    { id: 'med-b', ownerId: 'u-b', purpose: 'PROFILE_AVATAR', status: 'ACTIVE', visibility: 'PUBLIC_PROFILE', createdAt: new Date('2026-12-27T11:00:00Z') },
  ];
  const prisma = {
    user: {
      findUnique: async ({ where }) => users.get(where.id) || null,
    },
    mediaAsset: {
      findMany: async ({ where }) =>
        assets.filter(
          (a) =>
            (!where.id || a.id === where.id) &&
            (!where.ownerId || a.ownerId === where.ownerId) &&
            (!where.purpose || a.purpose === where.purpose) &&
            (!where.status || a.status === where.status) &&
            (!where.visibility || a.visibility === where.visibility),
        ),
    },
  };
  const svc = new MediaService(prisma, new PrivateStorageService());

  const listA = await svc.listAuthorized({ userId: 'u-a', accountType: 'PARTNER' }, undefined, 'PROFILE_AVATAR');
  const listB = await svc.listAuthorized({ userId: 'u-b', accountType: 'CUSTOMER' }, undefined, 'PROFILE_AVATAR');
  const listC = await svc.listAuthorized({ userId: 'u-c', accountType: 'CUSTOMER' }, undefined, 'PROFILE_AVATAR');

  assert.deepEqual(listA.map((x) => x.id), ['med-a']);
  assert.deepEqual(listB.map((x) => x.id), ['med-b']);
  assert.deepEqual(listC, []);

  // Updating Account A's avatar never affects Account B or Account C
  assets.push({ id: 'med-a2', ownerId: 'u-a', purpose: 'PROFILE_AVATAR', status: 'ACTIVE', visibility: 'PUBLIC_PROFILE', createdAt: new Date('2026-12-27T12:00:00Z') });
  users.get('u-a').avatarMediaId = 'med-a2';
  const listA2 = await svc.listAuthorized({ userId: 'u-a', accountType: 'PARTNER' }, undefined, 'PROFILE_AVATAR');
  const listB2 = await svc.listAuthorized({ userId: 'u-b', accountType: 'CUSTOMER' }, undefined, 'PROFILE_AVATAR');
  const listC2 = await svc.listAuthorized({ userId: 'u-c', accountType: 'CUSTOMER' }, undefined, 'PROFILE_AVATAR');
  assert.deepEqual(listA2.map((x) => x.id), ['med-a2']);
  assert.deepEqual(listB2.map((x) => x.id), ['med-b']);
  assert.deepEqual(listC2, []);
});
