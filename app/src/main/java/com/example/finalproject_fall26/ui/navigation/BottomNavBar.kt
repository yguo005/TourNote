package com.example.finalproject_fall26.ui.navigation

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController

/** One tab in the bottom bar. The icon is an emoji so no extra icon library is needed. */
private data class BottomNavItem(val screen: Screen, val label: String, val icon: String)

/** The top-level screens that get a tab. Summary is a detail screen, so it has no tab. */
private val bottomNavItems = listOf(
    BottomNavItem(Screen.Record, "Record", "🎙️"),
    BottomNavItem(Screen.History, "History", "📋"),
)

/** True if this route should show the bottom bar (Record, History); false for Summary. */
fun isTopLevelRoute(route: String?): Boolean = bottomNavItems.any { it.screen.route == route }

/**
 * Material 3 bottom navigation bar.
 * Docs: https://developer.android.com/develop/ui/compose/navigation#bottom-nav
 */
@Composable
fun TourNoteBottomBar(navController: NavHostController, currentRoute: String?) {
    NavigationBar {
        bottomNavItems.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.screen.route,   // highlights the current tab
                onClick = {
                    navController.navigate(item.screen.route) {
                        // Go back to the start screen first, so tabs don't pile up on the back stack
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true   // tapping the current tab again doesn't open a 2nd copy
                        restoreState = true      // coming back to a tab restores its scroll position etc.
                    }
                },
                icon = { Text(item.icon) },
                label = { Text(item.label) }
            )
        }
    }
}
