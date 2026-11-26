package com.fdxsoft.cfdidata_scanner.util

import org.json.JSONObject
import retrofit2.Response

/**
 * Mensaje para el usuario a partir de una respuesta de error de SAT.DATA. SAT.DATA responde los errores con JSON
 * {"message": ...} (y {"errors": {campo: detalle}} en validaciones); en un error Retrofit no llena body(), viene en
 * errorBody(), así que hay que leerlo de ahí para no perder mensajes como «Demasiados intentos fallidos...».
 */
object ServerError {

    private val CAMPOS = mapOf(
        "userName" to "Usuario",
        "password" to "Contraseña",
        "name" to "Nombre",
        "lastName" to "Apellidos",
        "email" to "Correo",
        "phoneNum" to "Teléfono",
        "userOrEmail" to "Usuario o correo"
    )

    fun message(response: Response<*>, fallback: String): String {
        val code = response.code()
        val raw = try {
            response.errorBody()?.string()
        } catch (e: Exception) {
            null
        }
        val server = parse(raw)
        return when (code) {
            429 -> server ?: "Demasiadas solicitudes. Espera unos minutos e intenta de nuevo."
            403 -> "Esta cuenta no tiene permiso para esta operación."
            else -> server ?: "$fallback (código $code)"
        }
    }

    /** "message" del JSON y, si es una validación, el detalle de cada campo. */
    fun parse(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return try {
            val json = JSONObject(raw)
            val errors = json.optJSONObject("errors")
            if (errors != null && errors.length() > 0) {
                errors.keys().asSequence().joinToString("\n") { k -> "• ${CAMPOS[k] ?: k}: ${errors.optString(k)}" }
            } else {
                json.optString("message").takeIf { it.isNotBlank() && it != "null" }
            }
        } catch (e: Exception) {
            null
        }
    }
}
