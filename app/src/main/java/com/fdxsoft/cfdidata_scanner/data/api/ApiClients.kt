package com.fdxsoft.cfdidata_scanner.data.api

import com.fdxsoft.cfdidata_scanner.BuildConfig
import com.fdxsoft.cfdidata_scanner.data.model.*
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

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
        val requestBuilder = chain.request().newBuilder()
        val token = getToken()
        if (!token.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(requestBuilder.build())
    }
}

/**
 * Clientes HTTP por URL base (una por ambiente). Se valida el certificado HTTPS normal:
 * ya no se aceptan certificados inválidos. El log de red solo existe en compilaciones de
 * depuración y no incluye cuerpos (ahí viajan contraseñas y datos fiscales).
 */
private fun httpClient(getToken: () -> String?): OkHttpClient {
    val builder = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(getToken))
        // Si el servidor no contesta pronto, se pasa al otro ambiente (respaldo)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
    if (BuildConfig.DEBUG) {
        builder.addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
    }
    return builder.build()
}

/** Un cliente de SAT.DATA por ambiente, cada uno con su sesión (token). */
object RetrofitClientFiscal {
    /** Token de cada ambiente (se abre sesión en los dos para el respaldo). */
    val tokens = ConcurrentHashMap<com.fdxsoft.cfdidata_scanner.env.AppEnvironment, String>()
    private val services = ConcurrentHashMap<com.fdxsoft.cfdidata_scanner.env.AppEnvironment, FiscalApiService>()

    fun api(env: com.fdxsoft.cfdidata_scanner.env.AppEnvironment): FiscalApiService = services.getOrPut(env) {
        Retrofit.Builder()
            .baseUrl(env.satDataUrl)
            .client(httpClient { tokens[env] })
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FiscalApiService::class.java)
    }
}

object RetrofitClientEasyEmail {
    @Volatile var easyAuthToken: String? = null
    private val services = ConcurrentHashMap<String, EasyEmailApiService>()

    fun api(baseUrl: String): EasyEmailApiService = services.getOrPut(baseUrl) {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(httpClient { easyAuthToken })
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(EasyEmailApiService::class.java)
    }
}
