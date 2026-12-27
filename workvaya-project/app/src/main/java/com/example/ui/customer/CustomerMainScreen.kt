package com.example.ui.customer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AppStrings
import com.example.data.model.SuperAppCatalog
import com.example.data.model.SuperAppOperations
import com.example.data.repository.WorkvayaRepository
import com.example.ui.auth.AuthViewModel

/**
 * Simplified 3-tab Customer shell:
 * Dashboard | Services | Profile
 */
@Composable
fun CustomerMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  val user by authViewModel.currentUser.collectAsState()
  val activeWorkspace by authViewModel.activeWorkspace.collectAsState()
  val isDemoMode by authViewModel.isDemoMode.collectAsState()
  val strings = AppStrings.forLanguage(user?.language ?: AppLanguage.EN)
  val cartItems by SuperAppOperations.cartItems.collectAsState()
  val cartQty = cartItems.sumOf { it.quantity }

  var selectedTab by remember(activeWorkspace) { mutableIntStateOf(0) }
  var exploreInitialQuery by remember(activeWorkspace) { mutableStateOf("") }
  var selectedCategoryId by remember(activeWorkspace) { mutableStateOf<String?>(null) }
  var showCart by remember(activeWorkspace) { mutableStateOf(false) }
  var showOpsCenter by remember(activeWorkspace) { mutableStateOf(false) }
  var showNotificationsScreen by remember(activeWorkspace) { mutableStateOf(false) }
  var showSettingsScreen by remember(activeWorkspace) { mutableStateOf(false) }

  val labels = listOf(strings.tabHome, strings.tabServices, strings.tabProfile)
  val activeIcons = listOf(Icons.Filled.Home, Icons.Filled.Build, Icons.Filled.Person)
  val inactiveIcons = listOf(Icons.Outlined.Home, Icons.Outlined.Build, Icons.Outlined.PersonOutline)

  val hideChrome = showNotificationsScreen || showSettingsScreen

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
      if (!hideChrome) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          labels.forEachIndexed { index, label ->
            val selected = selectedTab == index && selectedCategoryId == null
            NavigationBarItem(
              selected = selected,
              onClick = {
                selectedCategoryId = null
                selectedTab = index
              },
              icon = {
                Icon(if (selected) activeIcons[index] else inactiveIcons[index], contentDescription = label)
              },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
          }
        }
      }
    }
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(bottom = innerPadding.calculateBottomPadding())) {
      val marketError by WorkvayaRepository.marketplaceError.collectAsState()
      marketError?.let { message ->
        Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
          Text(message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.statusBarsPadding().padding(10.dp))
        }
      }

      if (isDemoMode) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().statusBarsPadding()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Text(
              "Demo Mode — Sample Preview Data",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer
            )
          }
        }
      }

      Box(modifier = Modifier.weight(1f).background(MaterialTheme.colorScheme.background)) {
        when {
          showNotificationsScreen -> {
            NotificationScreen(
              onBack = { showNotificationsScreen = false },
              onOpenOrders = {
                showNotificationsScreen = false
                selectedTab = 1
              }
            )
          }
          showSettingsScreen -> {
            SettingsScreen(
              authViewModel = authViewModel,
              onBack = { showSettingsScreen = false },
              onOpenNotifications = {
                showSettingsScreen = false
                showNotificationsScreen = true
              },
              onLogout = onLogout
            )
          }
          selectedCategoryId != null && user != null -> {
            val openCategory = SuperAppCatalog.byId(selectedCategoryId!!)
            if (openCategory != null) {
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
            }
          }
          else -> {
            when (selectedTab) {
              0 -> HomeScreen(
                authViewModel = authViewModel,
                onOpenCategory = { id ->
                  SuperAppCatalog.markRecent(id)
                  exploreInitialQuery = ""
                  selectedTab = 1
                },
                onNavigateExplore = { q ->
                  exploreInitialQuery = q
                  selectedTab = 1
                },
                onOpenNotifications = { showNotificationsScreen = true }
              )
              1 -> CustomerServicesScreen(
                viewModel = authViewModel,
                initialQuery = exploreInitialQuery
              )
              2 -> ProfileScreen(
                viewModel = authViewModel,
                onOpenSettings = { showSettingsScreen = true },
                onOpenNotifications = { showNotificationsScreen = true },
                onLogout = onLogout
              )
            }
          }
        }
      }
    }
  }
}
