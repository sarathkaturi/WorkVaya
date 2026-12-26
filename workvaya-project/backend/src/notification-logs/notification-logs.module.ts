import { Module } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { NotificationLogsController } from './notification-logs.controller';
import { NotificationLogsService } from './notification-logs.service';

@Module({
  controllers: [NotificationLogsController],
  providers: [PrismaService, NotificationLogsService],
  exports: [NotificationLogsService],
})
export class NotificationLogsModule {}
