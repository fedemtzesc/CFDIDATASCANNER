package com.fdxsoft.cfdidata_scanner.env

import android.content.Context
import com.fdxsoft.cfdidata_scanner.BuildConfig

/** Ambientes de trabajo. Las URLs vienen de build.gradle.kts (buildConfigField). */
enum class AppEnvironment(val label: String, val satDataUrl: String, val eetUrl: String) {
    PRODUCCION("Producción", BuildConfig.SATDATA_URL_PRD, BuildConfig.EET_URL_PRD),
    DEMO("Demo", BuildConfig.SATDATA_URL_DEMO, BuildConfig.EET_URL_DEMO);

    /** El otro ambiente: el respaldo si éste no responde (los dos SAT.DATA usan la misma llave de cifrado). */
    fun otro(): AppEnvironment = if (this == PRODUCCION) DEMO else PRODUCCION

    companion object {
        val DEFAULT = PRODUCCION
    }
}

/** Ambiente elegido por el usuario; si nunca eligió, Producción. */
object EnvironmentStore {
    private const val PREFS = "scanner_environment"
    private const val KEY = "environment"

    fun get(context: Context): AppEnvironment {
        val name = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null)
        return AppEnvironment.entries.firstOrNull { it.name == name } ?: AppEnvironment.DEFAULT
    }

    fun set(context: Context, environment: AppEnvironment) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, environment.name).apply()
    }
}
