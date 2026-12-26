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
    const provider=await req('/services/profile','provider','POST',{enableProvider:true,area:'Chirala, Andhra Pradesh',headline:'AC technician',experience:'2 years',skills:['AC Repair']},201);
    const customer=await req('/services/profile','customer','POST',{enableProvider:false,area:'Chirala, Andhra Pradesh'},201);
    await req('/services/profile','other','POST',{area:'Chirala, Andhra Pradesh'},201);
    await req('/services','customer','POST',{title:'Forbidden',price:1,estimatedDuration:'10 mins'},403);
    const listing=await req('/services','provider','POST',{title:'AC maintenance',price:450,estimatedDuration:'45 minutes',category:'AC_APPLIANCE'},201);
    const found=await req('/services','customer');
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
    await req('/payments/order','customer','POST',{amountInr:450},503);
    await req('/payments/verify','customer','POST',{orderId:'no-real-payment'},503);
    assert.equal(await db.paymentTransaction.count(),0);
    assert.equal(await db.booking.count(),1);
    const customerRecord=await db.user.findUnique({where:{id:customer.id}});
    assert.equal(customerRecord.accountType,'CUSTOMER');
    assert.equal((await db.user.findUnique({where:{id:provider.id}})).accountType,'CUSTOMER');
    console.log('PASS: marketplace HTTP + PostgreSQL — authentication rejection, provider permissions, shared listing, private profile, server pricing, idempotency, booking visibility and status permissions, notifications, requirements, disabled payments and no fake transactions.');
  } finally { await app.close();global.fetch=nativeFetch; }
}
main().catch(e=>{console.error(e);process.exitCode=1});
