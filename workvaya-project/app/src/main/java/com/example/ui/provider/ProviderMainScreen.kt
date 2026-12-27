package com.example.ui.provider

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.data.repository.WorkvayaRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.auth.AuthViewModel
import com.example.ui.customer.NotificationScreen
import com.example.ui.customer.SettingsScreen

@Composable
fun ProviderMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  val activeWorkspace by authViewModel.activeWorkspace.collectAsState()
  val isDemoMode by authViewModel.isDemoMode.collectAsState()
  var selectedTab by remember(activeWorkspace) { mutableIntStateOf(0) }
  var showNotifications by remember(activeWorkspace) { mutableStateOf(false) }
  var showSettings by remember(activeWorkspace) { mutableStateOf(false) }

  val items = listOf("Dashboard", "Requests", "Services", "Earnings", "Profile")
  val activeIcons = listOf(Icons.Filled.Dashboard, Icons.Filled.Assignment, Icons.Filled.HomeRepairService, Icons.Filled.AccountBalanceWallet, Icons.Filled.Person)
  val inactiveIcons = listOf(Icons.Outlined.Dashboard, Icons.Outlined.Assignment, Icons.Outlined.HomeRepairService, Icons.Outlined.AccountBalanceWallet, Icons.Outlined.PersonOutline)
  val hideChrome = showNotifications || showSettings

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      if (!hideChrome) {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          items.forEachIndexed { index, item ->
            val selected = selectedTab == index
            NavigationBarItem(
              icon = { Icon(if (selected) activeIcons[index] else inactiveIcons[index], contentDescription = item) },
              label = { Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              selected = selected,
              onClick = { selectedTab = index }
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
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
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
          showNotifications -> {
            NotificationScreen(
              onBack = { showNotifications = false },
              onOpenOrders = {
                showNotifications = false
                selectedTab = 1
              }
            )
          }
          showSettings -> {
            SettingsScreen(
              authViewModel = authViewModel,
              onBack = { showSettings = false },
              onOpenNotifications = {
                showSettings = false
                showNotifications = true
              },
              onLogout = onLogout
            )
          }
          else -> {
            when (selectedTab) {
              0 -> ProviderHomeScreen(
                viewModel = authViewModel,
                onOpenRequests = { selectedTab = 1 },
                onOpenServices = { selectedTab = 2 },
                onOpenNotifications = { showNotifications = true }
              )
              1 -> ProviderOrdersScreen(authViewModel)
              2 -> ProviderServicesScreen(authViewModel)
              3 -> ProviderEarningsScreen(authViewModel)
              4 -> ProviderProfileScreen(
                viewModel = authViewModel,
                onOpenSettings = { showSettings = true },
                onLogout = onLogout
              )
            }
          }
        }
      }
    }
  }
}
