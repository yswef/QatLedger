import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// ── إصدار التطبيق ────────────────────────────────────────────────
// CI يمرر رقم التشغيل: -PversionCode=42 -PversionName=1.1.0
val ciVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
// رقم الإصدار الظاهر = محتوى version.txt (نفسه المستخدم في وسم الإصدار واسم الـ APK).
// versionCode يبقى رقم تشغيل CI حتى يزيد دائماً ويمكن التحديث فوق النسخة المثبتة.
val appVersionName: String = rootProject.file("version.txt")
    .takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotBlank() } ?: "1.1.0"
val ciVersionName = (project.findProperty("versionName") as String?) ?: appVersionName

// ── توقيع الإصدار (مفتاح شخصي ثابت لضمان التحديث السلس) ─────────
// على CI: keystore.properties يُكتب من الأسرار. محلياً: ضعه بجانب settings.gradle.kts
// أو مرّر -PkeystoreFile=release.jks مباشرة (يُستخدم في CI عندما يولّد الـ workflow مفتاحاً بنفسه).
val keystorePropsFile = rootProject.file("keystore.properties").takeIf { it.exists() }
    ?: rootProject.file("signing/keystore.properties.ci")
val cliKeystorePath = (project.findProperty("keystoreFile") as String?)
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) FileInputStream(keystorePropsFile).use { load(it) }
    // قيم الاعتماد الافتراضية لمفتاح يُدار عبر الـ workflow نفسه
    if (getProperty("storeFile") == null && cliKeystorePath != null) {
        setProperty("storeFile", cliKeystorePath)
        setProperty("storePassword", (project.findProperty("keystorePassword") as String?) ?: "qatledger-ci")
        setProperty("keyAlias", (project.findProperty("keyAlias") as String?) ?: "qatledger")
        setProperty("keyPassword", (project.findProperty("keyPassword") as String?) ?: "qatledger-ci")
    }
}
val hasSigning = keystoreProps.getProperty("storeFile")?.let { rootProject.file(it).exists() } == true

android {
    namespace = "ye.qatledger"
    compileSdk = 34

    defaultConfig {
        applicationId = "ye.qatledger"
        minSdk = 26            // Android 8.0 — يغطي كل الأجهزة المستهدفة
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = ciVersionName
        resourceConfigurations += listOf("ar", "en")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (hasSigning) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false        // حسابي: لا نخاطر بإزالة كلاسات Room
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasSigning) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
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
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}")
    }
}

ksp {
    // مخرجات Room في مسار واضح
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.documentfile)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
