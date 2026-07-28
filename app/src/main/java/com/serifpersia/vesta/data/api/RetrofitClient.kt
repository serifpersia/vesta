package com.serifpersia.vesta.data.api

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val wikipediaClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .addInterceptor(Interceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "Vesta/1.0 (Android; Medication Reminder; https://github.com/serifpersia/vesta)")
                .build()
            chain.proceed(request)
        })
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val wikipediaApi: WikipediaApi by lazy {
        createWikipediaApi("en")
    }

    fun createWikipediaApi(languageCode: String): WikipediaApi {
        return Retrofit.Builder()
            .baseUrl("https://${languageCode}.wikipedia.org/")
            .client(wikipediaClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WikipediaApi::class.java)
    }
}
