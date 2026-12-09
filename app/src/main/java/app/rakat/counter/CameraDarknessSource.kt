package app.rakat.counter

import android.content.Context
import android.hardware.camera2.CaptureRequest
import android.os.SystemClock
import android.util.Size
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Front-camera sujood sensing.
 *
 * The phone lies screen-up on the floor, so the front camera looks at the ceiling.
 * In sujood your head comes down over the phone and the picture goes dark.
 * We measure average brightness of tiny frames (no image is saved or uploaded),
 * lock auto-exposure after a short warm-up so the camera can't "brighten away"
 * the shadow, and report NEAR when brightness falls well below the room baseline.
 *
 * @param nearRatio frame is NEAR when brightness < baseline * nearRatio.
 *                  Higher = more sensitive (0.2 .. 0.6).
 */
class CameraDarknessSource(
    private val context: Context,
    private val owner: LifecycleOwner,
    private val nearRatio: Float,
) {
    enum class Status { STARTING, OK, TOO_DARK, UNAVAILABLE }

    @Volatile var isNear: Boolean = false
        private set
    @Volatile var status: Status = Status.STARTING
        private set

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null

    // Analyzer-thread state
    private var baseline = -1f
    private var framesSinceStart = 0
    private var lastFrameAt = 0L

    fun start() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val resolution = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(320, 240),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolution)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { image -> analyze(image) }
                p.unbindAll()
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_FRONT_CAMERA, analysis)
            } catch (e: Exception) {
                status = Status.UNAVAILABLE
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        try {
            provider?.unbindAll()
        } catch (_: Exception) {
        }
        executor.shutdown()
        isNear = false
    }

    private fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes[0] // Y (brightness) plane
            val buffer = plane.buffer
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val w = image.width
            val h = image.height
            var sum = 0L
            var n = 0
            var y = 0
            while (y < h) {
                val rowStart = y * rowStride
                var x = 0
                while (x < w) {
                    sum += (buffer.get(rowStart + x * pixelStride).toInt() and 0xFF)
                    n++
                    x += 8
                }
                y += 8
            }
            if (n > 0) onBrightness(sum.toFloat() / n)
        } catch (_: Exception) {
            // ignore a bad frame
        } finally {
            image.close()
        }
    }

    private fun onBrightness(luma: Float) {
        val now = SystemClock.elapsedRealtime()
        // Camera was paused (screen off / app hidden) -> warm up again.
        if (now - lastFrameAt > 2000) {
            framesSinceStart = 0
            baseline = -1f
            setAeLock(false)
        }
        lastFrameAt = now
        framesSinceStart++

        // Warm-up: let auto-exposure settle, follow the room brightness.
        if (framesSinceStart <= WARMUP_FRAMES) {
            baseline = if (baseline < 0) luma else baseline * 0.8f + luma * 0.2f
            if (framesSinceStart == WARMUP_FRAMES) setAeLock(true)
            isNear = false
            return
        }

        if (baseline < MIN_BASELINE) {
            status = Status.TOO_DARK
            isNear = false
            baseline = baseline * 0.99f + luma * 0.01f
            return
        }
        status = Status.OK

        val nearThreshold = baseline * nearRatio
        val farThreshold = baseline * minOf(nearRatio + 0.2f, 0.9f)
        if (!isNear && luma < nearThreshold) {
            isNear = true
        } else if (isNear && luma > farThreshold) {
            isNear = false
        }

        // Adapt slowly to room-light changes, only while nothing is over the phone.
        if (!isNear) baseline = baseline * 0.995f + luma * 0.005f
    }

    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    private fun setAeLock(locked: Boolean) {
        ContextCompat.getMainExecutor(context).execute {
            val cam = camera ?: return@execute
            try {
                Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(
                    CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
                        .build()
                )
            } catch (_: Exception) {
            }
        }
    }

    private companion object {
        const val WARMUP_FRAMES = 45   // ~1.5 s at 30 fps
        const val MIN_BASELINE = 12f   // 0..255; below this the room is too dark for the camera
    }
}
