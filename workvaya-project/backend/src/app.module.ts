import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { PrismaService } from './prisma/prisma.service';
import { MarketplaceAuth } from './marketplace/marketplace-auth';
import { HealthController } from './health/health.controller';
import { CategoriesController } from './categories/categories.controller';
import { ServicesController } from './services/services.controller';
import { BookingsController } from './bookings/bookings.controller';
import { PaymentsController } from './payments/payments.controller';
import { DigitalIdController } from './digital-id/digital-id.controller';
import { MediaModule } from './media/media.module';

@Module({
  imports: [ConfigModule.forRoot({ isGlobal: true }), MediaModule],
  controllers: [HealthController, CategoriesController, ServicesController, BookingsController, PaymentsController, DigitalIdController],
  providers: [PrismaService, MarketplaceAuth],
})
export class AppModule {}
