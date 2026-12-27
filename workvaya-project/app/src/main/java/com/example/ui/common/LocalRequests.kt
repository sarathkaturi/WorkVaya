package com.example.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.media.MediaUploadState
import com.example.data.media.WorkvayaMediaManager
import com.example.data.model.ServiceCategory
import com.example.data.model.ServiceRequirement
import com.example.data.model.User
import com.example.data.remote.MarketplaceRemote
import com.example.data.repository.WorkvayaRepository
import kotlinx.coroutines.launch

@Composable
fun ListingPhotos(urls:List<String>) {
  if(urls.isEmpty()) return
  LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
    items(urls) { url ->
      AsyncImage(model=url,contentDescription="Service photo",contentScale=ContentScale.Crop,
        modifier=Modifier.size(112.dp,82.dp))
    }
  }
}

@Composable
private fun ActionForm(
  title:String, action:String, close:()->Unit, allowed:Boolean=true,
  submit:suspend ()->Result<Unit>, done:()->Unit, content:@Composable ColumnScope.()->Unit
) {
  val scope=rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var failure by remember { mutableStateOf("") }
  AlertDialog(onDismissRequest={if(!busy) close()}, title={Text(title)},
    text={
      Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        content()
        if(failure.isNotBlank()) Text(failure,color=MaterialTheme.colorScheme.error)
      }
    },confirmButton={
      Button(enabled=allowed && !busy,onClick={
        busy=true
        scope.launch {
          val result=submit()
          busy=false
          if(result.isSuccess) done() else failure=result.exceptionOrNull()?.message ?: "Please try again."
        }
      }) { Text(if(busy) "Saving…" else action) }
    },dismissButton={TextButton(enabled=!busy,onClick=close){Text("Back")}})
}

@Composable
private fun Field(label:String,value:String,limit:Int=100,change:(String)->Unit) {
  OutlinedTextField(value,{change(it.take(limit))},label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=limit<=140)
}

@Composable
fun EditNeed(user:User, existing:ServiceRequirement?, close:()->Unit, saved:()->Unit) {
  var service by remember { mutableStateOf(existing?.serviceRequired.orEmpty()) }
  var category by remember { mutableStateOf(ServiceCategory.entries.find { it.name==existing?.category }?:ServiceCategory.OTHER) }
  var details by remember { mutableStateOf(existing?.additionalDetails.orEmpty()) }
  var budget by remember { mutableStateOf(existing?.expectedBudget?.toString().orEmpty()) }
  var date by remember { mutableStateOf(existing?.preferredDate?.takeIf { IstScheduleUtils.isValidDate(it) }.orEmpty()) }
  var radius by remember { mutableStateOf(existing?.radiusKm?.toString()?:"25") }
  val ready=service.isNotBlank() && (budget.toDoubleOrNull()?:0.0)>0 && IstScheduleUtils.isValidDate(date) &&
    (radius.toIntOrNull()?:0) in 1..100 && user.location.publicAreaLabel().isNotBlank()
  ActionForm(if(existing==null)"Post a Request" else "Edit request",if(existing==null)"Post Request" else "Save",close,ready,{
    WorkvayaRepository.changeRequest(existing?.id,mapOf("serviceRequired" to service.trim(),
      "expectedBudget" to (budget.toDoubleOrNull()?:0.0),"preferredDate" to date.trim(),
      "category" to category.name,"additionalDetails" to details.trim(),"radiusKm" to (radius.toIntOrNull()?:25)))
  },saved) {
    if(existing!=null) Text("Editing clears the existing quotes. Workers can quote again.")
    Field("Service needed",service,140){service=it}
    var open by remember { mutableStateOf(false) }
    Box {
      OutlinedButton(onClick={open=true}){Text(category.displayName)}
      DropdownMenu(expanded=open,onDismissRequest={open=false}) {
        ServiceCategory.entries.forEach { option ->
          DropdownMenuItem(text={Text(option.displayName)},onClick={category=option;open=false})
        }
      }
    }
    Field("Job details",details,500){details=it}
    Text("Nearby workers can see these job details. Keep phone numbers and exact addresses private.")
    Field("Expected budget in ₹",budget,12){budget=it}
    IstDatePickerField(
      selectedDateIso = date,
      onDateSelected = { date = it },
      label = "Preferred Date *"
    )
    Text("Location · "+user.location.publicAreaLabel().ifBlank { "Set your location in Profile first" })
    Field("Search radius in km (1–100)",radius,3){radius=it}
    Text("Without GPS, matching uses the same PIN or area.")
  }
}

@Composable
fun CustomerOffers(r:ServiceRequirement, address:String, edit:()->Unit, profile:(String,String)->Unit, booked:()->Unit) {
  var choosing by remember { mutableStateOf("") }
  var cancel by remember { mutableStateOf(false) }
  var destination by remember { mutableStateOf(address) }
  if(r.status!="open") {
    r.responses.find { it.providerId==r.selectedWorker }?.let { Text("Booked with "+it.providerName) }
    return
  }
  Text("My quotes ("+r.responses.size+") · "+r.radiusKm+" km")
  r.responses.forEach { q ->
    HorizontalDivider()
    TextButton(onClick={profile(q.providerId,q.providerName)}){Text(q.providerName+" · View profile")}
    val timeLabel = if (q.availableTime.isNotBlank()) " · ${IstScheduleUtils.formatDisplayTime(q.availableTime)} IST" else ""
    Text("₹${q.offeredPrice} · ${IstScheduleUtils.formatDisplayDate(q.availableDate)}$timeLabel")
    if(q.duration.isNotBlank())Text("Duration · "+q.duration)
    if(q.message.isNotBlank())Text(q.message)
    Button(enabled=q.quoteId.isNotBlank(),onClick={choosing=q.quoteId}){Text("Choose worker")}
    if(choosing.isNotBlank() && choosing==q.quoteId) {
      var confirmDate by remember(q.quoteId) {
        mutableStateOf(q.availableDate.ifBlank { r.preferredDate }.takeIf { IstScheduleUtils.isValidDate(it) }.orEmpty())
      }
      var confirmTime by remember(q.quoteId) {
        mutableStateOf(q.availableTime.takeIf { IstScheduleUtils.isValidAppointmentTime(confirmDate, it) }.orEmpty())
      }
      ActionForm("Confirm booking","Confirm",{choosing=""},destination.isNotBlank() && IstScheduleUtils.isValidAppointmentTime(confirmDate, confirmTime),{
        WorkvayaRepository.chooseQuote(r.id,q.quoteId,destination.trim(),confirmDate.trim(),confirmTime.trim())
      },{choosing="";booked()}) {
        Text(q.providerName+" · ₹"+q.offeredPrice)
        Text("Only this worker will receive the address. Other quotes will close.")
        IstDatePickerField(
          selectedDateIso = confirmDate,
          onDateSelected = { confirmDate = it },
          label = "Appointment Date *",
          disableTodayWhenPastNinePm = true
        )
        IstAppointmentTimeField(
          selectedDateIso = confirmDate,
          selectedTime24 = confirmTime,
          onTimeSelected = { confirmTime = it },
          label = "Appointment Time (IST) *"
        )
        Field("Service address",destination,500){destination=it}
      }
    }
  }
  Row {
    TextButton(onClick=edit){Text("Edit")}
    TextButton(onClick={cancel=true}){Text("Cancel request")}
  }
  if(cancel) ActionForm("Cancel this request?","Cancel request",{cancel=false},submit={
    WorkvayaRepository.changeRequest(r.id,mapOf("cancel" to true))
  },done={cancel=false}) {Text("Workers will no longer see this request.")}
}

@Composable
fun WorkerOffer(r:ServiceRequirement, workerId:String) {
  var show by remember { mutableStateOf(false) }
  val mine=r.responses.firstOrNull { it.providerId==workerId }
  var amount by remember(r.expectedBudget){ mutableStateOf(r.expectedBudget.toString()) }
  var duration by remember { mutableStateOf("") }
  var date by remember(r.preferredDate) { mutableStateOf(r.preferredDate.takeIf { IstScheduleUtils.isValidDate(it) }.orEmpty()) }
  var note by remember { mutableStateOf("") }
  if(r.additionalDetails.isNotBlank())Text(r.additionalDetails)
  Text(r.category.replace('_',' ')+" · "+r.radiusKm+" km")
  if(mine!=null) Text("Your quote · ₹"+mine.offeredPrice)
  Button(onClick={show=true}){Text(if(mine==null)"I'm interested" else "Withdraw quote")}
  if(!show)return
  if(mine!=null) {
    ActionForm("Withdraw your quote?","Withdraw",{show=false},submit={WorkvayaRepository.withdrawQuote(r.id)},done={show=false}) {Text(r.serviceRequired)}
  } else {
    ActionForm("Send a quote","Send",{show=false},(amount.toDoubleOrNull()?:0.0)>0 && IstScheduleUtils.isValidDate(date),{
      WorkvayaRepository.sendQuote(r.id,mapOf("offeredPrice" to (amount.toDoubleOrNull()?:0.0),
        "availableDate" to date.trim(),"duration" to duration.trim(),"message" to note.trim()))
    },{show=false}) {
      Text(r.serviceRequired+" · The customer chooses one worker.")
      Field("Your price in ₹",amount,12){amount=it}
      Field("Estimated duration",duration,80){duration=it}
      IstDatePickerField(
        selectedDateIso = date,
        onDateSelected = { date = it },
        label = "Available Date *"
      )
      Field("Message (optional)",note,300){note=it}
    }
  }
}