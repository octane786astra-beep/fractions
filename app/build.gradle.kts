import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
  alias(libs.plugins.hilt)
}

// The release key stays outside the repository. Without this file a release build is left unsigned.
val signing = rootProject.file("keystore.properties").takeIf { it.exists() }
  ?.let { file -> Properties().apply { file.inputStream().use(::load) } }

android {
  namespace = "com.fractions.launcher"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.fractions.launcher"
    minSdk = 27
    targetSdk = 35
    versionCode = 7
    versionName = "0.7.0"
  }
  // The licence texts travel inside the app, as the licences ask.
  sourceSets { getByName("main") { assets.directories.add("$rootDir/licenses") } }
  signingConfigs {
    signing?.let { key ->
      create("release") {
        storeFile = file(key.getProperty("storeFile"))
        storePassword = key.getProperty("storePassword")
        keyAlias = key.getProperty("keyAlias")
        keyPassword = key.getProperty("keyPassword")
      }
    }
  }
  buildTypes {
    // TEST_BUILD: chats come only from the test app until the user allows real ones, and goals of one minute are offered.
    debug { buildConfigField("boolean", "TEST_BUILD", "true") }
    // The debug build at full speed. Android runs a debuggable app much slower, so smoothness can only be judged here.
    // It has the same key and name, so it installs over the debug build and keeps its data.
    create("smooth") {
      initWith(getByName("debug"))
      isDebuggable = false
      matchingFallbacks += "debug"
    }
    release {
      buildConfigField("boolean", "TEST_BUILD", "false")
      signingConfig = signingConfigs.findByName("release")
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  debugImplementation(libs.androidx.compose.ui.tooling)

  implementation(libs.hilt.android)
  ksp(libs.hilt.compiler)
  implementation(libs.hilt.navigation.compose)
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  ksp(libs.room.compiler)
  implementation(libs.datastore.preferences)
  implementation(libs.coil.compose)
  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.biometric)
  implementation(libs.profileinstaller)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
