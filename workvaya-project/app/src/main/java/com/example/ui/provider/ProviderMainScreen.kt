package com.example.ui.provider

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ui.auth.AuthViewModel

@Composable
fun ProviderMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val items = listOf("Home", "Services", "Orders", "Earnings", "Profile")
  val icons = listOf(Icons.Default.Home, Icons.Default.List, Icons.Default.Assignment, Icons.Default.CheckCircle, Icons.Default.Person)

  Scaffold(
    bottomBar = {
      NavigationBar {
        items.forEachIndexed { index, item ->
          NavigationBarItem(
            icon = { Icon(icons[index], contentDescription = item) },
            label = { Text(item) },
            selected = selectedTab == index,
            onClick = { selectedTab = index }
          )
        }
      }
    }
  ) { innerPadding ->
    Box(modifier = Modifier.padding(innerPadding)) {
      when (selectedTab) {
        0 -> ProviderHomeScreen(authViewModel)
        1 -> ProviderServicesScreen(authViewModel)
        2 -> ProviderOrdersScreen(authViewModel)
        3 -> ProviderEarningsScreen(authViewModel)
        4 -> ProviderProfileScreen(authViewModel, onLogout)
      }
    }
  }
}
