package com.example.finalproject_fall26.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.finalproject_fall26.data.firebase.KeyDate
import com.example.finalproject_fall26.data.firebase.Tour
import com.example.finalproject_fall26.ui.components.InfoRow
import com.example.finalproject_fall26.ui.components.KeyDateRow
import com.example.finalproject_fall26.ui.components.formatMoney
import com.example.finalproject_fall26.util.CalendarHelper
import com.example.finalproject_fall26.util.CalendarResult
import com.example.finalproject_fall26.viewmodel.TourUiState
import com.example.finalproject_fall26.viewmodel.TourViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Screen 3: Summary & Key Dates for one tour, opened with route "summary/{tourId}". */
@Composable
fun SummaryScreen(
    tourId: String,
    onBack: () -> Unit,
    vm: TourViewModel = viewModel()
) {
    // LaunchedEffect: runs once when the screen appears (and again only if tourId changes)
    LaunchedEffect(tourId) { vm.load(tourId) }

    val state by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current    // needed to start the calendar app

    // Snackbar instead of Toast: Material-styled, appears inside the app
    val snackbarHostState = remember { SnackbarHostState() }
    // A coroutine scope tied to this screen; showSnackbar is a suspend function
    val scope = rememberCoroutineScope()

    // Messages from the ViewModel (e.g. delete failed)
    LaunchedEffect(message) {
        val m = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(m)
        vm.messageShown()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            TextButton(onClick = onBack) { Text("← Back") }

            when (val s = state) {
                TourUiState.Loading ->
                    CircularProgressIndicator()

                TourUiState.NotFound ->
                    Text("This tour no longer exists.")

                is TourUiState.Error ->
                    Text(s.message, color = MaterialTheme.colorScheme.error)

                is TourUiState.Loaded ->
                    TourDetails(
                        tour = s.tour,
                        onAddToCalendar = { keyDate ->
                            val text = when (CalendarHelper.addToCalendar(context, keyDate, s.tour.propertyName)) {
                                CalendarResult.Opened -> null
                                CalendarResult.InvalidDate -> "Couldn't read this date: ${keyDate.date}"
                                CalendarResult.NoCalendarApp -> "No calendar app found on this device."
                            }
                            text?.let { scope.launch { snackbarHostState.showSnackbar(it) } }
                        },
                        onDelete = { vm.delete(onDeleted = onBack) }
                    )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun TourDetails(
    tour: Tour,
    onAddToCalendar: (KeyDate) -> Unit,   // receives which date was tapped; the parent decides what to do
    onDelete: () -> Unit
) {
    // rememberSaveable: small local UI state that also survives rotation
    var showTranscript by rememberSaveable { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val tourDate = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(tour.createdAt))

    // ----- Header -----
    Text(tour.propertyName, style = MaterialTheme.typography.headlineSmall)
    Text("Toured $tourDate", style = MaterialTheme.typography.bodySmall)
    Spacer(Modifier.height(12.dp))

    // ----- Key facts -----
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            InfoRow("Rent", formatMoney(tour.rentMonthly)?.let { "$it/mo" })
            InfoRow("Deposit", formatMoney(tour.deposit))
            InfoRow("Fees", tour.fees)
            InfoRow("Lease", tour.leaseLengthMonths?.let { "$it months" })
            InfoRow("Pets", tour.petPolicy)
            InfoRow("Parking", tour.parking)
            InfoRow("Agent", tour.agentContact)
        }
    }
    Spacer(Modifier.height(16.dp))

    // ----- Summary -----
    Text("Summary", style = MaterialTheme.typography.titleMedium)
    Text(tour.summary.ifBlank { "No summary." })
    Spacer(Modifier.height(16.dp))

    // ----- Key dates -----
    Text("Key dates", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    if (tour.keyDates.isEmpty()) {
        Text("No dates were mentioned in this tour.")
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // sortedBy: earliest first ("YYYY-MM-DD" strings sort in date order)
            tour.keyDates.sortedBy { it.date }.forEach { keyDate ->
                KeyDateRow(keyDate = keyDate, onAddToCalendar = { onAddToCalendar(keyDate) })
            }
        }
    }
    Spacer(Modifier.height(16.dp))

    // ----- Transcript (collapsible) -----
    TextButton(onClick = { showTranscript = !showTranscript }) {
        Text(if (showTranscript) "Hide transcript ▲" else "Show transcript ▼")
    }
    if (showTranscript) {
        Text(tour.transcript.ifBlank { "No transcript." }, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(24.dp))

    // ----- Delete (asks for confirmation first) -----
    OutlinedButton(
        onClick = { showDeleteDialog = true },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Delete this tour") }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },   // tap outside / back = cancel
            title = { Text("Delete this tour?") },
            text = { Text("\"${tour.propertyName}\" will be removed permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}
