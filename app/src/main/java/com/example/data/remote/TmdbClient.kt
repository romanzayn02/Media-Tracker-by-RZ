package com.example.data.remote

import com.example.BuildConfig
import com.example.data.local.AppSettings
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class TmdbAuthInterceptor(
    private val bearerTokenProvider: () -> String,
    private val apiKeyProvider: () -> String
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val originalRequest = chain.request()
        val originalUrl = originalRequest.url
        val currentApiKey = apiKeyProvider()
        val currentBearer = bearerTokenProvider()

        // Ensure api_key query param uses the active configured key alongside Bearer Auth
        val urlWithApiKey = if (currentApiKey.isNotBlank()) {
            originalUrl.newBuilder()
                .setQueryParameter("api_key", currentApiKey)
                .build()
        } else {
            originalUrl
        }

        val requestBuilder = originalRequest.newBuilder()
            .url(urlWithApiKey)
            .header("Accept", "application/json")

        if (currentBearer.isNotBlank()) {
            val cleanBearer = currentBearer.removePrefix("Bearer ").removePrefix("bearer ").trim()
            requestBuilder.header("Authorization", "Bearer $cleanBearer")
        }

        return chain.proceed(requestBuilder.build())
    }
}

object TmdbClient {
    const val BASE_URL = "https://api.themoviedb.org/3/"
    const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w500"
    const val BACKDROP_BASE_URL = "https://image.tmdb.org/t/p/w1280"

    @Volatile
    private var overrideApiKey: String = ""

    @Volatile
    private var overrideBearerToken: String = ""

    val API_KEY: String
        get() = overrideApiKey.takeIf { it.isNotBlank() }
            ?: BuildConfig.TMDB_API_KEY.takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_API_KEY

    val BEARER_TOKEN: String
        get() = overrideBearerToken.takeIf { it.isNotBlank() }
            ?: BuildConfig.TMDB_BEARER_TOKEN.takeIf { it.isNotBlank() }
            ?: AppSettings.DEFAULT_BEARER_TOKEN

    fun applyCredentials(customApiKey: String, customBearerToken: String) {
        overrideApiKey = customApiKey.trim()
        overrideBearerToken = customBearerToken.trim()
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(
                TmdbAuthInterceptor(
                    bearerTokenProvider = { BEARER_TOKEN },
                    apiKeyProvider = { API_KEY }
                )
            )
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val apiService: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TmdbApiService::class.java)
    }
}
