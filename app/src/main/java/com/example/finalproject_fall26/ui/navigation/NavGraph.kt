package com.example.finalproject_fall26.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.finalproject_fall26.ui.screens.HistoryScreen
import com.example.finalproject_fall26.ui.screens.RecordScreen
import com.example.finalproject_fall26.ui.screens.SummaryScreen

/** All screens (destinations) in the app. */
sealed class Screen(val route: String) {
    object Record : Screen("record")
    object History : Screen("history")

    // {tourId} is a placeholder, like a URL path parameter (/users/{id})
    object Summary : Screen("summary/{tourId}") {
        fun createRoute(tourId: String) = "summary/$tourId"   // "abc123" -> "summary/abc123"
    }
}

/**
 * The navigation graph. The navController is created in MainActivity (not here),
 * because the bottom bar in MainActivity also needs it.
 */
@Composable
fun SetupNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Record.route, // the first screen
        modifier = modifier
    ) {
        composable(Screen.Record.route) {
            RecordScreen(
                onOpenSummary = { tourId -> navController.navigate(Screen.Summary.createRoute(tourId)) }
            )
        }
        composable(Screen.History.route) {
            HistoryScreen(
                onOpenTour = { tourId -> navController.navigate(Screen.Summary.createRoute(tourId)) }
            )
        }
        composable(
            route = Screen.Summary.route,
            arguments = listOf(navArgument("tourId") { type = NavType.StringType })
        ) { backStackEntry ->
            // Read the {tourId} part of the route; only the id is passed, the screen loads the tour itself
            val tourId = backStackEntry.arguments?.getString("tourId") ?: return@composable
            SummaryScreen(
                tourId = tourId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
