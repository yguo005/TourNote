package com.example.finalproject_fall26.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.finalproject_fall26.data.firebase.KeyDate
import java.text.SimpleDateFormat
import java.util.Locale

// Shared UI pieces and formatting used by several screens (public, so any screen can import them).

// ---------- Formatting helpers ----------

/** 2450.0 -> "$2,450" ; null -> null */
fun formatMoney(amount: Double?): String? = amount?.let { "\$%,.0f".format(it) }

/** "2027-01-15" -> "Jan 15, 2027" ; anything unreadable is shown as-is */
fun prettyDate(date: String): String = try {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(parser.parse(date)!!)
} catch (e: Exception) {
    date
}

/**
 * True only for real dates in "YYYY-MM-DD" form, e.g. "2027-01-15".
 * Protects date sorting/comparison from values like "TBD" or "Jan 10".
 */
fun isValidIsoDate(date: String): Boolean {
    if (!date.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) return false
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(date) != null
    } catch (e: Exception) {
        false   // right shape but impossible, e.g. "2027-02-30"
    }
}

/** "signing_deadline" -> "Sign lease by" */
fun keyDateTypeLabel(type: String): String = when (type) {
    "signing_deadline" -> "Sign lease by"
    "application_due" -> "Application due"
    "move_in" -> "Move-in"
    else -> "Date"
}

// ---------- Reusable composables ----------

/** "Label     value" row; shows "—" when the value is unknown (null). */
@Composable
fun InfoRow(label: String, value: String?) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, fontWeight = FontWeight.Bold, modifier = Modifier.width(90.dp))
        Text(value ?: "—")
    }
}

/** One key date with an "Add to Calendar" button. */
@Composable
fun KeyDateRow(keyDate: KeyDate, onAddToCalendar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // weight(1f): the text column takes all remaining space, pushing the button to the right
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    keyDateTypeLabel(keyDate.type),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(prettyDate(keyDate.date), style = MaterialTheme.typography.titleMedium)
                if (keyDate.description.isNotBlank()) {
                    Text(keyDate.description, style = MaterialTheme.typography.bodyMedium)
                }
            }
            FilledTonalButton(onClick = onAddToCalendar) {
                Text("Add to Calendar")
            }
        }
    }
}
