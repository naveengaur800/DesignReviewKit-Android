//
//  ComposeIntegration.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.integration

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.naveengaur.designreviewkit.DesignInspector

/**
 * The inspector instance installed by [DesignInspectorHost]; `null` outside one.
 *
 * Composables that own triggers (debug menus, toolbars) read this instead of
 * threading the inspector through parameters.
 */
val LocalDesignInspector: ProvidableCompositionLocal<DesignInspector?> =
    staticCompositionLocalOf { null }

/**
 * Install [inspector] for all descendants.
 *
 * ```kotlin
 * setContent {
 *     DesignInspectorHost(inspector) { AppContent() }
 * }
 * ```
 */
@Composable
fun DesignInspectorHost(inspector: DesignInspector, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalDesignInspector provides inspector, content = content)
}

/**
 * Convenience trigger: begin a capture on the hosting activity.
 *
 * @return The trigger, or `null` when no inspector is installed or the
 *   composition isn't hosted in an activity.
 */
@Composable
fun rememberInspectorTrigger(): (() -> Unit)? {
    val inspector = LocalDesignInspector.current ?: return null
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() } ?: return null
    return remember(inspector, activity) {
        { inspector.beginCapture(activity) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
