import { Injectable, BadRequestException, ServiceUnavailableException } from '@nestjs/common';
import {
  DeleteObjectCommand,
  GetObjectCommand,
  HeadBucketCommand,
  PutObjectCommand,
  S3Client,
} from '@aws-sdk/client-s3';
import { createHmac, randomBytes, timingSafeEqual } from 'crypto';
import * as fs from 'fs/promises';
import * as path from 'path';

/**
 * Private object storage abstraction.
 * - Uses S3-compatible private object storage (MinIO / AWS S3 / GCS Interop / R2) when
 *   MEDIA_STORAGE_BUCKET + credentials are provided via server-side environment variables.
 * - Falls back to a strictly confined non-public local directory in offline dev/tests.
 */
@Injectable()
export class PrivateStorageService {
  private readonly baseDir: string;
  private readonly signingSecret: string;
  private readonly signedUrlTtlSec: number;
  private readonly bucket: string | null;
  private readonly s3Client: S3Client | null;
  private readonly mode: 's3_compatible' | 'local_private';
  private readonly isProduction: boolean;

  constructor() {
    this.isProduction = process.env.NODE_ENV === 'production';
    this.baseDir = path.resolve(process.env.MEDIA_STORAGE_ROOT || path.join(process.cwd(), '.private-media'));
    this.signingSecret = process.env.MEDIA_SIGNING_SECRET || randomBytes(32).toString('hex');
    this.signedUrlTtlSec = Number(process.env.MEDIA_SIGNED_URL_TTL_SEC || 300);

    const configuredBucket = process.env.MEDIA_STORAGE_BUCKET?.trim() || '';
    const accessKeyId = process.env.MEDIA_S3_ACCESS_KEY?.trim() || '';
    const secretAccessKey = process.env.MEDIA_S3_SECRET_KEY?.trim() || '';

    if (configuredBucket && accessKeyId && secretAccessKey) {
      this.bucket = configuredBucket;
      this.mode = 's3_compatible';
      this.s3Client = new S3Client({
        region: process.env.MEDIA_S3_REGION?.trim() || 'ap-south-1',
        endpoint: process.env.MEDIA_STORAGE_ENDPOINT?.trim() || undefined,
        forcePathStyle: process.env.MEDIA_S3_FORCE_PATH_STYLE === 'true',
        credentials: { accessKeyId, secretAccessKey },
      });
    } else {
      this.bucket = null;
      this.s3Client = null;
      this.mode = 'local_private';
    }
  }

  private sanitizeKey(storageKey: string): string {
    const raw = String(storageKey || '');
    const decoded = (() => {
      try {
        return decodeURIComponent(raw);
      } catch {
        throw new BadRequestException('Invalid encoded storage key');
      }
    })();
    if (
      !decoded ||
      decoded.includes('\0') ||
      decoded.includes('\\') ||
      decoded.includes('..') ||
      raw.includes('..') ||
      raw.includes('%2e') ||
      raw.includes('%2E')
    ) {
      throw new BadRequestException('Invalid storage key');
    }
    return decoded.replace(/^\/+/, '');
  }

  private resolveSafePath(storageKey: string): string {
    const cleanKey = this.sanitizeKey(storageKey);
    const resolved = path.resolve(this.baseDir, cleanKey);
    if (!resolved.startsWith(this.baseDir + path.sep)) {
      throw new BadRequestException('Storage path escapes private bucket boundary');
    }
    return resolved;
  }

  async checkReadiness(): Promise<{ mode: string; writable: boolean; bucketConfigured: boolean }> {
    if (this.s3Client && this.bucket) {
      try {
        await this.s3Client.send(new HeadBucketCommand({ Bucket: this.bucket }));
        return { mode: this.mode, writable: true, bucketConfigured: true };
      } catch {
        return { mode: this.mode, writable: false, bucketConfigured: true };
      }
    }
    if (this.isProduction) {
      return { mode: 's3_unconfigured', writable: false, bucketConfigured: false };
    }
    try {
      await fs.mkdir(this.baseDir, { recursive: true });
      const probeFile = path.join(this.baseDir, '.readiness-probe');
      await fs.writeFile(probeFile, 'ok', { mode: 0o600 });
      await fs.unlink(probeFile);
      return { mode: this.mode, writable: true, bucketConfigured: false };
    } catch {
      return { mode: this.mode, writable: false, bucketConfigured: false };
    }
  }

  async putObject(storageKey: string, data: Buffer): Promise<void> {
    const cleanKey = this.sanitizeKey(storageKey);
    if (this.s3Client && this.bucket) {
      try {
        await this.s3Client.send(
          new PutObjectCommand({
            Bucket: this.bucket,
            Key: cleanKey,
            Body: data,
          }),
        );
        return;
      } catch {
        throw new ServiceUnavailableException('Cloud media storage is temporarily unavailable.');
      }
    }
    if (this.isProduction) {
      throw new ServiceUnavailableException('Cloud media storage is not configured in production.');
    }
    const target = this.resolveSafePath(cleanKey);
    await fs.mkdir(path.dirname(target), { recursive: true });
    await fs.writeFile(target, data, { mode: 0o600 });
  }

  async getObject(storageKey: string): Promise<Buffer> {
    const cleanKey = this.sanitizeKey(storageKey);
    if (this.s3Client && this.bucket) {
      try {
        const resp = await this.s3Client.send(
          new GetObjectCommand({ Bucket: this.bucket, Key: cleanKey }),
        );
        const chunks: Uint8Array[] = [];
        const stream = resp.Body as AsyncIterable<Uint8Array>;
        for await (const chunk of stream) {
          chunks.push(chunk);
        }
        return Buffer.concat(chunks);
      } catch {
        throw new ServiceUnavailableException('Cloud media storage is temporarily unavailable.');
      }
    }
    if (this.isProduction) {
      throw new ServiceUnavailableException('Cloud media storage is not configured in production.');
    }
    const target = this.resolveSafePath(cleanKey);
    return fs.readFile(target);
  }

  async deleteObject(storageKey: string): Promise<void> {
    const cleanKey = this.sanitizeKey(storageKey);
    if (this.s3Client && this.bucket) {
      await this.s3Client
        .send(new DeleteObjectCommand({ Bucket: this.bucket, Key: cleanKey }))
        .catch(() => undefined);
      return;
    }
    if (this.isProduction) {
      return;
    }
    const target = this.resolveSafePath(cleanKey);
    await fs.unlink(target).catch(() => undefined);
  }

  createSignedDownloadUrl(
    mediaId: string,
    variant: 'original' | 'optimized' | 'thumb' = 'optimized',
    overrideTtlSec?: number,
  ): {
    url: string;
    expiresAtEpochSec: number;
    sig: string;
  } {
    const ttl = overrideTtlSec ?? this.signedUrlTtlSec;
    const expiresAtEpochSec = Math.floor(Date.now() / 1000) + ttl;
    const payload = `${mediaId}:${variant}:${expiresAtEpochSec}`;
    const sig = createHmac('sha256', this.signingSecret).update(payload).digest('hex');
    const apiBase = (process.env.PUBLIC_API_BASE_URL || '/api/v1').replace(/\/+$/, '');
    const url = `${apiBase}/media/${encodeURIComponent(mediaId)}/download?variant=${variant}&exp=${expiresAtEpochSec}&sig=${sig}`;
    return { url, expiresAtEpochSec, sig };
  }

  verifySignedDownloadToken(
    mediaId: string,
    variant: string,
    exp: string,
    sig: string,
  ): boolean {
    if (variant !== 'original' && variant !== 'optimized' && variant !== 'thumb') {
      return false;
    }
    const expNum = Number(exp);
    if (!Number.isFinite(expNum) || expNum < Math.floor(Date.now() / 1000)) {
      return false;
    }
    if (!/^[0-9a-f]{64}$/i.test(sig || '')) {
      return false;
    }
    const payload = `${mediaId}:${variant}:${expNum}`;
    const expected = createHmac('sha256', this.signingSecret).update(payload).digest('hex');
    const a = Buffer.from(expected, 'hex');
    const b = Buffer.from(sig, 'hex');
    return a.length === b.length && timingSafeEqual(a, b);
  }
}
