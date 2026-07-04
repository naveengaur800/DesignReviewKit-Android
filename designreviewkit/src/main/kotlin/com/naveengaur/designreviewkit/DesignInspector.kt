//
//  DesignInspector.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit

import android.app.Activity
import android.util.Log
import androidx.annotation.MainThread
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import com.naveengaur.designreviewkit.capture.ScreenCapturer
import com.naveengaur.designreviewkit.integration.OverlayController
import com.naveengaur.designreviewkit.model.AppMetadata
import com.naveengaur.designreviewkit.model.DeviceMetadata
import com.naveengaur.designreviewkit.model.ReviewSession
import com.naveengaur.designreviewkit.pdf.PdfReportGenerator
import com.naveengaur.designreviewkit.presentation.InspectorEvent
import com.naveengaur.designreviewkit.presentation.InspectorViewModel
import com.naveengaur.designreviewkit.presentation.ui.InspectorRoot
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Entry point for design review: capture screens, annotate them, and export a PDF report.
 *
 * Create one instance at the host app's composition root and inject it wherever the
 * trigger lives (shake handler, debug menu, toolbar button). All session state lives
 * in this instance — there is no shared global.
 *
 * ```kotlin
 * val inspector = DesignInspector()
 * // on shake:
 * inspector.beginCapture(activity)
 * ```
 */
class DesignInspector(
    private val configuration: DesignInspectorConfiguration = DesignInspectorConfiguration(),
) {

    private val capturer = ScreenCapturer()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var viewModel: InspectorViewModel? = null

    private val overlay = OverlayController(
        onBack = { viewModel?.dispatch(InspectorEvent.Toolbar.CloseTapped) },
        // The session survives the host activity: the reviewer re-triggers
        // after rotation or navigation and continues where they left off.
        onHostDestroyed = {},
    )

    /** Whether a session with at least one captured screen is open. */
    val hasActiveSession: Boolean
        get() = viewModel != null

    /**
     * Snapshot [activity]'s window, then present the annotation overlay.
     *
     * Start a new session, or resume the open one by appending a fresh capture.
     * No-op when disabled, while the overlay is already presented, or when
     * capture fails.
     */
    @MainThread
    fun beginCapture(activity: Activity) {
        if (!configuration.isEnabled || overlay.isPresented) return

        scope.launch {
            val screen = capturer.capture(activity)
            if (screen == null) {
                Log.w(TAG, "Capture failed; inspector not presented")
                return@launch
            }
            if (activity.isDestroyed || activity.isFinishing) return@launch

            val existing = viewModel
            val presented = if (existing != null) {
                existing.appendCapturedScreen(screen)
                existing
            } else {
                createViewModel(activity, screen).also { viewModel = it }
            }

            overlay.present(activity) {
                InspectorTheme { InspectorRoot(presented) }
            }
        }
    }

    /** Tear down the session and overlay entirely (host-side escape hatch). */
    @MainThread
    fun endSession() {
        overlay.dismiss()
        viewModel = null
    }

    private fun createViewModel(activity: Activity, screen: com.naveengaur.designreviewkit.model.CapturedScreen) =
        InspectorViewModel(
            session = ReviewSession(
                startedAt = Instant.now(),
                appMetadata = AppMetadata.current(activity),
                deviceMetadata = DeviceMetadata.current(activity),
                screens = listOf(screen),
            ),
            reportGenerator = PdfReportGenerator(activity.applicationContext),
            tokenResolver = configuration.tokenResolver,
            scope = scope,
            onSuspend = { overlay.dismiss() },
            onEndSession = { endSession() },
        )

    private companion object {
        const val TAG = "DesignReviewKit"
    }
}

/** The kit's own Material theme — the overlay never inherits host theming. */
@androidx.compose.runtime.Composable
private fun InspectorTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
        content = content,
    )
}
