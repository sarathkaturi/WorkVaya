import { Body, Controller, Get, Headers, Patch } from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { IsBoolean, IsOptional } from 'class-validator';
import { PrismaService } from '../prisma/prisma.service';
import { resolveBearerSession } from '../common/auth-session.util';
import { NotificationPreferencesService } from './notification-preferences.service';

class UpdateNotificationPreferencesDto {
  @IsOptional()
  @IsBoolean()
  emailOrders?: boolean;

  @IsOptional()
  @IsBoolean()
  emailReminders?: boolean;

  @IsOptional()
  @IsBoolean()
  emailAnnouncements?: boolean;

  @IsOptional()
  @IsBoolean()
  smsOrders?: boolean;

  @IsOptional()
  @IsBoolean()
  pushOrders?: boolean;

  @IsOptional()
  @IsBoolean()
  pushReminders?: boolean;

  @IsOptional()
  @IsBoolean()
  inAppAll?: boolean;

  // Accepted harmlessly if client sends them, but ALWAYS forced true server-side.
  @IsOptional()
  @IsBoolean()
  securityAlertsEmail?: boolean;

  @IsOptional()
  @IsBoolean()
  securityAlertsSms?: boolean;

  @IsOptional()
  @IsBoolean()
  securityAlertsInApp?: boolean;
}

@ApiTags('notification-preferences')
@ApiBearerAuth()
@Controller('notification-preferences')
export class NotificationPreferencesController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly prefsService: NotificationPreferencesService,
  ) {}

  @Get()
  @ApiOperation({ summary: 'Read user notification preferences (security alerts always stay enabled)' })
  async getPreferences(@Headers('authorization') authHeader?: string) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    return this.prefsService.getForUser(session.user.id);
  }

  @Patch()
  @ApiOperation({ summary: 'Update user notification channel preferences; security alerts cannot be turned off' })
  async updatePreferences(
    @Headers('authorization') authHeader: string | undefined,
    @Body() dto: UpdateNotificationPreferencesDto,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    return this.prefsService.updateForUser(session.user.id, {
      emailOrders: dto.emailOrders,
      emailReminders: dto.emailReminders,
      emailAnnouncements: dto.emailAnnouncements,
      smsOrders: dto.smsOrders,
      pushOrders: dto.pushOrders,
      pushReminders: dto.pushReminders,
      inAppAll: dto.inAppAll,
    });
  }
}
