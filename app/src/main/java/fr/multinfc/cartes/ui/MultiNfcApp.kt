package fr.multinfc.cartes.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.multinfc.cartes.data.CardCategory
import fr.multinfc.cartes.ui.about.AboutScreen
import fr.multinfc.cartes.ui.edit.EditCardScreen
import fr.multinfc.cartes.ui.home.HomeScreen
import fr.multinfc.cartes.ui.received.ReceivedScreen
import fr.multinfc.cartes.ui.share.ShareScreen

private const val HOME = "home"
private const val SHARE = "share"
private const val RECEIVED = "received"
private const val ABOUT = "about"

@Composable
fun MultiNfcApp() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showTabs = route == HOME || route == SHARE || route == RECEIVED

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showTabs) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = route == HOME,
                        onClick = { nav.openTab(HOME) },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { Text("Cartes") },
                    )
                    NavigationBarItem(
                        selected = route == SHARE,
                        onClick = { nav.openTab(SHARE) },
                        icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                        label = { Text("Partager") },
                    )
                    NavigationBarItem(
                        selected = route == RECEIVED,
                        onClick = { nav.openTab(RECEIVED) },
                        icon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        label = { Text("Reçues") },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = HOME,
            modifier = Modifier.padding(padding),
        ) {
            composable(HOME) {
                HomeScreen(
                    onCreate = { category ->
                        nav.navigate("edit/0?category=${category.name}")
                    },
                    onEdit = { id -> nav.navigate("edit/$id") },
                    onShare = { nav.openTab(SHARE) },
                    onAbout = { nav.navigate(ABOUT) },
                )
            }
            composable(SHARE) {
                ShareScreen(onCreate = { nav.navigate("edit/0?category=${CardCategory.PERSONAL.name}") })
            }
            composable(RECEIVED) {
                ReceivedScreen()
            }
            composable(ABOUT) {
                AboutScreen(onBack = { nav.popBackStack() })
            }
            composable(
                route = "edit/{id}?category={category}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("category") {
                        type = NavType.StringType
                        defaultValue = CardCategory.PERSONAL.name
                    },
                ),
            ) {
                EditCardScreen(
                    onBack = { nav.popBackStack() },
                    onOpenShare = { nav.openTab(SHARE) },
                )
            }
        }
    }
}

private fun androidx.navigation.NavHostController.openTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
