import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.baselineprofile")
    id("io.github.takahirom.roborazzi")
}
baselineProfile { saveInSrc = true }
val stakCloudUrl = providers.environmentVariable("STAK_CLOUD_URL").orElse("").get()
val stakCloudKey = providers.environmentVariable("STAK_CLOUD_PUBLIC_KEY").orElse("").get()
// MDBList key: env wins, otherwise local.properties (never committed, see AGENTS.md).
val localSecrets = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
val mdbListKey = providers.environmentVariable("MDBLIST_KEY").orElse(localSecrets.getProperty("MDBLIST_KEY") ?: "").get()
// Simkl public OAuth client id (not a secret): env wins, otherwise local.properties.
val simklClientId = providers.environmentVariable("SIMKL_CLIENT_ID").orElse(localSecrets.getProperty("SIMKL_CLIENT_ID") ?: "").get()
require(stakCloudKey.isEmpty() || stakCloudKey.startsWith("sb_publishable_")) { "Use a Supabase publishable key, never an admin/service key." }
fun configString(value:String)="\""+value.replace("\\","\\\\").replace("\"","\\\"").replace("\n","").replace("\r","")+"\""
android {
    namespace = "app.stak.nativeapp"
    compileSdk = 35
    // The official update key stays outside source control. Contributors can build
    // with Android's local debug key; only the private key can update official APKs.
    val privateSigningFile = file(providers.environmentVariable("STAK_KEYSTORE_PATH").orElse("../signing/stak-preview.keystore").get())
    signingConfigs {
        getByName("debug") {
            if (privateSigningFile.isFile) {
                storeFile = privateSigningFile
                storePassword = providers.environmentVariable("STAK_KEYSTORE_PASSWORD").orElse("android").get()
                keyAlias = providers.environmentVariable("STAK_KEY_ALIAS").orElse("androiddebugkey").get()
                keyPassword = providers.environmentVariable("STAK_KEY_PASSWORD").orElse("android").get()
            }
        }
        create("release") {
            if (privateSigningFile.isFile) {
                storeFile = privateSigningFile
                storePassword = providers.environmentVariable("STAK_KEYSTORE_PASSWORD").orElse("android").get()
                keyAlias = providers.environmentVariable("STAK_KEY_ALIAS").orElse("androiddebugkey").get()
                keyPassword = providers.environmentVariable("STAK_KEY_PASSWORD").orElse("android").get()
            } else {
                // Contributor builds without the private key use the local debug key.
                initWith(getByName("debug"))
            }
        }
    }
    defaultConfig {
        applicationId = "app.stak.nativeapp"
        minSdk = 26
        targetSdk = 35
        versionCode = 162
        versionName = "1.1.0"
        buildConfigField("String", "STAK_CLOUD_URL", configString(stakCloudUrl))
        buildConfigField("String", "STAK_CLOUD_PUBLIC_KEY", configString(stakCloudKey))
        buildConfigField("String", "MDBLIST_KEY", configString(mdbListKey))
        buildConfigField("String", "SIMKL_CLIENT_ID", configString(simklClientId))
        manifestPlaceholders["appLabel"] = "STAK"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug {
            // Install alongside the old port while comparing fresh-install states.
            applicationIdSuffix = ".parity"
            versionNameSuffix = "-preview"
            manifestPlaceholders["appLabel"] = "STAK"
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isProfileable = true
        }
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".parity"
            versionNameSuffix = ""
            manifestPlaceholders["appLabel"] = "STAK"
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            isShrinkResources = true
            matchingFallbacks += listOf("release")
        }

    }
    buildFeatures { compose = true; buildConfig = true }
    // Roborazzi renders the design gallery on the JVM; it needs the Android
    // resources and the Compose test manifest.
    testOptions { unitTests { isIncludeAndroidResources = true } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.09.01")
    implementation(composeBom)
    implementation("dev.chrisbanes.haze:haze:1.1.1")
    implementation("com.materialkolor:material-kolor:2.0.0")
    implementation("com.airbnb.android:lottie-compose:6.6.2")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.2")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.metrics:metrics-performance:1.0.0")
    baselineProfile(project(":baselineprofile"))
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.15.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation(platform("androidx.compose:compose-bom:2025.09.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.43.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-accessibility-check:1.43.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.09.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}


