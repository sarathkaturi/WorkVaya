import { Controller, Get } from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import { PrismaService } from '../prisma/prisma.service';
import { PrivateStorageService } from '../media/storage.service';

@ApiTags('health')
@Controller('health')
export class HealthController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: PrivateStorageService,
  ) {}

  @Get()
  @ApiOperation({ summary: 'Liveness & core database connectivity check' })
  async check() {
    try {
      await this.prisma.$queryRaw`SELECT 1`;
      return { status: 'ok', database: 'connected', version: '1.0.0' };
    } catch {
      return { status: 'degraded', database: 'unreachable', version: '1.0.0' };
    }
  }

  @Get('ready')
  @ApiOperation({ summary: 'Readiness check covering PostgreSQL, private object storage, and Redis config' })
  async ready() {
    let database = 'unreachable';
    try {
      await this.prisma.$queryRaw`SELECT 1`;
      database = 'connected';
    } catch {
      database = 'unreachable';
    }

    const storageStatus = await this.storage.checkReadiness();
    const redisConfigured = Boolean(process.env.REDIS_URL?.trim());
    const ready = database === 'connected' && storageStatus.writable;

    return {
      status: ready ? 'ready' : 'degraded',
      database,
      storage: storageStatus,
      redis: redisConfigured ? 'configured' : 'not_configured',
      version: '1.0.0',
    };
  }
}
