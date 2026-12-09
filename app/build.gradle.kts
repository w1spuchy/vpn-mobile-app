import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val vpnConfigProps = Properties()
val vpnConfigFile = rootProject.file("vpn-config.properties")
if (vpnConfigFile.exists()) {
    FileInputStream(vpnConfigFile).use { vpnConfigProps.load(it) }
}

fun buildConfigQuote(value: String?): String {
    val sanitized = (value ?: "").replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$sanitized\""
}

android {
    namespace = "com.example.vpnmobileservice"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.vpnmobileservice"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "DEFAULT_WG_ENDPOINT", buildConfigQuote(vpnConfigProps.getProperty("WG_ENDPOINT")))
        buildConfigField("String", "DEFAULT_WG_SERVER_PUBLIC_KEY", buildConfigQuote(vpnConfigProps.getProperty("WG_SERVER_PUBLIC_KEY")))
        buildConfigField("String", "DEFAULT_WG_CLIENT_PRIVATE_KEY", buildConfigQuote(vpnConfigProps.getProperty("WG_CLIENT_PRIVATE_KEY")))
        buildConfigField("String", "DEFAULT_WG_CLIENT_ADDRESS", buildConfigQuote(vpnConfigProps.getProperty("WG_CLIENT_ADDRESS")))
        buildConfigField("String", "DEFAULT_WG_DNS", buildConfigQuote(vpnConfigProps.getProperty("WG_DNS", "1.1.1.1")))
        buildConfigField("String", "DEFAULT_WG_ALLOWED_IPS", buildConfigQuote(vpnConfigProps.getProperty("WG_ALLOWED_IPS", "0.0.0.0/0")))
        buildConfigField("String", "DEFAULT_WG_PRESHARED_KEY", buildConfigQuote(vpnConfigProps.getProperty("WG_PRESHARED_KEY", "")))
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.wireguard.tunnel)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
