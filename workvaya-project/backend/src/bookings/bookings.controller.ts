import { Body, Controller, Get, Headers, Post, Patch, Param, BadRequestException, NotFoundException, ForbiddenException, ConflictException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';
import { booking, optional, required, schedule, transition, requireMobileAndBookingConsent } from '../marketplace/marketplace-data';
import { randomUUID } from 'crypto';
@Controller()
export class BookingsController {
  constructor(private readonly prisma:PrismaService,private readonly auth:MarketplaceAuth){}
  @Get('bookings')
  async get(@Headers('authorization') h:string) {
    const u=await this.auth.user(h);
    return (await this.prisma.booking.findMany({where:{OR:[{userId:u.id},{providerId:u.id}]},include:{user:{select:{name:true}}},orderBy:{createdAt:'desc'},take:250})).map(booking);
  }
  @Post('bookings')
  async create(@Headers('authorization') h:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h);
    requireMobileAndBookingConsent(u, 'book a service');
    const key=u.id+':'+required(b.requestId,'request ID',100);
    const old=await this.prisma.booking.findUnique({where:{requestKey:key},include:{user:{select:{name:true}}}});
    if(old)return booking(old);
    const service=await this.prisma.serviceListing.findUnique({where:{id:required(b.serviceId,'service ID')},include:{provider:true}});
    if(!service||!service.isActive||!service.provider.providerEnabled||service.provider.isSuspended)throw new NotFoundException('Service unavailable.');
    if(service.providerId===u.id)throw new BadRequestException('You cannot book your own service.');
    const when=schedule(b.date,b.time);
    const row=await this.prisma.$transaction(async tx=>{
      const row=await tx.booking.create({data:{userId:u.id,serviceId:service.id,serviceTitle:service.title,providerId:service.providerId,
        providerName:service.provider.name,amount:service.price,status:'SCHEDULED',...when,
        address:required(b.address,'service address',500),notes:optional(b.notes),paymentMethod:'UNPAID',invoiceNumber:'WVY-'+randomUUID(),requestKey:key},
        include:{user:{select:{name:true}}}});
      await tx.inAppNotification.create({data:{userId:row.providerId,orderRef:row.id,eventType:'BOOKING',title:'New service request',body:row.serviceTitle}});
      return row;
    });
    return booking(row);
  }
  @Patch('bookings/:id/status')
  async status(@Headers('authorization') h:string,@Param('id') id:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h); const row=await this.prisma.booking.findUnique({where:{id}});
    if(!row)throw new NotFoundException('Booking not found.');
    if(row.userId!==u.id&&row.providerId!==u.id)throw new ForbiddenException();
    const next=required(b.status,'status',30).toUpperCase();
    if (next === 'ACCEPTED') {
      requireMobileAndBookingConsent(u, 'accept an appointment');
    }
    if(!transition(row.status,next,row.providerId===u.id,row.userId===u.id))throw new BadRequestException('Invalid booking status transition.');
    return this.prisma.$transaction(async tx=>{
      if(next==='CANCELLED'){
        await tx.$queryRaw`SELECT id FROM bookings WHERE id=${id} FOR UPDATE`;
        const payment=await tx.directPayment.findUnique({where:{bookingId:id}});
        if(payment && payment.state!=='OPEN')throw new ConflictException('Resolve the payment with the worker before cancellation.');
      }
      const result=await tx.booking.updateMany({where:{id,status:row.status},data:{status:next}});
      if(result.count!==1)throw new ConflictException('Booking changed. Refresh and retry.');
      const updated=await tx.booking.findUniqueOrThrow({where:{id},include:{user:{select:{name:true}}}});
      await tx.inAppNotification.create({data:{userId:row.providerId===u.id?row.userId:row.providerId,orderRef:id,eventType:'BOOKING',title:'Booking status updated',body:row.serviceTitle+': '+next}});
      return booking(updated);
    });
  }
  @Post('cart/checkout')
  async cart(){throw new BadRequestException('Cart checkout is disabled in Beta-1. Book an individual published service.');}
  @Get('marketplace/notifications')
  async notifications(@Headers('authorization') h:string){
    const u=await this.auth.user(h);
    return this.prisma.inAppNotification.findMany({where:{userId:u.id},orderBy:{createdAt:'desc'},take:100});
  }
}
