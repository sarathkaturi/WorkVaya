import { BadRequestException } from '@nestjs/common';
import { Booking, ServiceListing, User } from '@prisma/client';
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
export function schedule(date:unknown,time:unknown) {
  const d=required(date,'date',10), t=required(time,'time',5);
  const parsed=new Date(d+'T'+t+':00+05:30');
  if(!/^\d{4}-\d{2}-\d{2}$/.test(d)||!/^([01]\d|2[0-3]):[0-5]\d$/.test(t)||!Number.isFinite(parsed.getTime())||
     new Date(d+'T12:00:00Z').toISOString().slice(0,10)!==d||parsed.getTime()<Date.now()-60000) throw new BadRequestException('Select a valid future date and time (IST).');
  return {date:d,time:t};
}
const categories=['HOME_SERVICES','ELECTRICAL_REPAIR','PLUMBING_REPAIR','CARPENTRY','PAINTING','AC_APPLIANCE','TRANSPORTATION','CLEANING','MECHANIC','PHOTOGRAPHY','COMPUTER_REPAIR','PROFESSIONAL','EDUCATION','HEALTH_WELLNESS','OTHER'];
export function category(value:unknown):string { return typeof value==='string'&&categories.includes(value)?value:'OTHER'; }
export function listing(row:ServiceListing & {provider:Pick<User,'name'>}) {
  return {id:row.id,title:row.title,category:category(row.category),description:row.description,price:row.price,
    pricingType:row.pricingType, rating:0,reviewCount:0,providerId:row.providerId,providerName:row.provider.name,
    providerVerified:false,location:row.location,distanceKm:0,estimatedDuration:row.estimatedDuration,isApproved:row.isActive,photoPaths:[]};
}
export function booking(row:Booking & {user:Pick<User,'name'>}) {
  return {id:row.id,serviceId:row.serviceId,serviceTitle:row.serviceTitle,customerId:row.userId,customerName:row.user.name,
    providerId:row.providerId,providerName:row.providerName,amount:row.amount,status:row.status.toUpperCase(),date:row.date,time:row.time,
    address:row.address,notes:row.notes??'',paymentId:'',paymentMethod:'UNPAID',invoiceNumber:row.invoiceNumber,isQuotationRequest:false};
}
export function transition(current:string,next:string,isProvider:boolean,isCustomer:boolean):boolean {
  if(next==='CANCELLED') return (isProvider||isCustomer)&&['SCHEDULED','ACCEPTED'].includes(current);
  return isProvider&&({SCHEDULED:'ACCEPTED',ACCEPTED:'PROVIDER_ARRIVING',PROVIDER_ARRIVING:'IN_PROGRESS',IN_PROGRESS:'COMPLETED'} as Record<string,string>)[current]===next;
}
