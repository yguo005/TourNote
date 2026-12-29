package com.example.finalproject_fall26

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.finalproject_fall26.ui.navigation.SetupNavGraph
import com.example.finalproject_fall26.ui.navigation.TourNoteBottomBar
import com.example.finalproject_fall26.ui.navigation.isTopLevelRoute
import com.example.finalproject_fall26.ui.theme.FinalProjectFall26Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            FinalProjectFall26Theme {
                // Created here so both the bottom bar and the NavGraph use the same navController
                val navController = rememberNavController()

                // Which screen is showing right now? Updates on every navigation.
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        // Show tabs on Record and History; hide on Summary (it has its own Back button)
                        if (isTopLevelRoute(currentRoute)) {
                            TourNoteBottomBar(navController, currentRoute)
                        }
                    }
                ) { innerPadding ->
                    // innerPadding keeps content from being hidden behind the bottom bar / system bars
                    SetupNavGraph(
                        navController = navController,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
