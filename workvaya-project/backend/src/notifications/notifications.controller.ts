import {
  Body,
  Controller,
  Get,
  Headers,
  Param,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import { IsEnum, IsNotEmpty, IsOptional, IsString } from 'class-validator';
import { PrismaService } from '../prisma/prisma.service';
import { assertPlatformStaff, resolveBearerSession } from '../common/auth-session.util';
import { NotificationsService } from './notifications.service';
import { OrderEventType } from './order-events';

class DispatchOrderEventDto {
  @IsString()
  @IsNotEmpty()
  orderRef!: string;

  @IsEnum(OrderEventType)
  eventType!: OrderEventType;

  @IsString()
  @IsNotEmpty()
  customerId!: string;

  @IsOptional()
  @IsString()
  partnerId?: string;
}

@ApiTags('notifications')
@ApiBearerAuth()
@Controller('notifications')
export class NotificationsController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly notificationsService: NotificationsService,
  ) {}

  @Get()
  @ApiOperation({ summary: 'List authenticated user in-app notifications and unread count' })
  async listMyNotifications(
    @Headers('authorization') authHeader?: string,
    @Query('limit') limit?: string,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    const parsedLimit = limit ? Number.parseInt(limit, 10) : 50;
    return this.notificationsService.listForUser(
      session.user.id,
      Number.isFinite(parsedLimit) ? parsedLimit : 50,
    );
  }

  @Patch(':id/read')
  @ApiOperation({ summary: 'Mark one owned in-app notification as read' })
  async markRead(
    @Headers('authorization') authHeader: string | undefined,
    @Param('id') id: string,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    return this.notificationsService.markRead(session.user.id, id);
  }

  @Post('read-all')
  @ApiOperation({ summary: 'Mark all owned in-app notifications as read' })
  async markAllRead(@Headers('authorization') authHeader?: string) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    return this.notificationsService.markAllRead(session.user.id);
  }

  @Post('dispatch-order-event')
  @ApiOperation({ summary: 'PLATFORM_STAFF: dispatch an order event across Customer & Service Partner matrix' })
  async dispatchOrderEvent(
    @Headers('authorization') authHeader: string | undefined,
    @Body() dto: DispatchOrderEventDto,
  ) {
    const session = await resolveBearerSession(this.prisma, authHeader);
    assertPlatformStaff(session.user.accountType);
    return this.notificationsService.dispatchOrderEvent({
      orderRef: dto.orderRef,
      eventType: dto.eventType,
      customerId: dto.customerId,
      partnerId: dto.partnerId,
    });
  }
}
