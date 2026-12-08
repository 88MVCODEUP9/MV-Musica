package br.com.mvmusica.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import br.com.mvmusica.ui.navigation.Screen
import br.com.mvmusica.ui.theme.PrimaryBlue

@Composable
fun MainBottomNavigation(navController: NavController) {
    val items = listOf(
        Triple(Screen.Home, Icons.Default.Home, "Início"),
        Triple(Screen.Download, Icons.Default.Download, "Baixar"),
        Triple(Screen.Biblioteca, Icons.Default.LibraryMusic, "Biblioteca"),
        Triple(Screen.Playlists, Icons.Default.QueueMusic, "Playlists")
    )
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val selectedRoute = when (route) {
        Screen.MeusMp3.route -> Screen.Download.route
        else -> route
    }
    NavigationBar(containerColor = Color(0xFF101012), contentColor = Color.White) {
        items.forEach { (screen, icon, label) ->
            NavigationBarItem(
                selected = selectedRoute == screen.route,
                onClick = {
                    navController.navigate(screen.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = PrimaryBlue,
                    selectedTextColor = PrimaryBlue,
                    indicatorColor = PrimaryBlue.copy(alpha = .12f),
                    unselectedIconColor = Color(0xFF929292),
                    unselectedTextColor = Color(0xFF929292)
                )
            )
        }
    }
}
