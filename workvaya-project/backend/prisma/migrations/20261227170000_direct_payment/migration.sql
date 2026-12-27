CREATE TABLE "direct_payments" (
  "booking_id" TEXT PRIMARY KEY REFERENCES "bookings"("id") ON DELETE RESTRICT ON UPDATE CASCADE,
  "reference" TEXT NOT NULL,
  "amount_paise" INTEGER NOT NULL CHECK ("amount_paise" > 0),
  "vpa" TEXT,
  "state" TEXT NOT NULL DEFAULT 'OPEN' CHECK ("state" IN ('OPEN','REPORTED','CONFIRMED')),
  "method" TEXT CHECK ("method" IN ('UPI','CASH')),
  "confirmed_at" TIMESTAMP(3),
  "version" INTEGER NOT NULL DEFAULT 0,
  CHECK (("state" = 'OPEN') = ("method" IS NULL)),
  CHECK (("state" = 'CONFIRMED') = ("confirmed_at" IS NOT NULL)),
  CHECK ("method" IS DISTINCT FROM 'UPI' OR "vpa" IS NOT NULL)
);
CREATE UNIQUE INDEX "direct_payments_reference_key" ON "direct_payments"("reference");
