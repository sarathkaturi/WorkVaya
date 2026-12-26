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
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf("") }
  val requestId = remember(service.id) { java.util.UUID.randomUUID().toString() }
  AlertDialog(
    onDismissRequest={ if(!busy) onDismiss() },
    title={Text("Request booking")},
    text={
      Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(service.title,style=MaterialTheme.typography.titleMedium)
        Text("₹${String.format("%.2f",service.price)} · ${service.estimatedDuration}")
        Text("Online payment is not enabled in Beta-1. No payment will be collected. The provider must accept your request.")
        OutlinedTextField(date,{date=it},label={Text("Date (YYYY-MM-DD)")},singleLine=true,enabled=!busy)
        OutlinedTextField(time,{time=it},label={Text("Time (HH:MM, 24-hour IST)")},singleLine=true,enabled=!busy)
        OutlinedTextField(destination,{destination=it},label={Text("Service address")},enabled=!busy)
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
      }
    },
    confirmButton={Button(enabled=!busy&&date.isNotBlank()&&time.isNotBlank()&&destination.isNotBlank(),onClick={
      busy=true
      scope.launch {
        val result=WorkvayaRepository.requestBooking(service,date.trim(),time.trim(),destination.trim(),requestId)
        busy=false
        if(result.isSuccess) onBooked() else error=result.exceptionOrNull()?.message ?: "Booking failed. Please try again."
      }
    }){Text(if(busy)"Submitting…" else "Send booking request")}},
    dismissButton={TextButton(enabled=!busy,onClick=onDismiss){Text("Cancel")}}
  )
}
