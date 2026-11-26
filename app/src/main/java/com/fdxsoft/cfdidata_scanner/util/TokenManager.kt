package com.fdxsoft.cfdidata_scanner.util

import android.content.Context
import com.fdxsoft.cfdidata_scanner.env.EnvironmentStore

/** Token de SAT.DATA, uno por ambiente (el de Demo no sirve en Producción). */
class TokenManager(private val context: Context) {

    private val sharedPreferences = context.getSharedPreferences("fdx_scanner_prefs", Context.MODE_PRIVATE)

    private fun key(): String = KEY_JWT_TOKEN + "_" + EnvironmentStore.get(context).name

    fun saveToken(token: String) {
        sharedPreferences.edit().putString(key(), token).apply()
    }

    fun getToken(): String? = sharedPreferences.getString(key(), null)

    fun clearToken() {
        sharedPreferences.edit().remove(key()).apply()
    }

    companion object {
        private const val KEY_JWT_TOKEN = "jwt_token"
    }
}
