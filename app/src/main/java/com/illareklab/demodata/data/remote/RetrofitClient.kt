package com.illareklab.demodata.data.remote

import com.illareklab.demodata.data.remote.model.RefreshTokenRequest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

object RetrofitClient {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues  = true
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private var sessionManager: com.illareklab.demodata.data.session.SessionManager? = null

    fun init(manager: com.illareklab.demodata.data.session.SessionManager) {
        sessionManager = manager
    }

    private val authInterceptor = Interceptor { chain ->
        val token = runBlocking { sessionManager?.accessToken?.firstOrNull() }
        val request = if (token != null) {
            chain.request().newBuilder()
                .addHeader("Authorization", "Bearer $token")
                .build()
        } else {
            chain.request()
        }
        chain.proceed(request)
    }

    private val tokenAuthenticator = object : Authenticator {
        override fun authenticate(route: Route?, response: Response): Request? {
            if (response.code != 401) return null

            val newTokens = runBlocking {
                try {
                    val currentRefresh = sessionManager?.refreshToken?.firstOrNull() ?: return@runBlocking null
                    val deviceId = sessionManager?.getDeviceId() ?: return@runBlocking null
                    val refreshResponse = retrofit401Client.create(ApiService::class.java).refreshToken(
                        projectSlug = NetworkConstants.PROJECT_SLUG,
                        request     = RefreshTokenRequest(
                            refreshToken = currentRefresh,
                            deviceId     = deviceId
                        )
                    )
                    if (refreshResponse.isSuccessful && refreshResponse.body() != null) {
                        val body = refreshResponse.body()!!
                        sessionManager?.updateTokens(body.accessToken, body.refreshToken)
                        body.accessToken
                    } else {
                        sessionManager?.logout()
                        null
                    }
                } catch (e: Exception) {
                    null
                }
            }

            return if (newTokens != null) {
                response.request.newBuilder()
                    .removeHeader("Authorization")
                    .addHeader("Authorization", "Bearer $newTokens")
                    .build()
            } else {
                null
            }
        }
    }

    private val retrofit401Client: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(NetworkConstants.BASE_URL)
            .client(
                OkHttpClient.Builder()
                    .addInterceptor(logging)
                    .build()
            )
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    private val client = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)
        .authenticator(tokenAuthenticator)
        .addInterceptor(logging)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(NetworkConstants.BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val apiService: ApiService = retrofit.create(ApiService::class.java)
}