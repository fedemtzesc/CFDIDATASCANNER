package com.fdxsoft.cfdidata_scanner.util

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.fdxsoft.cfdidata_scanner.BuildConfig
import com.fdxsoft.cfdidata_scanner.env.EnvironmentStore

/**
 * Cuenta de EasyEmailTemplate para mandar el correo de prueba con los datos descifrados.
 * Opcional y por ambiente; se guarda cifrada en el celular. Ya no va escrita en el código.
 */
data class EmailSettings(val username: String, val password: String, val templateId: String) {
    val isConfigured: Boolean get() = username.isNotBlank() && password.isNotBlank() && templateId.isNotBlank()
}

class EmailSettingsStore(private val context: Context) {

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "scanner_email_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun k(name: String) = name + "_" + EnvironmentStore.get(context).name

    fun get(): EmailSettings = EmailSettings(
        username = prefs.getString(k("eet_user"), "") ?: "",
        password = prefs.getString(k("eet_password"), "") ?: "",
        templateId = prefs.getString(k("eet_template"), BuildConfig.EET_TEMPLATE_DEFAULT) ?: BuildConfig.EET_TEMPLATE_DEFAULT
    )

    fun save(settings: EmailSettings) {
        prefs.edit()
            .putString(k("eet_user"), settings.username.trim())
            .putString(k("eet_password"), settings.password)
            .putString(k("eet_template"), settings.templateId.trim())
            .apply()
    }
}
