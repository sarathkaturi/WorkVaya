import {
  BadRequestException,
  Body,
  Controller,
  Delete,
  Get,
  Headers,
  Optional,
  Param,
  Patch,
  Post,
  Query,
  Res,
  ServiceUnavailableException,
  UnauthorizedException,
  UploadedFile,
  UseInterceptors,
} from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBearerAuth, ApiConsumes, ApiOperation, ApiTags } from '@nestjs/swagger';
import { AccountType, MediaPurpose, MediaVisibility } from '@prisma/client';
import { Response } from 'express';
import { createHash } from 'crypto';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';
import { PrismaService } from '../prisma/prisma.service';
import { AuthPrincipal, MediaService } from './media.service';

@ApiTags('media')
@Controller()
export class MediaController {
  constructor(
    private readonly mediaService: MediaService,
    private readonly prisma: PrismaService,
    @Optional() private readonly marketplaceAuth?: MarketplaceAuth,
  ) {}

  private async resolvePrincipal(authHeader?: string): Promise<AuthPrincipal> {
    if (process.env.MEDIA_ENABLED !== 'true') {
      throw new ServiceUnavailableException('Media storage is disabled in WorkVaya V1.');
    }
    if (!authHeader || !authHeader.startsWith('Bearer ')) {
      throw new UnauthorizedException('Missing Bearer session token.');
    }
    const token = authHeader.slice('Bearer '.length).trim();
    if (!token) throw new UnauthorizedException('Invalid session token.');

    // Firebase ID tokens are 3-part JWTs authenticated via MarketplaceAuth.
    if (token.split('.').length === 3 && this.marketplaceAuth) {
      const user = await this.marketplaceAuth.user(authHeader);
      return {
        userId: user.id,
        accountType: user.accountType as AccountType,
        staffProfile: user.staffProfile,
      };
    }

    const tokenHash = createHash('sha256').update(token).digest('hex');
    const session = await this.prisma.userSession.findUnique({
      where: { tokenHash },
      include: { user: true },
    });
    if (!session || session.revokedAt || session.expiresAt.getTime() < Date.now()) {
      throw new UnauthorizedException('Session expired or revoked.');
    }
    if (session.user.isSuspended) {
      throw new UnauthorizedException('Account suspended.');
    }
    return {
      userId: session.user.id,
      accountType: session.user.accountType as AccountType,
      staffProfile: session.user.staffProfile,
    };
  }

  @Post('media/upload')
  @ApiBearerAuth()
  @ApiConsumes('multipart/form-data')
  @ApiOperation({ summary: 'Upload an image into private object storage with server-side validation' })
  @UseInterceptors(
    FileInterceptor('file', {
      limits: { fileSize: 15 * 1024 * 1024 },
    }),
  )
  async upload(
    @Headers('authorization') authHeader: string | undefined,
    @Headers('idempotency-key') idempotencyKey: string | undefined,
    @UploadedFile() file: Express.Multer.File,
    @Body('entityRef') entityRef: string,
    @Body('purpose') purposeRaw: string,
    @Body('visibility') visibilityRaw?: string,
    @Body('categoryId') categoryId?: string,
    @Body('sha256Hash') sha256Hash?: string,
    @Body('aiAnalysisOptIn') aiAnalysisOptIn?: string,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    if (!file || !file.buffer) {
      throw new BadRequestException('Image file field "file" is required.');
    }
    if (!entityRef || entityRef.trim().length < 2) {
      throw new BadRequestException('Valid entityRef is required.');
    }
    const purpose = MediaPurpose[purposeRaw as keyof typeof MediaPurpose];
    if (!purpose) {
      throw new BadRequestException(`Unsupported media purpose: ${purposeRaw}`);
    }
    const requestedVisibility = visibilityRaw
      ? MediaVisibility[visibilityRaw as keyof typeof MediaVisibility]
      : undefined;

    return this.mediaService.uploadImage(actor, {
      buffer: file.buffer,
      originalName: file.originalname,
      declaredMime: file.mimetype,
      entityRef: entityRef.trim(),
      purpose,
      requestedVisibility,
      categoryId,
      idempotencyKey,
      sha256Hash,
      aiAnalysisOptIn: aiAnalysisOptIn === 'true',
    });
  }

  @Get('media')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'List authorized media assets for an entity or purpose' })
  async list(
    @Headers('authorization') authHeader: string | undefined,
    @Query('entityRef') entityRef?: string,
    @Query('purpose') purposeRaw?: string,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    const purpose = purposeRaw ? MediaPurpose[purposeRaw as keyof typeof MediaPurpose] : undefined;
    return this.mediaService.listAuthorized(actor, entityRef, purpose);
  }

  @Get('media/:mediaId/url')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Mint short-lived signed download URLs after ownership/RBAC check' })
  async getSignedUrl(
    @Headers('authorization') authHeader: string | undefined,
    @Param('mediaId') mediaId: string,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    return this.mediaService.mintSignedUrl(actor, mediaId);
  }

  @Get('media/:mediaId/download')
  @ApiOperation({ summary: 'Stream media using verified short-lived HMAC signed link (enforces public/private visibility)' })
  async downloadSigned(
    @Param('mediaId') mediaId: string,
    @Query('variant') variant = 'optimized',
    @Query('exp') exp = '',
    @Query('sig') sig = '',
    @Headers('authorization') authHeader: string | undefined,
    @Res() res: Response,
  ) {
    if (process.env.MEDIA_ENABLED !== 'true') {
      throw new ServiceUnavailableException('Media storage is disabled in WorkVaya V1.');
    }
    const actor = authHeader ? await this.resolvePrincipal(authHeader) : undefined;
    const { buffer, mimeType } = await this.mediaService.readSignedBinary(mediaId, variant, exp, sig, actor);
    res.setHeader('Content-Type', mimeType);
    res.setHeader('Cache-Control', 'private, no-store');
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.send(buffer);
  }

  @Patch('media/:mediaId/visibility')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Toggle public visibility of an owned recent work proof photo' })
  async updateVisibility(
    @Headers('authorization') authHeader: string | undefined,
    @Param('mediaId') mediaId: string,
    @Body('isPublic') isPublic: boolean,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    return this.mediaService.updateVisibility(actor, mediaId, Boolean(isPublic));
  }

  @Delete('media/:mediaId')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Delete a media asset respecting ownership and retention policies' })
  async remove(
    @Headers('authorization') authHeader: string | undefined,
    @Param('mediaId') mediaId: string,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    return this.mediaService.deleteMedia(actor, mediaId);
  }

  @Patch('users/me/avatar')
  @ApiBearerAuth()
  @ApiOperation({ summary: 'Bind or clear the authenticated user profile photo (public-safe only)' })
  async updateAvatar(
    @Headers('authorization') authHeader: string | undefined,
    @Body('mediaId') mediaId: string | null,
  ) {
    const actor = await this.resolvePrincipal(authHeader);
    return this.mediaService.updateProfileAvatar(actor, mediaId);
  }
}
