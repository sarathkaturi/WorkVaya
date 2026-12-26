import { Controller, Get, ServiceUnavailableException } from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import { PrismaService } from '../prisma/prisma.service';

@ApiTags('health')
@Controller('health')
export class HealthController {
  constructor(private readonly prisma: PrismaService) {}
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
    return { status: 'ready', database: 'connected', version: '1.0.0', firebaseConfigured: !!process.env.FIREBASE_WEB_API_KEY, paymentsEnabled: false };
  }
}
