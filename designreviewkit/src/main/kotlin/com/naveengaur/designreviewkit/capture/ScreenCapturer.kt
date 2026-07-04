//
//  ScreenCapturer.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.capture

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.model.CapturedScreen
import com.naveengaur.designreviewkit.typography.TextElementHarvester
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** Capture a frozen screenshot of the host activity before the inspector presents itself. */
internal class ScreenCapturer {

    /**
     * Snapshot the activity's window into a captured screen.
     *
     * Capture happens before the inspector's overlay attaches, so the
     * inspector never appears in its own screenshots. Element and text
     * harvesting run first, synchronously, while the tree is live.
     *
     * @return The captured screen, or `null` when the window has no size
     *   or the snapshot can't be taken.
     */
    suspend fun capture(activity: Activity): CapturedScreen? {
        val decorView = activity.window.decorView
        if (decorView.width <= 0 || decorView.height <= 0) return null

        val density = activity.resources.displayMetrics.density
        val fontScale = activity.resources.configuration.fontScale
        val elementFrames = ElementFrameHarvester.harvest(decorView, density)
        val textCapture = TextElementHarvester.harvest(
            rootView = decorView,
            density = density,
            fontScale = fontScale,
            resolveResourceName = { resId ->
                runCatching { activity.resources.getResourceEntryName(resId) }.getOrNull()
            },
        )

        val bitmap = captureBitmap(activity) ?: return null
        val imageData = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, stream)
                bitmap.recycle()
                stream.toByteArray()
            }
        }

        return CapturedScreen(
            id = UUID.randomUUID(),
            imageData = imageData,
            imageSizeDp = Size(decorView.width / density, decorView.height / density),
            density = density,
            capturedAt = Instant.now(),
            annotations = emptyList(),
            elementFrames = elementFrames,
            textElements = textCapture.elements,
            fontExtractionUnavailable = textCapture.fontExtractionUnavailable,
        )
    }

    /** PixelCopy first (sees hardware surfaces); software draw as the never-fails fallback. */
    private suspend fun captureBitmap(activity: Activity): Bitmap? {
        val decorView = activity.window.decorView
        val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)

        val pixelCopyResult = suspendCancellableCoroutine { continuation ->
            runCatching {
                PixelCopy.request(
                    activity.window,
                    bitmap,
                    { result -> continuation.resume(result) },
                    Handler(Looper.getMainLooper()),
                )
            }.onFailure { continuation.resume(PixelCopy.ERROR_UNKNOWN) }
        }
        if (pixelCopyResult == PixelCopy.SUCCESS) return bitmap

        Log.w(TAG, "PixelCopy failed ($pixelCopyResult); falling back to software draw")
        return runCatching {
            decorView.draw(Canvas(bitmap))
            bitmap
        }.getOrElse {
            bitmap.recycle()
            null
        }
    }

    private companion object {
        /** JPEG quality balancing fidelity against multi-screen session memory. */
        const val COMPRESSION_QUALITY = 80
        const val TAG = "DesignReviewKit"
    }
}
