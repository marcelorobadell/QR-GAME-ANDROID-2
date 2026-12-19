package com.example.ui.components

import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.fiscal.FiscalQrDecoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraScannerPreview(
  torchEnabled: Boolean,
  autoFocusEnabled: Boolean,
  analysisEnabled: Boolean,
  onDecoded: (String) -> Unit,
  onCameraAvailabilityChanged: (Boolean) -> Unit,
  onTorchAvailabilityChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val owner = LocalLifecycleOwner.current
  val view = remember(context) {
    PreviewView(context).apply {
      implementationMode = PreviewView.ImplementationMode.COMPATIBLE
      scaleType = PreviewView.ScaleType.FILL_CENTER
    }
  }
  val controller = remember(view) { LifecycleCameraController(context) }
  val enabled by rememberUpdatedState(analysisEnabled)
  val decoded by rememberUpdatedState(onDecoded)
  val availability by rememberUpdatedState(onCameraAvailabilityChanged)
  val torchAvailability by rememberUpdatedState(onTorchAvailabilityChanged)
  var streaming by remember { mutableStateOf(false) }

  AndroidView(factory = { view }, modifier = modifier)
  DisposableEffect(view, owner) {
    val main = ContextCompat.getMainExecutor(context)
    val worker = Executors.newSingleThreadExecutor()
    val active = AtomicBoolean(true)
    var previous: String? = null
    var lastSeen = 0L
    var lastAttempt = -1000L
    controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
    controller.setImageAnalysisBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
    controller.setImageAnalysisResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
      ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
    ).build())
    controller.setImageAnalysisAnalyzer(worker) { frame ->
      try {
        val now = SystemClock.elapsedRealtime()
        if (active.get() && enabled && now - lastAttempt >= 180L) {
          lastAttempt = now
          val plane = frame.planes[0]
          val value = FiscalQrDecoder.decodePlane(plane.buffer, plane.rowStride, plane.pixelStride, frame.cropRect)
          if (value != null) {
            lastSeen = now
            if (value != previous) {
              previous = value
              main.execute {
                if (active.get() && enabled && owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                  decoded(value)
                }
              }
            }
          } else if (now - lastSeen > 1200L) {
            previous = null
          }
        }
      } finally {
        frame.close()
      }
    }
    val observer = Observer<PreviewView.StreamState> { state ->
      streaming = state == PreviewView.StreamState.STREAMING
      availability(streaming)
      torchAvailability(streaming && controller.cameraInfo?.hasFlashUnit() == true)
    }
    view.previewStreamState.observe(owner, observer)
    val initialized = controller.initializationFuture
    initialized.addListener({
      if (active.get()) {
        try {
          initialized.get()
          controller.cameraSelector = if (controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
            CameraSelector.DEFAULT_BACK_CAMERA
          } else CameraSelector.DEFAULT_FRONT_CAMERA
          controller.bindToLifecycle(owner)
          view.controller = controller
        } catch (_: Exception) {
          availability(false)
          torchAvailability(false)
        }
      }
    }, main)
    onDispose {
      active.set(false)
      view.previewStreamState.removeObserver(observer)
      controller.clearImageAnalysisAnalyzer()
      view.controller = null
      controller.unbind()
      worker.shutdown()
      streaming = false
      availability(false)
      torchAvailability(false)
    }
  }
  LaunchedEffect(controller, streaming, torchEnabled) {
    if (streaming && controller.cameraInfo?.hasFlashUnit() == true) controller.enableTorch(torchEnabled)
  }
  LaunchedEffect(controller, streaming, autoFocusEnabled) {
    val control = controller.cameraControl
    if (streaming && control != null) {
      val interop = Camera2CameraControl.from(control)
      if (autoFocusEnabled) interop.clearCaptureRequestOptions()
      else interop.setCaptureRequestOptions(CaptureRequestOptions.Builder()
        .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF).build())
    }
  }
}
