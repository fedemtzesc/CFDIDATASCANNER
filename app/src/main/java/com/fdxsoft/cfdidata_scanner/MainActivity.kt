package com.fdxsoft.cfdidata_scanner

import android.Manifest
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
import com.fdxsoft.cfdidata_scanner.ui.viewmodel.ScannerViewModel
import com.fdxsoft.cfdidata_scanner.ui.login.LoginScreen
import com.fdxsoft.cfdidata_scanner.ui.login.LoginViewModel

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }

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
                            onRequestPermission = { requestPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            onLogout = { isLoggedIn = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MainScreen(
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onLogout: () -> Unit
) {
    val viewModel: ScannerViewModel = viewModel()
    var isScanning by remember { mutableStateOf(false) }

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
            Text(
                text = "Escáner Fiscal QR",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onLogout) {
                Text(text = "Salir", color = MaterialTheme.colorScheme.error)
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
                            viewModel.processScannedQr(qrValue)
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
                        if (hasCameraPermission) {
                            viewModel.resetScanner()
                            isScanning = true
                        } else {
                            onRequestPermission()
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