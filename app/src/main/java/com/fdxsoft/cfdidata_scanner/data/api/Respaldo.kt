package com.fdxsoft.cfdidata_scanner.data.api

import android.util.Log
import com.fdxsoft.cfdidata_scanner.env.AppEnvironment
import retrofit2.Response
import java.io.IOException

/**
 * Respaldo entre ambientes de SAT.DATA (fdxsoft y easyemailtemplate usan la misma llave de cifrado): cada llamada va al
 * ambiente elegido y, si no responde (sin conexión, tiempo agotado o error del servidor 500/502/503/504), se repite en
 * el otro. Si el servidor contesta que no (contraseña, QR inválido), no se cambia: el otro diría lo mismo.
 */
object Respaldo {

    private const val TAG = "SCANNER_RESPALDO"
    private val SERVIDOR_CAIDO = setOf(500, 502, 503, 504)

    /** {@code respaldo}: contestó el otro ambiente porque el elegido no respondió. */
    data class Resultado<T>(val response: Response<T>, val ambiente: AppEnvironment, val respaldo: Boolean)

    suspend fun <T> llamar(elegido: AppEnvironment, llamada: suspend (FiscalApiService) -> Response<T>): Resultado<T> {
        try {
            val r = llamada(RetrofitClientFiscal.api(elegido))
            if (r.code() !in SERVIDOR_CAIDO) {
                return Resultado(r, elegido, false)
            }
            Log.w(TAG, "${elegido.label} respondió ${r.code()}: se intenta en ${elegido.otro().label}")
        } catch (e: IOException) {
            Log.w(TAG, "${elegido.label} no respondió (${e.message}): se intenta en ${elegido.otro().label}")
        }
        val otro = elegido.otro()
        return Resultado(llamada(RetrofitClientFiscal.api(otro)), otro, true)
    }
}
