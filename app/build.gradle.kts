import java.util.Base64

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
}

// The logo images are stored as base64 text (logo_header.webp.b64 and
// logo_splash.webp.b64 in this module dir) because the push route cannot
// store raw binary. Decode them into res/drawable at configuration time so
// the Android resource merger finds them as R.drawable.logo_header and
// R.drawable.logo_splash.
listOf("logo_header", "logo_splash").forEach { name ->
  val encoded = file("$name.webp.b64")
  val decoded = file("src/main/res/drawable/$name.webp")
  if (encoded.exists()) {
    decoded.parentFile.mkdirs()
    decoded.writeBytes(Base64.getDecoder().decode(encoded.readText().trim()))
  }
}

// Release: the launcher icon is the Robin portrait (ic_launcher_robin.webp.b64,
// 432px WebP) because the push route cannot store raw binary. Decode it into
// res/drawable at configuration time as ic_launcher_foreground.png and delete
// the old vector foreground (ic_launcher_foreground.xml) so the resource
// merger sees exactly one ic_launcher_foreground. The adaptive-icon
// background is the dark vector ic_launcher_background.xml (repo file).
val robinIconEncoded = file("ic_launcher_robin.webp.b64")
if (robinIconEncoded.exists()) {
  val oldForeground = file("src/main/res/drawable/ic_launcher_foreground.xml")
  if (oldForeground.exists()) oldForeground.delete()
  val decodedIcon = file("src/main/res/drawable/ic_launcher_foreground.png")
  decodedIcon.parentFile.mkdirs()
  decodedIcon.writeBytes(Base64.getDecoder().decode(robinIconEncoded.readText().trim()))
}

// 1.0.3: the two Persian font files are stored as base64 text in parts
// (vazirmatn.ttf.b64.part1/.part2, ibm_plex_sans_arabic.ttf.b64.part1/2/3
// in this module dir) because the push route cannot store raw binary and
// one CLI argument cannot carry more than 128 KB. The parts are split on
// 4-character boundaries, so joining them restores the exact base64 text.
// Decode them into res/font at configuration time so the resource merger
// finds them as R.font.vazirmatn and R.font.ibm_plex_sans_arabic. The old
// files were Latin-only subsets (no Persian glyphs), so picking another
// font changed nothing — these are the full Persian builds.
// 1.0.3 (Shabnam): the Yekan preset's font is the full Persian Shabnam
// build (shabnam.ttf.b64.part1/.part2); Readex Pro has no Persian-capable
// build, so R.font.shabnam replaces R.font.readex_pro.
mapOf("vazirmatn" to 2, "ibm_plex_sans_arabic" to 3, "shabnam" to 2).forEach { (name, parts) ->
  val partFiles = (1..parts).map { i -> file("$name.ttf.b64.part$i") }
  if (partFiles.all { it.exists() }) {
    val encodedText = partFiles.joinToString("") { it.readText().trim() }
    val decoded = file("src/main/res/font/$name.ttf")
    decoded.parentFile.mkdirs()
    decoded.writeBytes(Base64.getDecoder().decode(encodedText))
  }
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.mehranime.app"
    minSdk = 24
    targetSdk = 36
    versionCode = 13
    versionName = "1.0.12"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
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
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

ksp {
  arg("ksp.incremental", "false")
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.exoplayer.hls)
  implementation(libs.androidx.media3.datasource.okhttp)
  implementation(libs.androidx.media3.ui)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.androidx.palette.ktx)
  implementation(libs.coil.compose)
  implementation(libs.converter.moshi)
  implementation(libs.jsoup)
  implementation(libs.lottie.compose)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
