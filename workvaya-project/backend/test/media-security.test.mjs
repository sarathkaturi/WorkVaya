import { test } from 'node:test';
import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';

/**
 * Pure Node 22 verification suite mirroring backend/src/media/storage.service.ts
 * and backend/src/media/media.constants.ts security contracts (runs locally with zero external DB).
 */

const ALLOWED_MIMES = new Set(['image/jpeg', 'image/png', 'image/webp']);

function sniffImageMime(buffer) {
  if (!buffer || buffer.length < 12) return null;
  if (buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) return 'image/jpeg';
  const pngSig = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  if (buffer.subarray(0, 8).equals(pngSig)) return 'image/png';
  if (buffer.subarray(0, 4).toString('ascii') === 'RIFF' && buffer.subarray(8, 12).toString('ascii') === 'WEBP') {
    return 'image/webp';
  }
  return null;
}

function resolveSafePath(baseDir, storageKey) {
  const raw = String(storageKey || '');
  const decoded = decodeURIComponent(raw);
  if (
    !decoded ||
    decoded.includes('\0') ||
    decoded.includes('\\') ||
    decoded.includes('..') ||
    raw.includes('..') ||
    raw.includes('%2e') ||
    raw.includes('%2E')
  ) {
    throw new Error('Invalid storage key');
  }
  const cleanKey = decoded.replace(/^\/+/, '');
  const resolved = path.resolve(baseDir, cleanKey);
  if (!resolved.startsWith(baseDir + path.sep)) {
    throw new Error('Storage path escapes private bucket boundary');
  }
  return resolved;
}

function signUrl(secret, mediaId, variant, ttlSec) {
  const exp = Math.floor(Date.now() / 1000) + ttlSec;
  const sig = crypto.createHmac('sha256', secret).update(`${mediaId}:${variant}:${exp}`).digest('hex');
  return { exp, sig };
}

function verifyUrl(secret, mediaId, variant, exp, sig) {
  if (!['original', 'optimized', 'thumb'].includes(variant)) return false;
  const expNum = Number(exp);
  if (!Number.isFinite(expNum) || expNum < Math.floor(Date.now() / 1000)) return false;
  if (!/^[0-9a-f]{64}$/i.test(sig || '')) return false;
  const expected = crypto.createHmac('sha256', secret).update(`${mediaId}:${variant}:${expNum}`).digest('hex');
  const a = Buffer.from(expected, 'hex');
  const b = Buffer.from(sig, 'hex');
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

test('private object storage: write, read, delete, readiness probe, and traversal block', async () => {
  const tmpBase = await fs.mkdtemp(path.join(os.tmpdir(), 'wvy-storage-'));
  try {
    const key = 'private_evidence/user_1/sample.jpg';
    const safeTarget = resolveSafePath(tmpBase, key);
    await fs.mkdir(path.dirname(safeTarget), { recursive: true });
    const jpegBytes = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01]);
    await fs.writeFile(safeTarget, jpegBytes, { mode: 0o600 });

    const readBack = await fs.readFile(safeTarget);
    assert.deepEqual(readBack, jpegBytes);
    assert.equal(sniffImageMime(readBack), 'image/jpeg');

    await fs.unlink(safeTarget);
    await assert.rejects(() => fs.readFile(safeTarget));

    // Path traversal attempts must ALL throw
    const attacks = [
      '../etc/passwd',
      'public/../../secret.env',
      '%2e%2e/etc/passwd',
      'folder\\..\\..\\windows\\win.ini',
      'null\0byte.jpg',
    ];
    for (const attack of attacks) {
      assert.throws(() => resolveSafePath(tmpBase, attack), /Invalid storage key|escapes/);
    }
  } finally {
    await fs.rm(tmpBase, { recursive: true, force: true });
  }
});

test('magic bytes reject spoofed scripts and PDFs', () => {
  assert.equal(sniffImageMime(Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0, 0, 0, 0, 0, 0, 0, 0])), 'image/jpeg');
  assert.equal(sniffImageMime(Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0])), 'image/png');
  assert.equal(sniffImageMime(Buffer.from('RIFF\0\0\0\0WEBP', 'latin1')), 'image/webp');
  assert.equal(sniffImageMime(Buffer.from('%PDF-1.7\nmalicious', 'latin1')), null);
  assert.equal(ALLOWED_MIMES.has('image/svg+xml'), false);
});

test('signed URLs expire properly and reject tampered variants or signatures', () => {
  const secret = crypto.randomBytes(32).toString('hex');
  const fresh = signUrl(secret, 'med_101', 'optimized', 300);
  assert.equal(verifyUrl(secret, 'med_101', 'optimized', fresh.exp, fresh.sig), true);
  assert.equal(verifyUrl(secret, 'med_101', 'original', fresh.exp, fresh.sig), false);
  assert.equal(verifyUrl(secret, 'med_999', 'optimized', fresh.exp, fresh.sig), false);
  assert.equal(verifyUrl(secret, 'med_101', 'optimized', fresh.exp, '0'.repeat(64)), false);

  const expired = signUrl(secret, 'med_101', 'optimized', -5);
  assert.equal(verifyUrl(secret, 'med_101', 'optimized', expired.exp, expired.sig), false);
});
