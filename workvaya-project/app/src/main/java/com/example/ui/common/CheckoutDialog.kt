package com.example.ui.common
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
@Composable
fun CheckoutDialog(serviceTitle:String,amount:Double,onDismiss:()->Unit,onPaymentSuccess:(String,String)->Unit) {
  AlertDialog(onDismissRequest=onDismiss,title={Text("Unavailable in Beta-1")},
    text={Text("Select an actual provider from Services to request a booking. Pay the worker directly after booking acceptance.")},
    confirmButton={TextButton(onClick=onDismiss){Text("Close")}})
}
