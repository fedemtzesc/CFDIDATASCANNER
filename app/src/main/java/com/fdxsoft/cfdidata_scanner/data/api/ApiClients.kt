package com.fdxsoft.cfdidata_scanner.data.api

import com.fdxsoft.cfdidata_scanner.data.model.*
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

interface FiscalApiService {
    @POST("api/v1/auth/log-in")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("api/v1/decrypt-fiscal-data")
    suspend fun decryptData(@Body request: DecryptRequest): Response<DecryptResponse>
}

interface EasyEmailApiService {
    @POST("auth/v1/log-in")
    suspend fun login(@Body request: EasyLoginRequest): Response<EasyLoginResponse>

    @POST("api/v1/immediate-sending")
    suspend fun sendImmediateEmail(@Body request: ImmediateSendingRequest): Response<ImmediateSendingResponse>
}

class AuthInterceptor(private val getToken: () -> String?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
        val original = chain.request()
        val token = getToken()
        val requestBuilder = original.newBuilder()
        if (!token.isNullOrBlank()) {
            requestBuilder.addHeader("Authorization", "Bearer $token")
        }
        return chain.proceed(requestBuilder.build())
    }
}

fun OkHttpClient.Builder.ignoreAllSSLErrors(): OkHttpClient.Builder {
    try {
        val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        })

        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, trustAllCerts, SecureRandom())
        val sslSocketFactory: SSLSocketFactory = sslContext.socketFactory

        this.sslSocketFactory(sslSocketFactory, trustAllCerts[0] as X509TrustManager)
        this.hostnameVerifier { _, _ -> true }
    } catch (e: Exception) {
        e.printStackTrace()
    }
    return this
}

object RetrofitClientFiscal {
    private const val BASE_URL = "https://cfdifast-demo.fdxsoft.com/"
    var authToken: String? = null

    val apiService: FiscalApiService by lazy {
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val client = OkHttpClient.Builder()
            .ignoreAllSSLErrors()
            .addInterceptor(AuthInterceptor { authToken })
            .addInterceptor(logging)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FiscalApiService::class.java)
    }
}

object RetrofitClientEasyEmail {
    //private const val BASE_URL = "https://easyemailtemplate-demo.fdxsoft.com/"
    private const val BASE_URL = "https://easyemailtemplate.com/"
    var easyAuthToken: String? = null

    val apiService: EasyEmailApiService by lazy {
        val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val client = OkHttpClient.Builder()
            .ignoreAllSSLErrors()
            .addInterceptor(AuthInterceptor { easyAuthToken })
            .addInterceptor(logging)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EasyEmailApiService::class.java)
    }
}