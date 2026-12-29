package com.example.finalproject_fall26.data.remote.api

import com.example.finalproject_fall26.data.remote.model.InteractionRequest
import com.example.finalproject_fall26.data.remote.model.InteractionResponse
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

/**
 * You write GeminiApiService by combining two sources:
 * The Gemini docs tell you what to send: the HTTP method, URL path, headers, and body.
 * The Retrofit docs tell you how to express that in Kotlin, using annotations.
 */

// curl -X POST "https://generativelanguage.googleapis.com/v1beta/interactions"
// https://aistudio.google.com/docs/audio?codelanguage=rest#input-audio
interface GeminiApiService {
    @Headers("Api-Revision: 2026-05-20")  // fixed header
    @POST("v1beta/interactions") // method + path
    suspend fun createInteraction(
        @Header("x-goog-api-key") apiKey: String, // per-call header, It could change (a new key, or different keys for different users), so it makes sense to pass it at call time.
        @Body request: InteractionRequest
    ): InteractionResponse

}