import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Propiedades locales: Supabase, firma de release. Nunca se sube al repo.
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
// Alias corto para Supabase (mismo objeto)
val supabaseProps = localProps

android {
    namespace = "com.zyrovent.glauncher"
    compileSdk = 34
    ndkVersion = "27.1.12297006"

    // ── Firma de release ────────────────────────────────────────────────────
    // Las credenciales viven en local.properties (nunca en el repo).
    // PKCS12: store password y key password son el mismo valor.
    signingConfigs {
        create("release") {
            storeFile     = rootProject.file(localProps.getProperty("KEYSTORE_PATH", "app/glauncher-release.jks"))
            storePassword = localProps.getProperty("KEYSTORE_PASS", "")
            keyAlias      = localProps.getProperty("KEY_ALIAS", "glauncher")
            keyPassword   = localProps.getProperty("KEYSTORE_PASS", "") // PKCS12: igual al store
        }
    }

    defaultConfig {
        applicationId = "com.zyrovent.glauncher"
        minSdk = 24
        // Android 10 (API 29): W^X prohíbe ejecutar binarios del directorio de la
        // app, así que el JVM se lanza dentro del propio proceso (sin exec).
        targetSdk = 29
        versionCode = 3
        versionName = "1.2"

        // ABI filters: ARM64 (todos los flagship/mid-range modernos),
        // ARM32 (gama baja/media antigua), x86_64 (emuladores y Chromebooks).
        // Se excluye x86 puro: prácticamente inexistente en dispositivos reales.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        buildConfigField(
            "String",
            "SUPABASE_URL",
            "\"${supabaseProps.getProperty("SUPABASE_URL", "")}\""
        )
        buildConfigField(
            "String",
            "SUPABASE_ANON",
            "\"${supabaseProps.getProperty("SUPABASE_ANON", "")}\""
        )
        // Backend de música (server/). Vacío = resolver en el propio móvil.
        buildConfigField(
            "String",
            "MUSIC_API",
            "\"${supabaseProps.getProperty("MUSIC_API", "")}\""
        )
    }

    // APKs separados por ABI → cada usuario descarga solo el de su chip.
    // Un APK universal "fat" con 3 ABIs pesa ~3× más sin beneficio para el usuario.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            // También genera un APK universal (útil para distribución fuera de Play)
            isUniversalApk = true
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            // R8 (minificación + ofuscación + tree-shaking) en release.
            // Reduce el tamaño del APK y mejora el tiempo de arranque (menos dex).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Debug sin minificar para stacktraces legibles
            isMinifyEnabled = false
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}")
        jniLibs {
            // Extraer los .so: libtagoff.so debe existir como fichero en disco
            // para poder usarlo en LD_PRELOAD del proceso del juego.
            useLegacyPackaging = true
        }
    }

    // Nativas: glauncher + tagoff (tagging de punteros) y pojavexec
    // (puente EGL/entrada de Pojav para el cliente).
    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    val composeBom = platform("androidx.compose:compose-bom:2024.04.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // Descompresión XZ para los .tar.xz de los runtimes de OpenJDK para Android.
    implementation("org.tukaani:xz:1.9")

    // Coil para carga fluida de GIFs, avatares e imágenes en Compose
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("io.coil-kt:coil-gif:2.6.0")

    // Reproductor de audio nativo (ExoPlayer) del GMusic.
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.4.1")

    // Llamadas de voz P2P (WebRTC) del GChat.
    implementation("io.github.webrtc-sdk:android:125.6422.07")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
