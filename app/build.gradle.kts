plugins {
    id("com.android.application") version "8.7.3"
    kotlin("android") version "1.9.24"
}

android {
    namespace = "io.github.vishnubalakumar0.codexquota"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.vishnubalakumar0.codexquota"
        minSdk = 26
        targetSdk = 35
        versionName = "2.3.0"
        versionCode = 13
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions.jvmTarget = "17"
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    val work = "2.10.1"
    implementation("androidx.work:work-runtime-ktx:$work")
    testImplementation("androidx.work:work-testing:$work")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("org.json:json:20250517")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("junit:junit:4.13.2")
}
