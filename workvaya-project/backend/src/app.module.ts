import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { PrismaService } from './prisma/prisma.service';
import { HealthController } from './health/health.controller';
import { AuthController } from './auth/auth.controller';
import { CategoriesController } from './categories/categories.controller';
import { MediaModule } from './media/media.module';

@Module({
  imports: [ConfigModule.forRoot({ isGlobal: true }), MediaModule],
  controllers: [HealthController, AuthController, CategoriesController],
  providers: [PrismaService],
})
export class AppModule {}
