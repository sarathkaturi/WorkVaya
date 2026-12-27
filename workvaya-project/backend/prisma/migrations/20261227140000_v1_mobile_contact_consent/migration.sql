-- AlterTable
ALTER TABLE "users" ADD COLUMN     "booking_contact_consent" BOOLEAN NOT NULL DEFAULT false,
ADD COLUMN     "public_qr_contact_consent" BOOLEAN NOT NULL DEFAULT false;
