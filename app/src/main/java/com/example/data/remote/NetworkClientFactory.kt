package com.example.data.remote

import com.example.BuildConfig
import com.example.data.preferences.SessionTokenStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.UUID
import java.util.concurrent.TimeUnit

class SecurityAndIdempotencyInterceptor(
  private val sessionTokenStore: SessionTokenStore,
) : Interceptor {

  override fun intercept(chain: Interceptor.Chain): Response {
    val original = chain.request()
    val builder = original.newBuilder()
      .header("Accept", "application/json")
      .header("X-App-Version", BuildConfig.VERSION_NAME)

    if (original.method == "POST" || original.method == "PUT" || original.method == "PATCH") {
      if (original.header("X-Idempotency-Key").isNullOrBlank()) {
        builder.header("X-Idempotency-Key", UUID.randomUUID().toString())
      }
    }

    val token = runCatching {
      runBlocking { sessionTokenStore.currentBearerToken() }
    }.getOrNull()

    if (!token.isNullOrBlank() && original.header("Authorization").isNullOrBlank()) {
      builder.header("Authorization", "Bearer $token")
    }

    return chain.proceed(builder.build())
  }
}

object NetworkClientFactory {
  private const val DEFAULT_STAGING_PLACEHOLDER_URL = "https://api.qrcashgame.invalid/api/v1/"

  fun createMoshi(): Moshi {
    return Moshi.Builder()
      .addLast(KotlinJsonAdapterFactory())
      .build()
  }

  fun createApiService(
    sessionTokenStore: SessionTokenStore,
    baseUrl: String = DEFAULT_STAGING_PLACEHOLDER_URL,
  ): QrCashApiService {
    val logging = HttpLoggingInterceptor().apply {
      level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    val client = OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .addInterceptor(SecurityAndIdempotencyInterceptor(sessionTokenStore))
      .addInterceptor(logging)
      .build()

    return Retrofit.Builder()
      .baseUrl(baseUrl)
      .client(client)
      .addConverterFactory(MoshiConverterFactory.create(createMoshi()))
      .build()
      .create(QrCashApiService::class.java)
  }
}
