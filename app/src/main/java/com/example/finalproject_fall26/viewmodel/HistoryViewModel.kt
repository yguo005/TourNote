package com.example.finalproject_fall26.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finalproject_fall26.data.firebase.Tour
import com.example.finalproject_fall26.data.repository.TourRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A one-time message for the Snackbar. showUndo = show an "Undo" button (after a delete). */
data class UiMessage(val text: String, val showUndo: Boolean = false)

class HistoryViewModel : ViewModel() {

    private val repository = TourRepository()

    // Declared before `tours` because Kotlin initializes properties top to bottom
    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    /**
     * Live list of tours from Firestore. Updates automatically when data changes.
     * null = still loading (Firestore hasn't answered yet), so the screen can show a spinner
     * instead of "No tours yet" for a split second.
     */
    val tours: StateFlow<List<Tour>?> = repository.observeTours()
        .catch { e ->
            Log.e("TourNote", "Could not load tours", e)
            _message.value = UiMessage("Couldn't load tours: ${e.message}")
            emit(emptyList())   // on error, show an empty list instead of crashing
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null) //Converts the Flow into a StateFlow that always has a current value (starting null = loading), which the screen can observe. It keeps listening for 5 seconds after the screen disappears, so rotating doesn't restart the listener.

    /** The last deleted tour, kept so "Undo" can put it back. */
    private var lastDeleted: Tour? = null

    fun delete(tour: Tour) {
        viewModelScope.launch {
            try {
                repository.deleteTour(tour.id)
                lastDeleted = tour
                _message.value = UiMessage("Deleted \"${tour.propertyName}\"", showUndo = true)
            } catch (e: Exception) {
                Log.e("TourNote", "Could not delete tour ${tour.id}", e)
                _message.value = UiMessage("Couldn't delete: ${e.message}")
            }
        }
    }

    fun undoDelete() {
        val tour = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            try {
                repository.restoreTour(tour)   // the live listener shows it again automatically
            } catch (e: Exception) {
                _message.value = UiMessage("Couldn't restore: ${e.message}")
            }
        }
    }

    /** The screen calls this after showing the Snackbar, so the same message isn't shown twice. */
    fun messageShown() {
        _message.value = null
    }
}
