import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.google.services)
}

// QA explicitly opts in; release and normal debug keep the official endpoint.
val qrFriendsStaging = providers.gradleProperty("qrFriendsStaging").orNull == "true"

// Public AdMob identifiers, not credentials. Debug always uses Google's test units.
// Release never requests test or live ads when production identifiers are absent/invalid.
val admobTestApp = "ca-app-pub-3940256099942544~3347511713"
val admobTestBanner = "ca-app-pub-3940256099942544/9214589741"
val admobTestRewarded = "ca-app-pub-3940256099942544/5224354917"

// Optional UMP QA only: emulator or SDK-registered physical test device.
// Test ad unit IDs stay fixed even if a publisher app ID is used for a configured privacy message.
val umpTestEea = providers.gradleProperty("umpTestEea").orNull == "true"
val umpTestReset = umpTestEea && providers.gradleProperty("umpTestReset").orNull == "true"
val umpTestDeviceHash = providers.gradleProperty("umpTestDeviceHash").orElse("").get().trim()
require(umpTestDeviceHash.isEmpty() || Regex("[A-Fa-f0-9]{32}").matches(umpTestDeviceHash)) { "Invalid UMP test device hash" }
val umpTestAppId = providers.gradleProperty("umpTestAppId").orElse("").get().trim()
require(umpTestAppId.isEmpty() || Regex("ca-app-pub-[0-9]{16}~[0-9]{10}").matches(umpTestAppId)) { "Invalid UMP test app ID" }
val debugAdmobApp = if (umpTestEea && umpTestAppId.isNotEmpty()) umpTestAppId else admobTestApp
val admobApp = providers.gradleProperty("admobAppId").orElse("").get().trim()
val admobBanner = providers.gradleProperty("admobBannerId").orElse("").get().trim()
val admobRewarded = providers.gradleProperty("admobRewardedId").orElse("").get().trim()
val interstitialId = providers.gradleProperty("admobInterstitialId").orElse("").get().trim()
val appIdValid = Regex("ca-app-pub-[0-9]{16}~[0-9]{10}").matches(admobApp)
val publisher = admobApp.substringBefore("~")
val liveAdsConfigured = appIdValid && publisher != "ca-app-pub-3940256099942544" &&
  listOf(admobBanner, admobRewarded).all { Regex("ca-app-pub-[0-9]{16}/[0-9]{10}").matches(it) && it.substringBefore("/") == publisher } &&
  admobBanner != admobRewarded

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.qrcashgame.xkqzpm"
    minSdk = 24
    targetSdk = 36
    versionCode = 2
    versionName = "1.0"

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
      buildConfigField("boolean", "QR_FRIENDS_STAGING", "false")
      buildConfigField("boolean", "ADMOB_ENABLED", liveAdsConfigured.toString())
      buildConfigField("boolean", "UMP_TEST_EEA", "false")
      buildConfigField("boolean", "UMP_TEST_RESET", "false")
      buildConfigField("String", "UMP_TEST_DEVICE_HASH", "\"\"")
      val safeAppId = if (liveAdsConfigured) admobApp else admobTestApp
      manifestPlaceholders["admobAppId"] = safeAppId
      buildConfigField("String", "ADMOB_APP_ID", "\"$safeAppId\"")
      buildConfigField("String", "ADMOB_BANNER_ID", if (liveAdsConfigured) "\"$admobBanner\"" else "\"\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", if (liveAdsConfigured) "\"$admobRewarded\"" else "\"\"")
      val interstitial = interstitialId.takeIf { liveAdsConfigured && it.startsWith("$publisher/") && Regex("ca-app-pub-[0-9]{16}/[0-9]{10}").matches(it) } ?: ""
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"$interstitial\"")
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      buildConfigField("boolean", "QR_FRIENDS_STAGING", qrFriendsStaging.toString())
      buildConfigField("boolean", "ADMOB_ENABLED", "true")
      buildConfigField("boolean", "UMP_TEST_EEA", umpTestEea.toString())
      buildConfigField("boolean", "UMP_TEST_RESET", umpTestReset.toString())
      buildConfigField("String", "UMP_TEST_DEVICE_HASH", "\"$umpTestDeviceHash\"")
      buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"ca-app-pub-3940256099942544/1033173712\"")
      manifestPlaceholders["admobAppId"] = debugAdmobApp
      buildConfigField("String", "ADMOB_APP_ID", "\"$debugAdmobApp\"")
      buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobTestBanner\"")
      buildConfigField("String", "ADMOB_REWARDED_ID", "\"$admobTestRewarded\"")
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
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.maxHeapSize = "2g"
        it.systemProperty("robolectric.dependency.repo.url", "https://repo1.maven.org/maven2")
        it.systemProperty("robolectric.dependency.repo.id", "mavenCentral")
        it.systemProperty("sun.net.client.defaultConnectTimeout", "30000")
        it.systemProperty("sun.net.client.defaultReadTimeout", "60000")
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}


googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation("com.google.android.libraries.ads.mobile.sdk:ads-mobile-sdk:1.7.0")
  implementation("com.google.android.ump:user-messaging-platform:4.0.0")
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation("com.google.mlkit:text-recognition:16.0.1")
  implementation("com.google.firebase:firebase-messaging:24.1.1")
  implementation("androidx.work:work-runtime-ktx:2.10.1")
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation("com.google.zxing:core:3.5.4")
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
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  implementation(libs.moshi.kotlin)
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
  "ksp"(libs.androidx.room.compiler)
  "ksp"(libs.moshi.kotlin.codegen)
}
