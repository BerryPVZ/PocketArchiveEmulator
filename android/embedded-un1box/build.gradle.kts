
plugins { id("com.android.library"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
    namespace = "org.un1box.android"
    compileSdk = 35
    defaultConfig {
        minSdk = 29
        buildConfigField("long", "SHUTDOWN_GRACE_MS", "35000L")
        buildConfigField("boolean", "JAILBREAK", "false")
        buildConfigField("String", "GIT_COMMIT", "\"9cafab8\"")
        buildConfigField("int", "VERSION_CODE", "15")
        buildConfigField("String", "VERSION_NAME", "\"0.0.15\"")
    }
    buildFeatures { compose = true; aidl = true; buildConfig = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui:1.7.8")
    implementation("androidx.compose.foundation:foundation:1.7.8")
    implementation("androidx.compose.material3:material3:1.3.2")
    implementation("androidx.documentfile:documentfile:1.0.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("junit:junit:4.13.2")
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
