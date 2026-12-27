import { randomUUID } from 'crypto';
import { nearby, coordinates, km } from './nearby';
import { Prisma, ServiceRequirement, User } from '@prisma/client';
import { booking } from '../marketplace/marketplace-data';
import { Body, Patch, Delete, ConflictException, StreamableFile, Header, Controller, Get, Headers, Post, Param, BadRequestException, NotFoundException, ForbiddenException } from '@nestjs/common';
import { MediaPurpose, MediaStatus, MediaVisibility } from '@prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';
import { PrivateStorageService } from '../media/storage.service';
import { required, optional, price, schedule, optionalSchedule, category, listing, requireMobileAndBookingConsent } from '../marketplace/marketplace-data';

@Controller('services')
export class ServicesController {
  constructor(
    private readonly prisma:PrismaService,
    private readonly auth:MarketplaceAuth,
    private readonly storage:PrivateStorageService,
  ) {}
  @Post('profile')
  async profile(@Headers('authorization') h:string,@Body() body:Record<string,unknown>) {
    const u=await this.auth.user(h);
    // Self-enrolment is ordinary provider capability only; never platform staff or verified badge.
    const area=optional(body.area,160);
    const skills=Array.isArray(body.skills)?body.skills.slice(0,20).map(s=>required(s,'skill',80)):[];
    const enableProvider = body.enableProvider === true;
    if (enableProvider) {
      requireMobileAndBookingConsent(u, 'activate worker mode');
      if (!u.emailVerifiedAt) {
        throw new BadRequestException('Verified email is required before activating worker mode.');
      }
      if (!u.name || u.name.trim().length < 2) {
        throw new BadRequestException('Full name is required before activating worker mode.');
      }
      const resolvedArea = area || u.publicArea;
      if (!resolvedArea || resolvedArea.trim().length < 2) {
        throw new BadRequestException('Service location is required before activating worker mode.');
      }
      const existingSkills = Array.isArray(u.publicSkills) ? u.publicSkills : [];
      if (skills.length === 0 && existingSkills.length === 0) {
        throw new BadRequestException('At least one skill is required before activating worker mode.');
      }
      if (process.env.MEDIA_ENABLED === 'true') {
        const avatarAsset = u.avatarMediaId
          ? await this.prisma.mediaAsset.findFirst({
              where: {
                id: u.avatarMediaId,
                ownerId: u.id,
                purpose: MediaPurpose.PROFILE_AVATAR,
                visibility: MediaVisibility.PUBLIC_PROFILE,
                status: MediaStatus.ACTIVE,
              },
            })
          : null;
        if (!avatarAsset) {
          throw new BadRequestException('A successfully uploaded profile photograph is required before activating worker mode.');
        }
      }
    }
    const updated=await this.prisma.user.update({where:{id:u.id},data:{
      ...(area?{publicArea:area}:{}),
      ...coordinates(body),
      ...(['AVAILABLE_NOW','OFFLINE','BUSY'].includes(String(body.availability))?{marketAvailability:String(body.availability)}:{}),
      ...(enableProvider?{providerEnabled:true,publicHeadline:optional(body.headline,100),
        publicExperience:optional(body.experience,500),
        ...(skills.length>0?{publicSkills:skills}:{})}:{}),
    }});
    return {id:updated.id,workVayaId:updated.workVayaId,providerEnabled:updated.providerEnabled};
  }
  private async resolveListingPhotoUrls(rawPhotoPaths: unknown): Promise<string[]> {
    if (process.env.MEDIA_ENABLED !== 'true') return [];
    const ids = Array.isArray(rawPhotoPaths)
      ? rawPhotoPaths.map((x) => String(x).trim()).filter(Boolean).slice(0, 6)
      : [];
    if (ids.length === 0) return [];
    const assets = await this.prisma.mediaAsset.findMany({
      where: {
        id: { in: ids },
        status: MediaStatus.ACTIVE,
        visibility: MediaVisibility.PUBLIC_PROFILE,
      },
    });
    const byId = new Map(assets.map((a) => [a.id, a]));
    const apiBase = (process.env.PUBLIC_API_BASE_URL || 'https://workvaya-api.onrender.com/api/v1').trim().replace(/\/+$/, '');
    return ids.flatMap((id) => {
      const a = byId.get(id);
      if (!a) return [];
      const s = this.storage.createSignedDownloadUrl(a.id, 'optimized', 300);
      return [`${apiBase}/media/${a.id}/download?variant=optimized&exp=${s.expiresAtEpochSec}&sig=${s.sig}`];
    });
  }

  @Get()
  async list(@Headers('authorization') h:string) {
    const viewer=await this.auth.user(h);
    const rows = await this.prisma.serviceListing.findMany({where:{isActive:true,provider:{providerEnabled:true,isSuspended:false}},
      include:{provider:{select:{name:true,marketLat:true,marketLon:true,marketAvailability:true,avatarMediaId:true}}},orderBy:{createdAt:'desc'}});
    const avatarIds=rows.flatMap(r=>r.provider.avatarMediaId?[r.provider.avatarMediaId]:[]);
    const avatars=process.env.MEDIA_ENABLED==='true' && avatarIds.length
      ? await this.prisma.mediaAsset.findMany({where:{id:{in:avatarIds},purpose:'PROFILE_AVATAR',status:'ACTIVE',visibility:'PUBLIC_PROFILE'}}):[];
    const base=(process.env.PUBLIC_API_BASE_URL||'https://workvaya-api.onrender.com/api/v1').replace(/\/+$/,'');
    return Promise.all(rows.map(async row=>{
      const avatar=avatars.find(a=>a.id===row.provider.avatarMediaId && a.ownerId===row.providerId);
      const link=avatar && this.storage.createSignedDownloadUrl(avatar.id,'thumb',300);
      const distance=km(viewer,row.provider.marketLat,row.provider.marketLon);
      return {...listing(row, []),
        distanceKm:distance===null?-1:Math.round(distance*10)/10,
        availability:row.provider.marketAvailability,
        avatarUrl:avatar&&link?base+'/media/'+avatar.id+'/download?variant=thumb&exp='+link.expiresAtEpochSec+'&sig='+link.sig:null};
    }));
  }
  @Post()
  async create(@Headers('authorization') h:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h); this.auth.provider(u);
    requireMobileAndBookingConsent(u, 'publish a service');
    const duration=required(b.estimatedDuration,'duration',80);
    const row=await this.prisma.serviceListing.create({data:{providerId:u.id,title:required(b.title,'service name',140),
      category:category(b.category),description:optional(b.description),price:price(b.price),pricingType:'Fixed',
      estimatedDuration:duration,location:required(u.publicArea,'public location',160),photoPaths:[]},include:{provider:{select:{name:true}}}});
    return listing(row, []);
  }
  @Get('public-profile/:id')
  async publicProfile(@Headers('authorization') h:string,@Param('id') id:string) {
    await this.auth.user(h);
    const u=await this.prisma.user.findUnique({where:{id},select:{id:true,workVayaId:true,name:true,publicArea:true,publicHeadline:true,publicExperience:true,publicSkills:true,providerEnabled:true,isSuspended:true,avatarMediaId:true,emailVerifiedAt:true,phoneVerifiedAt:true,identityVerifiedAt:true}});
    if(!u||!u.providerEnabled||u.isSuspended)throw new NotFoundException('Provider unavailable.');
    const completed=await this.prisma.booking.count({where:{providerId:id,status:'COMPLETED'}});
    const mediaEnabled = process.env.MEDIA_ENABLED === 'true';
    const apiBase=(process.env.PUBLIC_API_BASE_URL||'https://workvaya-api.onrender.com/api/v1').trim().replace(/\/+$/,'');
    const publicAvatar = mediaEnabled && u.avatarMediaId
      ? await this.prisma.mediaAsset.findFirst({
          where: {
            id: u.avatarMediaId,
            ownerId: u.id,
            purpose: MediaPurpose.PROFILE_AVATAR,
            visibility: MediaVisibility.PUBLIC_PROFILE,
            status: MediaStatus.ACTIVE,
          },
        })
      : null;
    const avatarUrl=publicAvatar?(() => {
      const s=this.storage.createSignedDownloadUrl(publicAvatar.id,'thumb',300);
      return `${apiBase}/media/${publicAvatar.id}/download?variant=thumb&exp=${s.expiresAtEpochSec}&sig=${s.sig}`;
    })():null;
    const publicWorkProofs: Array<{ mediaId: string; url: string }> = [];
    return {
      id:u.id,
      workVayaId:u.workVayaId,
      name:u.name,
      area:u.publicArea,
      headline:u.publicHeadline,
      experience:u.publicExperience,
      skills:u.publicSkills,
      completed,
      avatarUrl,
      publicWorkProofs,
      emailVerified:Boolean(u.emailVerifiedAt),
      mobileVerified:Boolean(u.phoneVerifiedAt),
      identityVerified:Boolean(u.identityVerifiedAt),
    };
  }
  private async fields(u:User,b:Record<string,unknown>) {
    const when=optionalSchedule(b.preferredDate,b.preferredTime);
    const radius=Number(b.radiusKm??25);
    if(!Number.isInteger(radius)||radius<1||radius>100) throw new BadRequestException('Choose a radius from 1 to 100 km.');
    return {serviceRequired:required(b.serviceRequired,'service',140),category:category(b.category),
      additionalDetails:optional(b.additionalDetails),expectedBudget:price(b.expectedBudget),
      preferredDate:when.date,preferredTime:when.time,location:required(u.publicArea,'area',160),
      requestLat:u.marketLat,requestLon:u.marketLon,radiusKm:radius,photoIds:[]};
  }

  private view(r:ServiceRequirement) {
    const {requestLat,requestLon,...visible}=r;
    return {...visible,createdAt:r.createdAt.toISOString(),responses:[]};
  }

  @Get('requirements')
  async requirements(@Headers('authorization') h:string) {
    const u=await this.auth.user(h);
    const rows=await this.prisma.serviceRequirement.findMany({
      where:{OR:[{customerId:u.id},...(u.providerEnabled?[{status:'open'}]:[])]},
      include:{responses:{include:{provider:{select:{name:true,providerEnabled:true,isSuspended:true}}}}},
      orderBy:{createdAt:'desc'}
    });
    const skills=Array.isArray(u.publicSkills)?u.publicSkills.map(String):[];
    const score=(r:ServiceRequirement)=>skills.some(s=>s.toLowerCase().split(/\s+/)
      .some(w=>w.length>=2 && r.serviceRequired.toLowerCase().includes(w)))?1:0;
    return rows.filter(r=>r.customerId===u.id||nearby(u,r)).sort((a,b)=>score(b)-score(a)).map(r=>{
      const owner=r.customerId===u.id;
      return {...this.view(r),customerName:owner?r.customerName:'Customer',customerId:owner?u.id:'',
        responses:r.responses.filter(x=>(owner||x.providerId===u.id)&&x.provider.providerEnabled&&!x.provider.isSuspended)
          .map(x=>({providerId:x.providerId,providerName:x.provider.name,quoteId:x.id,
            offeredPrice:x.offeredPrice??r.expectedBudget,duration:x.duration,message:x.message,
            availableDate:x.availableDate||r.preferredDate,availableTime:x.availableTime||r.preferredTime}))};
    });
  }

  @Get('requirements/:id/photos/:photoId')
  @Header('Cache-Control','private, no-store')
  async photo(@Headers('authorization') h:string,@Param('id') id:string,@Param('photoId') photoId:string) {
    const u=await this.auth.user(h);
    const r=await this.prisma.serviceRequirement.findUnique({where:{id}});
    if(process.env.MEDIA_ENABLED!=='true'||!r||!(r.customerId===u.id||nearby(u,r)||r.selectedWorker===u.id)
      || !Array.isArray(r.photoIds)||!r.photoIds.includes(photoId)) throw new NotFoundException();
    const a=await this.prisma.mediaAsset.findFirst({where:{id:photoId,ownerId:r.customerId,purpose:'BOOKING_REFERENCE',status:'ACTIVE',visibility:'SCOPED_TRANSACTION'}});
    if(!a)throw new NotFoundException();
    return new StreamableFile(await this.storage.getObject(a.optimizedKey||a.storageKey),{type:a.mimeType});
  }

  @Post('requirements')
  async requirement(@Headers('authorization') h:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h);
    requireMobileAndBookingConsent(u, 'post a service request');
    return this.view(await this.prisma.serviceRequirement.create({
      data:{customerId:u.id,customerName:u.name,...await this.fields(u,b)}
    }));
  }

  // Serialize edits, responses, withdrawals and awards on the same request.
  private async lock(tx:Prisma.TransactionClient,id:string) {
    await tx.$queryRaw`SELECT id FROM service_requirements WHERE id=${id} FOR UPDATE`;
    const r=await tx.serviceRequirement.findUnique({where:{id}});
    if(!r)throw new NotFoundException('Request unavailable.');
    if(r.status!=='open')throw new ConflictException('This request has already closed.');
    return r;
  }

  @Patch('requirements/:id')
  async edit(@Headers('authorization') h:string,@Param('id') id:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h);
    const fields=b.cancel===true?null:await this.fields(u,b);
    return this.prisma.$transaction(async tx=>{
      const r=await this.lock(tx,id);
      if(r.customerId!==u.id)throw new ForbiddenException();
      const replies=await tx.requirementResponse.findMany({where:{requirementId:id}});
      for(const x of replies) await tx.inAppNotification.create({data:{userId:x.providerId,eventType:'BOOKING',
        title:fields?'Request updated. Please quote again.':'Request cancelled',body:r.serviceRequired}});
      await tx.requirementResponse.deleteMany({where:{requirementId:id}});
      await tx.serviceRequirement.update({where:{id},data:fields??{status:'cancelled'}});
      return {ok:true};
    });
  }

  @Post('requirements/:id/respond')
  async respond(@Headers('authorization') h:string,@Param('id') id:string,@Body() b:Record<string,unknown>={}) {
    const u=await this.auth.user(h); this.auth.provider(u);
    requireMobileAndBookingConsent(u, 'submit a quotation');
    return this.prisma.$transaction(async tx=>{
      const r=await this.lock(tx,id);
      if(!nearby(u,r))throw new ForbiddenException('Outside the service area or your own request.');
      const existing=await tx.requirementResponse.findUnique({where:{requirementId_providerId:{requirementId:id,providerId:u.id}}});
      if(existing)throw new ConflictException('You already responded.');
      const when=optionalSchedule(b.availableDate||r.preferredDate,b.availableTime);
      const offer=price(b.offeredPrice??r.expectedBudget);
      await tx.requirementResponse.create({data:{requirementId:id,providerId:u.id,offeredPrice:offer,
        duration:optional(b.duration,80),availableDate:when.date,availableTime:when.time,message:optional(b.message,300)}});
      await tx.inAppNotification.create({data:{userId:r.customerId,eventType:'BOOKING',title:'New quote for '+r.serviceRequired,body:u.name+' · INR '+offer}});
      return {ok:true};
    });
  }

  @Delete('requirements/:id/respond')
  async withdraw(@Headers('authorization') h:string,@Param('id') id:string) {
    const u=await this.auth.user(h);
    return this.prisma.$transaction(async tx=>{
      await this.lock(tx,id);
      await tx.requirementResponse.deleteMany({where:{requirementId:id,providerId:u.id}});
      return {ok:true};
    });
  }

  @Post('requirements/:id/confirm')
  async confirm(@Headers('authorization') h:string,@Param('id') id:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h);
    requireMobileAndBookingConsent(u, 'confirm a booking');
    return this.prisma.$transaction(async tx=>{
      const r=await this.lock(tx,id);
      if(r.customerId!==u.id)throw new ForbiddenException();
      const q=await tx.requirementResponse.findFirst({where:{requirementId:id,id:required(b.quoteId,'quote')},include:{provider:true}});
      if(!q||!nearby(q.provider,r))throw new ConflictException('Quote unavailable. Refresh and try again.');
      const when=schedule(b.date||b.appointmentDate||q.availableDate||r.preferredDate,b.time||b.appointmentTime||q.availableTime||r.preferredTime);
      const amount=q.offeredPrice??r.expectedBudget;
      // A private one-off service keeps the existing booking foreign key intact.
      const svc=await tx.serviceListing.create({data:{providerId:q.providerId,title:r.serviceRequired,
        category:r.category,description:'',price:amount,pricingType:'Fixed',estimatedDuration:q.duration,
        location:r.location,isActive:false}});
      const order=await tx.booking.create({data:{userId:u.id,providerId:q.providerId,providerName:q.provider.name,
        serviceId:svc.id,serviceTitle:r.serviceRequired,amount,...when,status:'ACCEPTED',paymentMethod:'UNPAID',
        requestKey:'requirement:'+id,address:required(b.address,'address',500),notes:r.additionalDetails,
        invoiceNumber:'WVY-'+randomUUID()},include:{user:{select:{name:true}}}});
      await tx.serviceRequirement.update({where:{id},data:{status:'booked',selectedWorker:q.providerId}});
      const replies=await tx.requirementResponse.findMany({where:{requirementId:id}});
      for(const x of replies)await tx.inAppNotification.create({data:{userId:x.providerId,eventType:'BOOKING',
        title:x.providerId===q.providerId?'Quote accepted':'Request closed',body:r.serviceRequired,
        orderRef:x.providerId===q.providerId?order.id:undefined}});
      return booking(order);
    });
  }
}
