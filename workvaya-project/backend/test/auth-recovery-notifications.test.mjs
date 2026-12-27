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
const { AuthController } = require('../dist/auth/auth.controller');
const { MediaModule } = require('../dist/media/media.module');
const { hashPasswordScrypt } = require('../dist/common/auth-session.util');
const { NotificationLogsModule } = require('../dist/notification-logs/notification-logs.module');
const { NotificationPreferencesModule } = require('../dist/notification-preferences/notification-preferences.module');
const { EmailModule } = require('../dist/email/email.module');
const { SmsModule } = require('../dist/sms/sms.module');
const { OtpModule } = require('../dist/otp/otp.module');
const { NotificationsModule } = require('../dist/notifications/notifications.module');
const { PasswordResetModule } = require('../dist/password-reset/password-reset.module');
const { EMAIL_PROVIDER } = require('../dist/email/email.provider');
const { SMS_PROVIDER } = require('../dist/sms/sms.provider');
const { PUSH_PROVIDER } = require('../dist/notifications/push.provider');

function matchesWhere(rec, where) {
  if (!where) return true;
  for (const [k, v] of Object.entries(where)) {
    if (k === 'OR' && Array.isArray(v)) {
      if (!v.some((sub) => matchesWhere(rec, sub))) return false;
    } else if (v === null) {
      if (rec[k] !== null && rec[k] !== undefined) return false;
    } else if (v !== undefined) {
      if (rec[k] !== v) return false;
    }
  }
  return true;
}

function sortByDesc(items, field) {
  return [...items].sort((a, b) => new Date(b[field]).getTime() - new Date(a[field]).getTime());
}

async function createRecoveryPrismaStub() {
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
        passwordHash: fixturePasswordHash,
        accountType: 'CUSTOMER',
        partnerCapabilities: [],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        emailVerifiedAt: null,
        phoneVerifiedAt: null,
        passwordChangedAt: null,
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
        passwordHash: fixturePasswordHash,
        accountType: 'CUSTOMER',
        partnerCapabilities: [],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        emailVerifiedAt: null,
        phoneVerifiedAt: null,
        passwordChangedAt: null,
      },
    ],
    [
      'partner_a',
      {
        id: 'partner_a',
        workVayaId: 'WVY-IN-2026-0003',
        name: 'Priya Verma Services',
        email: 'priya.verma@workvaya.in',
        phone: '+919123456789',
        passwordHash: fixturePasswordHash,
        accountType: 'PARTNER',
        partnerCapabilities: ['Service Provider'],
        staffProfile: null,
        isSuspended: false,
        avatarMediaId: null,
        emailVerifiedAt: null,
        phoneVerifiedAt: null,
        passwordChangedAt: null,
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
        passwordHash: fixturePasswordHash,
        accountType: 'PLATFORM_STAFF',
        partnerCapabilities: [],
        staffProfile: 'Super Admin',
        isSuspended: false,
        avatarMediaId: null,
        emailVerifiedAt: null,
        phoneVerifiedAt: null,
        passwordChangedAt: null,
      },
    ],
  ]);

  const sessions = new Map();
  const otpChallenges = [];
  const resetTokens = [];
  const inAppNotifications = [];
  const preferences = new Map();
  const notificationLogs = [];
  const auditLogs = [];

  return {
    $connect: async () => undefined,
    $disconnect: async () => undefined,
    user: {
      findFirst: async ({ where }) => Array.from(users.values()).find((u) => matchesWhere(u, where)) || null,
      findUnique: async ({ where }) => users.get(where.id) || null,
      update: async ({ where, data }) => {
        const u = users.get(where.id);
        Object.assign(u, data);
        return u;
      },
    },
    userSession: {
      create: async ({ data }) => {
        const rec = { id: crypto.randomUUID(), revokedAt: null, createdAt: new Date(), ...data };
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
      updateMany: async ({ where, data }) => {
        let count = 0;
        for (const rec of sessions.values()) {
          if (matchesWhere(rec, where)) {
            Object.assign(rec, data);
            count++;
          }
        }
        return { count };
      },
    },
    otpChallenge: {
      create: async ({ data }) => {
        const rec = {
          id: crypto.randomUUID(),
          consumedAt: null,
          invalidatedAt: null,
          createdAt: new Date(),
          ...data,
        };
        otpChallenges.push(rec);
        return rec;
      },
      findFirst: async ({ where, orderBy }) => {
        let matches = otpChallenges.filter((c) => matchesWhere(c, where));
        if (orderBy?.createdAt === 'desc') matches = sortByDesc(matches, 'createdAt');
        return matches[0] || null;
      },
      update: async ({ where, data }) => {
        const rec = otpChallenges.find((c) => c.id === where.id);
        Object.assign(rec, data);
        return rec;
      },
      updateMany: async ({ where, data }) => {
        let count = 0;
        for (const rec of otpChallenges) {
          if (matchesWhere(rec, where)) {
            Object.assign(rec, data);
            count++;
          }
        }
        return { count };
      },
    },
    passwordResetToken: {
      create: async ({ data }) => {
        const rec = {
          id: crypto.randomUUID(),
          usedAt: null,
          invalidatedAt: null,
          createdAt: new Date(),
          ...data,
        };
        resetTokens.push(rec);
        return rec;
      },
      findUnique: async ({ where }) => resetTokens.find((t) => t.tokenHash === where.tokenHash) || null,
      update: async ({ where, data }) => {
        const rec = resetTokens.find((t) => t.id === where.id);
        Object.assign(rec, data);
        return rec;
      },
      updateMany: async ({ where, data }) => {
        let count = 0;
        for (const rec of resetTokens) {
          if (matchesWhere(rec, where)) {
            Object.assign(rec, data);
            count++;
          }
        }
        return { count };
      },
    },
    inAppNotification: {
      create: async ({ data }) => {
        const rec = {
          id: crypto.randomUUID(),
          isRead: false,
          readAt: null,
          createdAt: new Date(),
          ...data,
        };
        inAppNotifications.push(rec);
        return rec;
      },
      findUnique: async ({ where }) => inAppNotifications.find((n) => n.id === where.id) || null,
      findMany: async ({ where, take }) =>
        sortByDesc(inAppNotifications.filter((n) => matchesWhere(n, where)), 'createdAt').slice(0, take ?? 50),
      update: async ({ where, data }) => {
        const rec = inAppNotifications.find((n) => n.id === where.id);
        Object.assign(rec, data);
        return rec;
      },
      updateMany: async ({ where, data }) => {
        let count = 0;
        for (const rec of inAppNotifications) {
          if (matchesWhere(rec, where)) {
            Object.assign(rec, data);
            count++;
          }
        }
        return { count };
      },
    },
    notificationPreference: {
      findUnique: async ({ where }) => preferences.get(where.userId) || null,
      create: async ({ data }) => {
        const rec = { id: crypto.randomUUID(), updatedAt: new Date(), ...data };
        preferences.set(rec.userId, rec);
        return rec;
      },
      update: async ({ where, data }) => {
        const rec = preferences.get(where.userId);
        Object.assign(rec, data, { updatedAt: new Date() });
        return rec;
      },
    },
    notificationLog: {
      create: async ({ data }) => {
        const now = new Date();
        const rec = { id: crypto.randomUUID(), createdAt: now, updatedAt: now, ...data };
        notificationLogs.push(rec);
        return rec;
      },
      findUnique: async ({ where }) => notificationLogs.find((l) => l.id === where.id) || null,
      findMany: async ({ where, take }) =>
        sortByDesc(notificationLogs.filter((l) => matchesWhere(l, where)), 'createdAt').slice(0, take ?? 50),
      update: async ({ where, data }) => {
        const rec = notificationLogs.find((l) => l.id === where.id);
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
    _debug: { users, sessions, otpChallenges, resetTokens, inAppNotifications, preferences, notificationLogs, auditLogs },
  };
}

function extractOtp(text) {
  const match = String(text).match(/\b(\d{6})\b/);
  return match ? match[1] : null;
}

function extractResetToken(text) {
  const match = String(text).match(/token=([a-f0-9]{64})/);
  return match ? match[1] : null;
}

async function login(baseUrl, identifier, channel = 'EMAIL', password = 'TestFixturePass#2026') {
  const body = { identifier, channel };
  if (password !== undefined) body.password = password;
  return fetch(`${baseUrl}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
}

test('Account recovery, OTP, password reset, session revocation, preferences & 8-event notification matrix', async () => {
  const tmpStorage = await fs.mkdtemp(path.join(os.tmpdir(), 'wvy-recovery-e2e-'));
  process.env.MEDIA_ENABLED = 'true';
  process.env.MEDIA_STORAGE_ROOT = tmpStorage;
  process.env.OTP_HASH_SECRET = crypto.randomBytes(32).toString('hex');
  process.env.OTP_RESEND_COOLDOWN_SEC = '0';
  process.env.PASSWORD_RESET_BASE_URL = 'https://app.workvaya.in/reset-password';

  const sentEmails = [];
  const sentSms = [];
  const sentPushes = [];

  const emailSpy = {
    name: 'TEST_BREVO_SPY',
    send: async (msg) => {
      sentEmails.push(msg);
      return { provider: 'TEST_BREVO_SPY', status: 'SENT', providerMessageId: `em_${sentEmails.length}` };
    },
  };
  const smsSpy = {
    name: 'TEST_MSG91_SPY',
    send: async (msg) => {
      sentSms.push(msg);
      return { provider: 'TEST_MSG91_SPY', status: 'SENT', providerMessageId: `sms_${sentSms.length}` };
    },
  };
  const pushSpy = {
    name: 'TEST_FCM_SPY',
    send: async (msg) => {
      sentPushes.push(msg);
      return { provider: 'TEST_FCM_SPY', status: 'SKIPPED_UNCONFIGURED', error: 'FCM test stub' };
    },
  };

  const prismaStub = await createRecoveryPrismaStub();
  const moduleRef = await Test.createTestingModule({
    imports: [
      MediaModule,
      NotificationLogsModule,
      NotificationPreferencesModule,
      EmailModule,
      SmsModule,
      OtpModule,
      NotificationsModule,
      PasswordResetModule,
    ],
    controllers: [AuthController],
    providers: [PrismaService],
  })
    .overrideProvider(PrismaService)
    .useValue(prismaStub)
    .overrideProvider(EMAIL_PROVIDER)
    .useValue(emailSpy)
    .overrideProvider(SMS_PROVIDER)
    .useValue(smsSpy)
    .overrideProvider(PUSH_PROVIDER)
    .useValue(pushSpy)
    .compile();

  const app = moduleRef.createNestApplication();
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(new ValidationPipe({ whitelist: true, forbidNonWhitelisted: true, transform: true }));
  await app.listen(0, '127.0.0.1');

  try {
    const baseUrl = `http://127.0.0.1:${app.getHttpServer().address().port}/api/v1`;

    // Login sessions on 2 devices for Customer A + Customer B + Admin
    const dev1 = await (await login(baseUrl, 'rahul.sharma@workvaya.in')).json();
    const dev2 = await (await login(baseUrl, 'rahul.sharma@workvaya.in')).json();
    const custB = await (await login(baseUrl, 'ananya.cust@workvaya.in')).json();
    const admin = await (await login(baseUrl, 'admin@workvaya.in')).json();

    // 1. User tries to disable mandatory security alerts + toggles emailOrders off
    const prefUpdateRes = await fetch(`${baseUrl}/notification-preferences`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${dev1.accessToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({
        emailOrders: false,
        emailAnnouncements: true,
        securityAlertsEmail: false,
        securityAlertsSms: false,
        securityAlertsInApp: false,
      }),
    });
    assert.equal(prefUpdateRes.status, 200);
    const updatedPrefs = await prefUpdateRes.json();
    assert.equal(updatedPrefs.emailOrders, false);
    assert.equal(updatedPrefs.emailAnnouncements, true);
    assert.equal(updatedPrefs.securityAlertsEmail, true);
    assert.equal(updatedPrefs.securityAlertsSms, true);
    assert.equal(updatedPrefs.securityAlertsInApp, true);

    // 2. Anti-enumeration on forgot password (identical response for real vs unknown email)
    const forgotUnknown = await (
      await fetch(`${baseUrl}/auth/password/forgot`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ identifier: 'nobody@workvaya.in', channel: 'EMAIL', mode: 'LINK' }),
      })
    ).json();
    const forgotReal1 = await (
      await fetch(`${baseUrl}/auth/password/forgot`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ identifier: 'rahul.sharma@workvaya.in', channel: 'EMAIL', mode: 'LINK' }),
      })
    ).json();
    assert.deepEqual(forgotUnknown, forgotReal1);
    const oldToken = extractResetToken(sentEmails[sentEmails.length - 1].text);
    assert.ok(oldToken);

    // 3. Second forgot-password request MUST immediately invalidate the first reset link
    await fetch(`${baseUrl}/auth/password/forgot`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: 'rahul.sharma@workvaya.in', channel: 'EMAIL', mode: 'LINK' }),
    });
    const newToken = extractResetToken(sentEmails[sentEmails.length - 1].text);
    assert.ok(newToken && newToken !== oldToken);

    const oldTokenRes = await fetch(`${baseUrl}/auth/password/reset`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: oldToken, newPassword: 'NewPassword123' }),
    });
    assert.equal(oldTokenRes.status, 400);

    // 4. Reset via valid email link → scrypt hash, old sessions revoked, security alerts sent despite emailOrders=false
    const resetRes = await fetch(`${baseUrl}/auth/password/reset`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: newToken, newPassword: 'NewPassword123' }),
    });
    assert.equal(resetRes.status, 201);
    const resetJson = await resetRes.json();
    assert.equal(resetJson.reset, true);
    assert.equal(resetJson.sessionsRevoked, 2);

    const storedUser = prismaStub._debug.users.get('cust_a');
    assert.ok(storedUser.passwordHash.startsWith('scrypt$'));
    assert.equal(storedUser.passwordHash.includes('NewPassword123'), false);

    // Reusing consumed reset token fails
    const reuseRes = await fetch(`${baseUrl}/auth/password/reset`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: newToken, newPassword: 'AnotherPassword1' }),
    });
    assert.equal(reuseRes.status, 400);

    // BOTH previous device sessions immediately return 401!
    assert.equal((await fetch(`${baseUrl}/auth/me`, { headers: { Authorization: `Bearer ${dev1.accessToken}` } })).status, 401);
    assert.equal((await fetch(`${baseUrl}/auth/me`, { headers: { Authorization: `Bearer ${dev2.accessToken}` } })).status, 401);

    // Mandatory security alert bypassed emailOrders=false
    assert.ok(sentEmails.some((e) => e.eventType === 'PASSWORD_CHANGED_SECURITY_ALERT'));
    assert.ok(sentSms.some((s) => s.eventType === 'PASSWORD_CHANGED_SECURITY_ALERT'));

    // Email login now enforces the new scrypt password hash
    assert.equal((await login(baseUrl, 'rahul.sharma@workvaya.in', 'EMAIL', 'WrongPass99')).status, 401);
    const freshLoginRes = await login(baseUrl, 'rahul.sharma@workvaya.in', 'EMAIL', 'NewPassword123');
    assert.equal(freshLoginRes.status, 201);
    const freshSession = await freshLoginRes.json();

    // 5. Phone SMS OTP recovery + invalid attempt lockout + old OTP invalidation + verify-otp exchange
    await fetch(`${baseUrl}/auth/password/forgot`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: '+919876543210', channel: 'SMS' }),
    });
    const firstOtp = extractOtp(sentSms[sentSms.length - 1].body);
    assert.ok(firstOtp);

    // Request a newer SMS OTP → previous OTP invalidated
    await fetch(`${baseUrl}/auth/password/forgot`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: '9876543210', channel: 'SMS' }),
    });
    const secondOtp = extractOtp(sentSms[sentSms.length - 1].body);
    assert.ok(secondOtp);
    assert.equal(
      (
        await fetch(`${baseUrl}/auth/password/verify-otp`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ identifier: '9876543210', channel: 'SMS', otp: firstOtp === secondOtp ? '000000' : firstOtp }),
        })
      ).status,
      400,
    );

    // 5 wrong attempts lock the active OTP challenge even if correct code is tried afterward
    for (let i = 0; i < 5; i++) {
      const wrongCode = secondOtp === '999999' ? '888888' : '999999';
      await fetch(`${baseUrl}/auth/password/verify-otp`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ identifier: '9876543210', channel: 'SMS', otp: wrongCode }),
      });
    }
    const lockedAttempt = await fetch(`${baseUrl}/auth/password/verify-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: '9876543210', channel: 'SMS', otp: secondOtp }),
    });
    assert.equal(lockedAttempt.status, 400);

    // Fresh SMS OTP succeeds and resets password again
    await fetch(`${baseUrl}/auth/password/forgot`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: '9876543210', channel: 'SMS' }),
    });
    const thirdOtp = extractOtp(sentSms[sentSms.length - 1].body);
    const verifyRes = await fetch(`${baseUrl}/auth/password/verify-otp`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ identifier: '9876543210', channel: 'SMS', otp: thirdOtp }),
    });
    assert.equal(verifyRes.status, 201);
    const { resetToken } = await verifyRes.json();
    assert.ok(resetToken);

    const smsResetRes = await fetch(`${baseUrl}/auth/password/reset`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ token: resetToken, newPassword: 'PhoneReset2026' }),
    });
    assert.equal(smsResetRes.status, 201);
    assert.equal((await fetch(`${baseUrl}/auth/me`, { headers: { Authorization: `Bearer ${freshSession.accessToken}` } })).status, 401);

    // Re-login with phone-reset password & re-enable emailOrders for matrix test
    const activeCustA = await (await login(baseUrl, 'rahul.sharma@workvaya.in', 'EMAIL', 'PhoneReset2026')).json();
    await fetch(`${baseUrl}/notification-preferences`, {
      method: 'PATCH',
      headers: { Authorization: `Bearer ${activeCustA.accessToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ emailOrders: true }),
    });

    // 6. Email & phone verification OTPs set emailVerifiedAt / phoneVerifiedAt
    await fetch(`${baseUrl}/auth/otp/send`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${activeCustA.accessToken}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ recipient: 'rahul.sharma@workvaya.in', channel: 'EMAIL', purpose: 'EMAIL_VERIFY' }),
    });
    const emailVerifyOtp = extractOtp(sentEmails[sentEmails.length - 1].text);
    const evRes = await fetch(`${baseUrl}/auth/otp/verify`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ recipient: 'rahul.sharma@workvaya.in', channel: 'EMAIL', purpose: 'EMAIL_VERIFY', code: emailVerifyOtp }),
    });
    assert.equal(evRes.status, 201);
    assert.ok(prismaStub._debug.users.get('cust_a').emailVerifiedAt);

    // 7. All 8 order events across Customer & Service Partner matrix
    const expectedEvents = [
      { type: 'NEW_BOOKING', cust: ['IN_APP', 'EMAIL'], partner: ['IN_APP', 'EMAIL', 'SMS', 'PUSH'] },
      { type: 'ORDER_ACCEPTED', cust: ['IN_APP', 'EMAIL', 'SMS', 'PUSH'], partner: ['IN_APP'] },
      { type: 'ORDER_REJECTED', cust: ['IN_APP', 'EMAIL', 'SMS', 'PUSH'], partner: ['IN_APP'] },
      { type: 'SERVICE_STARTED', cust: ['IN_APP', 'SMS', 'PUSH'], partner: ['IN_APP'] },
      { type: 'SERVICE_COMPLETED', cust: ['IN_APP', 'EMAIL', 'PUSH'], partner: ['IN_APP', 'EMAIL'] },
      { type: 'PAYMENT_SUCCESS', cust: ['IN_APP', 'EMAIL', 'SMS'], partner: ['IN_APP', 'EMAIL', 'PUSH'] },
      { type: 'ORDER_CANCELLED', cust: ['IN_APP', 'EMAIL', 'SMS', 'PUSH'], partner: ['IN_APP', 'EMAIL', 'SMS', 'PUSH'] },
      { type: 'REFUND_ISSUED', cust: ['IN_APP', 'EMAIL', 'SMS'], partner: ['IN_APP', 'EMAIL'] },
    ];

    // Non-staff gets 403 on dispatch-order-event & global notification logs
    assert.equal(
      (
        await fetch(`${baseUrl}/notifications/dispatch-order-event`, {
          method: 'POST',
          headers: { Authorization: `Bearer ${activeCustA.accessToken}`, 'Content-Type': 'application/json' },
          body: JSON.stringify({ orderRef: 'TXN-1', eventType: 'NEW_BOOKING', customerId: 'cust_a', partnerId: 'partner_a' }),
        })
      ).status,
      403,
    );
    assert.equal((await fetch(`${baseUrl}/notification-logs`, { headers: { Authorization: `Bearer ${activeCustA.accessToken}` } })).status, 403);

    for (const ev of expectedEvents) {
      const res = await fetch(`${baseUrl}/notifications/dispatch-order-event`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${admin.accessToken}`, 'Content-Type': 'application/json' },
        body: JSON.stringify({
          orderRef: `WVY-ORD-${ev.type}`,
          eventType: ev.type,
          customerId: 'cust_a',
          partnerId: 'partner_a',
        }),
      });
      assert.equal(res.status, 201);
      const body = await res.json();
      assert.deepEqual(body.results[0].dispatched, ev.cust);
      assert.deepEqual(body.results[1].dispatched, ev.partner);
    }

    // 8. In-app notification isolation & mark-read
    const custANotifs = await (await fetch(`${baseUrl}/notifications`, { headers: { Authorization: `Bearer ${activeCustA.accessToken}` } })).json();
    assert.ok(custANotifs.notifications.length >= 8);
    const firstNotifId = custANotifs.notifications[0].id;
    assert.equal(
      (
        await fetch(`${baseUrl}/notifications/${firstNotifId}/read`, {
          method: 'PATCH',
          headers: { Authorization: `Bearer ${custB.accessToken}` },
        })
      ).status,
      403,
    );
    assert.equal(
      (
        await fetch(`${baseUrl}/notifications/${firstNotifId}/read`, {
          method: 'PATCH',
          headers: { Authorization: `Bearer ${activeCustA.accessToken}` },
        })
      ).status,
      200,
    );
    const readAllRes = await (
      await fetch(`${baseUrl}/notifications/read-all`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${activeCustA.accessToken}` },
      })
    ).json();
    assert.ok(readAllRes.updatedCount >= 7);

    // 9. Masked delivery logs + zero plaintext secrets in logs + staff retry workflow
    const myLogs = await (await fetch(`${baseUrl}/notification-logs/me`, { headers: { Authorization: `Bearer ${activeCustA.accessToken}` } })).json();
    assert.ok(myLogs.logs.length > 0);
    const emailLog = myLogs.logs.find((l) => l.channel === 'EMAIL');
    assert.ok(emailLog.recipientMasked.includes('***@workvaya.in'));
    assert.equal(emailLog.recipientMasked.includes('rahul.sharma'), false);
    // Ensure raw OTP/token never appears anywhere in logs
    const serializedLogs = JSON.stringify(myLogs.logs);
    assert.equal(serializedLogs.includes(newToken), false);
    assert.equal(serializedLogs.includes(thirdOtp), false);
    assert.equal(serializedLogs.includes('PhoneReset2026'), false);

    // Staff retries an unconfigured push log → attempt increments to 2
    const allLogs = await (await fetch(`${baseUrl}/notification-logs`, { headers: { Authorization: `Bearer ${admin.accessToken}` } })).json();
    const skippedPush = allLogs.logs.find((l) => l.status === 'SKIPPED_UNCONFIGURED');
    assert.ok(skippedPush);
    const retryRes = await (
      await fetch(`${baseUrl}/notification-logs/${skippedPush.id}/retry`, {
        method: 'POST',
        headers: { Authorization: `Bearer ${admin.accessToken}` },
      })
    ).json();
    assert.equal(retryRes.attempts, 2);
    assert.equal(retryRes.status, 'QUEUED');

    // Delivered IN_APP log cannot be retried
    const deliveredLog = allLogs.logs.find((l) => l.status === 'DELIVERED');
    assert.equal(
      (
        await fetch(`${baseUrl}/notification-logs/${deliveredLog.id}/retry`, {
          method: 'POST',
          headers: { Authorization: `Bearer ${admin.accessToken}` },
        })
      ).status,
      400,
    );
  } finally {
    await app.close();
    await fs.rm(tmpStorage, { recursive: true, force: true });
  }
});
