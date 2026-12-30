import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { alias(libs.plugins.android.application) }

android {
  namespace = "com.fractions.fakechat"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.fractions.fakechat"
    minSdk = 27
    targetSdk = 35
    versionCode = 1
    versionName = "1.0"
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
}

kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }

dependencies { implementation(libs.androidx.core.ktx) }
