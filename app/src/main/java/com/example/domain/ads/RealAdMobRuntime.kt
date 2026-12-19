package com.example.domain.ads

import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.BuildConfig
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentDebugSettings
import android.util.Log
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** SDK integration for the two MVP placements. No account IDs, fiscal data or balances are sent. */
class RealAdMobRuntime(context: Context) {
  private val appContext = context.applicationContext
  private val consent by lazy { UserMessagingPlatform.getConsentInformation(appContext) }
  private val consentMutex = Mutex()
  private var initialization: CompletableDeferred<Boolean>? = null
  private var consentChecked = false
  private var consentAllowed = false
  private var debugResetApplied = false

  enum class PrivacyReview { COMPLETED, NOT_REQUIRED, FAILED }
  data class Status(
    val ready: Boolean,
    val privacyOptionsRequired: Boolean,
    val privacyReview: PrivacyReview? = null,
  )

  // Official UMP debug mechanism. Never activated by a release build.
  private fun consentParameters(): ConsentRequestParameters {
    val params = ConsentRequestParameters.Builder()
    if (BuildConfig.DEBUG && BuildConfig.UMP_TEST_EEA) {
      val debug = ConsentDebugSettings.Builder(appContext)
        .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
      if (BuildConfig.UMP_TEST_DEVICE_HASH.isNotBlank()) {
        debug.addTestDeviceHashedId(BuildConfig.UMP_TEST_DEVICE_HASH)
      }
      params.setConsentDebugSettings(debug.build())
      if (BuildConfig.UMP_TEST_RESET && !debugResetApplied) {
        consent.reset()
        debugResetApplied = true
      }
    }
    return params.build()
  }
  private fun privacyRequired() =
    consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

  suspend fun refreshConsent(activity: Activity, force: Boolean = false): Status =
    withContext(Dispatchers.Main.immediate) {
      consentMutex.withLock {
        if (!BuildConfig.ADMOB_ENABLED || !activity.isUsableForAds()) return@withLock Status(false, false)
        if (!consentChecked || force) {
          consentAllowed = false
          val updated = withTimeoutOrNull(30_000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
              consent.requestConsentInfoUpdate(
                activity, consentParameters(),
                { if (cont.isActive) cont.resume(true) },
                { error ->
                  if (BuildConfig.DEBUG) Log.w("QrUmp", "Consent update error code=${error.errorCode}")
                  if (cont.isActive) cont.resume(false)
                },
              )
            }
          } == true
          if (!updated || !activity.isUsableForAds()) return@withLock Status(false, privacyRequired())
          val completed = suspendCancellableCoroutine<Boolean> { cont ->
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
              if (BuildConfig.DEBUG && error != null) Log.w("QrUmp", "Consent form error code=${error.errorCode}")
              if (cont.isActive) cont.resume(error == null)
            }
          }
          consentChecked = completed
          consentAllowed = completed && consent.canRequestAds()
        }
        val status = Status(consentAllowed && consent.canRequestAds() && initializeIfAllowed(), privacyRequired())
        if (BuildConfig.DEBUG) Log.i("QrUmp", "Consent status=${consent.consentStatus}; privacy requirement=${consent.privacyOptionsRequirementStatus}; canRequestAds=${consent.canRequestAds()}; ready=${status.ready}")
        status
      }
    }

  suspend fun showPrivacyOptions(activity: Activity): Status =
    withContext(Dispatchers.Main.immediate) {
      consentMutex.withLock {
        if (!BuildConfig.ADMOB_ENABLED || !privacyRequired()) {
          // A stale click is not a reason to collect consent again.
          return@withLock Status(
            BuildConfig.ADMOB_ENABLED && consentAllowed && consent.canRequestAds() && initializeIfAllowed(),
            false, PrivacyReview.NOT_REQUIRED,
          )
        }
        consentAllowed = false
        if (!activity.isUsableForAds()) return@withLock Status(false, true, PrivacyReview.FAILED)
        val completed = suspendCancellableCoroutine<Boolean> { cont ->
          UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (BuildConfig.DEBUG && error != null) Log.w("QrUmp", "Privacy options error code=${error.errorCode}")
            if (cont.isActive) cont.resume(error == null)
          }
        }
        consentChecked = completed
        consentAllowed = completed && consent.canRequestAds()
        Status(
          consentAllowed && initializeIfAllowed(),
          privacyRequired(),
          if (completed) PrivacyReview.COMPLETED else PrivacyReview.FAILED,
        )
      }
    }

  private suspend fun initializeIfAllowed(): Boolean {
    if (!consentAllowed || !consent.canRequestAds()) return false
    val pending = initialization ?: CompletableDeferred<Boolean>().also { result ->
      initialization = result
      withContext(Dispatchers.IO) {
        try {
          MobileAds.initialize(appContext, InitializationConfig.Builder(BuildConfig.ADMOB_APP_ID).build()) {
            result.complete(true)
          }
        } catch (e: Exception) {
          result.complete(false)
        }
      }
    }
    val ready = withTimeoutOrNull(40_000L) { pending.await() } == true
    if (!ready && pending.isCompleted) initialization = null
    return ready
  }

  private var interstitial: InterstitialAd? = null
  private var loadedAt = 0L
  private var loading = false
  private val limits = appContext.getSharedPreferences("interstitial_frequency", Context.MODE_PRIVATE)
  private val main = android.os.Handler(android.os.Looper.getMainLooper())

  fun preloadInterstitial() {
    val unit = BuildConfig.ADMOB_INTERSTITIAL_ID
    if (interstitial != null || loading || unit.isBlank() || !consentAllowed || !consent.canRequestAds()) return
    loading = true
    InterstitialAd.load(AdRequest.Builder(unit).build(), object : AdLoadCallback<InterstitialAd> {
      override fun onAdLoaded(ad: InterstitialAd) {
        main.post { loading = false; interstitial = ad; loadedAt = android.os.SystemClock.elapsedRealtime() }
      }
      override fun onAdFailedToLoad(adError: LoadAdError) { main.post { loading = false } }
    })
  }

  private var actionsSinceAd = 0
  fun recordUserAction() { actionsSinceAd = (actionsSinceAd + 1).coerceAtMost(2) }

  fun showAtBreak(activity: Activity) {
    if (!activity.isUsableForAds() || !consentAllowed || !consent.canRequestAds()) return
    val now = System.currentTimeMillis()
    if (actionsSinceAd < 2 || now - limits.getLong("last", 0L) < 300_000L) return
    val ad = interstitial ?: run { preloadInterstitial(); return }
    interstitial = null
    if (android.os.SystemClock.elapsedRealtime() - loadedAt >= 3_600_000L) {
      ad.destroy()
      preloadInterstitial()
      return
    }
    ad.adEventCallback = object : InterstitialAdEventCallback {
      override fun onAdDismissedFullScreenContent() { main.post { ad.destroy(); preloadInterstitial() } }
      override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
        main.post { ad.destroy(); preloadInterstitial() }
      }
    }
    actionsSinceAd = 0
    limits.edit().putLong("last", now).apply()
    runCatching { ad.show(activity) }.onFailure { ad.destroy() }
  }

  /** The only success path is the SDK's earned-reward callback, followed by dismissal. */
  suspend fun presentRewarded(
    activity: Activity,
    unitId: String,
    placementIsCurrent: () -> Boolean,
  ): Boolean = withContext(Dispatchers.Main.immediate) {
    if (!BuildConfig.ADMOB_ENABLED || !consentAllowed || !consent.canRequestAds() ||
      unitId != BuildConfig.ADMOB_REWARDED_ID || unitId.isBlank() ||
      !activity.isUsableForAds() || !placementIsCurrent()) return@withContext false

    val ad = try {
      withTimeoutOrNull(20_000L) {
        suspendCancellableCoroutine<RewardedAd?> { cont ->
          RewardedAd.load(AdRequest.Builder(unitId).build(), object : AdLoadCallback<RewardedAd> {
            override fun onAdLoaded(ad: RewardedAd) {
              activity.runOnUiThread {
                if (cont.isActive) cont.resume(ad) else ad.destroy()
              }
            }
            override fun onAdFailedToLoad(adError: LoadAdError) {
              activity.runOnUiThread { if (cont.isActive) cont.resume(null) }
            }
          })
        }
      }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
      ?: return@withContext false

    if (!activity.isUsableForAds() || !placementIsCurrent() || !consentAllowed || !consent.canRequestAds()) {
      ad.destroy()
      return@withContext false
    }
    withTimeoutOrNull(600_000L) {
      suspendCancellableCoroutine<Boolean> { cont ->
        var earned = false
        var finished = false
        fun finish(success: Boolean) {
          if (finished) return
          finished = true
          ad.destroy()
          if (cont.isActive) cont.resume(success)
        }
        ad.adEventCallback = object : RewardedAdEventCallback {
          override fun onAdDismissedFullScreenContent() {
            activity.runOnUiThread { finish(earned) }
          }
          override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
            activity.runOnUiThread { finish(false) }
          }
        }
        cont.invokeOnCancellation { activity.runOnUiThread { finish(false) } }
        try {
          ad.show(activity) { activity.runOnUiThread { if (!finished) earned = true } }
        } catch (e: Exception) { finish(false) }
      }
    } == true
  }
}

fun Context.findAdActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findAdActivity()
  else -> null
}

private fun Activity.isUsableForAds(): Boolean =
  !isFinishing && !isDestroyed &&
    ((this as? LifecycleOwner)?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) == true)
