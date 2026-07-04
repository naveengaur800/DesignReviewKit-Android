//
//  OverlayController.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.integration

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Present the inspector as a full-window overlay inside the host activity's
 * window: a ComposeView attached to the decor view, above everything the
 * activity shows, sharing its insets and theme-independent.
 *
 * The overlay is bound to one activity instance. When that activity is
 * destroyed (rotation, theme change, finish), the overlay detaches and
 * [onHostDestroyed] fires — the session lives on in the inspector, and the
 * reviewer re-triggers to continue.
 */
internal class OverlayController(
    private val onBack: () -> Unit,
    private val onHostDestroyed: () -> Unit,
) {

    private var overlayView: OverlayFrame? = null
    private var hostActivity: Activity? = null
    private var viewTreeOwner: OverlayViewTreeOwner? = null
    private var backCallback: OnBackPressedCallback? = null
    private var originalSoftInputMode: Int? = null
    private var lifecycleCallbacks: Application.ActivityLifecycleCallbacks? = null

    val isPresented: Boolean
        get() = overlayView != null

    /** Attach the overlay to [activity]'s decor view and compose [content] into it. */
    fun present(activity: Activity, content: @Composable () -> Unit) {
        if (isPresented) return
        val decorView = activity.window.decorView as? ViewGroup ?: return

        val frame = OverlayFrame(activity) { onBack() }
        val owner = OverlayViewTreeOwner()
        // Kit-owned ViewTree owners make the overlay independent of the host
        // activity's type — a plain Activity host has none to inherit.
        frame.setViewTreeLifecycleOwner(owner)
        frame.setViewTreeSavedStateRegistryOwner(owner)
        frame.setViewTreeViewModelStoreOwner(owner)

        val composeView = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent(content)
        }
        frame.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        decorView.addView(
            frame,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        // The comment sheet needs the window to resize for the IME; restore the
        // host's own mode on dismiss.
        originalSoftInputMode = activity.window.attributes.softInputMode
        activity.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        registerBackHandling(activity)
        registerDestroyWatch(activity)

        overlayView = frame
        hostActivity = activity
        viewTreeOwner = owner
        owner.moveToResumed()
    }

    /** Detach the overlay, restoring everything borrowed from the host window. */
    fun dismiss() {
        val frame = overlayView ?: return
        val activity = hostActivity

        viewTreeOwner?.moveToDestroyed()
        (frame.parent as? ViewGroup)?.removeView(frame)

        backCallback?.remove()
        backCallback = null

        if (activity != null) {
            originalSoftInputMode?.let { activity.window.setSoftInputMode(it) }
            lifecycleCallbacks?.let { activity.application.unregisterActivityLifecycleCallbacks(it) }
        }
        lifecycleCallbacks = null
        originalSoftInputMode = null
        overlayView = null
        hostActivity = null
        viewTreeOwner = null
    }

    // MARK: - Back

    private fun registerBackHandling(activity: Activity) {
        // ComponentActivity hosts get predictive-back correctness; the
        // OverlayFrame's key listener is the plain-Activity fallback.
        if (activity is ComponentActivity) {
            val callback = object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    onBack()
                }
            }
            activity.onBackPressedDispatcher.addCallback(callback)
            backCallback = callback
        }
    }

    // MARK: - Host Destruction

    private fun registerDestroyWatch(activity: Activity) {
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            override fun onActivityDestroyed(destroyed: Activity) {
                if (destroyed === hostActivity) {
                    dismiss()
                    onHostDestroyed()
                }
            }

            override fun onActivityCreated(a: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(a: Activity) = Unit
            override fun onActivityResumed(a: Activity) = Unit
            override fun onActivityPaused(a: Activity) = Unit
            override fun onActivityStopped(a: Activity) = Unit
            override fun onActivitySaveInstanceState(a: Activity, outState: Bundle) = Unit
        }
        activity.application.registerActivityLifecycleCallbacks(callbacks)
        lifecycleCallbacks = callbacks
    }

    // MARK: - Overlay Root

    /** Full-window frame that intercepts BACK for hosts without a back dispatcher. */
    private class OverlayFrame(
        activity: Activity,
        private val onBackKey: () -> Unit,
    ) : FrameLayout(activity) {

        init {
            isClickable = true // Consume touches so the host UI beneath stays inert.
            isFocusableInTouchMode = true
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                onBackKey()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    /** Lifecycle, saved-state, and view-model owners scoped to one overlay attachment. */
    private class OverlayViewTreeOwner :
        LifecycleOwner,
        SavedStateRegistryOwner,
        ViewModelStoreOwner {

        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        init {
            savedStateController.performRestore(null)
        }

        override val lifecycle: Lifecycle get() = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
        override val viewModelStore: ViewModelStore get() = store

        fun moveToResumed() {
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }

        fun moveToDestroyed() {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }
}
