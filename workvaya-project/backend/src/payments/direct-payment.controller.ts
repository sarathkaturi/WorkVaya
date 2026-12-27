import { BadRequestException, Body, ConflictException, Controller, ForbiddenException, Get, Header, Headers, NotFoundException, Param, Post } from '@nestjs/common';
import { randomBytes } from 'node:crypto';
import { PrismaService } from '../prisma/prisma.service';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';

const active = ['ACCEPTED','PROVIDER_ARRIVING','IN_PROGRESS','COMPLETED'];
function invalid():never {throw new BadRequestException('Invalid payment action.');}
function changed():never {throw new ConflictException('Payment changed. Refresh before continuing.');}
function denied():never {throw new ForbiddenException('Payment unavailable.');}
export function makeUpi(vpa:string,name:string,ref:string,paise:number){
  const fields={pa:vpa,pn:name.replace(/[\u0000-\u001f\u007f]/g,' ').trim().slice(0,60)||'WorkVaya worker',
    tr:ref,tn:'WorkVaya '+ref,am:(paise/100).toFixed(2),cu:'INR'};
  return 'upi://pay?'+Object.entries(fields).map(([k,v])=>k+'='+encodeURIComponent(v)).join('&');
}
@Controller('direct-pay')
export class DirectPaymentController {
  constructor(private readonly db:PrismaService,private readonly auth:MarketplaceAuth){}
  @Get('history')
  @Header('Cache-Control','private, no-store')
  async history(@Headers('authorization') h:string){
    const user=await this.auth.user(h);
    const where={state:'CONFIRMED',booking:{providerId:user.id}};
    const [total,rows]=await this.db.$transaction([
      this.db.directPayment.aggregate({where,_sum:{amountPaise:true}}),
      this.db.directPayment.findMany({where:{state:'CONFIRMED',booking:{OR:[{providerId:user.id},{userId:user.id}]}},
        select:{reference:true,confirmedAt:true,method:true,amountPaise:true,
          booking:{select:{providerId:true,serviceTitle:true,invoiceNumber:true}}},
        orderBy:{confirmedAt:'desc'},take:100})
    ]);
    return {receivedPaise:total._sum.amountPaise??0,items:rows.map(({booking,...p})=>({...p,
      received:booking.providerId===user.id,service:booking.serviceTitle,invoice:booking.invoiceNumber}))};
  }

  @Post(':id')
  @Header('Cache-Control','private, no-store')
  async act(@Headers('authorization') h:string,@Param('id') id:string,@Body() b:Record<string,unknown>){
    const actor=await this.auth.user(h);
    if(!b || typeof b.action!=='string')invalid();
    const action=b.action;
    const allowed=action==='view'?['action']:['action','version',...(action==='issue'?['vpa']:[])];
    if(Object.keys(b).some(k=>!allowed.includes(k)))invalid();
    return this.db.$transaction(async tx=>{
      // Serialize all payment decisions with booking status changes.
      const match=await tx.$queryRaw<Array<{id:string}>>`SELECT id FROM bookings WHERE id=${id} AND (user_id=${actor.id} OR provider_id=${actor.id}) FOR UPDATE`;
      if(!match.length)throw new NotFoundException();
      const order=await tx.booking.findUniqueOrThrow({where:{id},include:{
        provider:{select:{isSuspended:true}},user:{select:{isSuspended:true}},directPayment:true}});
      const worker=order.providerId===actor.id;
      if(!active.includes(order.status)||order.userId===order.providerId||order.provider.isSuspended||order.user.isSuspended) denied();
      const amountPaise=Math.round(order.amount*100);
      if(!Number.isSafeInteger(amountPaise)||amountPaise<1||amountPaise>100000000||Math.abs(order.amount*100-amountPaise)>0.00001)invalid();
      let p=order.directPayment;
      if(p && p.amountPaise!==amountPaise)changed();
      if((order.paymentId||order.paymentMethod!=='UNPAID') && p?.state!=='CONFIRMED')changed();
      if(action!=='view'){
        if(b.version!==(p?.version??0)||p?.state==='CONFIRMED')changed();
        let title:string;
        const base={bookingId:id,amountPaise,reference:'WV'+randomBytes(12).toString('hex'),version:1};
        if(action==='issue'){
          if(!worker)denied();
          if(p && p.state!=='OPEN')changed();
          if(typeof b.vpa!=='string'||!(/^[A-Za-z0-9][A-Za-z0-9._-]{1,99}@[A-Za-z][A-Za-z0-9.-]{1,63}$/).test(b.vpa))invalid();
          const vpa=b.vpa;
          p=await tx.directPayment.upsert({where:{bookingId:id},create:{...base,vpa},
            update:{vpa,reference:base.reference,version:{increment:1}}});
          title='UPI payment request ready';
        }else if(action==='upi'||action==='cash'){
          if(worker)denied();
          if((p && p.state!=='OPEN')||(action==='upi'&&!p?.vpa))changed();
          const method=action==='cash'?'CASH':'UPI';
          p=await tx.directPayment.upsert({where:{bookingId:id},create:{...base,vpa:p?.vpa,method,state:'REPORTED'},
            update:{state:'REPORTED',method,version:{increment:1}}});
          title='Customer reports payment. Check receipt';
        }else if(action==='confirm'||action==='decline'){
          if(!worker)denied();
          if(p?.state!=='REPORTED'||!p.method)changed();
          if(action==='confirm'){
            await tx.booking.update({where:{id},data:{paymentMethod:p.method,paymentId:p.reference}});
            p=await tx.directPayment.update({where:{bookingId:id},data:{state:'CONFIRMED',confirmedAt:new Date(),version:{increment:1}}});
            title='Payment confirmed by worker';
          }else{
            p=await tx.directPayment.update({where:{bookingId:id},data:{state:'OPEN',method:null,version:{increment:1}}});
            title='Worker could not confirm receipt. Check before paying again';
          }
        }else invalid();
        await tx.inAppNotification.create({data:{userId:worker?order.userId:order.providerId,orderRef:id,
          eventType:'PAYMENT',title,body:'INR '+(amountPaise/100).toFixed(2)+' • '+order.serviceTitle}});
      }
      const vpa=p?.state==='OPEN' ? p.vpa : null;
      return {worker,amountPaise,service:order.serviceTitle,payee:order.providerName,invoice:order.invoiceNumber,
        reference:p?.reference,version:p?.version??0,state:p?.state??'OPEN',method:p?.method,confirmedAt:p?.confirmedAt,
        vpa,upiUri:vpa&&p?makeUpi(vpa,order.providerName,p.reference,amountPaise):null};
    });
  }
}
