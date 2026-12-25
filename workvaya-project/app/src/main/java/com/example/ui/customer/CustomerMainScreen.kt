package com.example.ui.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppStrings
import com.example.data.model.SuperAppCatalog
import com.example.data.model.SuperAppOperations
import com.example.ui.auth.AuthViewModel

/**
 * Main 5-tab mobile shell aligned strictly with the WorkVaya PRD:
 * Home | Explore | Work | Chats | Profile
 */
@Composable
fun CustomerMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  val user by authViewModel.currentUser.collectAsState()
  val strings = AppStrings.forLanguage(user?.language ?: com.example.data.model.AppLanguage.EN)
  val conversations by com.example.data.repository.WorkvayaRepository.conversations.collectAsState()
  val unreadChats = conversations.sumOf { it.unreadCount }
  val cartItems by SuperAppOperations.cartItems.collectAsState()
  val cartQty = cartItems.sumOf { it.quantity }

  var selectedTab by remember { mutableIntStateOf(0) }
  var exploreInitialQuery by remember { mutableStateOf("") }
  var selectedCategoryId by remember { mutableStateOf<String?>(null) }
  var showCart by remember { mutableStateOf(false) }
  var showOpsCenter by remember { mutableStateOf(false) }

  if (showCart) {
    UniversalCartDialog(
      onDismiss = { showCart = false },
      onOrderConfirmed = {
        showCart = false
        showOpsCenter = true
      }
    )
  }
  if (showOpsCenter) {
    OperationsCenterDialog(
      referralCode = user?.referralCode ?: "WVY2026",
      onDismiss = { showOpsCenter = false }
    )
  }

  val labels = listOf(strings.tabHome, strings.tabExplore, strings.tabWork, strings.tabChats, strings.tabProfile)
  val activeIcons = listOf(Icons.Filled.Home, Icons.Filled.Search, Icons.Filled.Work, Icons.Filled.Chat, Icons.Filled.Person)
  val inactiveIcons = listOf(Icons.Outlined.Home, Icons.Outlined.Search, Icons.Outlined.WorkOutline, Icons.Outlined.ChatBubbleOutline, Icons.Outlined.PersonOutline)

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    floatingActionButton = {
      if (selectedTab == 0 || selectedTab == 1 || selectedCategoryId != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          SmallFloatingActionButton(
            onClick = { showOpsCenter = true },
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            shape = RoundedCornerShape(999.dp)
          ) {
            Icon(Icons.Filled.ReceiptLong, contentDescription = "Orders & Ops")
          }
          if (cartQty > 0) {
            ExtendedFloatingActionButton(
              onClick = { showCart = true },
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
              shape = RoundedCornerShape(999.dp)
            ) {
              Icon(Icons.Filled.ShoppingCart, contentDescription = "Universal Cart", modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Cart ($cartQty)")
            }
          }
        }
      }
    },
    bottomBar = {
      NavigationBar {
        labels.forEachIndexed { index, label ->
          NavigationBarItem(
            selected = selectedTab == index && selectedCategoryId == null,
            onClick = {
              selectedCategoryId = null
              selectedTab = index
            },
            icon = {
              if (index == 3 && unreadChats > 0) {
                BadgedBox(badge = { Badge { Text("$unreadChats") } }) {
                  Icon(if (selectedTab == index && selectedCategoryId == null) activeIcons[index] else inactiveIcons[index], contentDescription = label)
                }
              } else {
                Icon(if (selectedTab == index && selectedCategoryId == null) activeIcons[index] else inactiveIcons[index], contentDescription = label)
              }
            },
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
          )
        }
      }
    }
  ) { innerPadding ->
    Box(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
      val openCategory = selectedCategoryId?.let { SuperAppCatalog.byId(it) }
      if (openCategory != null && user != null) {
        CategoryDetailScreen(
          category = openCategory,
          userLocation = user!!.location,
          onBack = { selectedCategoryId = null },
          onOpenExplore = { q ->
            selectedCategoryId = null
            exploreInitialQuery = q
            selectedTab = 1
          }
        )
      } else {
        when (selectedTab) {
          0 -> HomeScreen(
            authViewModel = authViewModel,
            onOpenCategory = { id ->
              SuperAppCatalog.markRecent(id)
              selectedCategoryId = id
            },
            onNavigateExplore = { q ->
              exploreInitialQuery = q
              selectedTab = 1
            },
            onNavigateWork = { selectedTab = 2 },
            onNavigateProfile = { selectedTab = 4 },
            onLogout = onLogout
          )
          1 -> ExploreScreen(
            viewModel = authViewModel,
            initialQuery = exploreInitialQuery,
            onOpenCategory = { id ->
              SuperAppCatalog.markRecent(id)
              selectedCategoryId = id
            }
          )
          2 -> WorkScreen(viewModel = authViewModel)
          3 -> ChatsScreen(viewModel = authViewModel)
          4 -> ProfileScreen(viewModel = authViewModel, onLogout = onLogout)
        }
      }
    }
  }
}
