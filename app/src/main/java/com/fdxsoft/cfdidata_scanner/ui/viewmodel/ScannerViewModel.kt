package com.fdxsoft.cfdidata_scanner.ui.viewmodel

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.fdxsoft.cfdidata_scanner.data.api.RetrofitClientFiscal
import com.fdxsoft.cfdidata_scanner.data.api.RetrofitClientEasyEmail
import com.fdxsoft.cfdidata_scanner.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScannerViewModel : ViewModel() {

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

    fun processScannedQr(
        qrContent: String,
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ) {
        if (isLoading) return
        isLoading = true
        isReadyForNext = false
        detailedLogs = "=== INICIANDO FLUJO DE PROCESAMIENTO ==="
        statusMessage = "Procesando código QR fiscal..."

        try {
            val fiscalPayload = Gson().fromJson(qrContent, FiscalDataPayload::class.java)
            val targetEmail = fiscalPayload.email ?: ""
            appendLog("QR Leído. RFC: ${fiscalPayload.rfc} | Email: $targetEmail | Lat: $latitude, Lon: $longitude")

            viewModelScope.launch(Dispatchers.IO) {
                try {
                    if (targetEmail.isBlank()) {
                        withContext(Dispatchers.Main) {
                            isLoading = false
                            isReadyForNext = true
                            statusMessage = "Error: El correo viene vacío en el QR"
                            appendLog("❌ Error: Falta el correo electrónico.")
                        }
                        return@launch
                    }

                    // --- PASO 1: DESENCRIPTACIÓN FISCAL ---
                    appendLog("--- [1/3] SERVIDOR FISCAL (Desencriptar) ---")

                    val decryptReq = DecryptRequest(
                        rfc = fiscalPayload.rfc,
                        razonSocial = fiscalPayload.razonSocial,
                        codigoPostal = fiscalPayload.codigoPostal,
                        email = fiscalPayload.email,
                        regimenFiscal = fiscalPayload.regimenFiscal,
                        regimenFiscalDescripcion = null,
                        usoCFDI = fiscalPayload.usoCFDI,
                        usoCFDIDescripcion = null,
                        latitude = latitude,
                        longitude = longitude
                    )
                    appendLog("Request Fiscal:\n${Gson().toJson(decryptReq)}")

                    val decryptRes = RetrofitClientFiscal.apiService.decryptData(decryptReq)
                    if (!decryptRes.isSuccessful || decryptRes.body()?.data.isNullOrEmpty()) {
                        val errorTxt = decryptRes.errorBody()?.string() ?: "Código ${decryptRes.code()}"
                        appendLog("❌ Error Fiscal [${decryptRes.code()}]: $errorTxt")
                        withContext(Dispatchers.Main) {
                            isLoading = false
                            isReadyForNext = true
                            statusMessage = "Error al desencriptar datos fiscales"
                        }
                        return@launch
                    }

                    val detail = decryptRes.body()!!.data!!.first()
                    appendLog("✔️ Datos fiscales desencriptados con éxito.")

                    // --- PASO 2: LOGIN EN EASY EMAIL ---
                    appendLog("--- [2/3] LOGIN EN EASY EMAIL ---")
                    val easyLoginReq = EasyLoginRequest(username = "fedemtzesc", password = "Cali.2506")
                    appendLog("Haciendo login en: https://easyemailtemplate.com/auth/v1/log-in")

                    val easyLoginRes = RetrofitClientEasyEmail.apiService.login(easyLoginReq)
                    if (!easyLoginRes.isSuccessful || easyLoginRes.body()?.data.isNullOrEmpty()) {
                        val errLogin = easyLoginRes.errorBody()?.string() ?: "Código ${easyLoginRes.code()}"
                        appendLog("❌ Error en Login EasyEmail [${easyLoginRes.code()}]: $errLogin")
                        withContext(Dispatchers.Main) {
                            isLoading = false
                            isReadyForNext = true
                            statusMessage = "Error al autenticar en EasyEmail"
                        }
                        return@launch
                    }

                    val jwtToken = easyLoginRes.body()!!.data!!.first().jwt!!
                    RetrofitClientEasyEmail.easyAuthToken = jwtToken
                    appendLog("✔️ Token JWT obtenido de EasyEmail exitosamente.")

                    // --- PASO 3: ENVÍO DE CORREO INMEDIATO ---
                    appendLog("--- [3/3] ENVÍO DE CORREO (Immediate Sending) ---")

                    val regCode = detail.regimenFiscal ?: fiscalPayload.regimenFiscal ?: ""
                    val regDesc = when {
                        !detail.regimenFiscalDescripcion.isNullOrBlank() -> detail.regimenFiscalDescripcion!!
                        else -> getRegimenDescripcion(regCode)
                    }

                    val usoCode = detail.usoCFDI ?: fiscalPayload.usoCFDI ?: ""
                    // Priorizamos de forma robusta la descripción devuelta por el servidor desencriptado
                    val usoDesc = when {
                        !detail.usoCFDIDescripcion.isNullOrBlank() -> detail.usoCFDIDescripcion!!
                        else -> getUsoCfdiDescripcion(usoCode)
                    }

                    val paramsMap = mutableMapOf<String, String>()
                    paramsMap["rfc"] = detail.rfc ?: fiscalPayload.rfc ?: ""
                    paramsMap["razonSocial"] = detail.razonSocial ?: fiscalPayload.razonSocial ?: ""
                    paramsMap["codigoPostal"] = detail.codigoPostal ?: fiscalPayload.codigoPostal ?: ""
                    paramsMap["regimenFiscal"] = regCode
                    paramsMap["regimenFiscalDescripcion"] = regDesc
                    paramsMap["usoCFDI"] = usoCode
                    paramsMap["usoCFDIDescripcion"] = usoDesc
                    paramsMap["latitude"] = latitude.toString()
                    paramsMap["longitude"] = longitude.toString()

                    val emailRequest = ImmediateSendingRequest(
                        templateId = "4A83",
                        recipients = listOf(targetEmail),
                        params = paramsMap
                    )

                    val requestJsonStr = Gson().toJson(emailRequest)
                    appendLog("Request Envío:\n$requestJsonStr")

                    val emailRes = RetrofitClientEasyEmail.apiService.sendImmediateEmail(emailRequest)

                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        if (emailRes.isSuccessful) {
                            val resBody = emailRes.body()
                            statusMessage = "¡Correo enviado con éxito!"
                            appendLog("✔️ Respuesta del servidor:\nMensaje: ${resBody?.message}\nStatus: ${resBody?.status}")
                        } else {
                            val errorBodyStr = emailRes.errorBody()?.string() ?: "Código ${emailRes.code()}"
                            statusMessage = "Error HTTP ${emailRes.code()} en correo"
                            appendLog("❌ Fallo en envío: $errorBodyStr")
                        }
                    }

                } catch (e: Exception) {
                    val errorDetail = e.localizedMessage ?: e.toString()
                    appendLog("❌ EXCEPCIÓN:\n$errorDetail")
                    Log.e("SCANNER_ERROR", "Excepción en flujo", e)
                    withContext(Dispatchers.Main) {
                        isLoading = false
                        isReadyForNext = true
                        statusMessage = "Excepción de red"
                    }
                }
            }
        } catch (e: Exception) {
            appendLog("❌ Excepción al parsear QR: ${e.localizedMessage}")
            isLoading = false
            isReadyForNext = true
            statusMessage = "Excepción al interpretar QR"
        }
    }

    fun resetScanner() {
        isReadyForNext = false
        isLoading = false
        statusMessage = "Listo para escanear QR"
        detailedLogs = "Esperando acción..."
    }
}