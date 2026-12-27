package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaPurpose
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.common.*
import java.io.File

@Composable
fun CustomerServicesScreen(
  viewModel: AuthViewModel,
  initialQuery: String = ""
) {
  val user by viewModel.currentUser.collectAsState()
  val activeUser = user ?: return
  var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Browse Services, 1 = Services Needed, 2 = My Bookings
  var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
  var selectedService by remember { mutableStateOf<ServiceListing?>(null) }
  var viewingProviderId by remember { mutableStateOf<Pair<String, String>?>(null) } // Pair(providerId, providerName)
  var showPostRequirementDialog by remember { mutableStateOf(false) }
  var toastMsg by remember { mutableStateOf("") }

  val services by WorkvayaRepository.listings.collectAsState()
  val bookings by WorkvayaRepository.bookings.collectAsState()
  val serviceRequirements by WorkvayaRepository.serviceRequirements.collectAsState()
  val myRequirements = serviceRequirements.filter { it.customerId == activeUser.id }
  val myBookings = bookings.filter { it.customerId == activeUser.id }

  if (viewingProviderId != null) {
    val (pId, pName) = viewingProviderId!!
    ProviderPublicProfileScreen(
      providerId = pId,
      providerName = pName,
      onBack = { viewingProviderId = null },
      onBookService = { svc ->
        viewingProviderId = null
        toastMsg = "Booking request sent. Awaiting provider."
      }
    )
    return
  }

  if (selectedService != null) {
    val svc = selectedService!!
    MarketplaceBookingDialog(service = svc, address = activeUser.location.fullLabel(),
      onDismiss = { selectedService = null }, onBooked = { selectedService = null; toastMsg = "Booking request sent. Awaiting provider." })
  }

  var editing by remember { mutableStateOf<ServiceRequirement?>(null) }
  var distanceLimit by remember { mutableIntStateOf(0) }
  var maxPrice by remember { mutableStateOf("") }
  var available by remember { mutableStateOf(false) }
  var filters by remember { mutableStateOf(false) }
  if(showPostRequirementDialog) {
    EditNeed(activeUser,editing,{showPostRequirementDialog=false; editing=null},{
      toastMsg=if(editing==null)"Request posted." else "Request updated."
      selectedSubTab=1
      showPostRequirementDialog=false
      editing=null
    })
  }

  Column(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Header & Search
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 2.dp,
      shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(if(selectedSubTab==1)"My Requests" else if(selectedSubTab==2)"My Bookings" else "Services",
            style = MaterialTheme.typography.titleLarge, modifier=Modifier.weight(1f), fontWeight = FontWeight.Bold)
          if(selectedSubTab!=2) TextButton(onClick={selectedSubTab=2}){Text("Bookings")}
          else TextButton(onClick={selectedSubTab=0}){Text("Services")}
          if (selectedSubTab == 1) {
            Button(
              onClick = { showPostRequirementDialog = true },
              modifier = Modifier.height(40.dp).testTag("post_requirement_button"),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Post")
            }
          }
        }

        if (selectedSubTab == 0) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search available services, providers...", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Filled.Clear, contentDescription = "Clear")
                }
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("services_search_field"),
            shape = RoundedCornerShape(14.dp),
            singleLine = true
          )
        }
      }
    }

    if(selectedSubTab==0) {
      Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.SpaceBetween) {
        TextButton(onClick={filters=!filters}){Text(if(filters)"Hide filters" else "Filters")}
        TextButton(onClick={selectedSubTab=1;showPostRequirementDialog=true}){Text("Can't find it? Post a request")}
      }
      if(filters){
        LazyRow(contentPadding=PaddingValues(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
          item { FilterChip(selected=available,onClick={available=!available},label={Text("Available now")}) }
          items(listOf(0,5,10,25,50,100)){ km ->
            FilterChip(selected=distanceLimit==km,onClick={distanceLimit=km},label={Text(if(km==0)"Any area" else "$km km")})
          }
        }
        OutlinedTextField(maxPrice,{maxPrice=it.filter { ch->ch.isDigit() }.take(7)},label={Text("Maximum price in ₹")},singleLine=true,modifier=Modifier.padding(horizontal=16.dp))
      }
    }
    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val subTabs = listOf(
        "Find Services",
        "Post a Request"
      )
      items(subTabs.size) { idx ->
        FilterChip(
          selected = selectedSubTab == idx,
          onClick = { selectedSubTab = idx },
          label = { Text(subTabs[idx]) },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
    }

    if (toastMsg.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
      ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(8.dp))
          Text(toastMsg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          IconButton(onClick = { toastMsg = "" }) {
            Icon(Icons.Filled.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
      when (selectedSubTab) {
        0 -> {
          val q = searchQuery.trim().lowercase()
          val filteredServices = services.filter { svc ->
            val searchable=listOf(svc.title,svc.category.displayName,svc.providerName,svc.description,svc.location).joinToString(" ").lowercase()
            svc.providerId!=activeUser.id &&
              q.split(" ").all { term ->
                if (term == "ac") Regex("""\bac\b|air condition""").containsMatchIn(searchable)
                else searchable.contains(term)
              } &&
              (!available || svc.availability=="AVAILABLE_NOW") &&
              (distanceLimit==0 || (svc.distanceKm>=0 && svc.distanceKm<=distanceLimit)) &&
              svc.price <= (maxPrice.toDoubleOrNull()?:Double.MAX_VALUE)
          }.sortedBy { if(it.distanceKm<0)Double.MAX_VALUE else it.distanceKm }
          if (filteredServices.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              EmptyStateView(
                icon = Icons.Filled.Handyman,
                title = "No services available",
                message = "No matching services found in your area yet."
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(filteredServices, key = { it.id }) { svc ->
                WorkvayaCard(
                  modifier = Modifier.fillMaxWidth().clickable {
                    viewingProviderId = svc.providerId to svc.providerName
                  }
                ) {
                  Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                  ) {
                    WorkvayaAvatar(userId=svc.providerId,displayName=svc.providerName,size=44.dp,remoteUrl=svc.avatarUrl)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(svc.providerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("${svc.title} • ${svc.category.displayName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("₹${String.format("%.2f", svc.price)} · ${svc.estimatedDuration}",
                        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                      if (svc.rating > 0.0) RatingBadge(rating = svc.rating)
                    }
                    Button(
                      onClick = { selectedService = svc },
                      shape = RoundedCornerShape(12.dp),
                      modifier = Modifier.height(48.dp).testTag("book_service_${svc.id}")
                    ) {
                      Text("Book Now")
                    }
                  }
                  Column(Modifier.padding(start=14.dp,end=14.dp,bottom=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    val area=if(svc.distanceKm>=0) "${svc.distanceKm} km · ${svc.location}" else svc.location
                    Text(area+" · "+svc.availability.replace('_',' ').lowercase(),style=MaterialTheme.typography.bodySmall)
                  }
                }
              }
            }
          }
        }
        1 -> {
          // Services Needed / Post Requirement
          if (myRequirements.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EmptyStateView(
                  icon = Icons.Filled.Assignment,
                  title = "No services needed posted",
                  message = "Post your custom service requirement to receive quotes from nearby providers."
                )
                Button(
                  onClick = { showPostRequirementDialog = true },
                  modifier = Modifier.height(48.dp),
                  shape = RoundedCornerShape(12.dp)
                ) {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Post a Request")
                }
              }
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(myRequirements, key = { it.id }) { req ->
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(16.dp)
                ) {
                  Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(req.serviceRequired, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                      StatusPill(req.status.uppercase())
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("Budget: ₹${req.expectedBudget}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                      val timeSuffix = if (req.preferredTime.isNotBlank()) " at ${IstScheduleUtils.formatDisplayTime(req.preferredTime)}" else ""
                      Text("When: ${IstScheduleUtils.formatDisplayDate(req.preferredDate)}$timeSuffix", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (req.additionalDetails.isNotBlank()) {
                      Text("Details: ${req.additionalDetails}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Location: ${req.location}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    CustomerOffers(req,activeUser.location.fullLabel(),
                      edit={editing=req;showPostRequirementDialog=true},
                      profile={id,name->viewingProviderId=id to name},
                      booked={selectedSubTab=2;toastMsg="Worker booked."})
                  }
                }
              }
            }
          }
        }
        2 -> {
          // My Bookings
          var expandedBookingId by remember { mutableStateOf<String?>(null) }
          if (myBookings.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              EmptyStateView(
                icon = Icons.Filled.BookmarkBorder,
                title = "No active bookings",
                message = "Choose a service or confirm a quote to track bookings here."
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(bottom = 24.dp)
            ) {
              items(myBookings, key = { it.id }) { booking ->
                val showPhotos = expandedBookingId == booking.id
                Card(
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(16.dp)
                ) {
                  Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(booking.serviceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                      StatusPill(booking.status.label)
                    }

                    HorizontalDivider()

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text("Date & Time: ${booking.date} at ${booking.time}", style = MaterialTheme.typography.bodySmall)
                      Text("₹${booking.amount}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    com.example.ui.common.WorkVayaDirectPay(booking.id, booking.status.name)
                    Text("Provider: ${booking.providerName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text("Invoice: ${booking.invoiceNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    BookingContactActionsRow(booking = booking, isWorkerView = false)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      if (booking.status == BookingStatus.ACCEPTED || booking.status == BookingStatus.SCHEDULED) {
                        Button(
                          onClick = { WorkvayaRepository.updateBookingStatus(booking.id, BookingStatus.CANCELLED) },
                          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
                          modifier = Modifier.weight(1f).height(48.dp),
                          shape = RoundedCornerShape(12.dp)
                        ) {
                          Text("Cancel")
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
