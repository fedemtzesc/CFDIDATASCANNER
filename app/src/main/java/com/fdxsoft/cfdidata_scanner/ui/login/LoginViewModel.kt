package com.fdxsoft.cfdidata_scanner.ui.login

import com.fdxsoft.cfdidata_scanner.data.api.Respaldo
import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fdxsoft.cfdidata_scanner.data.api.RetrofitClientFiscal
import com.fdxsoft.cfdidata_scanner.data.model.LoginRequest
import com.fdxsoft.cfdidata_scanner.env.AppEnvironment
import com.fdxsoft.cfdidata_scanner.env.EnvironmentStore
import com.fdxsoft.cfdidata_scanner.util.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenManager = TokenManager(application)

    // Sin credenciales precargadas: cada negocio entra con su cuenta de SAT.DATA.
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var isLoginSuccess by mutableStateOf(false)

    var environment by mutableStateOf(EnvironmentStore.get(application))
        private set

    init {
        // Las sesiones guardadas de los dos ambientes (la del otro es el respaldo)
        AppEnvironment.entries.forEach { env ->
            tokenManager.getToken(env)?.takeIf { it.isNotBlank() }?.let { RetrofitClientFiscal.tokens[env] = it }
        }
        if (!tokenManager.getToken().isNullOrBlank()) {
            isLoginSuccess = true
        }
    }

    fun selectEnvironment(env: AppEnvironment) {
        EnvironmentStore.set(getApplication(), env)
        environment = env
        errorMessage = null
    }

    /** Cierra la sesión del ambiente actual. */
    fun logout() {
        tokenManager.clearToken()
        RetrofitClientFiscal.tokens.clear()
        password = ""
        isLoginSuccess = false
    }

    fun onLoginClick(onSuccess: () -> Unit) {
        if (username.isBlank() || password.isBlank()) {
            errorMessage = "Ingresa usuario y contraseña"
            return
        }

        isLoading = true
        errorMessage = null

        viewModelScope.launch(Dispatchers.IO) {
            try {
                RetrofitClientFiscal.tokens.clear()
                val pedido = LoginRequest(username.trim(), password)
                val r = Respaldo.llamar(environment) { it.login(pedido) }
                val response = r.response

                withContext(Dispatchers.Main) {
                    isLoading = false
                    val body = response.body()
                    val token = body?.jwt?.replace("\"", "")?.trim()?.removePrefix("Bearer ")?.trim().orEmpty()
                    if (response.isSuccessful && body?.status == true && token.isNotBlank() && token != "NO_TOKEN") {
                        tokenManager.saveToken(r.ambiente, token)
                        RetrofitClientFiscal.tokens[r.ambiente] = token
                        sesionDeRespaldo(r.ambiente, pedido)
                        isLoginSuccess = true
                        onSuccess()
                    } else if (body != null) {
                        errorMessage = body.message ?: "Usuario o contraseña incorrectos"
                    } else {
                        // 401 con «Usuario o contraseña incorrectos» o el bloqueo por intentos fallidos («Intenta de
                        // nuevo en N minuto(s)»), o 429 del límite de peticiones: viene en errorBody, no en body()
                        errorMessage = com.fdxsoft.cfdidata_scanner.util.ServerError.message(response, "No se pudo iniciar sesión")
                    }
                }
            } catch (e: Exception) {
                Log.e("LOGIN", "Error de red en login", e)
                withContext(Dispatchers.Main) {
                    isLoading = false
                    errorMessage = "No se pudo conectar con ${environment.label}: ${e.localizedMessage}"
                }
            }
        }
    }

    /** Abre sesión también en el otro ambiente, para usarlo si el elegido no responde. No estorba si falla. */
    private fun sesionDeRespaldo(usado: AppEnvironment, pedido: LoginRequest) {
        viewModelScope.launch(Dispatchers.IO) {
            val otro = usado.otro()
            try {
                val body = RetrofitClientFiscal.api(otro).login(pedido).body()
                val token = body?.jwt?.replace("\"", "")?.trim()?.removePrefix("Bearer ")?.trim().orEmpty()
                if (body?.status == true && token.isNotBlank() && token != "NO_TOKEN") {
                    tokenManager.saveToken(otro, token)
                    RetrofitClientFiscal.tokens[otro] = token
                }
            } catch (e: Exception) {
                Log.w("LOGIN", "Sin sesión de respaldo en ${otro.label}: ${e.message}")
            }
        }
    }
}
