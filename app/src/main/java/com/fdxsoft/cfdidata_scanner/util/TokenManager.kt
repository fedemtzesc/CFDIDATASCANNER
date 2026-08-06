package com.fdxsoft.cfdidata_scanner.util

import android.content.Context
import android.util.Log

class TokenManager(context: Context) {

    private val sharedPreferences = context.getSharedPreferences("fdx_scanner_prefs", Context.MODE_PRIVATE)

    fun saveToken(token: String) {
        Log.d("CFDI_FAST_TOKEN", "Guardando token: $token")
        sharedPreferences.edit().putString(KEY_JWT_TOKEN, token).apply()
    }

    fun getToken(): String? {
        val token = sharedPreferences.getString(KEY_JWT_TOKEN, null)
        Log.d("CFDI_FAST_TOKEN", "Leyendo token: $token")
        return token
    }

    fun clearToken() {
        sharedPreferences.edit().remove(KEY_JWT_TOKEN).apply()
    }

    companion object {
        private const val KEY_JWT_TOKEN = "jwt_token"
    }
}