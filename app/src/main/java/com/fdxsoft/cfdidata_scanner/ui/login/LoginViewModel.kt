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
import com.fdxsoft.cfdidata_scanner.util.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenManager = TokenManager(application)

    var username by mutableStateOf("business")
    var password by mutableStateOf("AhMesAmies2506")
    var isLoading by mutableStateOf(false)
    var errorMessage by mutableStateOf<String?>(null)
    var isLoginSuccess by mutableStateOf(false)

    init {
        val saved = tokenManager.getToken()
        Log.d("LOGIN_DEBUG", "Token guardado recuperado en init: $saved")
        if (!saved.isNullOrBlank()) {
            RetrofitClientFiscal.authToken = saved
            isLoginSuccess = true
        }
    }

    fun onLoginClick(onSuccess: () -> Unit) {
        if (username.isBlank() || password.isBlank()) {
            errorMessage = "Ingresa usuario y contraseña"
            return
        }

        isLoading = true
        errorMessage = null
        Log.d("LOGIN_DEBUG", "Iniciando petición de login para usuario: $username")

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val response = RetrofitClientFiscal.apiService.login(LoginRequest(username, password))
                Log.d("LOGIN_DEBUG", "Respuesta HTTP recibida. Código: ${response.code()}, Éxito: ${response.isSuccessful}")

                withContext(Dispatchers.Main) {
                    isLoading = false
                    if (response.isSuccessful && response.body() != null) {
                        val body = response.body()!!
                        Log.d("LOGIN_DEBUG", "Cuerpo de respuesta OK: status=${body.status}, message=${body.message}, jwt=${body.jwt}")

                        val token = body.jwt ?: ""
                        if (body.status == true && token.isNotBlank()) {
                            var cleanToken = token.replace("\"", "").trim()
                            if (cleanToken.startsWith("Bearer ", ignoreCase = true)) {
                                cleanToken = cleanToken.substring(7).trim()
                            }
                            tokenManager.saveToken(cleanToken)
                            RetrofitClientFiscal.authToken = cleanToken
                            isLoginSuccess = true
                            Log.d("LOGIN_DEBUG", "Login exitoso, token guardado correctamente.")
                            onSuccess()
                        } else {
                            errorMessage = body.message ?: "Credenciales incorrectas"
                            Log.w("LOGIN_DEBUG", "Login rechazado por servidor: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string() ?: "Sin detalle"
                        errorMessage = "Error en el servidor (${response.code()})"
                        Log.e("LOGIN_DEBUG", "Error HTTP: ${response.code()} - $errorBody")
                    }
                }
            } catch (e: Exception) {
                Log.e("LOGIN_DEBUG", "Excepción crítica en corrutina de login: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    isLoading = false
                    errorMessage = "Error de red: ${e.localizedMessage}"
                }
            }
        }
    }
}