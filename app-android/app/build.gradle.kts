plugins {
    id("com.android.application")
}

android {
    namespace = "ao.isptec.geskitinfo"
    compileSdk = 37

    defaultConfig {
        applicationId = "ao.isptec.geskitinfo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
        buildConfigField("String", "SERVER_URL", "\"${property("servidorUrl")}\"")
        // Client ID "Aplicacao Web": identifica o nosso servidor perante a Google (nao e segredo)
        buildConfigField(
            "String", "GOOGLE_CLIENT_ID",
            "\"38114806645-voclq8vtgink581356mq4hcd5v9tfmj8.apps.googleusercontent.com\"",
        )
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    // Google Credential Manager, pedido no enunciado (F1)
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.2.1")
    // Leitor de QR da Google; a geracao dos codigos e nossa (loan/QrCode.kt)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
