import { Body, Controller, Get, Headers, Post, Param, BadRequestException, NotFoundException, ForbiddenException } from '@nestjs/common';
import { PrismaService } from '../prisma/prisma.service';
import { MarketplaceAuth } from '../marketplace/marketplace-auth';
import { required, optional, price, schedule, category, listing } from '../marketplace/marketplace-data';

@Controller('services')
export class ServicesController {
  constructor(private readonly prisma:PrismaService, private readonly auth:MarketplaceAuth) {}
  @Post('profile')
  async profile(@Headers('authorization') h:string,@Body() body:Record<string,unknown>) {
    const u=await this.auth.user(h);
    // Self-enrolment is ordinary provider capability only; never platform staff or verified badge.
    const area=optional(body.area,160);
    const skills=Array.isArray(body.skills)?body.skills.slice(0,20).map(s=>required(s,'skill',80)):[];
    const updated=await this.prisma.user.update({where:{id:u.id},data:{
      ...(area?{publicArea:area}:{}),
      ...(body.enableProvider===true?{providerEnabled:true,publicHeadline:optional(body.headline,100),
        publicExperience:optional(body.experience,500),publicSkills:skills}:{}),
    }});
    return {id:updated.id,workVayaId:updated.workVayaId,providerEnabled:updated.providerEnabled};
  }
  @Get()
  async list(@Headers('authorization') h:string) {
    await this.auth.user(h);
    return (await this.prisma.serviceListing.findMany({where:{isActive:true,provider:{providerEnabled:true,isSuspended:false}},
      include:{provider:{select:{name:true}}},orderBy:{createdAt:'desc'},take:500})).map(listing);
  }
  @Post()
  async create(@Headers('authorization') h:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h); this.auth.provider(u);
    const duration=required(b.estimatedDuration,'duration',80);
    const row=await this.prisma.serviceListing.create({data:{providerId:u.id,title:required(b.title,'service name',140),
      category:category(b.category),description:optional(b.description),price:price(b.price),pricingType:'Fixed',
      estimatedDuration:duration,location:required(u.publicArea,'public location',160)},include:{provider:{select:{name:true}}}});
    return listing(row);
  }
  @Get('public-profile/:id')
  async publicProfile(@Headers('authorization') h:string,@Param('id') id:string) {
    await this.auth.user(h);
    const u=await this.prisma.user.findUnique({where:{id},select:{id:true,name:true,publicArea:true,publicHeadline:true,publicExperience:true,publicSkills:true,providerEnabled:true,isSuspended:true}});
    if(!u||!u.providerEnabled||u.isSuspended)throw new NotFoundException('Provider unavailable.');
    const completed=await this.prisma.booking.count({where:{providerId:id,status:'COMPLETED'}});
    return {id:u.id,name:u.name,area:u.publicArea,headline:u.publicHeadline,experience:u.publicExperience,skills:u.publicSkills,completed};
  }
  @Get('requirements')
  async requirements(@Headers('authorization') h:string) {
    const u=await this.auth.user(h);
    const rows=await this.prisma.serviceRequirement.findMany({where:{OR:[{customerId:u.id},...(u.providerEnabled&&u.publicArea?[{status:'open',location:u.publicArea}]:[])]},
      include:{responses:{select:{providerId:true,provider:{select:{name:true}}}}},orderBy:{createdAt:'desc'},take:200});
    return rows.map(r=>({id:r.id,customerId:r.customerId,customerName:r.customerName,serviceRequired:r.serviceRequired,
      expectedBudget:r.expectedBudget,preferredDate:r.preferredDate,preferredTime:r.preferredTime,location:r.location,additionalDetails:r.additionalDetails,status:r.status,createdAt:r.createdAt.toISOString(),
      responses:r.responses.filter(x=>r.customerId===u.id||x.providerId===u.id).map(x=>({providerId:x.providerId,providerName:x.provider.name}))}));
  }
  @Post('requirements')
  async requirement(@Headers('authorization') h:string,@Body() b:Record<string,unknown>) {
    const u=await this.auth.user(h);
    const r=await this.prisma.serviceRequirement.create({data:{customerId:u.id,customerName:u.name,serviceRequired:required(b.serviceRequired,'service',140),
      expectedBudget:price(b.expectedBudget),...(()=>{const s=schedule(b.preferredDate,b.preferredTime);return {preferredDate:s.date,preferredTime:s.time};})(),
      location:required(u.publicArea,'public location',160),additionalDetails:optional(b.additionalDetails)}});
    return {...r,createdAt:r.createdAt.toISOString(),responses:[]};
  }
  @Post('requirements/:id/respond')
  async respond(@Headers('authorization') h:string,@Param('id') id:string) {
    const u=await this.auth.user(h); this.auth.provider(u);
    const r=await this.prisma.serviceRequirement.findUnique({where:{id}});
    if(!r||r.status!=='open')throw new NotFoundException('Requirement unavailable.');
    if(r.customerId===u.id||!u.publicArea||u.publicArea!==r.location) throw new ForbiddenException('This request is not available to you.');
    await this.prisma.requirementResponse.upsert({where:{requirementId_providerId:{requirementId:id,providerId:u.id}},update:{},create:{requirementId:id,providerId:u.id}});
    return {ok:true};
  }
}
