import {
  Controller,
  Get,
  Headers,
  Param,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { DeliveryStatus, NotificationChannel } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { assertPlatformStaff, resolveBearerSession } from '../common/auth-session.util';
import { NotificationLogsService } from './notification-logs.service';

@ApiTags('notification-logs')
@ApiBearerAuth()
@Controller('notification-logs')
export class NotificationLogsController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly logsService: NotificationLogsService,
  ) {}

  @Get('me')
  @ApiOperation({ summary: 'Get authenticated user notification delivery logs (recipients masked)' })
  async myLogs(
    @Headers('authorization') authHeader?: string,
    @Query('limit') limit?: string,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    const parsedLimit = limit ? Number.parseInt(limit, 10) : 50;
    const logs = await this.logsService.listForUser(
      session.user.id,
      Number.isFinite(parsedLimit) ? parsedLimit : 50,
    );
    return { logs };
  }

  @Get()
  @ApiOperation({ summary: 'PLATFORM_STAFF: list platform notification delivery logs' })
  async allLogs(
    @Headers('authorization') authHeader?: string,
    @Query('status') status?: DeliveryStatus,
    @Query('channel') channel?: NotificationChannel,
    @Query('limit') limit?: string,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    assertPlatformStaff(session.user.accountType);
    const parsedLimit = limit ? Number.parseInt(limit, 10) : 100;
    const validStatuses = new Set<string>(Object.values(DeliveryStatus));
    const validChannels = new Set<string>(Object.values(NotificationChannel));
    const logs = await this.logsService.listAll(
      status && validStatuses.has(status) ? status : undefined,
      channel && validChannels.has(channel) ? channel : undefined,
      Number.isFinite(parsedLimit) ? parsedLimit : 100,
    );
    return { logs };
  }

  @Post(':id/retry')
  @ApiOperation({ summary: 'PLATFORM_STAFF: queue a failed or unconfigured notification log for retry' })
  async retryLog(
    @Headers('authorization') authHeader: string | undefined,
    @Param('id') id: string,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    assertPlatformStaff(session.user.accountType);
    return this.logsService.markRetryAttempt(id, session.user.id);
  }
}
