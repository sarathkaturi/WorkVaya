package com.example.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.ServiceListing
import com.example.data.repository.WorkvayaRepository
import kotlinx.coroutines.launch

@Composable
fun MarketplaceBookingDialog(service: ServiceListing, address: String, onDismiss: () -> Unit, onBooked: () -> Unit) {
  val scope = rememberCoroutineScope()
  var date by remember { mutableStateOf("") }
  var time by remember { mutableStateOf("") }
  var destination by remember { mutableStateOf(address) }
  var notes by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val requestId = remember(service.id) { java.util.UUID.randomUUID().toString() }
  AlertDialog(
    onDismissRequest={ if(!busy) onDismiss() },
    title={Text("Confirm Booking")},
    text={
      Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(service.title,style=MaterialTheme.typography.titleMedium)
        Text("Provider: ${service.providerName}",style=MaterialTheme.typography.bodySmall)
        Text("₹${String.format("%.2f",service.price)} · ${service.estimatedDuration}")
        Text("No payment now. After acceptance, pay the worker directly by UPI or cash.")
        IstDatePickerField(
          selectedDateIso = date,
          onDateSelected = { date = it },
          label = "Appointment Date *",
          enabled = !busy,
          disableTodayWhenPastNinePm = true
        )
        IstAppointmentTimeField(
          selectedDateIso = date,
          selectedTime24 = time,
          onTimeSelected = { time = it },
          label = "Appointment Time (IST) *",
          enabled = !busy
        )
        OutlinedTextField(destination,{destination=it},label={Text("Service address *")},enabled=!busy)
        OutlinedTextField(notes,{notes=it.take(500)},label={Text("Instructions / notes (optional)")},enabled=!busy)
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
      }
    },
    confirmButton={Button(enabled=!busy && IstScheduleUtils.isValidAppointmentTime(date, time) && destination.isNotBlank(),onClick={
      busy=true
      scope.launch {
        val result=WorkvayaRepository.requestBooking(service,date.trim(),time.trim(),destination.trim(),requestId,notes.trim())
        busy=false
        if(result.isSuccess) onBooked() else error=result.exceptionOrNull()?.message ?: "Booking failed. Please try again."
      }
    }){Text(if(busy)"Submitting…" else "Confirm Booking")}},
    dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Cancel")}}
  )
}
