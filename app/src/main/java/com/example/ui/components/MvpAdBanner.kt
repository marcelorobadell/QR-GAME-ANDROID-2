package com.example.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback

/** A single SDK banner, sized to the actual available width and destroyed when it leaves composition. */
@Composable
fun MvpAdBanner(unitId: String) {
  if (!BuildConfig.ADMOB_ENABLED || unitId != BuildConfig.ADMOB_BANNER_ID ||
    unitId.isBlank() || LocalInspectionMode.current) return
  val context = LocalContext.current
  BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val widthDp = maxWidth.value.toInt()
    if (widthDp >= 200) {
      val adView = remember(context, widthDp, unitId) { AdView(context) }
      DisposableEffect(adView) { onDispose { adView.destroy() } }
      AndroidView(factory = { adView }, modifier = Modifier.wrapContentSize())
      LaunchedEffect(adView) {
        val size = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, widthDp)
        // No retry loop; AdMob controls the refresh frequency when the view is visible.
        runCatching {
          adView.loadAd(BannerAdRequest.Builder(unitId, size).build(), object : AdLoadCallback<BannerAd> {})
        }
      }
    }
  }
}
