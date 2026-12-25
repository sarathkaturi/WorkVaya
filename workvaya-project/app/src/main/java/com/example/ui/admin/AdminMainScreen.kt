package com.example.ui.admin

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.example.ui.auth.AuthViewModel

@Composable
fun AdminMainScreen(
  authViewModel: AuthViewModel,
  onLogout: () -> Unit
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val items = listOf("Overview", "Users", "Moderate", "Finance", "Comms")
  val icons = listOf(
    Icons.Filled.Dashboard,
    Icons.Filled.People,
    Icons.Filled.VerifiedUser,
    Icons.Filled.AccountBalanceWallet,
    Icons.Filled.MarkEmailRead
  )

  Scaffold(
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      NavigationBar {
        items.forEachIndexed { index, item ->
          NavigationBarItem(
            icon = { Icon(icons[index], contentDescription = item) },
            label = { Text(item, maxLines = 1) },
            selected = selectedTab == index,
            onClick = { selectedTab = index }
          )
        }
      }
    }
  ) { innerPadding ->
    Box(modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())) {
      when (selectedTab) {
        0 -> AdminOverviewScreen(authViewModel, onLogout)
        1 -> AdminUsersScreen(authViewModel)
        2 -> AdminProvidersScreen(authViewModel)
        3 -> AdminFinanceScreen(authViewModel)
        4 -> AdminEmailLogsScreen(authViewModel)
      }
    }
  }
}
