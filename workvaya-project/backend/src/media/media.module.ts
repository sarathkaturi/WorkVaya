import { Module } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { MediaController } from './media.controller';
import { MediaService } from './media.service';
import { PrivateStorageService } from './storage.service';

@Module({
  controllers: [MediaController],
  providers: [PrismaService, PrivateStorageService, MediaService],
  exports: [MediaService, PrivateStorageService],
})
export class MediaModule {}
