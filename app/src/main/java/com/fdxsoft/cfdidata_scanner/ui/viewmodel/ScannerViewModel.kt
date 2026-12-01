package com.fdxsoft.cfdidata_scanner.ui.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.fdxsoft.cfdidata_scanner.data.api.RetrofitClientFiscal
import com.fdxsoft.cfdidata_scanner.data.api.RetrofitClientEasyEmail
import com.fdxsoft.cfdidata_scanner.data.model.*
import com.fdxsoft.cfdidata_scanner.env.EnvironmentStore
import com.fdxsoft.cfdidata_scanner.util.EmailSettingsStore
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val emailSettingsStore = EmailSettingsStore(application)

    /** Ambiente en el que se trabaja (se muestra en la pantalla). */
    val environment = EnvironmentStore.get(application)

    /** true cuando SAT.DATA rechaza el token (vencido): la pantalla regresa al login. */
    var sessionExpired by mutableStateOf(false)

    var isLoading by mutableStateOf(false)
    var statusMessage by mutableStateOf("Listo para escanear QR")
    var detailedLogs by mutableStateOf("Esperando acción...")
    var isReadyForNext by mutableStateOf(false)

    private fun appendLog(msg: String) {
        Log.d("SCANNER_DEBUG", msg)
        detailedLogs += "\n• $msg"
    }

    private fun getRegimenDescripcion(code: String?): String {
        return when (code) {
            "601" -> "601 - General de Ley Personas Morales"
            "603" -> "603 - Personas Morales con Fines no Lucrativos"
            "605" -> "605 - Sueldos y Salarios e Ingresos Asimilados a Salarios"
            "606" -> "606 - Arrendamiento"
            "607" -> "607 - Régimen de Enajenación o Adquisición de Bienes"
            "608" -> "608 - Demás ingresos"
            "610" -> "610 - Residentes en el Extranjero sin Establecimiento Permanente en México"
            "611" -> "611 - Ingresos por Dividendos (socios y accionistas)"
            "612" -> "612 - Personas Físicas con Actividades Empresariales y Profesionales"
            "614" -> "614 - Ingresos por intereses"
            "615" -> "615 - Régimen de los ingresos por obtención de premios"
            "616" -> "616 - Sin obligaciones fiscales"
            "620" -> "620 - Sociedades Cooperativas de Producción que optan por diferir sus ingresos"
            "621" -> "621 - Incorporación Fiscal"
            "622" -> "622 - Actividades Agrícolas, Ganaderas, Silvícolas y Pesqueras"
            "623" -> "623 - Opcional para Grupos de Sociedades"
            "624" -> "624 - Coordinados"
            "625" -> "625 - Régimen de las Actividades Empresariales con ingresos a través de Plataformas Tecnológicas"
            "626" -> "626 - Régimen Simplificado de Confianza (RESICO)"
            else -> code ?: "Sin especificar"
        }
    }

    private fun getUsoCfdiDescripcion(code: String?): String {
        return when (code) {
            "G01" -> "G01 - Adquisición de mercancías"
            "G02" -> "G02 - Devoluciones, descuentos o bonificaciones"
            "G03" -> "G03 - Gastos en general"
            "I01" -> "I01 - Construcciones"
            "I04" -> "I04 - Equipo de cómputo y accesorios"
            "I08" -> "I08 - Otra maquinaria y equipo"
            "D01" -> "D01 - Honorarios médicos, dentales y gastos hospitalarios"
            "D02" -> "D02 - Gastos médicos por incapacidad o discapacidad"
            "S01" -> "S01 - Sin efectos fiscales"
            "CP01" -> "CP01 - Pagos"
            else -> code ?: "Sin especificar"
        }
    }

    /** Mensaje del servidor (campo "message" del JSON de error) o el código HTTP. */
    private fun serverMessage(errorBody: String?, code: Int): String {
        return try {
            JSONObject(errorBody ?: "").optString("message").ifBlank { "Código $code" }
        } catch (e: Exception) {
            "Código $code"
        }
    }

    fun processScannedQr(
        qrContent: String,
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ) {
        if (isLoading) return
        isLoading = true
        isReadyForNext = false
        detailedLogs = "=== INICIANDO (${environment.label}) ==="
        statusMessage = "Procesando código QR fiscal..."

        val fiscalPayload = try {
            Gson().fromJson(qrContent, FiscalDataPayload::class.java)
        } catch (e: Exception) {
            null
        }
        if (fiscalPayload?.rfc.isNullOrBlank()) {
            appendLog("❌ El código leído no es un QR de CFDI-FAST.")
            isLoading = false
            isReadyForNext = true
            statusMessage = "El código no es un QR de CFDI-FAST"
            return
        }
        val targetEmail = fiscalPayload!!.email.orEmpty()
        appendLog("QR leído. RFC: ${fiscalPayload.rfc} | Correo: $targetEmail")

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // --- PASO 1: DESCIFRADO EN SAT.DATA (ambiente elegido) ---
                appendLog("--- [1] SAT.DATA ${environment.label}: descifrar ---")
                val decryptReq = DecryptRequest(
                    rfc = fiscalPayload.rfc,
                    razonSocial = fiscalPayload.razonSocial,
                    codigoPostal = fiscalPayload.codigoPostal,
                    email = fiscalPayload.email,
                    regimenFiscal = fiscalPayload.regimenFiscal,
                    regimenFiscalDescripcion = fiscalPayload.regimenFiscalDescripcion,
                    usoCFDI = fiscalPayload.usoCFDI,
                    usoCFDIDescripcion = fiscalPayload.usoCFDIDescripcion,
                    latitude = latitude,
                    longitude = longitude
                )
                val r = com.fdxsoft.cfdidata_scanner.data.api.Respaldo.llamar(environment) { it.decryptData(decryptReq) }
                val decryptRes = r.response
                if (r.respaldo) appendLog("⚠ ${environment.label} no respondió: se usó ${r.ambiente.label}")
                if (decryptRes.code() == 401) {
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        statusMessage = if (r.respaldo) "${environment.label} no respondió y no tienes sesión en " +
                            "${r.ambiente.label}: vuelve a iniciar sesión (se abre en los dos)." else "Tu sesión venció. Vuelve a iniciar sesión."
                        appendLog("❌ Sesión vencida (401).")
                        sessionExpired = true
                    }
                    return@launch
                }
                if (!decryptRes.isSuccessful || decryptRes.body()?.data.isNullOrEmpty()) {
                    val msg = when (decryptRes.code()) {
                        // SAT.DATA solo descifra para cuentas de negocio (BUSINESS) o administrador
                        403 -> "Esta cuenta no es de negocio. Entra con la cuenta de negocio de SAT.DATA (${environment.label})."
                        // 400 «QR no válido para este ambiente», 409 «cuenta no activada»: su mensaje dice qué hacer
                        else -> com.fdxsoft.cfdidata_scanner.util.ServerError.message(decryptRes, "No se pudieron descifrar los datos")
                    }
                    appendLog("❌ SAT.DATA [${decryptRes.code()}]: $msg")
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        statusMessage = msg
                    }
                    return@launch
                }

                val detail = decryptRes.body()!!.data!!.first()
                val regCode = detail.regimenFiscal ?: fiscalPayload.regimenFiscal ?: ""
                val regDesc = detail.regimenFiscalDescripcion?.takeIf { it.isNotBlank() } ?: getRegimenDescripcion(regCode)
                val usoCode = detail.usoCFDI ?: fiscalPayload.usoCFDI ?: ""
                val usoDesc = detail.usoCFDIDescripcion?.takeIf { it.isNotBlank() } ?: getUsoCfdiDescripcion(usoCode)
                appendLog("✔️ Datos descifrados:\n  RFC: ${detail.rfc}\n  Razón social: ${detail.razonSocial}\n  CP: ${detail.codigoPostal}\n  Correo: ${detail.email}\n  Régimen: $regDesc\n  Uso CFDI: $usoDesc")

                // --- PASO 2 (opcional): CORREO DE PRUEBA CON EASYEMAILTEMPLATE ---
                val email = emailSettingsStore.get()
                if (!email.isConfigured) {
                    appendLog("ℹ️ Correo no configurado: se omite el envío (Ajustes → Correo).")
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        statusMessage = "¡Datos fiscales descifrados!"
                    }
                    return@launch
                }

                appendLog("--- [2] EasyEmailTemplate ${environment.label}: enviar correo ---")
                val eet = RetrofitClientEasyEmail.api(environment.eetUrl)
                val easyLoginRes = eet.login(EasyLoginRequest(username = email.username, password = email.password))
                val jwt = easyLoginRes.body()?.data?.firstOrNull()?.jwt
                if (!easyLoginRes.isSuccessful || jwt.isNullOrBlank()) {
                    appendLog("❌ Login de EasyEmailTemplate [${easyLoginRes.code()}]: ${serverMessage(easyLoginRes.errorBody()?.string(), easyLoginRes.code())}")
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        statusMessage = "Datos descifrados, pero no se pudo entrar a EasyEmailTemplate"
                    }
                    return@launch
                }
                RetrofitClientEasyEmail.easyAuthToken = jwt

                val paramsMap = mapOf(
                    "rfc" to (detail.rfc ?: fiscalPayload.rfc ?: ""),
                    "razonSocial" to (detail.razonSocial ?: ""),
                    "codigoPostal" to (detail.codigoPostal ?: ""),
                    "regimenFiscal" to regCode,
                    "regimenFiscalDescripcion" to regDesc,
                    "usoCFDI" to usoCode,
                    "usoCFDIDescripcion" to usoDesc,
                    "latitude" to latitude.toString(),
                    "longitude" to longitude.toString()
                )
                val recipient = detail.email?.takeIf { it.isNotBlank() } ?: targetEmail
                val emailRes = eet.sendImmediateEmail(
                    ImmediateSendingRequest(templateId = email.templateId, recipients = listOf(recipient), params = paramsMap)
                )

                withContext(Dispatchers.Main) {
                    isLoading = false
                    isReadyForNext = true
                    if (emailRes.isSuccessful) {
                        statusMessage = "¡Correo enviado a $recipient!"
                        appendLog("✔️ Correo enviado: ${emailRes.body()?.message}")
                    } else {
                        statusMessage = "Datos descifrados, pero el correo falló (${emailRes.code()})"
                        appendLog("❌ Envío de correo: ${serverMessage(emailRes.errorBody()?.string(), emailRes.code())}")
                    }
                }
            } catch (e: Exception) {
                Log.e("SCANNER_ERROR", "Excepción en flujo", e)
                appendLog("❌ Error de red: ${e.localizedMessage ?: e.toString()}")
                withContext(Dispatchers.Main) {
                    isLoading = false
                    isReadyForNext = true
                    statusMessage = "No se pudo conectar con ${environment.label}"
                }
            }
        }
    }

    fun loadEmailSettings() = emailSettingsStore.get()

    fun saveEmailSettings(settings: com.fdxsoft.cfdidata_scanner.util.EmailSettings) {
        emailSettingsStore.save(settings)
    }

    fun resetScanner() {
        isReadyForNext = false
        isLoading = false
        statusMessage = "Listo para escanear QR"
        detailedLogs = "Esperando acción..."
    }
}