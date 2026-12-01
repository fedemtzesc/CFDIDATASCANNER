plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.fdxsoft.cfdidata_scanner"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.fdxsoft.cfdidata_scanner"
        minSdk = 24
        targetSdk = 37
        versionCode = 4
        versionName = "1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URLs por ambiente (el usuario elige el ambiente en el login; Producción por defecto)
        buildConfigField("String", "SATDATA_URL_DEMO", "\"https://satdata.fdxsoft.com/\"")
        buildConfigField("String", "SATDATA_URL_PRD", "\"https://satdata.easyemailtemplate.com/\"")
        buildConfigField("String", "EET_URL_DEMO", "\"https://easyemailtemplate-demo.fdxsoft.com/\"")
        buildConfigField("String", "EET_URL_PRD", "\"https://easyemailtemplate.com/\"")
        // Plantilla de EasyEmailTemplate por defecto para el correo de prueba (se puede cambiar en la app)
        buildConfigField("String", "EET_TEMPLATE_DEFAULT", "\"4A83\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Retrofit y Gson para consumir las APIs
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")

    // ViewModel Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // ZXing Embedded (Se puede conservar por compatibilidad o eliminar si ya usas 100% ML Kit)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Google ML Kit Barcode Scanning (Lectura ultrarrápida nativa)
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // CameraX para el visor de alta velocidad
    implementation("androidx.camera:camera-camera2:1.3.1")
    implementation("androidx.camera:camera-lifecycle:1.3.1")
    implementation("androidx.camera:camera-view:1.3.1")

    // Iconos extendidos de Material Design (para el login)
    implementation("androidx.compose.material:material-icons-extended:1.6.0")

    // Cifrado seguro para el TokenManager (EncryptedSharedPreferences)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")

    // Dependencia para Google Play Services Location:
    implementation("com.google.android.gms:play-services-location:21.3.0")
}