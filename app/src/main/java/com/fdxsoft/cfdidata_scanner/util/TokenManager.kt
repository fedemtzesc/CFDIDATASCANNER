package com.fdxsoft.cfdidata_scanner.util

import android.content.Context
import com.fdxsoft.cfdidata_scanner.env.AppEnvironment
import com.fdxsoft.cfdidata_scanner.env.EnvironmentStore

/** Token de SAT.DATA, uno por ambiente (el de Demo no sirve en Producción). */
class TokenManager(private val context: Context) {

    private val sharedPreferences = context.getSharedPreferences("fdx_scanner_prefs", Context.MODE_PRIVATE)

    private fun key(env: AppEnvironment): String = KEY_JWT_TOKEN + "_" + env.name

    fun saveToken(env: AppEnvironment, token: String) {
        sharedPreferences.edit().putString(key(env), token).apply()
    }

    fun getToken(env: AppEnvironment = EnvironmentStore.get(context)): String? = sharedPreferences.getString(key(env), null)

    /** Cierra la sesión en los dos ambientes. */
    fun clearToken() {
        sharedPreferences.edit().apply { AppEnvironment.entries.forEach { remove(key(it)) } }.apply()
    }

    companion object {
        private const val KEY_JWT_TOKEN = "jwt_token"
    }
}
