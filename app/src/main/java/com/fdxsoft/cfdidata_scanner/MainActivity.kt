package com.fdxsoft.cfdidata_scanner

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.journeyapps.barcodescanner.BarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.fdxsoft.cfdidata_scanner.ui.viewmodel.ScannerViewModel
import com.fdxsoft.cfdidata_scanner.ui.login.LoginScreen
import com.fdxsoft.cfdidata_scanner.ui.login.LoginViewModel

class MainActivity : ComponentActivity() {

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        checkAndRequestPermissions()

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val loginViewModel: LoginViewModel = viewModel()
                    var isLoggedIn by remember { mutableStateOf(loginViewModel.isLoginSuccess) }

                    if (!isLoggedIn) {
                        LoginScreen(
                            viewModel = loginViewModel,
                            onLoginSuccess = { isLoggedIn = true }
                        )
                    } else {
                        MainScreen(
                            hasCameraPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
                            onRequestPermissions = { checkAndRequestPermissions() },
                            onLogout = {
                                loginViewModel.logout()
                                isLoggedIn = false
                            }
                        )
                    }
                }
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.CAMERA)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }

        if (permissionsToRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(permissionsToRequest.toTypedArray())
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun MainScreen(
    hasCameraPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onLogout: () -> Unit
) {
    val viewModel: ScannerViewModel = viewModel()
    var isScanning by remember { mutableStateOf(false) }
    var showEmailSettings by remember { mutableStateOf(false) }

    // Si SAT.DATA rechaza el token (vencido), regresa al login.
    LaunchedEffect(viewModel.sessionExpired) {
        if (viewModel.sessionExpired) onLogout()
    }

    if (showEmailSettings) {
        EmailSettingsDialog(
            initial = viewModel.loadEmailSettings(),
            environmentLabel = viewModel.environment.label,
            onSave = {
                viewModel.saveEmailSettings(it)
                showEmailSettings = false
            },
            onDismiss = { showEmailSettings = false }
        )
    }
    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Cabecera fija
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Escáner Fiscal QR",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Ambiente: ${viewModel.environment.label} · v${BuildConfig.VERSION_NAME}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showEmailSettings = true }) {
                    Text(text = "Correo")
                }
                TextButton(onClick = onLogout) {
                    Text(text = "Salir", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Centro dinámico (Cámara o Botón de Escaneo)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    text = viewModel.statusMessage,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            if (viewModel.isLoading) {
                CircularProgressIndicator(modifier = Modifier.padding(12.dp))
            } else if (isScanning) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .padding(bottom = 8.dp)
                ) {
                    FastZXingCameraView(
                        onQrScanned = { qrValue ->
                            isScanning = false

                            // Obtener ubicación en tiempo real al escanear
                            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                                .addOnSuccessListener { location ->
                                    val lat = location?.latitude ?: 0.0
                                    val lng = location?.longitude ?: 0.0

                                    if (lat != 0.0 && lng != 0.0) {
                                        viewModel.processScannedQr(qrValue, lat, lng)
                                    } else {
                                        // Intento de respaldo con lastLocation si getCurrentLocation retorna null
                                        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                            viewModel.processScannedQr(
                                                qrValue,
                                                lastLoc?.latitude ?: 0.0,
                                                lastLoc?.longitude ?: 0.0
                                            )
                                        }
                                    }
                                }
                                .addOnFailureListener {
                                    // Respaldo en caso de fallo en el proveedor GPS
                                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                        viewModel.processScannedQr(
                                            qrValue,
                                            lastLoc?.latitude ?: 0.0,
                                            lastLoc?.longitude ?: 0.0
                                        )
                                    }
                                }
                        }
                    )
                }
                Button(
                    onClick = { isScanning = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(text = "Cancelar", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        val hasLocationPermission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED

                        if (hasCameraPermission && hasLocationPermission) {
                            viewModel.resetScanner()
                            isScanning = true
                        } else {
                            onRequestPermissions()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = "ESCANEAR QR",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // VISOR DE LOGS INTERNOS GIGANTE
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp, bottom = 4.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Consola de Procesos:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = viewModel.detailedLogs,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
fun FastZXingCameraView(onQrScanned: (String) -> Unit) {
    var scannedAlready by remember { mutableStateOf(false) }

    AndroidView(
        factory = { ctx ->
            BarcodeView(ctx).apply {
                val formats = listOf(BarcodeFormat.QR_CODE)
                val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to formats)
                decoderFactory = DefaultDecoderFactory(formats, hints, null, 0)

                resume()
                decodeSingle { result ->
                    if (!scannedAlready && result.text != null) {
                        scannedAlready = true
                        onQrScanned(result.text)
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
        update = { barcodeView ->
            if (!barcodeView.isPreviewActive) {
                barcodeView.resume()
            }
        }
    )
}

/** Cuenta de EasyEmailTemplate (opcional) para mandar el correo de prueba; se guarda cifrada y por ambiente. */
@Composable
fun EmailSettingsDialog(
    initial: com.fdxsoft.cfdidata_scanner.util.EmailSettings,
    environmentLabel: String,
    onSave: (com.fdxsoft.cfdidata_scanner.util.EmailSettings) -> Unit,
    onDismiss: () -> Unit
) {
    var user by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var template by remember { mutableStateOf(initial.templateId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correo de prueba ($environmentLabel)") },
        text = {
            Column {
                Text(
                    text = "Opcional. Si lo dejas vacío, el escáner solo descifra y muestra los datos.",
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = user, onValueChange = { user = it },
                    label = { Text("Usuario de EasyEmailTemplate") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Contraseña") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                OutlinedTextField(
                    value = template, onValueChange = { template = it },
                    label = { Text("ID de plantilla") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(com.fdxsoft.cfdidata_scanner.util.EmailSettings(user, password, template))
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
