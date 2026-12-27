import {
  BadRequestException,
  ForbiddenException,
  Injectable,
  NotFoundException,
} from '@nestjs/common';
import { AccountType, MediaAsset, MediaPurpose, MediaStatus, MediaVisibility } from '@prisma/client';
import { createHash, randomUUID } from 'crypto';
import { PrismaService } from '../prisma/prisma.service';
import {
  ALLOWED_IMAGE_MIMES,
  MAX_BYTES_BY_PURPOSE,
  RETENTION_DAYS_BY_PURPOSE,
  enforceMediaVisibility,
  extForMime,
  sniffImageMime,
} from './media.constants';
import { PrivateStorageService } from './storage.service';

export interface AuthPrincipal {
  userId: string;
  accountType: AccountType;
  staffProfile?: string | null;
}

export interface UploadedImageInput {
  buffer: Buffer;
  originalName: string;
  declaredMime: string;
  entityRef: string;
  purpose: MediaPurpose;
  requestedVisibility?: MediaVisibility;
  categoryId?: string;
  idempotencyKey?: string;
  sha256Hash?: string;
  aiAnalysisOptIn?: boolean;
}

@Injectable()
export class MediaService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: PrivateStorageService,
  ) {}

  async uploadImage(actor: AuthPrincipal, input: UploadedImageInput) {
    if (!input.buffer || input.buffer.length === 0) {
      throw new BadRequestException('Uploaded image file is empty.');
    }
    if (!input.entityRef || input.entityRef.includes('..') || input.entityRef.includes('\\') || input.entityRef.includes('\0')) {
      throw new BadRequestException('Invalid entityRef.');
    }

    const sniffedMime = sniffImageMime(input.buffer);
    if (!sniffedMime || !ALLOWED_IMAGE_MIMES.has(sniffedMime)) {
      throw new BadRequestException('Invalid file content. Only JPEG, PNG, and WebP images are permitted.');
    }

    const maxBytes = MAX_BYTES_BY_PURPOSE[input.purpose];
    if (input.buffer.length > maxBytes) {
      throw new BadRequestException(
        `File exceeds the ${Math.round(maxBytes / (1024 * 1024))} MB limit for ${input.purpose}.`,
      );
    }

    const serverHash = createHash('sha256').update(input.buffer).digest('hex');
    if (input.sha256Hash && input.sha256Hash.toLowerCase() !== serverHash) {
      throw new BadRequestException('Checksum mismatch — please retry upload.');
    }

    // Duplicate & idempotency prevention
    if (input.idempotencyKey) {
      const byIdem = await this.prisma.mediaAsset.findUnique({
        where: { idempotencyKey: input.idempotencyKey },
      });
      if (byIdem && byIdem.ownerId === actor.userId && byIdem.status !== MediaStatus.DELETED) {
        return byIdem;
      }
    }

    const duplicate = await this.prisma.mediaAsset.findFirst({
      where: {
        ownerId: actor.userId,
        entityRef: input.entityRef,
        purpose: input.purpose,
        sha256Hash: serverHash,
        status: MediaStatus.ACTIVE,
      },
    });
    if (duplicate) {
      return duplicate;
    }

    const safeVisibility = enforceMediaVisibility(input.purpose, input.requestedVisibility);
    const id = randomUUID();
    const ext = extForMime(sniffedMime);
    const bucketPrefix = safeVisibility.toLowerCase();
    const storageKey = `${bucketPrefix}/${actor.userId}/${id}.${ext}`;
    const optimizedKey = `${bucketPrefix}/${actor.userId}/${id}_opt.jpg`;
    const thumbnailKey = `${bucketPrefix}/${actor.userId}/thumbs/${id}_thumb.jpg`;

    await this.storage.putObject(storageKey, input.buffer);

    // Optional Sharp optimization & thumbnail pipeline (gracefully falls back if sharp isn't installed in dev).
    let widthPx = 0;
    let heightPx = 0;
    try {
      // eslint-disable-next-line @typescript-eslint/no-var-requires
      const sharp = require('sharp');
      const base = sharp(input.buffer).rotate();
      const meta = await base.metadata();
      widthPx = meta.width || 0;
      heightPx = meta.height || 0;
      const maxDim = input.purpose === MediaPurpose.PROFILE_AVATAR ? 960 : 1600;
      const optBuf = await base
        .clone()
        .resize({ width: maxDim, height: maxDim, fit: 'inside', withoutEnlargement: true })
        .jpeg({ quality: 82 })
        .toBuffer();
      const thumbBuf = await base
        .clone()
        .resize({ width: 256, height: 256, fit: 'cover' })
        .jpeg({ quality: 72 })
        .toBuffer();
      await this.storage.putObject(optimizedKey, optBuf);
      await this.storage.putObject(thumbnailKey, thumbBuf);
    } catch {
      await this.storage.putObject(optimizedKey, input.buffer);
      await this.storage.putObject(thumbnailKey, input.buffer);
    }

    const retentionDays = RETENTION_DAYS_BY_PURPOSE[input.purpose] || 365;
    const retentionUntil = new Date(Date.now() + retentionDays * 86400 * 1000);
    const sanitizedName = (input.originalName || 'upload.jpg').replace(/[^A-Za-z0-9._-]/g, '_').slice(0, 120);

    const created = await this.prisma.mediaAsset.create({
      data: {
        id,
        ownerId: actor.userId,
        entityRef: input.entityRef,
        purpose: input.purpose,
        visibility: safeVisibility,
        categoryId: input.categoryId || null,
        storageKey,
        optimizedKey,
        thumbnailKey,
        originalName: sanitizedName,
        mimeType: sniffedMime,
        sizeBytes: input.buffer.length,
        widthPx,
        heightPx,
        sha256Hash: serverHash,
        idempotencyKey: input.idempotencyKey || null,
        aiAnalysisOptIn: Boolean(input.aiAnalysisOptIn),
        retentionUntil,
        status: MediaStatus.ACTIVE,
      },
    });

    if (input.purpose === MediaPurpose.PROFILE_AVATAR) {
      await this.prisma.user.update({
        where: { id: actor.userId },
        data: { avatarMediaId: created.id },
      });
    }

    await this.prisma.auditLog.create({
      data: {
        actorId: actor.userId,
        action: 'MEDIA_UPLOADED',
        targetRef: created.id,
        metadata: {
          purpose: created.purpose,
          visibility: created.visibility,
          entityRef: created.entityRef,
          sizeBytes: created.sizeBytes,
          aiAnalysisOptIn: created.aiAnalysisOptIn,
        },
      },
    });

    return created;
  }

  async listAuthorized(actor: AuthPrincipal, entityRef?: string, purpose?: MediaPurpose) {
    if (purpose === MediaPurpose.PROFILE_AVATAR) {
      const owner = await this.prisma.user.findUnique({
        where: { id: actor.userId },
        select: { avatarMediaId: true },
      });
      if (!owner?.avatarMediaId) {
        return [];
      }
      return this.prisma.mediaAsset.findMany({
        where: {
          id: owner.avatarMediaId,
          ownerId: actor.userId,
          purpose: MediaPurpose.PROFILE_AVATAR,
          status: MediaStatus.ACTIVE,
          visibility: MediaVisibility.PUBLIC_PROFILE,
        },
        take: 1,
      });
    }
    const isStaff = actor.accountType === AccountType.PLATFORM_STAFF;
    const records = await this.prisma.mediaAsset.findMany({
      where: {
        status: MediaStatus.ACTIVE,
        ...(isStaff ? {} : { ownerId: actor.userId }),
        ...(entityRef ? { entityRef } : {}),
        ...(purpose ? { purpose } : {}),
      },
      orderBy: { createdAt: 'desc' },
      take: 100,
    });
    return records.filter((item) => this.canReadAsset(actor, item, isStaff));
  }

  async mintSignedUrl(actor: AuthPrincipal, mediaId: string) {
    const asset = await this.prisma.mediaAsset.findUnique({ where: { id: mediaId } });
    if (!asset || asset.status === MediaStatus.DELETED) {
      throw new NotFoundException('Media asset not found.');
    }
    const isStaff = actor.accountType === AccountType.PLATFORM_STAFF;
    if (!this.canReadAsset(actor, asset, isStaff)) {
      throw new ForbiddenException('You are not authorized to access this private photograph.');
    }
    const opt = this.storage.createSignedDownloadUrl(asset.id, 'optimized');
    const thumb = this.storage.createSignedDownloadUrl(asset.id, 'thumb');

    if (asset.visibility !== MediaVisibility.PUBLIC_PROFILE) {
      await this.prisma.auditLog.create({
        data: {
          actorId: actor.userId,
          action: 'MEDIA_SIGNED_URL_ISSUED',
          targetRef: asset.id,
          metadata: { visibility: asset.visibility },
        },
      });
    }

    return {
      mediaId: asset.id,
      url: opt.url,
      thumbnailUrl: thumb.url,
      expiresAtEpochSec: opt.expiresAtEpochSec,
    };
  }

  async readSignedBinary(
    mediaId: string,
    variant: string,
    exp: string,
    sig: string,
    actor?: AuthPrincipal,
  ) {
    if (!this.storage.verifySignedDownloadToken(mediaId, variant, exp, sig)) {
      throw new ForbiddenException('Signed media link is invalid or expired.');
    }
    const asset = await this.prisma.mediaAsset.findUnique({ where: { id: mediaId } });
    if (!asset || asset.status !== MediaStatus.ACTIVE) {
      throw new NotFoundException('Media asset not found.');
    }
    if (asset.visibility !== MediaVisibility.PUBLIC_PROFILE) {
      if (!actor) {
        throw new ForbiddenException('This photograph is private and no longer publicly accessible.');
      }
      const isStaff = actor.accountType === AccountType.PLATFORM_STAFF;
      if (!this.canReadAsset(actor, asset, isStaff)) {
        throw new ForbiddenException('You are not authorized to access this private photograph.');
      }
    }
    const key =
      variant === 'thumb'
        ? asset.thumbnailKey || asset.storageKey
        : variant === 'original'
          ? asset.storageKey
          : asset.optimizedKey || asset.storageKey;
    const buffer = await this.storage.getObject(key);
    return {
      buffer,
      mimeType: variant === 'original' ? asset.mimeType : 'image/jpeg',
    };
  }

  async deleteMedia(actor: AuthPrincipal, mediaId: string) {
    const asset = await this.prisma.mediaAsset.findUnique({ where: { id: mediaId } });
    if (!asset || asset.status === MediaStatus.DELETED) {
      throw new NotFoundException('Media asset not found.');
    }
    const isStaff = actor.accountType === AccountType.PLATFORM_STAFF;
    if (asset.ownerId !== actor.userId && !isStaff) {
      throw new ForbiddenException('Only the owner or authorized staff may delete this image.');
    }

    // Enforce retention policy for locked dispute/evidence assets
    if (
      asset.visibility === MediaVisibility.PRIVATE_EVIDENCE &&
      !['PROFILE_AVATAR','PORTFOLIO_ITEM'].includes(asset.purpose) &&
      asset.retentionUntil &&
      asset.retentionUntil.getTime() > Date.now() &&
      !isStaff
    ) {
      throw new ForbiddenException('Private evidence is retained under dispute policy and cannot be removed yet.');
    }

    await this.prisma.mediaAsset.update({
      where: { id: asset.id },
      data: { status: MediaStatus.DELETED, deletedAt: new Date() },
    });
    await this.storage.deleteObject(asset.storageKey);
    if (asset.optimizedKey) await this.storage.deleteObject(asset.optimizedKey);
    if (asset.thumbnailKey) await this.storage.deleteObject(asset.thumbnailKey);

    if (asset.purpose === MediaPurpose.PROFILE_AVATAR) {
      await this.prisma.user.updateMany({
        where: { id: asset.ownerId, avatarMediaId: asset.id },
        data: { avatarMediaId: null, providerEnabled: false },
      });
    }

    const audit = await this.prisma.auditLog.create({
      data: {
        actorId: actor.userId,
        action: 'MEDIA_DELETED',
        targetRef: asset.id,
        metadata: { purpose: asset.purpose, visibility: asset.visibility },
      },
    });

    return { mediaId: asset.id, deleted: true, auditLogId: audit.id };
  }

  async updateVisibility(actor: AuthPrincipal, mediaId: string, isPublic: boolean) {
    const asset = await this.prisma.mediaAsset.findUnique({ where: { id: mediaId } });
    if (!asset || asset.status === MediaStatus.DELETED) {
      throw new NotFoundException('Media asset not found.');
    }
    if (asset.ownerId !== actor.userId) {
      throw new ForbiddenException('Only the owner may change photo visibility.');
    }
    if (
      asset.purpose === MediaPurpose.VERIFICATION_DOC ||
      asset.purpose === MediaPurpose.HEALTHCARE_PRIVATE ||
      asset.visibility === MediaVisibility.RESTRICTED_DOCUMENT ||
      asset.visibility === MediaVisibility.RESTRICTED_HEALTHCARE
    ) {
      throw new ForbiddenException('Private verification and healthcare documents can never be made public.');
    }
    if (isPublic && !['PROFILE_AVATAR','PRODUCT_LISTING','WORK_COMPLETION','PORTFOLIO_ITEM'].includes(asset.purpose))
      throw new ForbiddenException('This type of attachment must remain private.');
    const nextVisibility = isPublic ? MediaVisibility.PUBLIC_PROFILE : MediaVisibility.PRIVATE_EVIDENCE;
    const updated = await this.prisma.mediaAsset.update({
      where: { id: asset.id },
      data: { visibility: nextVisibility },
    });
    if (asset.purpose === MediaPurpose.PROFILE_AVATAR && !isPublic) {
      await this.prisma.user.updateMany({
        where: { id: actor.userId, avatarMediaId: asset.id },
        data: { providerEnabled: false },
      });
    }
    return { mediaId: updated.id, visibility: updated.visibility };
  }

  async updateProfileAvatar(actor: AuthPrincipal, mediaId: string | null) {
    if (!mediaId) {
      await this.prisma.$transaction(async tx => {
        const owner=await tx.user.findUniqueOrThrow({where:{id:actor.userId}});
        if(owner.avatarMediaId) await tx.mediaAsset.updateMany({
          where:{id:owner.avatarMediaId,ownerId:owner.id,purpose:'PROFILE_AVATAR',status:'ACTIVE'},
          data:{visibility:'PRIVATE_EVIDENCE'}
        });
        await tx.user.update({where:{id:owner.id},data:{avatarMediaId:null,providerEnabled:false}});
      });
      return { status: 'cleared' };
    }
    const asset = await this.prisma.mediaAsset.findUnique({ where: { id: mediaId } });
    if (!asset || asset.ownerId !== actor.userId || asset.status !== MediaStatus.ACTIVE) {
      throw new ForbiddenException('Invalid profile photo reference.');
    }
    if (asset.purpose !== MediaPurpose.PROFILE_AVATAR || asset.visibility !== MediaVisibility.PUBLIC_PROFILE) {
      throw new BadRequestException('Private evidence or sensitive images cannot be set as a public profile photo.');
    }
    await this.prisma.user.update({
      where: { id: actor.userId },
      data: { avatarMediaId: asset.id },
    });
    return { status: 'updated', mediaId: asset.id };
  }

  private canReadAsset(actor: AuthPrincipal, asset: MediaAsset, isStaff: boolean): boolean {
    if (asset.visibility === MediaVisibility.PUBLIC_PROFILE) return true;
    if (asset.ownerId === actor.userId) return true;
    if (asset.visibility === MediaVisibility.RESTRICTED_HEALTHCARE) {
      // Healthcare images are never broadly exposed even to general platform staff.
      return false;
    }
    if (asset.visibility === MediaVisibility.RESTRICTED_DOCUMENT) {
      return isStaff && (actor.staffProfile === 'Super Admin' || actor.staffProfile === 'Moderation' || actor.staffProfile === 'Operations');
    }
    return isStaff;
  }
}
