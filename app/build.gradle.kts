import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    kotlin("plugin.serialization") version "2.0.21"
}
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

fun readSigningConfig(name: String, environmentName: String): String {
    return providers.environmentVariable(environmentName).orNull?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: error("Missing signing config: set $environmentName or `$name` in keystore.properties.")
}

val hasReleaseSigning = keystorePropertiesFile.exists() ||
    providers.environmentVariable("ANDROID_KEYSTORE_PATH").orNull?.isNotBlank() == true

if (providers.environmentVariable("REQUIRE_RELEASE_SIGNING").orNull == "true") {
    check(hasReleaseSigning) { "Release signing is required for CI distribution." }
}

val releaseVersion = providers.environmentVariable("RELEASE_VERSION").orNull
val releaseVersionParts = releaseVersion?.let { version ->
    require(Regex("""(0|[1-9]\d{0,3})\.(0|[1-9]\d{0,2})\.(0|[1-9]\d{0,2})""").matches(version)) {
        "RELEASE_VERSION must be MAJOR.MINOR.PATCH (minor and patch below 1000)."
    }
    version.split(".").map(String::toInt)
}
val releaseVersionCode = releaseVersionParts?.let { (major, minor, patch) ->
    val code = major.toLong() * 1_000_000 + minor * 1_000 + patch
    require(code in 1..2_100_000_000L) { "Release version exceeds Android versionCode limits." }
    code.toInt()
}
val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use(::load)
    }
}

fun readConfig(name: String): String {
    return providers.gradleProperty(name).orNull
        ?: System.getenv(name)
        ?: localProperties.getProperty(name)
        ?: error(
            "Missing required config `$name`. Set it in local.properties, ~/.gradle/gradle.properties, or environment variables."
        )
}

fun String.asBuildConfigString(): String {
    return "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""
}

android {
    namespace = "com.asfine.mythought"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(readSigningConfig("storeFile", "ANDROID_KEYSTORE_PATH"))
                storePassword = readSigningConfig("storePassword", "ANDROID_KEYSTORE_PASSWORD")
                keyAlias = readSigningConfig("keyAlias", "ANDROID_KEY_ALIAS")
                keyPassword = readSigningConfig("keyPassword", "ANDROID_KEY_PASSWORD")
            }
        }
    }

    defaultConfig {
        applicationId = "com.asfine.mythought"
        minSdk = 26
        targetSdk = 36
        versionCode = releaseVersionCode ?: 1
        versionName = releaseVersion ?: "1.0"

        buildConfigField(
            "String",
            "SUPABASE_URL",
            readConfig("SUPABASE_URL").asBuildConfigString()
        )

        buildConfigField(
            "String",
            "SUPABASE_ANON_KEY",
            readConfig("SUPABASE_ANON_KEY").asBuildConfigString()
        )

        buildConfigField(
            "String",
            "WEB_CLIENT_ID",
            readConfig("WEB_CLIENT_ID").asBuildConfigString()
        )

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")

            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.google.auth)
    implementation(libs.supabase.auth)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    implementation("io.github.jan-tennert.supabase:supabase-kt:3.6.0")
    implementation("io.github.jan-tennert.supabase:postgrest-kt:3.6.0")
    implementation("io.ktor:ktor-client-okhttp:3.5.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("com.patrykandpatrick.vico:compose:2.0.0-alpha.28")
    implementation("com.patrykandpatrick.vico:compose-m3:2.0.0-alpha.28")

    testImplementation(libs.junit)
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}