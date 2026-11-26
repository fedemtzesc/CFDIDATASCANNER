package com.fdxsoft.cfdidata_scanner.data.model

// --- MODELOS DE AUTENTICACIÓN (Servidor Fiscal) ---
data class LoginRequest(
    val userOrEmail: String,
    val password: String
)

data class LoginResponse(
    val jwt: String?,
    val message: String?,
    val status: Boolean?
)

// --- MODELOS DE DESENCRIPTACIÓN FISCAL ---
data class FiscalDataPayload(
    val rfc: String?,
    val razonSocial: String?,
    val codigoPostal: String?,
    val email: String?,
    val regimenFiscal: String?,
    val regimenFiscalDescripcion: String?,
    val usoCFDI: String?,
    val usoCFDIDescripcion: String?
)

data class DecryptRequest(
    val rfc: String?,
    val razonSocial: String?,
    val codigoPostal: String?,
    val email: String?,
    val regimenFiscal: String?,
    val regimenFiscalDescripcion: String?,
    val usoCFDI: String?,
    val usoCFDIDescripcion: String?,
    val latitude: Double?,
    val longitude: Double?
)

data class DecryptResponse(
    val timestamp: String?,
    val message: String?,
    val status: String?,
    val extra: String?,
    val httpStatus: Int,
    val data: List<FiscalDetailDto>?
)

data class FiscalDetailDto(
    val rfc: String?,
    val razonSocial: String?,
    val codigoPostal: String?,
    val email: String?,
    val regimenFiscal: String?,
    val regimenFiscalDescripcion: String?,
    val usoCFDI: String?,
    val usoCFDIDescripcion: String?,
    val latitude: Double?,
    val longitude: Double?
)

// --- MODELOS DE AUTENTICACIÓN (EasyEmailTemplate) ---
data class EasyLoginRequest(
    val username: String,
    val password: String
)

data class EasyLoginResponse(
    val timestamp: String?,
    val message: String?,
    val status: String?,
    val extra: String?,
    val httpStatus: Int,
    val data: List<EasyLoginDataDto>?
)

data class EasyLoginDataDto(
    val username: String?,
    val jwt: String?
)

// --- MODELOS PARA ENVÍO DE CORREOS ---
data class ImmediateSendingRequest(
    val templateId: String,
    val recipients: List<String>,
    val params: Map<String, String>
)

data class ImmediateSendingResponse(
    val timestamp: String?,
    val message: String?,
    val status: String?,
    val extra: String?,
    val httpStatus: Int,
    val data: Any?
)