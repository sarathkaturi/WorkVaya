import {
  BadRequestException,
  Body,
  ConflictException,
  Controller,
  ForbiddenException,
  Get,
  Header,
  Headers,
  NotFoundException,
  Param,
  Patch,
} from '@nestjs/common';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';
import { isValidIndianMobile, normalizeIndianMobile } from '../marketplace/marketplace-data';
import { PrismaService } from '../prisma/prisma.service';

const ELIGIBLE_BOOKING_STATUSES = new Set(['ACCEPTED', 'PROVIDER_ARRIVING', 'IN_PROGRESS']);

@Controller()
export class ContactController {
  constructor(
    private readonly prisma: PrismaService,
    private readonly auth: MarketplaceAuth,
  ) {}

  @Get('me/contact')
  @Header('Cache-Control', 'private, no-store')
  async getMyContact(@Headers('authorization') h: string) {
    const user = await this.auth.user(h);
    return {
      phone: user.phone || '',
      mobileVerified: Boolean(user.phoneVerifiedAt && user.phone),
      bookingContactConsent: Boolean(user.bookingContactConsent),
      publicQrContactConsent: Boolean(user.publicQrContactConsent),
    };
  }

  @Patch('me/contact')
  @Header('Cache-Control', 'private, no-store')
  async updateMyContact(
    @Headers('authorization') h: string,
    @Body() body: Record<string, unknown>,
  ) {
    const user = await this.auth.user(h);
    const data: {
      phone?: string;
      phoneVerifiedAt?: null;
      bookingContactConsent?: boolean;
      publicQrContactConsent?: boolean;
    } = {};
    if (body.phone !== undefined) {
      const normalized = normalizeIndianMobile(body.phone);
      if (!normalized) {
        throw new BadRequestException('Enter a valid 10-digit Indian mobile number (+91).');
      }
      if (normalized !== user.phone) {
        const existing = await this.prisma.user.findUnique({ where: { phone: normalized } });
        if (existing && existing.id !== user.id) {
          throw new ConflictException('This mobile number is already associated with another account.');
        }
        data.phone = normalized;
        // Manual entry never marks a number as verified; OTP verification sets phoneVerifiedAt.
        data.phoneVerifiedAt = null;
      }
    }
    if (body.bookingContactConsent !== undefined) {
      if (typeof body.bookingContactConsent !== 'boolean') {
        throw new BadRequestException('bookingContactConsent must be a boolean.');
      }
      data.bookingContactConsent = body.bookingContactConsent;
    }
    if (body.publicQrContactConsent !== undefined) {
      if (typeof body.publicQrContactConsent !== 'boolean') {
        throw new BadRequestException('publicQrContactConsent must be a boolean.');
      }
      data.publicQrContactConsent = body.publicQrContactConsent;
    }
    const updated = Object.keys(data).length > 0
      ? await this.prisma.user.update({ where: { id: user.id }, data })
      : user;
    return {
      phone: updated.phone || '',
      mobileVerified: Boolean(updated.phoneVerifiedAt && updated.phone),
      bookingContactConsent: Boolean(updated.bookingContactConsent),
      publicQrContactConsent: Boolean(updated.publicQrContactConsent),
    };
  }

  @Get('bookings/:id/contact')
  @Header('Cache-Control', 'private, no-store')
  async getBookingContact(
    @Headers('authorization') h: string,
    @Param('id') id: string,
  ) {
    const actor = await this.auth.user(h);
    const row = await this.prisma.booking.findUnique({
      where: { id },
      include: {
        user: {
          select: {
            id: true,
            name: true,
            phone: true,
            phoneVerifiedAt: true,
            bookingContactConsent: true,
            isSuspended: true,
          },
        },
        provider: {
          select: {
            id: true,
            name: true,
            phone: true,
            phoneVerifiedAt: true,
            bookingContactConsent: true,
            isSuspended: true,
          },
        },
      },
    });
    if (!row) {
      throw new NotFoundException('Booking not found.');
    }
    const isCustomer = row.userId === actor.id;
    const isProvider = row.providerId === actor.id;
    if (!isCustomer && !isProvider) {
      throw new ForbiddenException('You are not authorized to access contact details for this booking.');
    }
    if (!ELIGIBLE_BOOKING_STATUSES.has(row.status.toUpperCase())) {
      throw new ForbiddenException('Contact details are only available while a booking is accepted or in progress.');
    }

    const selfParty = isCustomer ? row.user : row.provider;
    const otherParty = isCustomer ? row.provider : row.user;

    if (!isValidIndianMobile(selfParty.phone)) {
      throw new ForbiddenException('Save a valid 10-digit Indian mobile number in Profile before accessing booking contact details.');
    }
    if (!selfParty.bookingContactConsent) {
      throw new ForbiddenException('Enable booking contact sharing in Profile before accessing booking contact details.');
    }
    if (otherParty.isSuspended || !isValidIndianMobile(otherParty.phone) || !otherParty.bookingContactConsent) {
      throw new ForbiddenException('The other party has not enabled booking contact sharing.');
    }

    return {
      bookingId: row.id,
      status: row.status.toUpperCase(),
      otherRole: isCustomer ? 'WORKER' : 'CUSTOMER',
      name: otherParty.name,
      phone: otherParty.phone,
      callUri: `tel:${otherParty.phone}`,
      address: isProvider ? row.address : '',
    };
  }
}
