package com.example.finalproject_fall26.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalproject_fall26.data.firebase.Tour
import com.example.finalproject_fall26.ui.components.formatMoney
import com.example.finalproject_fall26.ui.components.isValidIsoDate
import com.example.finalproject_fall26.ui.components.prettyDate
import com.example.finalproject_fall26.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    // The screen receives functions instead of the navController. NavGraph decides what they do.
    onOpenTour: (String) -> Unit,   // receives the tapped tour's id
    vm: HistoryViewModel = viewModel()
) {
    val tours by vm.tours.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    // Snackbar = Material's small message bar at the bottom (with an optional action like "Undo")
    val snackbarHostState = remember { SnackbarHostState() }

    // Whenever a new message arrives, show it once
    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = m.text,
            actionLabel = if (m.showUndo) "Undo" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) vm.undoDelete()
        vm.messageShown()
    }

    // Box: lets the Snackbar sit on top of the list, at the bottom
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            // History is a tab in the bottom bar now, so it doesn't need a Back button
            Text("Past tours", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))

            // Snapshot the value into a local so Kotlin can smart-cast it
            val list = tours
            when {
                list == null ->                       // still waiting for Firestore
                    CircularProgressIndicator()

                list.isEmpty() ->
                    Text("No tours yet. Record or upload your first tour on the Record tab!")

                else ->
                    // LazyColumn = scrolling list that only draws visible items (like RecyclerView)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(list, key = { it.id }) { tour ->
                            TourCard(
                                tour = tour,
                                onClick = { onOpenTour(tour.id) },
                                onDelete = { vm.delete(tour) }
                            )
                        }
                    }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun TourCard(tour: Tour, onClick: () -> Unit, onDelete: () -> Unit) {
    val dateText = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(tour.createdAt))
    // Next upcoming date: the smallest valid date that is today or later.
    // "YYYY-MM-DD" strings sort in date order, so plain string comparison works;
    // isValidIsoDate skips values like "TBD" that would compare wrongly.
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val next = tour.keyDates
        .filter { isValidIsoDate(it.date) && it.date >= today }
        .minByOrNull { it.date } //Keeps future dates and picks the earliest

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)   // tap the card -> open its Summary
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(tour.propertyName, style = MaterialTheme.typography.titleMedium)
            Text("Toured $dateText", style = MaterialTheme.typography.bodySmall)
            formatMoney(tour.rentMonthly)?.let { Text("$it/mo") } //Shows the rent only if it isn't null
            next?.let {
                Text(
                    "Next: ${it.description} – ${prettyDate(it.date)}",
                    color = MaterialTheme.colorScheme.primary
                )
            }
            TextButton(onClick = onDelete) { Text("Delete") }
        }
    }
}
