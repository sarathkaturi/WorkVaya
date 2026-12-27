import { BadRequestException } from '@nestjs/common';
import { ServiceRequirement, User } from '@prisma/client';

export function coordinates(body:Record<string,unknown>) {
  const {latitude,longitude}=body;
  if(latitude==null && longitude==null) return {marketLat:null,marketLon:null};
  if(typeof latitude!=='number'||typeof longitude!=='number'||!Number.isFinite(latitude)||
     !Number.isFinite(longitude)||Math.abs(latitude)>90||Math.abs(longitude)>180)
    throw new BadRequestException('Check your location and try again.');
  // Keep only approximate area coordinates (about 1 km).
  return {marketLat:Math.round(latitude*100)/100,marketLon:Math.round(longitude*100)/100};
}
export function km(u:User, lat:number|null, lon:number|null) {
  if(lat==null||lon==null||u.marketLat==null||u.marketLon==null)return null;
  const rad=Math.PI/180;
  const h=Math.sin((lat-u.marketLat)*rad/2)**2+Math.cos(lat*rad)*Math.cos(u.marketLat*rad)*Math.sin((lon-u.marketLon)*rad/2)**2;
  return 12742*Math.asin(Math.sqrt(Math.min(1,h)));
}
export function nearby(u:User,r:ServiceRequirement) {
  if(!u.providerEnabled||u.isSuspended||u.id===r.customerId||r.status!=='open')return false;
  const distance=km(u,r.requestLat,r.requestLon);
  if(distance!==null)return distance<=r.radiusKm;
  const norm=(s:string)=>s.toLowerCase().replace(/\s+/g,' ').trim();
  const pin=(s:string)=>s.match(/\b[1-9]\d{5}\b/)?.[0];
  return Boolean(u.publicArea && (norm(u.publicArea)===norm(r.location)||
    (pin(u.publicArea)&&pin(u.publicArea)===pin(r.location))));
}