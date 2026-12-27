package com.example.ui.customer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ServiceListing
import com.example.data.remote.MarketplacePublicProfileDto
import com.example.data.repository.WorkvayaRepository
import com.example.ui.common.MarketplaceBookingDialog
import com.example.ui.common.StatusPill
import com.example.ui.common.WorkvayaAvatar
import com.example.ui.common.WorkvayaCard

@Composable
fun ProviderPublicProfileScreen(providerId:String,providerName:String,onBack:()->Unit,onBookService:(ServiceListing)->Unit) {
  val listings by WorkvayaRepository.listings.collectAsState()
  var profile by remember(providerId) { mutableStateOf<MarketplacePublicProfileDto?>(null) }
  var failed by remember(providerId) { mutableStateOf("") }
  var selected by remember { mutableStateOf<ServiceListing?>(null) }
  LaunchedEffect(providerId) {
    val r=WorkvayaRepository.loadPublicProfile(providerId)
    profile=r.getOrNull()
    failed=r.exceptionOrNull()?.message.orEmpty()
  }
  selected?.let { service ->
    MarketplaceBookingDialog(service,WorkvayaRepository.currentUser.value?.location?.fullLabel().orEmpty(),
      onDismiss={selected=null},onBooked={selected=null;onBookService(service)})
  }
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    item {
      TextButton(onClick=onBack){Text("Back")}
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        WorkvayaAvatar(
          userId = providerId,
          displayName = profile?.name ?: providerName,
          size = 56.dp,
          remoteUrl = profile?.avatarUrl
        )
        Column {
          Text(profile?.name ?: providerName,style=MaterialTheme.typography.headlineSmall)
          profile?.workVayaId?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
        }
      }
      profile?.let { p ->
        Text(p.headline.ifBlank{"Service Provider"})
        Text(p.area)
        Text("Completed jobs: ${p.completed}")
        Text("Rating: No verified reviews yet")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (p.emailVerified) StatusPill("Email Verified")
        }
        if(p.experience.isNotBlank()) Text("Experience: ${p.experience}")
        if(p.skills.isNotEmpty()) Text("Skills: ${p.skills.joinToString()}")
      } ?: Text(failed.ifBlank{"Loading public profile…"})
      Text("Published services",style=MaterialTheme.typography.titleMedium)
    }
    items(listings.filter { it.providerId==providerId },key={it.id}) { service ->
      WorkvayaCard(modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
          if(service.description.isNotBlank())Text(service.description)
          Text(service.title,style=MaterialTheme.typography.titleMedium)
          Text("₹${String.format("%.2f",service.price)} · ${service.estimatedDuration}")
          Button(onClick={selected=service}){Text("Request booking")}
        }
      }
    }
  }
}
