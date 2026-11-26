package com.fdxsoft.cfdidata_scanner.ui.login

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
        val saved = tokenManager.getToken()
        if (!saved.isNullOrBlank()) {
            RetrofitClientFiscal.authToken = saved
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
        RetrofitClientFiscal.authToken = null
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
        val baseUrl = environment.satDataUrl

        viewModelScope.launch(Dispatchers.IO) {
            try {
                RetrofitClientFiscal.authToken = null
                val response = RetrofitClientFiscal.api(baseUrl).login(LoginRequest(username.trim(), password))

                withContext(Dispatchers.Main) {
                    isLoading = false
                    val body = response.body()
                    val token = body?.jwt?.replace("\"", "")?.trim()?.removePrefix("Bearer ")?.trim().orEmpty()
                    if (response.isSuccessful && body?.status == true && token.isNotBlank() && token != "NO_TOKEN") {
                        tokenManager.saveToken(token)
                        RetrofitClientFiscal.authToken = token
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
}
