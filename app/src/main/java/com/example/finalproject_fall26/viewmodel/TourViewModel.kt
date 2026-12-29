package com.example.finalproject_fall26.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finalproject_fall26.data.firebase.Tour
import com.example.finalproject_fall26.data.repository.TourRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Every state of the Summary screen. */
sealed interface TourUiState {
    data object Loading : TourUiState
    data class Loaded(val tour: Tour) : TourUiState
    data object NotFound : TourUiState
    data class Error(val message: String) : TourUiState
}

/** ViewModel for the Summary & Key Dates screen: loads one tour from Firestore by id. */
class TourViewModel : ViewModel() {

    private val repository = TourRepository()

    private val _state = MutableStateFlow<TourUiState>(TourUiState.Loading)
    val state: StateFlow<TourUiState> = _state.asStateFlow()

    /** One-time message for the Snackbar (e.g. delete failed). null = nothing to show. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var loadedId: String? = null

    /** Load one tour from Firestore. Safe to call again: skips if already loaded (e.g. after rotation). */
    fun load(tourId: String) {
        if (tourId == loadedId) return
        loadedId = tourId

        viewModelScope.launch {
            _state.value = TourUiState.Loading
            // try is an expression: whichever branch runs, its last line becomes the new state
            _state.value = try {
                val tour = repository.getTour(tourId)        // READ once from Firestore
                if (tour != null) TourUiState.Loaded(tour) else TourUiState.NotFound
            } catch (e: Exception) {
                Log.e("TourNote", "Could not load tour $tourId", e)
                TourUiState.Error("Couldn't load this tour: ${e.message}")
            }
        }
    }

    /** Delete this tour, then run onDeleted (the screen uses it to go back). */
    fun delete(onDeleted: () -> Unit) {
        // as?: "cast if possible, otherwise null" -> only delete when a tour is loaded
        val tour = (_state.value as? TourUiState.Loaded)?.tour ?: return
        viewModelScope.launch {
            try {
                repository.deleteTour(tour.id)
                onDeleted()
            } catch (e: Exception) {
                Log.e("TourNote", "Could not delete tour ${tour.id}", e)
                // Keep showing the tour; just tell the user it failed
                _message.value = "Couldn't delete: ${e.message}"
            }
        }
    }

    /** The screen calls this after showing the Snackbar, so the same message isn't shown twice. */
    fun messageShown() {
        _message.value = null
    }
}
