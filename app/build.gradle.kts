plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

fun prop(name: String, default: String): String =
    providers.gradleProperty(name).getOrElse(default).trimEnd('/') + "/"

// Release versioning (see docs/VERSIONING.md): YYYY.MM.DD[.N], starting 2026.11.21.
// versionCode is derived from it (YYYYMMDD * 100 + N, N defaults to 1) so the two can never drift apart.
val appVersionName = "2026.11.21"
val appVersionCode: Int = appVersionName.split('.').let { p ->
    require(p.size in 3..4 && p.all { it.isNotEmpty() && it.all(Char::isDigit) }) { "Bad appVersionName: $appVersionName" }
    (p[0] + p[1] + p[2]).toInt() * 100 + (p.getOrNull(3)?.toInt() ?: 1)
}

android {
    namespace = "dev.patronhubdevs.weather"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.patronhubdevs.weather"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Product website assigned to this app (PatronHubDevs About standard §3). Blank = entry is omitted.
        buildConfigField("String", "PRODUCT_WEBSITE", "\"https://my-weather.patronhubdevs.com\"")

        // Endpoints only. No API keys are ever embedded (see docs/PROVIDERS.md).
        buildConfigField("String", "FORECAST_BASE_URL", "\"${prop("forecastBaseUrl", "https://api.open-meteo.com")}\"")
        buildConfigField("String", "AIR_QUALITY_BASE_URL", "\"${prop("airQualityBaseUrl", "https://air-quality-api.open-meteo.com")}\"")
        buildConfigField("String", "GEOCODING_BASE_URL", "\"${prop("geocodingBaseUrl", "https://geocoding-api.open-meteo.com")}\"")
        buildConfigField("String", "RADAR_API_BASE", "\"${prop("radarApiBase", "https://api.rainviewer.com").trimEnd('/')}\"")
    }

    signingConfigs {
        create("release") {
            val file = providers.gradleProperty("PHD_KEYSTORE_FILE").orNull
            if (file != null) {
                storeFile = file(file)
                storePassword = providers.gradleProperty("PHD_KEYSTORE_PASSWORD").orNull
                keyAlias = providers.gradleProperty("PHD_KEY_ALIAS").orNull
                keyPassword = providers.gradleProperty("PHD_KEY_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
    testOptions { unitTests.isReturnDefaultValues = true }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.play.services.location)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
