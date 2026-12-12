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
  private val lock = Any()
  private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
  private var backgroundThread: HandlerThread? = null
  private var backgroundHandler: Handler? = null
  private var cameraDevice: CameraDevice? = null
  private var captureSession: CameraCaptureSession? = null
  private var previewRequestBuilder: CaptureRequest.Builder? = null
  private var previewSurface: Surface? = null
  private var isOpening = false
  @Volatile
  private var isReleased = false
  private var torchOn = false
  private var autoFocusOn = true

  fun openCameraIfNeeded(surfaceTexture: SurfaceTexture) {
    synchronized(lock) {
      if (isReleased || cameraDevice != null || isOpening) return
    }
    openCamera(surfaceTexture)
  }

  fun openCamera(surfaceTexture: SurfaceTexture) {
    if (isReleased) return
    if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
      onAvailabilityChanged(false)
      return
    }
    val manager = cameraManager ?: run {
      onAvailabilityChanged(false)
      return
    }

    val handler: Handler
    synchronized(lock) {
      if (isReleased || isOpening || cameraDevice != null) return
      startBackgroundThread()
      handler = backgroundHandler ?: run {
        onAvailabilityChanged(false)
        return
      }
      isOpening = true
    }

    val rearCameraId = runCatching {
      manager.cameraIdList.firstOrNull { id ->
        val facing = manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
        facing == CameraCharacteristics.LENS_FACING_BACK
      } ?: manager.cameraIdList.firstOrNull()
    }.getOrNull()

    if (rearCameraId == null) {
      synchronized(lock) { isOpening = false }
      onAvailabilityChanged(false)
      return
    }

    runCatching {
      manager.openCamera(
        rearCameraId,
        object : CameraDevice.StateCallback() {
          override fun onOpened(camera: CameraDevice) {
            synchronized(lock) {
              isOpening = false
              if (isReleased) {
                runCatching { camera.close() }
                return
              }
              cameraDevice = camera
            }
            onAvailabilityChanged(true)
            createPreviewSession(camera, surfaceTexture)
          }

          override fun onDisconnected(camera: CameraDevice) {
            synchronized(lock) {
              isOpening = false
              runCatching { camera.close() }
              if (cameraDevice === camera) cameraDevice = null
            }
            onAvailabilityChanged(false)
          }

          override fun onError(camera: CameraDevice, error: Int) {
            synchronized(lock) {
              isOpening = false
              runCatching { camera.close() }
              if (cameraDevice === camera) cameraDevice = null
            }
            onAvailabilityChanged(false)
          }
        },
        handler,
      )
    }.onFailure {
      synchronized(lock) { isOpening = false }
      onAvailabilityChanged(false)
    }
  }

  private fun createPreviewSession(camera: CameraDevice, surfaceTexture: SurfaceTexture) {
    val handler: Handler
    val surface: Surface
    synchronized(lock) {
      if (isReleased || cameraDevice !== camera) return
      val thread = backgroundThread
      val currentHandler = backgroundHandler
      if (thread == null || !thread.isAlive || currentHandler == null) return
      handler = currentHandler

      surface = runCatching {
        surfaceTexture.setDefaultBufferSize(1280, 720)
        Surface(surfaceTexture)
      }.getOrNull() ?: return
      previewSurface?.release()
      previewSurface = surface
    }

    runCatching {
      val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
        addTarget(surface)
      }
      synchronized(lock) {
        if (isReleased || cameraDevice !== camera) return
        previewRequestBuilder = builder
      }
      @Suppress("DEPRECATION")
      camera.createCaptureSession(
        listOf(surface),
        object : CameraCaptureSession.StateCallback() {
          override fun onConfigured(session: CameraCaptureSession) {
            synchronized(lock) {
              if (isReleased || cameraDevice !== camera) {
                runCatching { session.close() }
                return
              }
              captureSession = session
            }
            applyControlsAndRepeat()
          }

          override fun onConfigureFailed(session: CameraCaptureSession) {
            onAvailabilityChanged(false)
          }
        },
        handler,
      )
    }.onFailure {
      onAvailabilityChanged(false)
    }
  }

  fun updateCaptureControls(torchEnabled: Boolean, autoFocusEnabled: Boolean) {
    synchronized(lock) {
      torchOn = torchEnabled
      autoFocusOn = autoFocusEnabled
    }
    applyControlsAndRepeat()
  }

  private fun applyControlsAndRepeat() {
    val session: CameraCaptureSession
    val builder: CaptureRequest.Builder
    val handler: Handler
    val af: Boolean
    val torch: Boolean
    synchronized(lock) {
      if (isReleased) return
      session = captureSession ?: return
      builder = previewRequestBuilder ?: return
      val thread = backgroundThread
      val currentHandler = backgroundHandler
      if (thread == null || !thread.isAlive || currentHandler == null) return
      handler = currentHandler
      af = autoFocusOn
      torch = torchOn
    }
    runCatching {
      builder.set(
        CaptureRequest.CONTROL_AF_MODE,
        if (af) {
          CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        } else {
          CameraMetadata.CONTROL_AF_MODE_OFF
        },
      )
      builder.set(
        CaptureRequest.FLASH_MODE,
        if (torch) CameraMetadata.FLASH_MODE_TORCH else CameraMetadata.FLASH_MODE_OFF,
      )
      session.setRepeatingRequest(builder.build(), null, handler)
    }
  }

  fun closeCamera() {
    synchronized(lock) {
      runCatching { captureSession?.close() }
      captureSession = null
      runCatching { cameraDevice?.close() }
      cameraDevice = null
      previewRequestBuilder = null
      runCatching { previewSurface?.release() }
      previewSurface = null
      isOpening = false
    }
  }

  fun release() {
    synchronized(lock) {
      isReleased = true
      closeCamera()
      runCatching { backgroundThread?.quitSafely() }
      backgroundThread = null
      backgroundHandler = null
    }
  }

  private fun startBackgroundThread() {
    val existing = backgroundThread
    if (existing == null || !existing.isAlive) {
      val thread = HandlerThread("QrCashCameraThread").apply { start() }
      backgroundThread = thread
      backgroundHandler = Handler(thread.looper)
    }
  }
}
