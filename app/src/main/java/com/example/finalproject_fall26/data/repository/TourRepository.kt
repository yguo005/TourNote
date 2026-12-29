package com.example.finalproject_fall26.data.repository

import com.example.finalproject_fall26.BuildConfig
import com.example.finalproject_fall26.data.remote.api.GeminiApiService
import com.example.finalproject_fall26.data.remote.api.RetrofitInstance
import com.example.finalproject_fall26.data.remote.model.InputPart
import com.example.finalproject_fall26.data.remote.model.InteractionRequest
import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.util.Base64
import com.example.finalproject_fall26.data.remote.model.ResponseFormat
import com.example.finalproject_fall26.data.remote.model.TourAnalysis
import com.example.finalproject_fall26.data.firebase.KeyDate
import com.example.finalproject_fall26.data.firebase.Tour
import com.google.firebase.Firebase
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import android.util.Log
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.delay
import retrofit2.HttpException

/**
 * Single source of truth for tours.
 * - Gemini API (through Retrofit): analyzes tour audio into a TourAnalysis.
 * - Cloud Firestore: saves, reads, listens to and deletes tours in the "tours" collection.
 * ViewModels only talk to this class; they never call Retrofit or Firestore directly.
 */
class TourRepository (
    //this is where the repository connects to RetrofitInstance → GeminiApiService.
    // api: GeminiApiService in constructor. dependency injection: the class receives what it depends on instead of creating it. It's the repository's main dependency. In a test, you could pass a fake API that returns sample JSON without using the internet or your API quota.
    private val api: GeminiApiService = RetrofitInstance.geminiApi
) {
    // Gson: a Google library that converts between JSON text and Kotlin/Java objects. reused to parse Gemini's answer text into TourAnalysis.
    private val gson = Gson()

    // The "tours" collection in Firestore (like a table in SQL)
    private val toursRef = Firebase.firestore.collection("tours")

    //companion object: Kotlin's version of Java static members.
    companion object {
        private const val MODEL = "gemini-3.5-flash-lite"
        private const val MAX_ATTEMPTS = 3          // 1 try + 2 retries when Gemini is busy
    }

    /**
     * Sends audio to Gemini and returns the parsed tour details.
     * */
    // suspend: it can wait for the network without freezing the UI.
    // It can only be called from a coroutine, such as viewModelScope.launch { } in the ViewModel.

    suspend fun analyzeAudio(bytes: ByteArray, mimeType: String): TourAnalysis {//bytes: the raw audio file. mimeType: its format, such as "audio/aac".
        // Fail early with a clear message instead of a confusing HTTP 401/403
        if (BuildConfig.GEMINI_API_KEY.isBlank()) {
            throw IllegalStateException("Gemini API key is missing. Add GEMINI_API_KEY to local.properties and rebuild.")
        }

        // JSON can only carry text, so the binary audio is converted to Base64 text.
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP) //NO_WRAP: no line breaks in the output, which JSON needs.

        val request = InteractionRequest(
            model = MODEL,
            input = listOf(
                InputPart(type = "text", text = buildPrompt()),
                InputPart(type = "audio", data = base64, mimeType = mimeType)
            ),
            responseFormat = ResponseFormat()
        )

        //makes the actual network call.
        //Retrofit turns it into POST https://generativelanguage.googleapis.com/v1beta/interactions with your key in the x-goog-api-key header and request converted to JSON as the body.
        // withRetry: if Gemini is busy (503) or rate-limited (429), wait and try again automatically
        val response = withRetry { api.createInteraction(BuildConfig.GEMINI_API_KEY, request) }

        // Find the model's text output: steps -> content -> text
        // This digs the answer out of the nested response. steps[] → content[] → text.
        val json = response.steps
            ?.filter {it.type == "model_output"} //?. "only continue if the value isn't null"
            ?.flatMap {it.content.orEmpty() } //join every step's content list into one list; orEmpty() turns null into []
            ?.firstOrNull{it.type == "text"} //The first text item, or null
            ?.text //json ends up holding a string such as {"propertyName":"Oak Apts","rentMonthly":2100,...}.
            ?: throw IllegalStateException("Empty response from Gemini (status=${response.status})")
        // Sometimes the model wraps JSON in ```json ... ``` fences; remove them before parsing
        val cleaned = json.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        return try {
            gson.fromJson(cleaned, TourAnalysis::class.java) //tells Gson which class to create
                ?: throw IllegalStateException("Gemini returned an empty analysis. Try again.")
        } catch (e: JsonSyntaxException) {
            Log.e("TourNote", "Gemini returned invalid JSON: $cleaned", e)
            throw IllegalStateException("Gemini's answer wasn't in the expected format. Try again.")
        }
    }

    /**
     * Runs [block]; if it fails with HTTP 503 (busy) or 429 (too many requests),
     * waits 2 s, then 4 s, and tries again. Any other error is thrown immediately.
     * <T>: a generic function (like Java generics), so it works for any return type.
     */
    private suspend fun <T> withRetry(block: suspend () -> T): T {
        var delayMs = 2_000L
        repeat(MAX_ATTEMPTS - 1) { attempt ->
            try {
                return block()                       // success -> leave withRetry with the result
            } catch (e: HttpException) {
                if (e.code() != 503 && e.code() != 429) throw e
                Log.w("TourNote", "Gemini HTTP ${e.code()}, retry ${attempt + 1} in ${delayMs}ms")
                delay(delayMs)                       // wait without blocking a thread
                delayMs *= 2                         // "exponential backoff": 2 s, 4 s, ...
            }
        }
        return block()                               // last attempt: any error goes to the ViewModel
    }

    /** Analyze audio with Gemini, save the result to Firestore, return the new document id. */
    suspend fun analyzeAndSave(bytes: ByteArray, mimeType: String, propertyName: String? = null): String {
        val analysis = analyzeAudio(bytes, mimeType)
        val tour = analysis.toTour(propertyName)
        return saveTour(tour)
    }

    /** Save an analysis you already have; returns the new document id. */
    suspend fun analyzeAndSaveFrom(analysis: TourAnalysis, propertyName: String? = null): String =
        saveTour(analysis.toTour(propertyName))

    /** WRITE: add a new document; Firestore generates the id. */
    suspend fun saveTour(tour: Tour): String =
        toursRef.add(tour).await().id //.await(): Firebase returns a Task, waits for it inside a coroutine

    /** READ once: load one tour by id (used by the Summary screen in Phase 5). */
    suspend fun getTour(id: String): Tour? =
        toursRef.document(id).get().await().toObject(Tour::class.java)

    /** LISTEN: a live stream of all tours, newest first. Emits again whenever data changes. */
    fun observeTours(): Flow<List<Tour>> = callbackFlow { // ① build a Flow from callbacks

        val registration = toursRef
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error -> // ② register Firestore's listener
                if (error != null) {
                    close(error)                       // ends the Flow with an error
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObjects(Tour::class.java).orEmpty()) // ④ each callback → one Flow value
            }
        awaitClose { registration.remove() }           // stop listening when nobody collects anymore, awaitClose keeps the Flow open (otherwise the block would finish right away) and runs the cleanup when the collector goes away.
    }

    /** DELETE: remove a tour. */
    suspend fun deleteTour(id: String) {
        toursRef.document(id).delete().await()
    }

    /** UNDO a delete: write the tour back under its original id (set() instead of add()). */
    suspend fun restoreTour(tour: Tour) {
        toursRef.document(tour.id).set(tour).await()
    }

    /** Convert Gemini's answer (TourAnalysis) into what we store (Tour). */
    //An extension function: it adds a toTour() method to TourAnalysis without changing that class.
    private fun TourAnalysis.toTour(nameOverride: String?): Tour = Tour(
        propertyName = nameOverride?.takeIf { it.isNotBlank() } ?: propertyName ?: "Untitled property",
        createdAt = System.currentTimeMillis(),
        transcript = transcript.orEmpty(),
        summary = summary.orEmpty(),
        rentMonthly = rentMonthly,
        deposit = deposit,
        fees = fees,
        leaseLengthMonths = leaseLengthMonths,
        petPolicy = petPolicy,
        parking = parking,
        agentContact = agentContact,
        keyDates = keyDates.orEmpty().map {
            KeyDate(date = it.date.orEmpty(), description = it.description.orEmpty(), type = it.type ?: "other")
        }
    )

    //the instructions sent with the audio
    private fun buildPrompt(): String {

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        //$today inserts the variable's value into the string
        return """
            You are analyzing an apartment tour conversation. Today's date is $today. 
            Return ONLY JSON with exactly these keys:
            propertyName, transcript, summary (3-6 bullet points as one string),
            rentMonthly (number or null), deposit (number or null), fees,
            leaseLengthMonths (integer or null), petPolicy, parking, agentContact,
            keyDates: array of {date: "YYYY-MM-DD", description, type}
            where type is one of: signing_deadline, application_due, move_in, other.
            Use null for anything not mentioned. Do not invent information.
        """.trimIndent()

    }
}
