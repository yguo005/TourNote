/**
 * one place where the app's connection to the Gemini server is set up
 */

package com.example.finalproject_fall26.data.remote.api

import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Reusable Retrofit configuration instance.
 *
 * Students should update the BASE_URL to point to their approved REST API
 * and create their own API service interfaces and response data classes in Milestone 1.
 */
object RetrofitInstance {  // object = singleton: only ONE exists in the whole app
    private const val BASE_URL = "https://generativelanguage.googleapis.com/" // which server to talk to

    private val client = OkHttpClient.Builder() // HOW to talk: timeouts, OkHttp creates connection pools and threads, so you build it once and reuse it
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build()

    // by lazy means don't run this block until the first time someone reads the property.
    // On that first read, Kotlin runs the block, saves the result, and returns it.
    // Every later read returns the saved value without running the block again.
    val retrofit: Retrofit by lazy { // the configured Retrofit "engine"
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val geminiApi: GeminiApiService by lazy { // a ready-to-use GeminiApiService
        retrofit.create(GeminiApiService::class.java) //GeminiApiService::class is a Kotlin class reference (type KClass); .java converts it to the Java version (type Class), Retrofit is a Java library, so it expects a Java Class.
    }

}
