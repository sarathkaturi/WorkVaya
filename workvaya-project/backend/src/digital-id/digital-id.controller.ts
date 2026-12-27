import {
  BadRequestException,
  Body,
  Controller,
  Get,
  Headers,
  HttpException,
  HttpStatus,
  Param,
  Patch,
  Post,
  Query,
  Req,
  Res,
} from '@nestjs/common';
import { MediaPurpose, MediaStatus, MediaVisibility, User } from '@prisma/client';
import type { Request, Response } from 'express';
import { MarketplaceAuth, newPublicVerifyToken } from '../marketplace/marketplace-auth';
import { PrivateStorageService } from '../media/storage.service';
import { PrismaService } from '../prisma/prisma.service';

const TOKEN_REGEX = /^[A-Za-z0-9_-]{16,96}$/;

export function escapeHtml(input: string): string {
  return String(input ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

export function computeProfileCompleted(
  user: Pick<User, 'name' | 'emailVerifiedAt' | 'providerEnabled' | 'publicArea' | 'publicSkills' | 'avatarMediaId'>,
  hasPublicAvatarOverride?: boolean,
): boolean {
  const hasName = user.name.trim().length >= 2;
  const hasEmail = Boolean(user.emailVerifiedAt);
  const hasArea = user.publicArea.trim().length >= 2;
  if (!user.providerEnabled) {
    return hasName && hasEmail && hasArea;
  }
  const skills = Array.isArray(user.publicSkills) ? user.publicSkills.filter((s) => String(s).trim().length > 0) : [];
  if (process.env.MEDIA_ENABLED === 'true') {
    const hasPhoto = hasPublicAvatarOverride !== undefined ? hasPublicAvatarOverride : Boolean(user.avatarMediaId);
    return hasName && hasEmail && hasArea && hasPhoto && skills.length >= 1;
  }
  return hasName && hasEmail && hasArea && skills.length >= 1;
}

export function computeVerificationBadges(
  user: Pick<User, 'emailVerifiedAt' | 'phoneVerifiedAt' | 'identityVerifiedAt' | 'isSuspended' | 'name' | 'providerEnabled' | 'publicArea' | 'publicSkills' | 'avatarMediaId'>,
  hasPublicAvatarOverride?: boolean,
) {
  return {
    emailVerified: Boolean(user.emailVerifiedAt),
    mobileVerified: Boolean(user.phoneVerifiedAt),
    profileCompleted: computeProfileCompleted(user, hasPublicAvatarOverride),
    accountActive: !user.isSuspended && Boolean(user.emailVerifiedAt),
    // Strictly granted only by an authorized identity verification service; never inferred.
    identityVerified: Boolean(user.identityVerifiedAt),
  };
}

@Controller()
export class DigitalIdController {
  private readonly verifyHits = new Map<string, number[]>();

  constructor(
    private readonly prisma: PrismaService,
    private readonly auth: MarketplaceAuth,
    private readonly storage: PrivateStorageService,
  ) {}

  private publicApiBase(): string {
    const raw = (process.env.PUBLIC_API_BASE_URL || 'https://workvaya-api.onrender.com/api/v1').trim();
    return raw.replace(/\/+$/, '');
  }

  private checkVerifyRateLimit(ip: string) {
    const now = Date.now();
    const windowMs = 60_000;
    const maxReq = 30;
    const recent = (this.verifyHits.get(ip) || []).filter((ts) => now - ts < windowMs);
    if (recent.length >= maxReq) {
      throw new HttpException('Too many verification requests. Please try again shortly.', HttpStatus.TOO_MANY_REQUESTS);
    }
    recent.push(now);
    this.verifyHits.set(ip, recent);
    if (this.verifyHits.size > 5000) {
      for (const [k, v] of this.verifyHits.entries()) {
        if (v.every((ts) => now - ts >= windowMs)) this.verifyHits.delete(k);
      }
    }
  }

  @Get('digital-id/me')
  async myDigitalId(@Headers('authorization') h: string) {
    const user = await this.auth.user(h);
    const active = user.publicVerifyToken
      ? user
      : await this.prisma.user.update({
          where: { id: user.id },
          data: { publicVerifyToken: newPublicVerifyToken() },
        });
    const token = active.publicVerifyToken!;
    const skills = Array.isArray(active.publicSkills) ? active.publicSkills.map((s) => String(s)) : [];
    const publicAvatar = process.env.MEDIA_ENABLED === 'true' && active.avatarMediaId
      ? await this.prisma.mediaAsset.findFirst({
          where: {
            id: active.avatarMediaId,
            ownerId: active.id,
            purpose: MediaPurpose.PROFILE_AVATAR,
            visibility: MediaVisibility.PUBLIC_PROFILE,
            status: MediaStatus.ACTIVE,
          },
        })
      : null;
    return {
      id: active.id,
      workVayaId: active.workVayaId,
      name: active.name,
      providerEnabled: active.providerEnabled,
      publicArea: active.publicArea,
      publicHeadline: active.publicHeadline,
      publicSkills: skills,
      publicVerifyToken: token,
      verificationUrl: `${this.publicApiBase()}/verify/${token}`,
      isRevoked: Boolean(active.publicVerifyRevokedAt),
      customerPublicOptIn: active.customerPublicOptIn,
      joinedAt: active.createdAt.toISOString(),
      badges: computeVerificationBadges(active, Boolean(publicAvatar)),
      accountStatus: active.isSuspended ? 'Suspended Account' : active.publicVerifyRevokedAt ? 'Revoked Digital ID' : 'Active Account',
    };
  }

  @Post('digital-id/regenerate-token')
  async regenerateToken(@Headers('authorization') h: string) {
    const user = await this.auth.user(h);
    const token = newPublicVerifyToken();
    const updated = await this.prisma.user.update({
      where: { id: user.id },
      data: { publicVerifyToken: token, publicVerifyRevokedAt: null },
    });
    return {
      publicVerifyToken: token,
      verificationUrl: `${this.publicApiBase()}/verify/${token}`,
      isRevoked: Boolean(updated.publicVerifyRevokedAt),
    };
  }

  @Post('digital-id/revoke')
  async revokeToken(@Headers('authorization') h: string) {
    const user = await this.auth.user(h);
    await this.prisma.user.update({
      where: { id: user.id },
      data: { publicVerifyRevokedAt: new Date() },
    });
    return { revoked: true };
  }

  @Patch('digital-id/privacy')
  async updatePrivacy(@Headers('authorization') h: string, @Body() body: Record<string, unknown>) {
    const user = await this.auth.user(h);
    if (typeof body.customerPublicOptIn !== 'boolean') {
      throw new BadRequestException('customerPublicOptIn boolean is required.');
    }
    const updated = await this.prisma.user.update({
      where: { id: user.id },
      data: { customerPublicOptIn: body.customerPublicOptIn },
    });
    return { customerPublicOptIn: updated.customerPublicOptIn };
  }

  @Get('verify/:token')
  async verifyPublicQr(
    @Param('token') token: string,
    @Query('format') format: string | undefined,
    @Headers('accept') accept: string | undefined,
    @Req() req: Request,
    @Res() res: Response,
  ) {
    const wantsJson = format === 'json' || Boolean(accept && accept.includes('application/json') && !accept.includes('text/html'));
    const clientIp = req.ip || req.socket?.remoteAddress || 'unknown';

    try {
      this.checkVerifyRateLimit(clientIp);
    } catch (e) {
      if (e instanceof HttpException && e.getStatus() === HttpStatus.TOO_MANY_REQUESTS) {
        return this.respondVerify(res, 429, wantsJson, {
          status: 'Verification Temporarily Unavailable',
          valid: false,
          message: 'Too many verification attempts. Please wait a minute and scan again.',
        });
      }
      throw e;
    }

    if (!TOKEN_REGEX.test(token || '')) {
      return this.respondVerify(res, 404, wantsJson, {
        status: 'Invalid QR Code',
        valid: false,
        message: 'This QR code is not a valid WorkVaya Digital ID verification link.',
      });
    }

    try {
      const user = await this.prisma.user.findUnique({
        where: { publicVerifyToken: token },
      });
      if (!user) {
        return this.respondVerify(res, 404, wantsJson, {
          status: 'Invalid QR Code',
          valid: false,
          message: 'No matching WorkVaya Digital ID was found for this QR code.',
        });
      }
      if (user.publicVerifyRevokedAt) {
        return this.respondVerify(res, 410, wantsJson, {
          status: 'Revoked Digital ID',
          valid: false,
          workVayaId: user.workVayaId,
          message: 'This Digital ID QR token has been revoked by the account holder.',
        });
      }
      if (user.isSuspended) {
        return this.respondVerify(res, 200, wantsJson, {
          status: 'Suspended Account',
          valid: false,
          workVayaId: user.workVayaId,
          message: 'This WorkVaya account is currently suspended.',
        });
      }

      const isWorker = user.providerEnabled;
      const mediaEnabled = process.env.MEDIA_ENABLED === 'true';
      const publicAvatar = mediaEnabled && user.avatarMediaId
        ? await this.prisma.mediaAsset.findFirst({
            where: {
              id: user.avatarMediaId,
              ownerId: user.id,
              purpose: MediaPurpose.PROFILE_AVATAR,
              visibility: MediaVisibility.PUBLIC_PROFILE,
              status: MediaStatus.ACTIVE,
            },
          })
        : null;
      const badges = computeVerificationBadges(user, Boolean(publicAvatar));
      const skills = Array.isArray(user.publicSkills) ? user.publicSkills.map((s) => String(s)).filter(Boolean) : [];
      const completedJobs = isWorker
        ? await this.prisma.booking.count({ where: { providerId: user.id, status: 'COMPLETED' } })
        : 0;

      const allowPublicAvatar = mediaEnabled && Boolean(publicAvatar) && (isWorker || user.customerPublicOptIn);
      const avatarSignedUrl = allowPublicAvatar && publicAvatar
        ? `${this.publicApiBase()}/media/${publicAvatar.id}/download?variant=thumb&exp=${this.storage.createSignedDownloadUrl(publicAvatar.id, 'thumb', 300).expiresAtEpochSec}&sig=${this.storage.createSignedDownloadUrl(publicAvatar.id, 'thumb', 300).sig}`
        : null;

      const publicProofs: string[] = [];

      if (!isWorker && !user.customerPublicOptIn) {
        return this.respondVerify(res, 200, wantsJson, {
          status: 'Active Account',
          valid: true,
          role: 'Customer',
          workVayaId: user.workVayaId,
          displayName: 'WorkVaya Member',
          publicOptIn: false,
          badges,
          joinedAt: user.createdAt.toISOString(),
          message: 'Customer has not opted into public profile sharing.',
        });
      }

      const publicPhone =
        isWorker && Boolean(user.phoneVerifiedAt) && Boolean(user.phone) && Boolean(user.publicQrContactConsent)
          ? user.phone
          : null;

      return this.respondVerify(res, 200, wantsJson, {
        status: 'Active Account',
        valid: true,
        role: isWorker ? 'Worker / Service Provider' : 'Customer',
        workVayaId: user.workVayaId,
        displayName: user.name,
        publicArea: isWorker ? user.publicArea : '',
        headline: isWorker ? user.publicHeadline : '',
        experience: isWorker ? user.publicExperience : '',
        skills: isWorker ? skills : [],
        completedJobs: isWorker ? completedJobs : null,
        rating: null, // Genuine ratings only when rating records exist
        avatarUrl: avatarSignedUrl,
        publicWorkProofs: publicProofs,
        publicPhone,
        badges,
        joinedAt: user.createdAt.toISOString(),
      });
    } catch {
      return this.respondVerify(res, 503, wantsJson, {
        status: 'Verification Temporarily Unavailable',
        valid: false,
        message: 'Verification service is temporarily unavailable. Please try again shortly.',
      });
    }
  }

  private respondVerify(
    res: Response,
    statusCode: number,
    wantsJson: boolean,
    payload: {
      status: string;
      valid: boolean;
      role?: string;
      workVayaId?: string;
      displayName?: string;
      publicArea?: string;
      headline?: string;
      experience?: string;
      skills?: string[];
      completedJobs?: number | null;
      rating?: number | null;
      avatarUrl?: string | null;
      publicWorkProofs?: string[];
      publicPhone?: string | null;
      publicOptIn?: boolean;
      badges?: ReturnType<typeof computeVerificationBadges>;
      joinedAt?: string;
      message?: string;
    },
  ) {
    if (wantsJson) {
      return res.status(statusCode).json(payload);
    }
    const statusColor = payload.valid ? '#146C43' : statusCode === 200 ? '#9A3412' : '#B91C1C';
    const badgePill = (label: string, ok: boolean) =>
      `<span class="badge ${ok ? 'ok' : 'no'}">${ok ? '&#10003;' : '&#10005;'} ${escapeHtml(label)}</span>`;

    const badgesHtml = payload.badges
      ? `<div class="badges">
          ${badgePill('Email Verified', payload.badges.emailVerified)}
          ${badgePill(payload.badges.mobileVerified ? 'Mobile Verified' : 'Mobile Not Verified', payload.badges.mobileVerified)}
          ${badgePill('Profile Completed', payload.badges.profileCompleted)}
          ${badgePill('Account Active', payload.badges.accountActive)}
        </div>`
      : '';

    const cleanPhone = payload.publicPhone ? payload.publicPhone.trim() : '';
    const contactHtml = cleanPhone
      ? `<div class="section">
          <h3>Verified Contact</h3>
          <div class="meta"><strong>Mobile:</strong> ${escapeHtml(cleanPhone)}</div>
          <div class="actions">
            <a class="btn call" href="tel:${escapeHtml(cleanPhone)}">Call Worker</a>
          </div>
        </div>`
      : '';

    const skillsHtml = payload.skills && payload.skills.length > 0
      ? `<div class="section"><h3>Skills</h3><div class="chips">${payload.skills.map((s) => `<span class="chip">${escapeHtml(s)}</span>`).join('')}</div></div>`
      : '';

    const proofsHtml = payload.publicWorkProofs && payload.publicWorkProofs.length > 0
      ? `<div class="section"><h3>Consented Work Proofs</h3><div class="gallery">${payload.publicWorkProofs.map((u) => `<img src="${escapeHtml(u)}" alt="Work proof" loading="lazy" />`).join('')}</div></div>`
      : '';

    const html = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>WORKVAYA Digital ID Verification</title>
  <style>
    body { margin: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; background: #F4F5F7; color: #1A1C20; padding: 16px; }
    .card { max-width: 480px; margin: 12px auto; background: #FFFFFF; border-radius: 20px; overflow: hidden; box-shadow: 0 10px 30px rgba(17,24,39,0.08); }
    .header { background: linear-gradient(135deg, #2D112B, #4A1942); color: #FFFFFF; padding: 20px; }
    .brand { font-size: 12px; letter-spacing: 1.2px; font-weight: 700; color: #F5C451; }
    .name { font-size: 22px; font-weight: 700; margin: 6px 0 2px; }
    .id { font-family: monospace; font-size: 13px; color: #F5C451; }
    .body { padding: 20px; }
    .status { display: inline-block; padding: 6px 12px; border-radius: 999px; font-weight: 700; font-size: 13px; color: #fff; background: ${statusColor}; margin-bottom: 12px; }
    .meta { font-size: 14px; color: #4B5563; margin: 6px 0; }
    .badges { display: flex; flex-wrap: wrap; gap: 6px; margin: 14px 0; }
    .badge { font-size: 12px; padding: 4px 10px; border-radius: 999px; font-weight: 600; }
    .badge.ok { background: #DCFCE7; color: #166534; }
    .badge.no { background: #F3F4F6; color: #4B5563; }
    .section { margin-top: 14px; }
    .section h3 { font-size: 13px; text-transform: uppercase; letter-spacing: 0.6px; color: #6B7280; margin: 0 0 8px; }
    .chips { display: flex; flex-wrap: wrap; gap: 6px; }
    .chip { background: #EEF2FF; color: #3730A3; padding: 4px 10px; border-radius: 8px; font-size: 13px; font-weight: 600; }
    .gallery { display: grid; grid-template-columns: repeat(2, 1fr); gap: 8px; }
    .gallery img { width: 100%; height: 110px; object-fit: cover; border-radius: 10px; }
    .actions { display: flex; gap: 10px; margin-top: 10px; flex-wrap: wrap; }
    .btn { display: inline-block; padding: 10px 14px; border-radius: 10px; font-size: 13px; font-weight: 700; text-decoration: none; color: #fff; }
    .btn.call { background: #2D112B; }
    .avatar { width: 64px; height: 64px; border-radius: 50%; object-fit: cover; border: 2px solid #F5C451; margin-bottom: 8px; }
    .disclaimer { margin-top: 18px; padding-top: 12px; border-top: 1px solid #E5E7EB; font-size: 12px; color: #6B7280; line-height: 1.45; }
  </style>
</head>
<body>
  <div class="card">
    <div class="header">
      <div class="brand">WORKVAYA OFFICIAL DIGITAL ID</div>
      ${payload.avatarUrl ? `<img class="avatar" src="${escapeHtml(payload.avatarUrl)}" alt="Profile photo" />` : ''}
      <div class="name">${escapeHtml(payload.displayName || payload.status)}</div>
      ${payload.workVayaId ? `<div class="id">${escapeHtml(payload.workVayaId)}</div>` : ''}
    </div>
    <div class="body">
      <div class="status">${escapeHtml(payload.status)}</div>
      ${payload.role ? `<div class="meta"><strong>Role:</strong> ${escapeHtml(payload.role)}</div>` : ''}
      ${payload.publicArea ? `<div class="meta"><strong>Service Area:</strong> ${escapeHtml(payload.publicArea)}</div>` : ''}
      ${payload.headline ? `<div class="meta">${escapeHtml(payload.headline)}</div>` : ''}
      ${payload.experience ? `<div class="meta"><strong>Experience:</strong> ${escapeHtml(payload.experience)}</div>` : ''}
      ${payload.completedJobs !== null && payload.completedJobs !== undefined ? `<div class="meta"><strong>Completed Jobs:</strong> ${payload.completedJobs}</div>` : ''}
      ${payload.rating !== null && payload.rating !== undefined ? `<div class="meta"><strong>Rating:</strong> ${payload.rating}</div>` : ''}
      ${payload.joinedAt ? `<div class="meta"><strong>Member Since:</strong> ${escapeHtml(payload.joinedAt.slice(0, 10))}</div>` : ''}
      ${payload.message ? `<div class="meta">${escapeHtml(payload.message)}</div>` : ''}
      ${badgesHtml}
      ${skillsHtml}
      ${contactHtml}
      ${proofsHtml}
      <div class="disclaimer">
        This QR code verifies WorkVaya account status only. It does not verify the physical identity of the person presenting the QR code.
      </div>
    </div>
  </div>
</body>
</html>`;
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    res.setHeader('Cache-Control', 'no-store');
    return res.status(statusCode).send(html);
  }
}
