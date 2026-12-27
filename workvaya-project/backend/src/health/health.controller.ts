import { Controller, Get, Optional, ServiceUnavailableException } from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import { PrivateStorageService } from '../media/storage.service';
import { PrismaService } from '../prisma/prisma.service';

@ApiTags('health')
@Controller('health')
export class HealthController {
  constructor(
    private readonly prisma: PrismaService,
    @Optional() private readonly storage?: PrivateStorageService,
  ) {}
  @Get()
  @ApiOperation({ summary: 'Core database connectivity check' })
  async check() {
    try {
      await this.prisma.$queryRaw`SELECT 1`;
      return { status: 'ok', database: 'connected', version: '1.0.0' };
    } catch {
      throw new ServiceUnavailableException('Database unavailable');
    }
  }
  @Get('ready')
  async ready() {
    await this.check();
    const mediaEnabled = process.env.MEDIA_ENABLED === 'true';
    const storageStatus = mediaEnabled && this.storage ? await this.storage.checkReadiness() : undefined;
    return {
      status: 'ready',
      database: 'connected',
      version: '1.0.0',
      firebaseConfigured: !!process.env.FIREBASE_WEB_API_KEY,
      paymentsEnabled: false,
      mediaEnabled,
      apiRevision: 'v1-date-only-avatar-1',
      features: { directPaymentRequests: true,  dateOnlyRequests: true, profilePhotoUploadsEnabled: mediaEnabled },
      ...(storageStatus ? { storage: storageStatus } : {}),
    };
  }
}
