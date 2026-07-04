//
//  ScreenImageCache.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.naveengaur.designreviewkit.model.CapturedScreen
import java.util.UUID

/** Decode captured image bytes; injected so state derivation stays JVM-testable. */
internal fun interface ImageDecoding {
    fun decode(data: ByteArray): ImageBitmap?
}

/** Production decoder backed by [BitmapFactory]. */
internal object BitmapImageDecoder : ImageDecoding {
    override fun decode(data: ByteArray): ImageBitmap? =
        runCatching { BitmapFactory.decodeByteArray(data, 0, data.size)?.asImageBitmap() }
            .getOrNull()
}

/**
 * Decode captured screens on demand and memoize the results, so the canvas,
 * thumbnail strip, and PDF preview share one decode per screen.
 */
internal class ScreenImageCache(private val decoder: ImageDecoding) {

    private val imagesByScreenId = mutableMapOf<UUID, ImageBitmap?>()

    /** Decode the screen's stored capture, returning the cached result on repeat calls. */
    fun image(screen: CapturedScreen): ImageBitmap? =
        imagesByScreenId.getOrPut(screen.id) { decoder.decode(screen.imageData) }

    /** Drop the cached decodes for screens that left the session. */
    fun removeImages(screenIds: List<UUID>) {
        screenIds.forEach { imagesByScreenId.remove(it) }
    }

    /** Drop everything — the session ended. */
    fun clear() {
        imagesByScreenId.clear()
    }
}
