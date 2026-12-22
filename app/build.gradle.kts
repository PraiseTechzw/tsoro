import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
  alias(libs.plugins.detekt)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.tsorogame.zqmkvr"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // Optional production AdMob overrides via AI Studio Secrets (.env / env vars).
    // Falls back to Google's official sample IDs so dev/debug builds stay safe from invalid traffic.
    val admobAppId = System.getenv("ADMOB_APP_ID")?.takeIf { it.isNotBlank() }
      ?: "ca-app-pub-3940256099942544~3347511713"
    val admobBannerId = System.getenv("ADMOB_BANNER_ID")?.takeIf { it.isNotBlank() }
      ?: "ca-app-pub-3940256099942544/6300978111"
    val admobRewardedId = System.getenv("ADMOB_REWARDED_ID")?.takeIf { it.isNotBlank() }
      ?: "ca-app-pub-3940256099942544/5224354917"
    val admobInterstitialId = System.getenv("ADMOB_INTERSTITIAL_ID")?.takeIf { it.isNotBlank() }
      ?: "ca-app-pub-3940256099942544/1033173712"

    manifestPlaceholders["ADMOB_APP_ID"] = admobAppId
    buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobBannerId\"")
    buildConfigField("String", "ADMOB_REWARDED_ID", "\"$admobRewardedId\"")
    buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$admobInterstitialId\"")
    buildConfigField("String", "PREMIUM_SUB_PRODUCT_ID", "\"tsoro_premium_monthly\"")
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
      isMinifyEnabled = false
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

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

composeCompiler {
  reportsDestination.set(layout.buildDirectory.dir("compose_compiler/reports"))
  metricsDestination.set(layout.buildDirectory.dir("compose_compiler/metrics"))
}

tasks.register("composeMetrics") {
  group = "verification"
  description = "Generates Jetpack Compose compiler metrics and stability reports for debug builds."
  dependsOn("compileDebugKotlin")
  val metricsDirProvider = layout.buildDirectory.dir("compose_compiler/metrics")
  val reportsDirProvider = layout.buildDirectory.dir("compose_compiler/reports")
  doLast {
    val metricsDir = metricsDirProvider.get().asFile
    val reportsDir = reportsDirProvider.get().asFile
    val metricsFiles = metricsDir.listFiles().orEmpty()
    if (metricsFiles.isEmpty()) {
      throw GradleException("Compose compiler metrics were not generated in ${metricsDir.path}")
    }
    logger.lifecycle("Compose compiler metrics generated: ${metricsFiles.size} file(s) in ${metricsDir.path}")
    logger.lifecycle("Compose compiler reports directory: ${reportsDir.path}")
  }
}

detekt {
  buildUponDefaultConfig = false
  allRules = false
  config.setFrom(files("${project.rootDir}/detekt/detekt-config.yml"))
  baseline = file("${projectDir}/detekt-baseline.xml")
  source.setFrom("src/main/java", "src/test/java")
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
  reports {
    html.required.set(true)
    html.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.html"))
    xml.required.set(true)
    xml.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.xml"))
    txt.required.set(true)
    txt.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.txt"))
    sarif.required.set(true)
    sarif.outputLocation.set(layout.buildDirectory.file("reports/detekt/detekt.sarif"))
  }
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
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
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.play.services.ads)
  implementation(libs.user.messaging.platform)
  implementation(libs.billing.ktx)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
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
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
