package com.example.ui.provider

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.model.ServiceCategory
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaMediaPicker
import java.io.File

@Composable
fun ProviderServicesScreen(viewModel: AuthViewModel) {
  val listings by WorkvayaRepository.listings.collectAsState()
  val activeUserId = viewModel.currentUser.collectAsState().value?.id ?: "u_2"
  var showAddDialog by remember { mutableStateOf(false) }

  if (showAddDialog) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ServiceCategory.HOME_SERVICES) }
    var photoPaths by remember { mutableStateOf<List<String>>(emptyList()) }
    val draftRef = remember { "listing_draft_${System.currentTimeMillis()}" }

    Dialog(onDismissRequest = { showAddDialog = false }) {
      Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        LazyColumn(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          item { Text("Add Service / Product Listing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
          item { OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Service or item title") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
          item { OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth()) }
          item { OutlinedTextField(value = priceText, onValueChange = { priceText = it.filter { ch -> ch.isDigit() || ch == '.' } }, label = { Text("Price (₹)") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(ServiceCategory.entries.take(6)) { cat ->
                FilterChip(
                  selected = selectedCategory == cat,
                  onClick = { selectedCategory = cat },
                  label = { Text(cat.displayName) },
                  modifier = Modifier.heightIn(min = 48.dp)
                )
              }
            }
          }
          item {
            WorkvayaMediaPicker(
              ownerUserId = activeUserId,
              entityRef = draftRef,
              purpose = MediaPurpose.PRODUCT_LISTING,
              title = "Product, Menu, or Service Photos",
              subtitle = "Upload real photos of your work, food, shop, or products.",
              maxPhotos = 6,
              allowMultiple = true,
              onAttachmentsChanged = { list -> photoPaths = list.map { it.localPath } }
            )
          }
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(onClick = { showAddDialog = false }, modifier = Modifier.weight(1f).height(48.dp)) { Text("Cancel") }
              Button(
                enabled = title.isNotBlank() && (priceText.toDoubleOrNull() ?: 0.0) > 0.0,
                onClick = {
                  WorkvayaRepository.addServiceListing(
                    title = title,
                    category = selectedCategory,
                    description = description.ifBlank { selectedCategory.displayName },
                    price = priceText.toDoubleOrNull() ?: 499.0,
                    pricingType = "Fixed",
                    photoPaths = photoPaths
                  )
                  showAddDialog = false
                },
                modifier = Modifier.weight(1f).height(48.dp)
              ) { Text("Publish") }
            }
          }
        }
      }
    }
  }

  Column(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("My Service Listings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Button(onClick = { showAddDialog = true }, modifier = Modifier.height(48.dp)) {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(4.dp))
        Text("Add Listing")
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxWidth().weight(1f),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      items(listings, key = { it.id }) { listing ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (listing.photoPaths.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listing.photoPaths) { path ->
                  AsyncImage(
                    model = File(path),
                    contentDescription = "${listing.title} photograph",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 100.dp, height = 74.dp).clip(RoundedCornerShape(10.dp))
                  )
                }
              }
            }
            Text(listing.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("Category: ${listing.category.displayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Text("Price: ₹${listing.price}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            StatusPill("Approved & Active")
          }
        }
      }
    }
  }
}
