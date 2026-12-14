plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    // TV heartbeat polling works without Firebase configuration.
}
android {
    namespace = "pk.lockbizz.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "pk.lockbizz.tv"
        minSdk = 26; targetSdk = 34
        versionCode = 1; versionName = "1.0.0"
        buildConfigField("String", "API_BASE", "\"https://lockbizz.tayyabali796.workers.dev/api/public/\"")
        buildConfigField("String", "CERT_PIN", "\"sha256/REPLACE_WITH_YOUR_PIN=\"")
    }
    buildFeatures { buildConfig = true; viewBinding = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt")) } }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation(platform("com.google.firebase:firebase-bom:33.3.0"))
    implementation("com.google.firebase:firebase-messaging-ktx")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.google.zxing:core:3.5.3")
    testImplementation("junit:junit:4.13.2")
}
