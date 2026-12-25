package com.example.ui.customer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.data.repository.WorkvayaRepository
import com.example.ui.common.*
import com.example.ui.theme.WorkvayaBurgundy
import com.example.ui.theme.WorkvayaRed

/**
 * Dedicated Category Discovery & Workflow Screen (Screens 3–9 of WORKVAYA 2.0 Master Prompt).
 * Renders distinct real-photo banners, canonical service options, and category-specific forms.
 */
@Composable
fun CategoryDetailScreen(
  category: SuperCategory,
  userLocation: UserLocation,
  onBack: () -> Unit,
  onOpenExplore: (String) -> Unit
) {
  BackHandler { onBack() }

  var selectedService by remember(category.id) { mutableStateOf(category.services.first()) }
  val offers = remember(category.id) { SuperAppCatalog.sampleOffersFor(category) }

  // Category-specific form state
  var fieldA by remember(category.id) {
    mutableStateOf(
      when (category.workflowType) {
        CategoryWorkflowType.RIDE -> userLocation.cityOrVillage.ifBlank { "Current Location" }
        CategoryWorkflowType.DELIVERY -> userLocation.cityOrVillage.ifBlank { "Pickup Address" }
        CategoryWorkflowType.TRAVEL -> "Coorg, Karnataka"
        else -> userLocation.shortLabel()
      }
    )
  }
  var fieldB by remember(category.id) { mutableStateOf("") }
  var notes by remember(category.id) { mutableStateOf("") }
  var cartCount by remember(category.id) { mutableIntStateOf(1) }
  var checkoutOffer by remember { mutableStateOf<Pair<String, Double>?>(null) }
  var statusMessage by remember { mutableStateOf("") }
  var attachedPhotoPaths by remember(category.id) { mutableStateOf<List<String>>(emptyList()) }
  val activeUserId = WorkvayaRepository.currentUser.collectAsState().value?.id ?: "u_1"
  val (categoryMediaPurpose, categoryMediaHint) = remember(category.id) {
    com.example.data.media.MediaValidationRules.purposeForCategory(category.id)
  }

  checkoutOffer?.let { (title, amount) ->
    CheckoutDialog(
      serviceTitle = title,
      amount = amount,
      onDismiss = { checkoutOffer = null },
      onPaymentSuccess = { _, method ->
        val fakeListing = ServiceListing(
          id = "cat_${category.id}",
          title = title,
          category = ServiceCategory.HOME_SERVICES,
          providerId = "u_2",
          providerName = "${category.shortName} Partner",
          description = notes.ifBlank { "${category.name} — $selectedService" },
          price = amount,
          pricingType = if (method == "Quote") "Quote" else "Fixed",
          rating = 4.8,
          reviewCount = 42,
          location = userLocation.shortLabel(),
          providerVerified = true
        )
        WorkvayaRepository.createBooking(
          service = fakeListing,
          date = "2026-12-27",
          time = "11:30 AM",
          address = fieldA.ifBlank { userLocation.fullLabel() },
          notes = notes.ifBlank { selectedService },
          paymentMethod = method,
          isQuotation = method == "Quote",
          attachmentPaths = attachedPhotoPaths
        )
        val kind = when (category.workflowType) {
          CategoryWorkflowType.RIDE -> TransactionKind.RIDE
          CategoryWorkflowType.FOOD -> TransactionKind.FOOD_ORDER
          CategoryWorkflowType.GROCERY, CategoryWorkflowType.SHOPPING -> TransactionKind.CART_ORDER
          CategoryWorkflowType.HOME_SERVICE -> TransactionKind.HOME_SERVICE
          CategoryWorkflowType.TRAVEL -> TransactionKind.TRAVEL
          CategoryWorkflowType.DELIVERY -> TransactionKind.DELIVERY
          else -> TransactionKind.OTHER
        }
        val txnRes = SuperAppOperations.recordServiceTransaction(
          kind = kind,
          title = title,
          addressLabel = fieldA.ifBlank { userLocation.shortLabel() },
          baseAmount = amount,
          workflowType = category.workflowType,
          idempotencyKey = "cat-${category.id}-${title.hashCode()}-${System.currentTimeMillis() / 10000}",
          partnerName = "${category.shortName} Verified Partner",
          etaText = if (kind == TransactionKind.RIDE) "4 mins away" else "25–35 mins"
        )
        checkoutOffer = null
        statusMessage = if (method == "Quote") {
          "Quotation request sent for $title (demo sandbox)."
        } else {
          txnRes.fold(
            onSuccess = { t -> "Confirmed ${t.id} (GST ₹${String.format("%.2f", t.gstAmount)}). Track live in Orders & Ops!" },
            onFailure = { e -> e.message ?: "Request already processed." }
          )
        }
      }
    )
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    // Photo Hero Banner with Breadcrumb & Back
    item {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(235.dp)
      ) {
        Image(
          painter = painterResource(id = category.imageResId),
          contentDescription = category.altText,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(
                  WorkvayaBurgundy.copy(alpha = 0.55f),
                  WorkvayaBurgundy.copy(alpha = 0.85f)
                )
              )
            )
        )
        Column(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = Color.White.copy(alpha = 0.22f)
            ) {
              IconButton(onClick = onBack, modifier = Modifier.testTag("category_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
              }
            }
            Text(
              text = "All Categories  ›  ${category.shortName}",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.9f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = Color.White,
              modifier = Modifier.size(48.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(category.icon, contentDescription = null, tint = WorkvayaRed, modifier = Modifier.size(26.dp))
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(category.name, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
              Text(category.description, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
            }
          }
        }
      }
    }

    // Status feedback banner
    if (statusMessage.isNotEmpty()) {
      item {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
          Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(statusMessage, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            IconButton(onClick = { statusMessage = "" }) {
              Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }

    // Canonical Service Options
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Select Service Option",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(category.services) { svc ->
            FilterChip(
              selected = selectedService == svc,
              onClick = { selectedService = svc },
              label = { Text(svc) },
              modifier = Modifier.heightIn(min = 48.dp)
            )
          }
        }
      }
    }

    // Category-Specific Workflow Panel
    item {
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          when (category.workflowType) {
            CategoryWorkflowType.RIDE -> {
              Text("Book $selectedService", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              OutlinedTextField(value = fieldA, onValueChange = { fieldA = it }, label = { Text("Pickup Location") }, leadingIcon = { Icon(Icons.Filled.MyLocation, contentDescription = null) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              OutlinedTextField(value = fieldB, onValueChange = { fieldB = it }, label = { Text("Destination") }, leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              WorkvayaGradientButton(
                text = "REQUEST RIDE (EST. ₹${if (selectedService.contains("Bike", true)) "49" else if (selectedService.contains("Auto", true)) "85" else "179"})",
                onClick = {
                  val est = if (selectedService.contains("Bike", true)) 49.0 else if (selectedService.contains("Auto", true)) 85.0 else 179.0
                  checkoutOffer = "$selectedService: $fieldA → ${fieldB.ifBlank { "City Center" }}" to est
                },
                modifier = Modifier.fillMaxWidth()
              )
            }
            CategoryWorkflowType.DELIVERY -> {
              Text("Schedule $selectedService", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              OutlinedTextField(value = fieldA, onValueChange = { fieldA = it }, label = { Text("Pickup Address") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              OutlinedTextField(value = fieldB, onValueChange = { fieldB = it }, label = { Text("Drop Address") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Package details & weight (e.g. 2 kg box)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              WorkvayaGradientButton(
                text = "BOOK PARCEL (EST. ₹79)",
                onClick = { checkoutOffer = "$selectedService (${notes.ifBlank { "Standard parcel" }})" to 79.0 },
                modifier = Modifier.fillMaxWidth()
              )
            }
            CategoryWorkflowType.FOOD, CategoryWorkflowType.GROCERY, CategoryWorkflowType.SHOPPING -> {
              Text("$selectedService • Quick Cart", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text("Choose an item below or set quantity for fast doorstep delivery.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Quantity: $cartCount", style = MaterialTheme.typography.titleSmall)
                OutlinedButton(onClick = { if (cartCount > 1) cartCount -= 1 }, modifier = Modifier.height(48.dp)) { Text("−") }
                OutlinedButton(onClick = { cartCount += 1 }, modifier = Modifier.height(48.dp)) { Text("+") }
              }
              val first = offers.first()
              WorkvayaGradientButton(
                text = "CHECKOUT ₹${(first.price * cartCount).toInt()} ($cartCount ITEM${if (cartCount > 1) "S" else ""})",
                onClick = { checkoutOffer = "${first.title} × $cartCount" to (first.price * cartCount) },
                modifier = Modifier.fillMaxWidth()
              )
            }
            CategoryWorkflowType.TRAVEL -> {
              Text("Plan $selectedService", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              OutlinedTextField(value = fieldA, onValueChange = { fieldA = it }, label = { Text("Destination") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              OutlinedTextField(value = fieldB, onValueChange = { fieldB = it }, label = { Text("Dates & Guests (e.g. 26–28 Dec • 2 Guests)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              WorkvayaGradientButton(
                text = "CHECK & RESERVE STAY",
                onClick = { checkoutOffer = "$selectedService in $fieldA" to 2199.0 },
                modifier = Modifier.fillMaxWidth()
              )
            }
            CategoryWorkflowType.JOBS, CategoryWorkflowType.FREELANCE -> {
              Text(category.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              Text(
                "Browse live verified openings, submit applications or proposals, and track interviews or milestones directly inside Explore & Work.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              WorkvayaGradientButton(
                text = "EXPLORE ${category.shortName.uppercase()} LISTINGS",
                onClick = { onOpenExplore(selectedService) },
                modifier = Modifier.fillMaxWidth()
              )
            }
            else -> {
              Text("Book / Enquire: $selectedService", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
              OutlinedTextField(value = fieldA, onValueChange = { fieldA = it }, label = { Text("Location / Preferred Mode") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), singleLine = true)
              OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Describe your requirement or preferred time") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
              if (category.workflowType == CategoryWorkflowType.HEALTHCARE) {
                Text(
                  "Note: WORKVAYA connects patients with qualified clinics and practitioners. It does not provide automated medical diagnoses.",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              WorkvayaGradientButton(
                text = "REQUEST BOOKING / QUOTE",
                onClick = { checkoutOffer = "$selectedService • ${category.shortName}" to offers.first().price },
                modifier = Modifier.fillMaxWidth()
              )
            }
          }
          WorkvayaMediaPicker(
            ownerUserId = activeUserId,
            entityRef = "booking_draft:${category.id}",
            purpose = categoryMediaPurpose,
            title = "${category.shortName} Photos",
            subtitle = categoryMediaHint,
            categoryId = category.id,
            maxPhotos = 4,
            allowMultiple = true,
            aiAnalysisSeparateNotice = true,
            onAttachmentsChanged = { list -> attachedPhotoPaths = list.map { it.localPath } }
          )
        }
      }
    }

    // Photo-Rich Popular Picks in this Category
    item {
      SectionHeader(
        title = "Popular in ${category.shortName}",
        modifier = Modifier.padding(horizontal = 16.dp)
      )
    }
    items(offers) { offer ->
      WorkvayaCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Image(
            painter = painterResource(id = offer.imageResId),
            contentDescription = offer.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(width = 88.dp, height = 72.dp)
              .clip(RoundedCornerShape(14.dp))
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(offer.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(offer.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (offer.price > 0) PriceText(amount = offer.price, unit = offer.unit) else StatusPill("Free")
              RatingBadge(rating = offer.rating)
            }
          }
          if (SuperAppOperations.isCartCompatible(category.workflowType) && offer.price > 0) {
            Button(
              onClick = {
                val res = SuperAppOperations.addToCart(offer, category.workflowType)
                statusMessage = res.getOrElse { it.message ?: "Could not add to cart" }
              },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.height(48.dp)
            ) {
              Text("Add")
            }
          } else {
            Button(
              onClick = { checkoutOffer = offer.title to offer.price },
              shape = RoundedCornerShape(999.dp),
              modifier = Modifier.height(48.dp)
            ) {
              Text(if (offer.price == 0.0) "Reserve" else "Book")
            }
          }
        }
      }
    }
  }
}
