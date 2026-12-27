/* Requires an EMPTY disposable PostgreSQL test DB with migrate deploy applied.
   Uses a simulated Firebase account lookup ONLY for identity fixtures; actual Prisma DB and HTTP routes are exercised. */
const assert = require('node:assert/strict');
const { NestFactory } = require('@nestjs/core');
const { ValidationPipe } = require('@nestjs/common');
const { AppModule } = require('../dist/app.module');
const { PrismaService } = require('../dist/prisma/prisma.service');

async function main(){
  if(process.env.WORKVAYA_TEST_DB!=='1') throw new Error('Use a disposable test DB and WORKVAYA_TEST_DB=1');
  process.env.FIREBASE_PROJECT_ID='workvaya2028';
  process.env.FIREBASE_WEB_API_KEY='local-test-only';
  process.env.MEDIA_ENABLED='true';
  process.env.NODE_ENV='test';
  for(const key of ['MEDIA_STORAGE_BUCKET','MEDIA_S3_ACCESS_KEY','MEDIA_S3_SECRET_KEY']) delete process.env[key];
  process.env.MEDIA_STORAGE_ROOT=require('node:fs').mkdtempSync(require('node:path').join(require('node:os').tmpdir(),'wv-test-'));
  const nativeFetch=global.fetch;
  const now=Math.floor(Date.now()/1000);
  const tokens={};
  for(const name of ['provider','customer','other']){
    const payload={aud:'workvaya2028',iss:'https://securetoken.google.com/workvaya2028',sub:name,exp:now+3600,auth_time:now};
    tokens[name]='fixture.'+Buffer.from(JSON.stringify(payload)).toString('base64url')+'.fixture';
  }
  global.fetch=async (url,options)=>{
    if(typeof url==='string'&&url.startsWith('https://identitytoolkit.googleapis.com/v1/accounts:lookup?')){
      const {idToken}=JSON.parse(options.body);
      const account=Object.keys(tokens).find(k=>tokens[k]===idToken);
      return account?new Response(JSON.stringify({users:[{localId:account,email:account+'@example.invalid',emailVerified:true,displayName:account,validSince:String(now-1000)}]}),{status:200}):new Response('{}',{status:401});
    }
    return nativeFetch(url,options);
  };
  const app=await NestFactory.create(AppModule,{logger:false});
  app.setGlobalPrefix('api/v1');
  app.useGlobalPipes(new ValidationPipe({whitelist:true,forbidNonWhitelisted:true,transform:true}));
  const db=app.get(PrismaService);
  try {
    await app.listen(0,'127.0.0.1');
    assert.equal(await db.user.count(),0,'Refusing to run on nonempty database');
    const base=(await app.getUrl())+'/api/v1';
    async function req(path, who, method='GET', body, expected=200){
      const r=await nativeFetch(base+path,{method,headers:{'Content-Type':'application/json',...(who?{Authorization:'Bearer '+(tokens[who]||who)}:{})},...(body?{body:JSON.stringify(body)}:{})});
      const data=await r.json();
      assert.equal(r.status,expected,method+' '+path+' '+JSON.stringify(data));
      return data;
    }
    await req('/services',null,'GET',null,401);
    await req('/services','bad.token.value','GET',null,401);
    async function image(who,purpose) {
      const file=require('node:fs').readFileSync(__dirname+'/fixture-photo.jpg');
      const fd=new FormData();
      fd.append('file',new Blob([file],{type:'image/jpeg'}),'photo.jpg');
      fd.append('entityRef',purpose+who);
      fd.append('purpose',purpose);
      fd.append('visibility',purpose==='BOOKING_REFERENCE'?'SCOPED_TRANSACTION':'PUBLIC_PROFILE');
      fd.append('sha256Hash',require('node:crypto').createHash('sha256').update(file).digest('hex'));
      const upload=await nativeFetch(base+'/media/upload',{method:'POST',body:fd,headers:{Authorization:'Bearer '+tokens[who],'Idempotency-Key':purpose+who}});
      const result=await upload.json();
      assert.equal(upload.status,201,JSON.stringify(result));
      return result.id;
    }
    const activate={enableProvider:true,skills:['AC Repair'],area:'Chirala',latitude:15.82,longitude:80.35};
    await req('/services/profile','provider','POST',{...activate,hasProfilePhoto:true},400);
    const avatar=await image('provider','PROFILE_AVATAR');
    await req('/users/me/avatar','provider','PATCH',{mediaId:avatar});
    const provider=await req('/services/profile','provider','POST',{...activate,area:'Chirala, Andhra Pradesh',headline:'AC technician',experience:'2 years',skills:['AC Repair']},201);
    const customer=await req('/services/profile','customer','POST',{enableProvider:false,latitude:15.83,longitude:80.35,area:'Chirala, Andhra Pradesh'},201);
    await req('/services/profile','other','POST',{area:'Chirala, Andhra Pradesh'},201);
    await req('/services','customer','POST',{title:'Forbidden',price:1,estimatedDuration:'10 mins'},403);
    const listingPhoto=await image('provider','PRODUCT_LISTING');
    const listing=await req('/services','provider','POST',{title:'AC maintenance',mediaIds:[listingPhoto],price:450,estimatedDuration:'45 minutes',category:'AC_APPLIANCE'},201);
    const found=await req('/services','customer');
    assert.equal(found[0].photoPaths.length,1);assert.equal(found[0].estimatedDuration,'45 minutes');
    assert.equal(found[0].id,listing.id);assert.equal(found[0].providerId,provider.id);assert.equal(found[0].rating,0);assert.equal(found[0].price,450);assert.ok(!JSON.stringify(found).includes('@example.invalid'));
    const publicProfile=await req('/services/public-profile/'+provider.id,'customer');
    assert.equal(publicProfile.headline,'AC technician');assert.ok(!('email' in publicProfile));
    const date=new Date(Date.now()+2*86400000).toISOString().slice(0,10), time='10:00';
    const data={serviceId:listing.id,date,time,address:'Test address, Chirala',requestId:'booking-fixture-1',amount:1,providerId:customer.id};
    await req('/bookings','provider','POST',data,400);
    const booking=await req('/bookings','customer','POST',data,201);
    assert.equal(booking.providerId,provider.id);assert.equal(booking.customerId,customer.id);assert.equal(booking.amount,450);
    assert.equal(booking.status,'SCHEDULED');assert.equal(booking.paymentMethod,'UNPAID');assert.equal(booking.paymentId,'');
    assert.equal((await req('/bookings','customer','POST',data,201)).id,booking.id);
    assert.equal((await req('/bookings','provider')).length,1);
    assert.equal((await req('/bookings','other')).length,0);
    await req('/bookings/'+booking.id+'/status','other','PATCH',{status:'ACCEPTED'},403);
    await req('/bookings/'+booking.id+'/status','customer','PATCH',{status:'COMPLETED'},400);
    await req('/bookings/'+booking.id+'/status','provider','PATCH',{status:'COMPLETED'},400);
    for(const status of ['ACCEPTED','PROVIDER_ARRIVING','IN_PROGRESS','COMPLETED']){
      const updated=await req('/bookings/'+booking.id+'/status','provider','PATCH',{status});assert.equal(updated.status,status);
    }
    const notifications=await req('/marketplace/notifications','customer');
    assert.equal(notifications.length,4);
    const requirement=await req('/services/requirements','customer','POST',{serviceRequired:'Plumbing',expectedBudget:300,preferredDate:date,preferredTime:time,additionalDetails:'Fix tap'},201);
    assert.equal((await req('/services/requirements','provider'))[0].id,requirement.id);
    await req('/services/requirements/'+requirement.id+'/respond','other','POST',{},403);
    await req('/services/requirements/'+requirement.id+'/respond','provider','POST',{},201);
    assert.equal((await req('/services/requirements','customer'))[0].responses[0].providerId,provider.id);
    const path='/services/requirements/'+requirement.id;
    await req(path+'/respond','provider','POST',{},409);
    await req(path+'/respond','provider','DELETE');
    assert.equal((await req('/services/requirements','customer'))[0].responses.length,0);
    await image('other','PROFILE_AVATAR');
    await req('/services/profile','other','POST',{...activate,latitude:17},201);
    assert.equal((await req('/services/requirements','other')).length,0);
    await req('/services/profile','other','POST',activate,201);
    for(const worker of ['provider','other'])await req(path+'/respond',worker,'POST',{offeredPrice:350,duration:'1 hour'},201);
    const replies=(await req('/services/requirements','customer'))[0].responses;
    assert.equal(replies.length,2);
    const confirm=path+'/confirm';
    const payload={address:'Private test address',quoteId:replies[0].quoteId};
    await req(confirm,'provider','POST',payload,403);
    const results=await Promise.all(replies.map(q=>nativeFetch(base+confirm,{method:'POST',headers:{Authorization:'Bearer '+tokens.customer,'Content-Type':'application/json'},body:JSON.stringify({...payload,quoteId:q.quoteId,amount:1})})));
    assert.deepEqual(results.map(r=>r.status).sort(),[201,409]);
    assert.equal((await results.find(r=>r.status===201).json()).amount,350);
    assert.equal((await req('/services','customer')).length,1);
    assert.equal((await req('/services/requirements','provider')).length,0);
    const photo=await image('customer','BOOKING_REFERENCE');
    const newReq={serviceRequired:'Tap repair',preferredDate:date,preferredTime:time,expectedBudget:300,photoIds:[photo]};
    const next=await req('/services/requirements','customer','POST',newReq,201);
    const route='/services/requirements/'+next.id;
    const photoPath=base+route+'/photos/'+photo;
    assert.equal((await nativeFetch(photoPath,{headers:{Authorization:'Bearer '+tokens.provider}})).status,200);
    await req(route,'customer','PATCH',{...newReq,expectedBudget:340});
    await req(route,'customer','PATCH',{cancel:true});
    assert.equal((await nativeFetch(photoPath,{headers:{Authorization:'Bearer '+tokens.provider}})).status,404);
    const link=base+'/media/'+publicProfile.avatarUrl.split('/media/')[1];
    await req('/users/me/avatar','provider','PATCH',{mediaId:null});
    assert.equal((await nativeFetch(link)).status,403);
    assert.equal((await req('/services','customer')).length,0);
    console.log('PASS: real avatar, distance, quote withdrawal, concurrent selection, edits, cancellation, photo access and avatar clearing');
    await req('/payments/order','customer','POST',{amountInr:450},503);
    await req('/payments/verify','customer','POST',{orderId:'no-real-payment'},503);
    assert.equal(await db.paymentTransaction.count(),0);
    assert.equal(await db.booking.count(),2);
    const customerRecord=await db.user.findUnique({where:{id:customer.id}});
    assert.equal(customerRecord.accountType,'CUSTOMER');
    assert.equal((await db.user.findUnique({where:{id:provider.id}})).accountType,'CUSTOMER');
    console.log('PASS: marketplace HTTP + PostgreSQL — authentication rejection, provider permissions, shared listing, private profile, server pricing, idempotency, booking visibility and status permissions, notifications, requirements, disabled payments and no fake transactions.');
  } finally { await app.close();global.fetch=nativeFetch;require("node:fs").rmSync(process.env.MEDIA_STORAGE_ROOT,{recursive:true,force:true}); }
}
main().catch(e=>{console.error(e);process.exitCode=1});
