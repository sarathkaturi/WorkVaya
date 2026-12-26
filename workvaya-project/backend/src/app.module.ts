import { Module } from '@nestjs/common';
import { ConfigModule } from '@nestjs/config';
import { PrismaService } from './prisma/prisma.service';
import { MarketplaceAuth } from './marketplace/marketplace-auth';
import { HealthController } from './health/health.controller';
import { CategoriesController } from './categories/categories.controller';
import { ServicesController } from './services/services.controller';
import { BookingsController } from './bookings/bookings.controller';
import { PaymentsController } from './payments/payments.controller';

// Beta-1 exposes only the Firebase-authenticated marketplace.
// Legacy auth, OTP, media and notification-delivery modules remain in source
// for future integration, but must not be exposed until securely integrated.
@Module({
  imports: [ConfigModule.forRoot({ isGlobal: true })],
  controllers: [HealthController, CategoriesController, ServicesController, BookingsController, PaymentsController],
  providers: [PrismaService, MarketplaceAuth],
})
export class AppModule {}
