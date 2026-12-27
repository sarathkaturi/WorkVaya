-- AlterTable
ALTER TABLE "users" ADD COLUMN     "market_availability" TEXT NOT NULL DEFAULT 'UNKNOWN',
ADD COLUMN     "market_lat" DOUBLE PRECISION,
ADD COLUMN     "market_lon" DOUBLE PRECISION;

-- AlterTable
ALTER TABLE "service_requirements" ADD COLUMN     "category" TEXT NOT NULL DEFAULT 'OTHER',
ADD COLUMN     "photo_ids" JSONB NOT NULL DEFAULT '[]',
ADD COLUMN     "radius_km" INTEGER NOT NULL DEFAULT 25,
ADD COLUMN     "request_lat" DOUBLE PRECISION,
ADD COLUMN     "request_lon" DOUBLE PRECISION,
ADD COLUMN     "selected_worker" TEXT;

-- AlterTable
ALTER TABLE "requirement_responses" ADD COLUMN     "available_date" TEXT NOT NULL DEFAULT '',
ADD COLUMN     "available_time" TEXT NOT NULL DEFAULT '',
ADD COLUMN     "duration" TEXT NOT NULL DEFAULT '',
ADD COLUMN     "message" TEXT NOT NULL DEFAULT '',
ADD COLUMN     "offered_price" DOUBLE PRECISION;