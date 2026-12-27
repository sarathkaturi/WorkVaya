package com.example.ui.common

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.remote.WorkvayaApiClient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

private val directClient=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
    .retryOnConnectionFailure(false).callTimeout(25,TimeUnit.SECONDS).build()
private fun rupees(paise:Long)="₹"+String.format(Locale.US,"%d.%02d",paise/100,paise%100)
private class DirectError(val status:Int):Exception()
private suspend fun directApi(uid:String, id:String?, command:JSONObject?=null)=withContext(Dispatchers.IO){
    val auth=FirebaseAuth.getInstance()
    val user=auth.currentUser?.takeIf{it.uid==uid} ?: error("Account changed")
    val token=user.getIdToken(false).await().token ?: error("Sign in")
    val root=WorkvayaApiClient.configuredBaseUrl.trimEnd('/')
    require(root.startsWith("https://"))
    val path=if(id==null)"history" else Uri.encode(id)
    val builder=Request.Builder().url("$root/direct-pay/$path").header("Authorization","Bearer $token")
        .header("Cache-Control","no-store")
    if(id!=null)builder.post((command?:JSONObject().put("action","view")).toString()
        .toRequestBody("application/json".toMediaType()))
    directClient.newCall(builder.build()).execute().use {r->
        if(!r.isSuccessful) throw DirectError(r.code)
        val data=JSONObject(r.body?.string() ?: error("No data"))
        check(auth.currentUser?.uid==uid)
        data
    }
}

@Composable
fun WorkVayaDirectPay(bookingId:String,status:String) {
    if(status !in setOf("ACCEPTED","PROVIDER_ARRIVING","IN_PROGRESS","COMPLETED"))return
    val uid=runCatching{FirebaseAuth.getInstance().currentUser?.uid}.getOrNull()?:return
    var show by remember(uid,bookingId){mutableStateOf(false)}
    OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()){Text("Payment & receipt")}
    if(show)key(uid,bookingId){DirectDialog(uid,bookingId){show=false}}
}

@Composable
fun DirectPaymentHistory() {
    val uid=runCatching{FirebaseAuth.getInstance().currentUser?.uid}.getOrNull()?:return
    var show by remember(uid){mutableStateOf(false)}
    OutlinedButton(onClick={show=true},modifier=Modifier.fillMaxWidth()){Text("Payment history & earnings")}
    if(show)key(uid){DirectDialog(uid,null){show=false}}
}

@Composable
private fun SaveDirectReceipt(item:JSONObject){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    var message by remember {mutableStateOf("")}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){uri->
        if(uri!=null)scope.launch {
            val text=listOf("WorkVaya | Worker-confirmed receipt",item.getString("service"),
                "Booking invoice "+item.getString("invoice"),"WorkVaya reference "+item.getString("reference"),
                "Amount "+rupees(item.getLong("amountPaise")),"Method "+item.getString("method"),
                "Confirmed (UTC) "+item.getString("confirmedAt"),
                "Manual acknowledgement by the worker. No independent bank verification.").joinToString("\n")
            message=try{
                withContext(Dispatchers.IO){checkNotNull(ctx.contentResolver.openOutputStream(uri)).use{it.write(text.toByteArray())}}
                "Receipt saved"
            }catch(e:Exception){"Could not save receipt"}
        }
    }
    TextButton(onClick={export.launch("WorkVaya-"+item.getString("reference")+".txt")}){Text("Save receipt")}
    if(message.isNotEmpty())Text(message)
}

@Composable
private fun DirectDialog(uid:String,id:String?,close:()->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var data by remember {mutableStateOf<JSONObject?>(null)}
    var errorText by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    var vpa by remember {mutableStateOf("")}
    var agree by remember {mutableStateOf(false)}
    var pending by remember {mutableStateOf("")}
    var message by remember {mutableStateOf("")}
    suspend fun runAction(action:String="view"){
        if(busy)return
        busy=true
        errorText=""
        try {
            val cmd=JSONObject().put("action",action)
            if(action!="view")cmd.put("version",data!!.getInt("version"))
            if(action=="issue")cmd.put("vpa",vpa.trim())
            val result=directApi(uid,id,cmd)
            if(result.optInt("version")!=data?.optInt("version")){
                agree=false
                pending=""
                message=""
            }
            data=result
            if(action=="issue")vpa=""
        }catch(e:CancellationException){throw e}
        catch(e:Exception){
            if((e as? DirectError)?.status==400){
                errorText="Check the UPI ID and try again."
            }else{
                data=null
                pending=""
                errorText=when((e as? DirectError)?.status){
                    403,404->"Payment is unavailable for this booking or server."
                    409->"Payment details changed. Refresh before continuing."
                    else->"Could not check payment status. Refresh before trying again."
                }
            }
        }finally{busy=false}
    }
    LaunchedEffect(uid,id){
        runAction()
        if(id!=null)while(isActive){
            delay(7000)
            if(data!=null && data?.optString("state")!="CONFIRMED" && pending.isEmpty())runAction()
        }
    }
    AlertDialog(onDismissRequest={if(!busy)close()},title={Text(if(id==null)"Payment history" else "Direct payment")},
        text={
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
                val info=data
                if(busy)LinearProgressIndicator()
                if(errorText.isNotBlank())Text(errorText,color=MaterialTheme.colorScheme.error)
                if(info!=null && id==null){
                    Text("Confirmed by you as worker",style=MaterialTheme.typography.labelLarge)
                    Text(rupees(info.getLong("receivedPaise")),style=MaterialTheme.typography.headlineMedium)
                    Text("Direct receipts only • No bank verification")
                    val rows=info.getJSONArray("items")
                    if(rows.length()==0)Text("No confirmed payments yet.")
                    for(i in 0 until rows.length()){
                        val item=rows.getJSONObject(i)
                        key(item.getString("reference")){
                            Text(item.getString("service")+" • "+rupees(item.getLong("amountPaise")))
                            Text((if(item.getBoolean("received"))"Received" else "Paid")+" • "+item.getString("method")+" • "+item.getString("confirmedAt").take(10))
                            SaveDirectReceipt(item)
                        }
                    }
                }else if(info!=null){
                    val worker=info.getBoolean("worker")
                    val amount=rupees(info.getLong("amountPaise"))
                    val dest=if(info.isNull("vpa"))"" else info.getString("vpa")
                    val link=if(info.isNull("upiUri"))"" else info.getString("upiUri")
                    Text(info.getString("service")+" • "+info.getString("payee"))
                    Text(amount,style=MaterialTheme.typography.headlineMedium)
                    when(info.getString("state")){
                        "CONFIRMED"->{
                            Text("Confirmed by worker • "+info.getString("method"))
                            Text("No independent bank verification.")
                            SaveDirectReceipt(info)
                        }
                        "REPORTED"->{
                            Text("Reported as "+info.getString("method")+" • Awaiting worker confirmation")
                            if(worker){
                                Text("Check your actual bank credit or count the cash. A screenshot is insufficient.")
                                Row{
                                    Checkbox(checked=agree,onCheckedChange={agree=it})
                                    Text("I received the full $amount for this job.")
                                }
                                Button(enabled=agree&&!busy,onClick={scope.launch{runAction("confirm")}}){Text("Confirm receipt")}
                                TextButton(enabled=!busy,onClick={pending="decline"}){Text("Payment not received")}
                            }else Text("Do not pay again. Ask the worker to check receipt.")
                        }
                        "OPEN"->{
                            if(link.isNotBlank()){
                                Text("Pay to $dest")
                                if(worker){
                                    val qr=remember(link){QrCodeGenerator.generateQrBitmap(link,640,android.graphics.Color.BLACK)}
                                    if(qr!=null) Image(qr.asImageBitmap(),"Customer scans to pay $amount",modifier=Modifier.fillMaxWidth().aspectRatio(1f).background(Color.White).padding(16.dp))
                                    else Text("QR unavailable. Use the customer's UPI app button.")
                                    Text("Ask the customer to scan and check the name and $amount. If paid, they must tap I paid by UPI on their phone.")
                                }else {
                                    Text("Scan the worker's QR or open your UPI app. Check the payee and $amount before authorizing. If already paid or pending, do not pay again.")
                                    Button(enabled=!busy,onClick={
                                        scope.launch{
                                            val oldVersion=info.getInt("version")
                                            runAction()
                                            val uri=Uri.parse(link)
                                            if(data?.optInt("version")==oldVersion && data?.optString("upiUri")==link && uri.scheme=="upi" && uri.host=="pay"){
                                                try {
                                                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW,uri),"Choose UPI app"))
                                                    message="Check your UPI app for the result. WorkVaya cannot verify bank transfers."
                                                }catch(e:Exception){message="Use the worker's QR or cash instead."}
                                            }else message="Refresh and check the payment details."
                                        }
                                    }){Text("Open UPI app • $amount")}
                                    OutlinedButton(enabled=!busy,onClick={pending="upi"}){Text("I paid by UPI")}
                                }
                            }
                            if(worker){
                                Text("Use your own UPI ID approved for receiving service payments. It will be shared with this customer. WorkVaya cannot verify ownership.")
                                OutlinedTextField(value=vpa,onValueChange={vpa=it.take(164)},singleLine=true,label={Text("Worker UPI ID")})
                                Button(enabled=!busy&&vpa.isNotBlank(),onClick={pending="issue"}){
                                    Text(if(dest.isBlank())"Generate payment QR" else "Replace payment QR")
                                }
                                Text("Cash also works. Ask the customer to report payment after handing it over.")
                            }else{
                                if(link.isBlank())Text("Ask your worker to generate the payment QR, or pay in cash.")
                                OutlinedButton(enabled=!busy,onClick={pending="cash"}){Text("I paid cash")}
                            }
                            Text("If an earlier transfer is pending, check it before making another payment.",style=MaterialTheme.typography.bodySmall)
                        }
                    }
                    if(pending.isNotEmpty()){
                        Text(when(pending){
                            "issue"->"Share "+vpa.trim()+" for $amount? Old QR copies may still work. Replace only if no transfer has started."
                            "decline"->"Return this report for review? This does not reverse a transfer."
                            else->"Report that you have already paid $amount by "+pending.uppercase()+"? This does not send money."
                        })
                        Row{
                            TextButton(enabled=!busy,onClick={pending=""}){Text("Back")}
                            Button(enabled=!busy,onClick={val choice=pending;pending="";scope.launch{runAction(choice)}}){Text("Continue")}
                        }
                    }
                    if(message.isNotEmpty())Text(message)
                }
            }
        },dismissButton={TextButton(enabled=!busy,onClick={scope.launch{runAction()}}){Text("Refresh")}},
        confirmButton={TextButton(onClick=close){Text("Close")}})
}
