plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "id.ragantara"
    compileSdk = 35
    defaultConfig { applicationId = "id.ragantara"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "0.1"
        for (k in listOf("SUPABASE_URL", "SUPABASE_KEY"))
            buildConfigField("String", k, "\"${providers.environmentVariable(k).getOrElse("")}\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
}
