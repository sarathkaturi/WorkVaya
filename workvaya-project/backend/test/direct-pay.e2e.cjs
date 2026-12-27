const assert=require('node:assert/strict');
const {NestFactory}=require('@nestjs/core');
const {AppModule}=require('../dist/app.module');
const {PrismaService}=require('../dist/prisma/prisma.service');
async function check(){
 if(!/^postgresql:\/\/postgres:[a-f0-9]{48}@127\.0\.0\.1:\d+\/wv_check$/.test(process.env.DATABASE_URL||'')||process.env.WORKVAYA_TEST_DB!=='1')throw Error('Use isolated check.mjs only');
 process.env.FIREBASE_PROJECT_ID='workvaya2028';
 process.env.FIREBASE_WEB_API_KEY='testing';
 const now=Math.floor(Date.now()/1000), users=['customer','worker','third'];
 const tokens=Object.fromEntries(users.map(sub=>[sub,'fixture.'+Buffer.from(JSON.stringify({aud:'workvaya2028',iss:'https://securetoken.google.com/workvaya2028',sub,exp:now+900,auth_time:now})).toString('base64url')+'.fixture']));
 const send=global.fetch;
 global.fetch=async(url,opts)=>{
   assert.ok(url.startsWith('https://identitytoolkit.googleapis.com/v1/accounts:lookup?'));
   const who=users.find(name=>tokens[name]===JSON.parse(opts.body).idToken);
   assert.ok(who);
   return new Response(JSON.stringify({users:[{localId:who,email:who+'@example.invalid',emailVerified:true,displayName:who}]}));
 };
 const app=await NestFactory.create(AppModule,{logger:false});
 try{
   app.setGlobalPrefix('api/v1');await app.listen(0,'127.0.0.1');
   const db=app.get(PrismaService),base=(await app.getUrl())+'/api/v1';
   assert.equal(await db.user.count(),0);
   for(const id of users)await db.user.create({data:{id,workVayaId:'WVY-'+id,firebaseUid:id,name:id,email:id+'@example.invalid',emailVerifiedAt:new Date(),providerEnabled:id==='worker'}});
   const service=await db.serviceListing.create({data:{providerId:'worker',title:'AC repair',price:500,description:'',estimatedDuration:'1 hour',category:'AC_APPLIANCE',pricingType:'Fixed'}});
   for(const [id,status,amount] of [['ac','ACCEPTED',400],['cash','COMPLETED',1],['closed','CANCELLED',400],['new','SCHEDULED',400],['cancel','ACCEPTED',400]]){
     await db.booking.create({data:{id,serviceId:service.id,userId:'customer',providerId:'worker',serviceTitle:service.title,providerName:'Worker & Co',date:'2030-01-01',time:'10:00',amount,address:'Chirala',status,invoiceNumber:'test-'+id,paymentMethod:'UNPAID'}});
   }
   async function call(who,path,body,status=201,method='POST'){
     const r=await send(base+path,{method,headers:{Authorization:'Bearer '+tokens[who],'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined});
     const data=await r.json();if(status)assert.equal(r.status,status,path+' '+JSON.stringify(data));
     return status?data:r.status;
   }
   const pay=(who,action,version,extra={},status=201,id='ac')=>call(who,'/direct-pay/'+id,{action,version,...extra},status);
   const vpa='demo@invalid';
   await pay('worker','view',undefined,{},403,'closed');
   await pay('worker','view',undefined,{},403,'new');
   await pay('third','view',undefined,{},404);
   await pay('customer','issue',0,{vpa},403);
   await pay('worker','issue',0,{vpa:'bad@invalid&am=1'},400);
   await pay('worker','issue',0,{vpa,amount:1},400);
   const qr=await pay('worker','issue',0,{vpa});
   const link=new URL(qr.upiUri);
   assert.equal(link.protocol,'upi:');assert.equal(link.host,'pay');
   for(const [k,v] of Object.entries({pa:vpa,pn:'Worker & Co',am:'400.00',cu:'INR',tr:qr.reference}))assert.equal(link.searchParams.get(k),v);
   assert.equal((await pay('customer','view')).state,'OPEN');
   console.log('PASS INR 400.00 from agreed booking, recipient and reference, role and amount checks');
   await pay('customer','upi',0,{},409);
   await pay('worker','confirm',1,{},409);
   const report=await pay('customer','upi',1);
   assert.equal(report.state,'REPORTED');
   assert.equal((await db.booking.findUnique({where:{id:'ac'}})).paymentMethod,'UNPAID');
   await pay('customer','confirm',2,{},403);
   await call('customer','/bookings/ac/status',{status:'CANCELLED'},409,'PATCH');
   await pay('worker','decline',2);
   await pay('customer','upi',3);
   const race=await Promise.all([1,2].map(()=>pay('worker','confirm',4,{},0)));
   assert.deepEqual(race.sort(),[201,409]);
   assert.equal((await pay('customer','view')).state,'CONFIRMED');
   await call('customer','/bookings/ac/status',{status:'CANCELLED'},409,'PATCH');
   await call('customer','/bookings/cancel/status',{status:'CANCELLED'},200,'PATCH');
   console.log('PASS report, decline, concurrent confirmation, restricted cancellation and idempotent totals');
   await pay('customer','cash',0,{},201,'cash');
   await pay('worker','confirm',1,{},201,'cash');
   for(const who of users){
     const result=await call(who,'/direct-pay/history',null,200,'GET');
     assert.equal(result.receivedPaise,who==='worker'?40100:0);
     assert.equal(result.items.length,who==='third'?0:2);
     assert.ok(!JSON.stringify(result).includes(vpa));
   }
   assert.equal(await db.inAppNotification.count({where:{eventType:'PAYMENT'}}),7);
   assert.equal(await db.paymentTransaction.count(),0);
   console.log('PASS INR 1 cash, payment notifications, private history, worker receipts, no bank verification fabricated');
 }finally{global.fetch=send;await app.close()}
}
check().catch(e=>{console.error(e);process.exitCode=1});
