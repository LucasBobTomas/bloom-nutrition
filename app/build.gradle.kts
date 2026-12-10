import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.bloom"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "app.bloom.nutrition"
        minSdk = 30
        targetSdk = 37
        versionCode = 3
        versionName = "1.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // La clé de signature reste hors du dépôt, dans ../bloom-nutrition-signature.
    // Toujours signer les versions avec la même clé, sinon la mise à jour oblige à désinstaller.
    val keystoreFile = rootProject.file("../bloom-nutrition-signature/keystore.properties")
    signingConfigs {
        if (keystoreFile.exists()) {
            val props = Properties().apply { keystoreFile.inputStream().use { load(it) } }
            create("release") {
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = if (keystoreFile.exists()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")
            // Optimisation R8 coupée : limitée aux bibliothèques, elle faisait planter l'appli au démarrage
            // (IllegalAccessError dans kotlin.collections). Le gain de fluidité vient surtout du mode non-debug.
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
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
    testImplementation("org.json:json:20240303") // vrai org.json pour les tests JVM
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("androidx.compose.material:material-icons-extended")
    // Scanner de code-barres fourni par Google Play services (pas de permission caméra)
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Téléchargement à la demande du module scanner (appli installée hors du Play Store)
    implementation("com.google.android.gms:play-services-base:18.5.0")
    // Play services tire une très vieille version de fragment (1.0.0) : on impose une version récente
    implementation("androidx.fragment:fragment-ktx:1.8.9")
}