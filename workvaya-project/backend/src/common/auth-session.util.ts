import { ForbiddenException, UnauthorizedException } from '@nestjs/common';
import { AccountType } from '@prisma/client';
import * as crypto from 'crypto';
import { PrismaService } from '../prisma/prisma.service';

// In-memory CSPRNG fallback keeps dev safe without hardcoded static secrets.
const DEV_EPHEMERAL_OTP_SECRET = crypto.randomBytes(32).toString('hex');

export function sha256Hex(raw: string): string {
  return crypto.createHash('sha256').update(raw).digest('hex');
}

export function hmacSecretValue(value: string): string {
  const secret = process.env.OTP_HASH_SECRET?.trim() || DEV_EPHEMERAL_OTP_SECRET;
  return crypto.createHmac('sha256', secret).update(value).digest('hex');
}

export function safeEqualHex(a: string, b: string): boolean {
  const bufA = Buffer.from(a, 'hex');
  const bufB = Buffer.from(b, 'hex');
  if (bufA.length === 0 || bufA.length !== bufB.length) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}

/**
 * Hash password using Node's built-in scrypt with a per-password 16-byte random salt.
 * Passwords can NEVER be retrieved or reversed from this format.
 */
export async function hashPasswordScrypt(plain: string): Promise<string> {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = await new Promise<Buffer>((resolve, reject) => {
    crypto.scrypt(plain, salt, 64, (err, key) => (err ? reject(err) : resolve(key)));
  });
  return `scrypt$${salt}$${derived.toString('hex')}`;
}

export async function verifyPasswordScrypt(plain: string, stored?: string | null): Promise<boolean> {
  if (!stored || !stored.startsWith('scrypt$')) return false;
  const parts = stored.split('$');
  if (parts.length !== 3) return false;
  const [, salt, expectedHex] = parts;
  if (!salt || !expectedHex) return false;
  const derived = await new Promise<Buffer>((resolve, reject) => {
    crypto.scrypt(plain, salt, 64, (err, key) => (err ? reject(err) : resolve(key)));
  });
  const actualBuf = derived;
  const expectedBuf = Buffer.from(expectedHex, 'hex');
  if (actualBuf.length !== expectedBuf.length) return false;
  return crypto.timingSafeEqual(actualBuf, expectedBuf);
}

export function maskEmail(email: string): string {
  const trimmed = email.trim().toLowerCase();
  const atIdx = trimmed.indexOf('@');
  if (atIdx <= 0) return '***';
  const local = trimmed.slice(0, atIdx);
  const domain = trimmed.slice(atIdx + 1);
  return `${local[0]}***@${domain}`;
}

export function maskPhone(phone: string): string {
  const digits = phone.replace(/[^\d+]/g, '');
  if (digits.length <= 4) return '****';
  return `${digits.slice(0, Math.min(3, digits.length - 4))}${'*'.repeat(Math.max(4, digits.length - 7))}${digits.slice(-4)}`;
}

export function maskRecipient(channel: string, recipient: string): string {
  if (channel === 'EMAIL' || recipient.includes('@')) return maskEmail(recipient);
  if (channel === 'SMS') return maskPhone(recipient);
  if (recipient.length <= 6) return '***';
  return `${recipient.slice(0, 2)}***${recipient.slice(-2)}`;
}

export function escapeHtml(input: string): string {
  return input
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function normalizeIdentifier(raw: string, channel: 'EMAIL' | 'SMS'): string {
  const trimmed = raw.trim();
  if (channel === 'EMAIL') return trimmed.toLowerCase();
  const digits = trimmed.replace(/[^\d+]/g, '');
  if (/^\d{10}$/.test(digits)) return `+91${digits}`;
  return digits;
}

export function isStrongPassword(password: string): boolean {
  if (password.length < 8 || password.length > 128) return false;
  return /[A-Za-z]/.test(password) && /\d/.test(password);
}

export async function resolveBearerSession(prisma: PrismaService, authHeader?: string) {
  if (!authHeader || !authHeader.startsWith('Bearer ')) {
    throw new UnauthorizedException('Missing Bearer session token.');
  }
  const token = authHeader.slice('Bearer '.length).trim();
  if (!token) throw new UnauthorizedException('Invalid session token.');
  const session = await prisma.userSession.findUnique({
    where: { tokenHash: sha256Hex(token) },
    include: { user: true },
  });
  if (!session || session.revokedAt || session.expiresAt.getTime() < Date.now()) {
    throw new UnauthorizedException('Session expired or revoked.');
  }
  if (session.user.isSuspended) {
    throw new UnauthorizedException('Account suspended.');
  }
  return session;
}

export function assertPlatformStaff(accountType: AccountType) {
  if (accountType !== AccountType.PLATFORM_STAFF) {
    throw new ForbiddenException('Platform staff access required.');
  }
}
