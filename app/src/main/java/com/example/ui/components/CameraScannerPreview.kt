package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

/**
 * Live rear camera preview backed by native Android Camera2 API.
 * Avoids uncached external CameraX artifacts while delivering real viewfinder streaming,
 * hardware torch control, and continuous autofocus when CAMERA permission is granted.
 */
@Composable
fun CameraScannerPreview(
  torchEnabled: Boolean,
  autoFocusEnabled: Boolean,
  onCameraAvailabilityChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var controller by remember { mutableStateOf<Camera2PreviewController?>(null) }

  DisposableEffect(context) {
    val camController = Camera2PreviewController(context, onCameraAvailabilityChanged)
    controller = camController
    onDispose {
      camController.release()
      controller = null
    }
  }

  LaunchedEffect(controller, torchEnabled, autoFocusEnabled) {
    controller?.updateCaptureControls(torchEnabled = torchEnabled, autoFocusEnabled = autoFocusEnabled)
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      TextureView(ctx).apply {
        surfaceTextureListener = object : TextureView.SurfaceTextureListener {
          override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            controller?.openCamera(surface)
          }

          override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) = Unit

          override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            controller?.closeCamera()
            return true
          }

          override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
      }
    },
    update = { view ->
      if (view.isAvailable) {
        view.surfaceTexture?.let { controller?.openCameraIfNeeded(it) }
      }
    },
  )
}

private class Camera2PreviewController(
  private val appContext: Context,
  private val onAvailabilityChanged: (Boolean) -> Unit,
) {
  private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
  private var backgroundThread: HandlerThread? = null
  private var backgroundHandler: Handler? = null
  private var cameraDevice: CameraDevice? = null
  private var captureSession: CameraCaptureSession? = null
  private var previewRequestBuilder: CaptureRequest.Builder? = null
  private var previewSurface: Surface? = null
  private var isOpening = false
  private var torchOn = false
  private var autoFocusOn = true

  fun openCameraIfNeeded(surfaceTexture: SurfaceTexture) {
    if (cameraDevice == null && !isOpening) {
      openCamera(surfaceTexture)
    }
  }

  fun openCamera(surfaceTexture: SurfaceTexture) {
    if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
      onAvailabilityChanged(false)
      return
    }
    val manager = cameraManager ?: run {
      onAvailabilityChanged(false)
      return
    }
    if (isOpening || cameraDevice != null) return

    val rearCameraId = runCatching {
      manager.cameraIdList.firstOrNull { id ->
        val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
        facing == CameraCharacteristics.LENS_FACING_BACK
      } ?: manager.cameraIdList.firstOrNull()
    }.getOrNull()

    if (rearCameraId == null) {
      onAvailabilityChanged(false)
      return
    }

    startBackgroundThread()
    isOpening = true

    runCatching {
      manager.openCamera(
        rearCameraId,
        object : CameraDevice.StateCallback() {
          override fun onOpened(camera: CameraDevice) {
            isOpening = false
            cameraDevice = camera
            onAvailabilityChanged(true)
            createPreviewSession(camera, surfaceTexture)
          }

          override fun onDisconnected(camera: CameraDevice) {
            isOpening = false
            camera.close()
            cameraDevice = null
            onAvailabilityChanged(false)
          }

          override fun onError(camera: CameraDevice, error: Int) {
            isOpening = false
            camera.close()
            cameraDevice = null
            onAvailabilityChanged(false)
          }
        },
        backgroundHandler,
      )
    }.onFailure {
      isOpening = false
      onAvailabilityChanged(false)
    }
  }

  private fun createPreviewSession(camera: CameraDevice, surfaceTexture: SurfaceTexture) {
    surfaceTexture.setDefaultBufferSize(1280, 720)
    val surface = Surface(surfaceTexture)
    previewSurface = surface

    runCatching {
      val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
        addTarget(surface)
      }
      previewRequestBuilder = builder
      @Suppress("DEPRECATION")
      camera.createCaptureSession(
        listOf(surface),
        object : CameraCaptureSession.StateCallback() {
          override fun onConfigured(session: CameraCaptureSession) {
            if (cameraDevice == null) return
            captureSession = session
            applyControlsAndRepeat()
          }

          override fun onConfigureFailed(session: CameraCaptureSession) {
            onAvailabilityChanged(false)
          }
        },
        backgroundHandler,
      )
    }.onFailure {
      onAvailabilityChanged(false)
    }
  }

  fun updateCaptureControls(torchEnabled: Boolean, autoFocusEnabled: Boolean) {
    torchOn = torchEnabled
    autoFocusOn = autoFocusEnabled
    applyControlsAndRepeat()
  }

  private fun applyControlsAndRepeat() {
    val session = captureSession ?: return
    val builder = previewRequestBuilder ?: return
    runCatching {
      builder.set(
        CaptureRequest.CONTROL_AF_MODE,
        if (autoFocusOn) {
          CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        } else {
          CameraMetadata.CONTROL_AF_MODE_OFF
        },
      )
      builder.set(
        CaptureRequest.FLASH_MODE,
        if (torchOn) CameraMetadata.FLASH_MODE_TORCH else CameraMetadata.FLASH_MODE_OFF,
      )
      session.setRepeatingRequest(builder.build(), null, backgroundHandler)
    }
  }

  fun closeCamera() {
    runCatching { captureSession?.close() }
    captureSession = null
    runCatching { cameraDevice?.close() }
    cameraDevice = null
    previewRequestBuilder = null
    previewSurface?.release()
    previewSurface = null
    isOpening = false
  }

  fun release() {
    closeCamera()
    backgroundThread?.quitSafely()
    backgroundThread = null
    backgroundHandler = null
  }

  private fun startBackgroundThread() {
    if (backgroundThread == null) {
      backgroundThread = HandlerThread("QrCashCameraThread").apply { start() }
      backgroundHandler = Handler(backgroundThread!!.looper)
    }
  }
}
