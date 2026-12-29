package com.example.finalproject_fall26.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.finalproject_fall26.R
import com.example.finalproject_fall26.audio.AudioRecorder
import com.example.finalproject_fall26.data.remote.model.TourAnalysis
import com.example.finalproject_fall26.data.repository.TourRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException

/** Every state of the analysis. The screen draws one of these. */
//sealed interface AnalyzeState: A fixed set of possible states. Java enum
sealed interface AnalyzeState {
    //data object Idle: A state with no data (only one instance exists)
    data object Idle : AnalyzeState
    data object Loading : AnalyzeState
    //data class Success(...): A state that carries the result
    data class Success(val tourId: String, val analysis: TourAnalysis) : AnalyzeState
    data class Error(val message: String) : AnalyzeState
}

/** Which recording buttons to show. */
enum class RecordingStatus { Idle, Recording, Paused }

/** The audio waiting to be analyzed: recorded in the app, or picked from the phone's files. */
sealed interface AudioInput {
    val label: String
    data class Recorded(val file: File, val seconds: Int) : AudioInput {
        override val label get() = "Recording (${formatSeconds(seconds)})"
    }
    data class Picked(val uri: Uri, val mimeType: String) : AudioInput {
        override val label get() = "File: ${uri.lastPathSegment ?: "audio"}"
    }
}

/** 75 -> "1:15" */
fun formatSeconds(s: Int): String = "%d:%02d".format(s / 60, s % 60)

// AndroidViewModel(application): A ViewModel that has access to the Application (a Context)
class RecordViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TourRepository()
    private val recorder = AudioRecorder(application)

    //_state / state: Write access stays private, read access is public
    private val _state = MutableStateFlow<AnalyzeState>(AnalyzeState.Idle)
    val state: StateFlow<AnalyzeState> = _state.asStateFlow()

    private val _propertyName = MutableStateFlow("")
    val propertyName: StateFlow<String> = _propertyName.asStateFlow()

    private val _recordingStatus = MutableStateFlow(RecordingStatus.Idle)
    val recordingStatus: StateFlow<RecordingStatus> = _recordingStatus.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _audioInput = MutableStateFlow<AudioInput?>(null)   // null = nothing to analyze yet
    val audioInput: StateFlow<AudioInput?> = _audioInput.asStateFlow()

    private var currentFile: File? = null
    private var timerJob: Job? = null

    // ---------- Property name ----------
    fun onPropertyNameChange(name: String) {
        _propertyName.value = name
    }

    // ---------- Recording ----------
    fun startRecording() {
        if (_recordingStatus.value != RecordingStatus.Idle) return
        val file = File(getApplication<Application>().cacheDir, "tour_${System.currentTimeMillis()}.aac")
        try {
            recorder.start(file)
        } catch (e: Exception) {
            Log.e("TourNote", "Could not start recording", e)
            _state.value = AnalyzeState.Error("Could not start recording: ${e.message}")
            return
        }
        currentFile = file
        _audioInput.value = null
        _elapsedSeconds.value = 0
        _state.value = AnalyzeState.Idle
        _recordingStatus.value = RecordingStatus.Recording
        startTimer()
    }

    fun pauseRecording() {
        if (_recordingStatus.value != RecordingStatus.Recording) return
        recorder.pause()
        timerJob?.cancel()
        _recordingStatus.value = RecordingStatus.Paused
    }

    fun resumeRecording() {
        if (_recordingStatus.value != RecordingStatus.Paused) return
        recorder.resume()
        _recordingStatus.value = RecordingStatus.Recording
        startTimer()
    }

    fun stopRecording() {
        if (_recordingStatus.value == RecordingStatus.Idle) return
        timerJob?.cancel()
        val ok = recorder.stop()
        _recordingStatus.value = RecordingStatus.Idle
        val file = currentFile
        if (ok && file != null && file.length() > 0) {
            _audioInput.value = AudioInput.Recorded(file, _elapsedSeconds.value)
        } else {
            _state.value = AnalyzeState.Error("Recording was too short. Try again.")
        }
    }

    fun onPermissionDenied() {
        _state.value = AnalyzeState.Error("Microphone permission is needed to record. You can still upload a file.")
    }

    /**
     * Called after the screen navigated to Summary: reset so the next tour starts clean.
     * Without this, state stays Success and coming back would open Summary again.
     */
    fun onSummaryOpened() {
        _state.value = AnalyzeState.Idle
        _audioInput.value = null
        _propertyName.value = ""
        _elapsedSeconds.value = 0
    }

    /** Adds 1 to the timer every second while recording; auto-stops at the maximum length. */
    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _elapsedSeconds.value += 1
                if (_elapsedSeconds.value >= MAX_RECORDING_SECONDS) {
                    // ~0.5 MB per minute, so 30 min stays safely under Gemini's ~20 MB inline limit
                    stopRecording()
                    _state.value = AnalyzeState.Error("Reached the 30-minute limit, so recording stopped. You can analyze it now.")
                    break
                }
            }
        }
    }

    // ---------- File upload ----------
    fun onFilePicked(uri: Uri) {
        val rawMime = getApplication<Application>().contentResolver.getType(uri)
        _audioInput.value = AudioInput.Picked(uri, normalizeMime(rawMime))
        _state.value = AnalyzeState.Idle
    }

    /** Android and Gemini sometimes use different names for the same format. */
    private fun normalizeMime(raw: String?): String = when (raw) {
        "audio/mpeg" -> "audio/mp3"
        "audio/x-aiff" -> "audio/aiff"
        "audio/x-wav", "audio/vnd.wave" -> "audio/wav"
        "audio/aac-adts", "audio/x-aac" -> "audio/aac"
        null -> "audio/mp3"
        else -> raw
    }

    // ---------- Analyze ----------
    /** Analyze whatever audio is ready (recorded or picked). */
    fun analyze() {
        val app = getApplication<Application>()
        when (val input = _audioInput.value ?: return) {
            is AudioInput.Recorded ->
                runAnalysis("audio/aac") { input.file.readBytes() }
            is AudioInput.Picked ->
                runAnalysis(input.mimeType) {
                    app.contentResolver.openInputStream(input.uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Could not open the selected file")
                }
        }
    }

    /** Still handy for demos: analyzes res/raw/test_tour.aiff. */
    fun analyzeTestFile() {
        val app = getApplication<Application>()
        runAnalysis("audio/aiff") {
            app.resources.openRawResource(R.raw.test_tour).use { it.readBytes() }
        }
    }

    /** Shared by analyze() and analyzeTestFile(): load bytes → Gemini → Firestore → update state. */
    private fun runAnalysis(mimeType: String, loadBytes: () -> ByteArray) {
        if (_state.value is AnalyzeState.Loading) return   // ignore double taps

        viewModelScope.launch {
            _state.value = AnalyzeState.Loading
            try {
                //withContext(Dispatchers.IO): Runs the file read on a background thread
                val bytes = withContext(Dispatchers.IO) { loadBytes() }
                if (bytes.size > MAX_AUDIO_BYTES) {
                    _state.value = AnalyzeState.Error("Audio is too large (max about 19 MB). Try a shorter recording.")
                    return@launch
                }
                val analysis = repository.analyzeAudio(bytes, mimeType)
                val tourId = repository.analyzeAndSaveFrom(analysis, _propertyName.value)
                _state.value = AnalyzeState.Success(tourId, analysis)

            } catch (e: HttpException) { //Server answered with an error code (4xx/5xx)
                Log.e("TourNote", "HTTP ${e.code()}: ${e.response()?.errorBody()?.string()}")
                _state.value = AnalyzeState.Error(
                    when (e.code()) {
                        400 -> "Gemini couldn't read this audio. Try MP3, WAV, AAC or AIFF."
                        401, 403 -> "API key problem. Check local.properties."
                        429 -> "Too many requests. Wait a minute and try again."
                        503 -> "Gemini is busy right now. Try again shortly."
                        else -> "Server error (${e.code()})."
                    }
                )
            } catch (e: IOException) { //No internet, or a timeout
                Log.e("TourNote", "Network error", e)
                _state.value = AnalyzeState.Error("No internet connection, or the request timed out.")
            } catch (e: Exception) {
                Log.e("TourNote", "Unexpected error", e)
                _state.value = AnalyzeState.Error("Something went wrong: ${e.message}")
            }
        }
    }

    /** Called when the ViewModel is destroyed: never leave the microphone on. */
    override fun onCleared() {
        timerJob?.cancel()
        recorder.stop()
    }

    companion object {
        // Inline audio must stay under ~20 MB per request
        private const val MAX_AUDIO_BYTES = 19 * 1024 * 1024
        private const val MAX_RECORDING_SECONDS = 30 * 60
    }
}