plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.edgarguitarist.afinador"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.edgarguitarist.afinador"
        minSdk = 28
        targetSdk = 35
        versionCode = 28
        versionName = "0.6.0"
        // `-PidSufijo=.prueba` instala una copia aparte (para probar varias ramas en el mismo emulador).
        (project.findProperty("idSufijo") as String?)?.let { applicationIdSuffix = it }
    }

    // Misma llave de release que Lince si está configurada (AFINADOR_* o, si no, LINCE_*); si no, la debug.
    fun clave(nombre: String): String? =
        (project.findProperty("AFINADOR_$nombre") ?: project.findProperty("LINCE_$nombre")) as String?
            ?: System.getenv("AFINADOR_$nombre") ?: System.getenv("LINCE_$nombre")
    val almacen = clave("STORE_FILE")?.takeIf { file(it).exists() }
    signingConfigs {
        if (almacen != null) {
            create("release") {
                storeFile = file(almacen)
                storePassword = clave("STORE_PASSWORD")
                keyAlias = clave("KEY_ALIAS")
                keyPassword = clave("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    // Capturas de los temas en la PC, sin emulador (herramientas/captura-pc.sh): Robolectric dibuja la
    // pantalla de verdad y Roborazzi la guarda como PNG.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { prueba ->
                prueba.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                prueba.systemProperty("roborazzi.test.record", "true")
                for (clave in listOf("tema", "estados", "salida", "idioma")) {
                    (project.findProperty("captura.$clave") as String?)?.let { prueba.systemProperty("captura.$clave", it) }
                }
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.39.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
