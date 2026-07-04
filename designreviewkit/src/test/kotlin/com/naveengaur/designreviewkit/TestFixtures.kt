//
//  TestFixtures.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.naveengaur.designreviewkit.model.Annotation
import com.naveengaur.designreviewkit.model.AppMetadata
import com.naveengaur.designreviewkit.model.CapturedScreen
import com.naveengaur.designreviewkit.model.DeviceMetadata
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.model.Severity
import java.time.Instant
import java.util.UUID

internal fun makeAnnotation(
    id: UUID = UUID.randomUUID(),
    normalizedRect: Rect = Rect(0.1f, 0.1f, 0.3f, 0.3f),
    severity: Severity = Severity.LOW,
    comment: String = "Comment",
    createdAt: Instant = Instant.ofEpochMilli(0),
) = Annotation(
    id = id,
    normalizedRect = normalizedRect,
    severity = severity,
    comment = comment,
    createdAt = createdAt,
)

internal fun makeScreen(
    id: UUID = UUID.randomUUID(),
    annotations: List<Annotation> = emptyList(),
    elementFrames: List<Rect> = emptyList(),
) = CapturedScreen(
    id = id,
    imageData = ByteArray(0),
    imageSizeDp = Size(400f, 800f),
    density = 2.625f,
    capturedAt = Instant.ofEpochMilli(0),
    annotations = annotations,
    elementFrames = elementFrames,
    textElements = emptyList(),
    fontExtractionUnavailable = false,
)

internal fun makeSession(screens: List<CapturedScreen>) = ReviewSession(
    startedAt = Instant.ofEpochMilli(0),
    appMetadata = AppMetadata(name = "Demo", version = "1.0", build = "1"),
    deviceMetadata = DeviceMetadata(
        model = "Test Device",
        system = "Android 16 (API 36)",
        screenSizeDp = Size(400f, 800f),
        density = 2.625f,
    ),
    screens = screens,
)
