import { BadRequestException, ForbiddenException } from '@nestjs/common';
import { Booking, ServiceListing, User } from '@prisma/client';
export function normalizeIndianMobile(raw: unknown): string | null {
  if (typeof raw !== 'string') return null;
  const trimmed = raw.trim().replace(/[\s-]/g, '');
  const digits = trimmed.startsWith('+91') ? trimmed.slice(3) : trimmed;
  if (!/^[6-9]\d{9}$/.test(digits)) return null;
  return `+91${digits}`;
}

export function isValidIndianMobile(raw: unknown): boolean {
  return normalizeIndianMobile(raw) !== null;
}

export function requireMobileAndBookingConsent(user: User, action = 'continue') {
  if (!isValidIndianMobile(user.phone)) {
    throw new ForbiddenException(`Save a valid 10-digit Indian mobile number (+91) in Profile before you can ${action}.`);
  }
  if (!user.bookingContactConsent) {
    throw new ForbiddenException(`Enable "Share contact details during accepted bookings" in Profile before you can ${action}.`);
  }
}
export function required(value:unknown, label:string, max=200):string {
  if(typeof value!=='string'||!value.trim()||value.trim().length>max) throw new BadRequestException('Invalid '+label);
  return value.trim();
}
export function optional(value:unknown, max=500):string {
  return value == null || value === '' ? '' : required(value,'text',max);
}
export function price(value:unknown):number {
  if(typeof value!=='number'||!Number.isFinite(value)||value<=0||value>1000000||Math.abs(value*100-Math.round(value*100))>0.00001) throw new BadRequestException('Enter a valid INR amount.');
  return value;
}
export function istNow(nowMs = Date.now()): { date: string; minutes: number } {
  const ist = new Date(nowMs + 330 * 60 * 1000);
  const y = ist.getUTCFullYear();
  const m = String(ist.getUTCMonth() + 1).padStart(2, '0');
  const d = String(ist.getUTCDate()).padStart(2, '0');
  return {
    date: `${y}-${m}-${d}`,
    minutes: ist.getUTCHours() * 60 + ist.getUTCMinutes(),
  };
}

export function validateScheduleDate(date: unknown, nowMs = Date.now()): string {
  const d = required(date, 'date', 10);
  if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) {
    throw new BadRequestException('Select a valid date (YYYY-MM-DD).');
  }
  const [y, m, day] = d.split('-').map(Number);
  const probe = new Date(Date.UTC(y, m - 1, day));
  if (probe.getUTCFullYear() !== y || probe.getUTCMonth() !== m - 1 || probe.getUTCDate() !== day) {
    throw new BadRequestException('Select a valid calendar date.');
  }
  const today = istNow(nowMs).date;
  if (d < today) {
    throw new BadRequestException('Previous dates cannot be selected.');
  }
  return d;
}

export function schedule(date: unknown, time: unknown, nowMs = Date.now()) {
  const d = validateScheduleDate(date, nowMs);
  const t = required(time, 'time', 5);
  const m = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(t);
  if (!m) {
    throw new BadRequestException('Select a valid appointment time (HH:mm).');
  }
  const minutes = Number(m[1]) * 60 + Number(m[2]);
  if (minutes < 9 * 60 || minutes > 21 * 60) {
    throw new BadRequestException('Appointment time must be between 09:00 AM and 09:00 PM IST.');
  }
  const now = istNow(nowMs);
  if (d === now.date && minutes <= now.minutes) {
    throw new BadRequestException('Select a future appointment time for today (IST).');
  }
  return { date: d, time: t };
}

export function optionalSchedule(date: unknown, time: unknown, nowMs = Date.now()) {
  const d = validateScheduleDate(date, nowMs);
  if (time === undefined || time === null || String(time).trim() === '') {
    return { date: d, time: '' };
  }
  return schedule(d, time, nowMs);
}
const categories=['HOME_SERVICES','ELECTRICAL_REPAIR','PLUMBING_REPAIR','CARPENTRY','PAINTING','AC_APPLIANCE','TRANSPORTATION','CLEANING','MECHANIC','PHOTOGRAPHY','COMPUTER_REPAIR','PROFESSIONAL','EDUCATION','HEALTH_WELLNESS','OTHER'];
export function category(value:unknown):string { return typeof value==='string'&&categories.includes(value)?value:'OTHER'; }
export function listing(row:ServiceListing & {provider:Pick<User,'name'>}, photoUrls: string[] = []) {
  return {id:row.id,title:row.title,category:category(row.category),description:row.description,price:row.price,
    pricingType:row.pricingType, rating:0,reviewCount:0,providerId:row.providerId,providerName:row.provider.name,
    providerVerified:false,location:row.location,distanceKm:0,estimatedDuration:row.estimatedDuration,isApproved:row.isActive,photoPaths:photoUrls};
}
export function booking(row:Booking & {user:Pick<User,'name'>}) {
  return {id:row.id,serviceId:row.serviceId,serviceTitle:row.serviceTitle,customerId:row.userId,customerName:row.user.name,
    providerId:row.providerId,providerName:row.providerName,amount:row.amount,status:row.status.toUpperCase(),date:row.date,time:row.time,
    address:row.status==='SCHEDULED'||row.status==='CANCELLED'?'':row.address,notes:row.notes??'',paymentId:row.paymentId??'',paymentMethod:row.paymentMethod,invoiceNumber:row.invoiceNumber,isQuotationRequest:false};
}
export function transition(current:string,next:string,isProvider:boolean,isCustomer:boolean):boolean {
  if(next==='CANCELLED') return (isProvider||isCustomer)&&['SCHEDULED','ACCEPTED'].includes(current);
  return isProvider&&({SCHEDULED:'ACCEPTED',ACCEPTED:'PROVIDER_ARRIVING',PROVIDER_ARRIVING:'IN_PROGRESS',IN_PROGRESS:'COMPLETED'} as Record<string,string>)[current]===next;
}
