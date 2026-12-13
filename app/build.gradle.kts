plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// versionName comes from the top CHANGELOG.md heading in CI (## v1.2.3 -> 1.2.3), else this default.
val appVersionName: String = (findProperty("versionName") as String?) ?: "3.0.0"
val appVersionCode: Int = appVersionName.split(".").map { it.toIntOrNull() ?: 0 }
    .let { (it.getOrElse(0) { 0 } * 10000) + (it.getOrElse(1) { 0 } * 100) + it.getOrElse(2) { 0 } }

android {
    // lumenkeys (a tiny root helper) is shipped as a "library" so Android unpacks it as a runnable file.
    packaging { jniLibs { useLegacyPackaging = true } }
    namespace = "io.github.emotionalleaves.lumen"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.emotionalleaves.lumen"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testProguardFiles("test-proguard-rules.pro")
        buildConfigField("String", "UPDATE_REPO", "\"EmotionalLeaves/Splitziner\"")
        // The emulator test builds with -PnoUpdates so Lumen doesn't offer an update in the middle of it.
        buildConfigField("boolean", "AUTO_UPDATE", if (findProperty("noUpdates") != null) "false" else "true")
    }

    signingConfigs {
        // A deliberately PUBLIC key, committed to the repo, so every build installs over the last one
        // without uninstalling. Fine for a sideloaded hobby app; never reuse it for a store release.
        create("public") {
            storeFile = rootProject.file("keystore/splitziner-public.jks")
            storePassword = "splitziner-public"
            keyAlias = "splitziner"
            keyPassword = "splitziner-public"
        }
    }

    buildTypes {
        release {
            // Optimized code makes Compose noticeably smoother. Lumen's own classes are kept as they are.
            isMinifyEnabled = !project.hasProperty("deviceTest")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("public")
        }
        debug {
            signingConfig = signingConfigs.getByName("public")
        }
    }

    // The emulator test runs against the optimized release build, the one people actually install.
    testBuildType = "release"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions { unitTests.isReturnDefaultValues = true }

    packaging {
        resources { excludes += setOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/AL2.0", "META-INF/LGPL2.1") }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20240303") // the real parser; Android's is a stub in JVM tests
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.runtime)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
