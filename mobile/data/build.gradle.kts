import java.util.Properties

// :data — Retrofit, DTO, mapper, DataStore, *RepositoryImpl (tech.md §4.2).
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// Debug: emulator memakai 10.5.58.28; HP fisik diisi lewat api.baseUrl di local.properties (tech.md §4.7).
val debugBaseUrl: String = localProps.getProperty("api.baseUrl") ?: "http://10.5.58.28:3000/api/v1/"
val releaseBaseUrl: String = localProps.getProperty("api.releaseBaseUrl") ?: "https://bin-locator.example.com/api/v1/"

android {
    namespace = "id.binlocator.data"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseBaseUrl\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":domain"))

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.javax.inject)
    api(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    api(libs.okhttp)
    api(libs.androidx.datastore.preferences)

    testImplementation(testFixtures(project(":domain")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.androidx.datastore.preferences.core)
}
