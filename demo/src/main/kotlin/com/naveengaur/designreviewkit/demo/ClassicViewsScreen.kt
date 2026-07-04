//
//  ClassicViewsScreen.kt
//  DesignReviewKit Demo
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.demo

import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.naveengaur.designreviewkit.integration.rememberInspectorTrigger

/**
 * Classic View hierarchy embedded via AndroidView: TextViews with styled spans
 * and a hairline divider, exercising the kit's View harvesting tier.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassicViewsScreen(onBack: () -> Unit) {
    val triggerInspector = rememberInspectorTrigger()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Classic Views") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    triggerInspector?.let { trigger ->
                        IconButton(onClick = trigger) {
                            Icon(Icons.Outlined.CenterFocusWeak, contentDescription = "Start design review")
                        }
                    }
                },
            )
        },
    ) { padding ->
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            factory = { context ->
                val density = context.resources.displayMetrics.density
                LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL

                    addView(
                        TextView(context).apply {
                            text = "Order summary"
                            textSize = 22f
                            setTypeface(typeface, Typeface.BOLD)
                            setTextColor(AndroidColor.rgb(28, 27, 31))
                        },
                    )

                    addView(
                        TextView(context).apply {
                            // Styled spans: per-run typography for the TextView tier.
                            text = SpannableString("3 items · $142.50 total").apply {
                                setSpan(StyleSpan(Typeface.BOLD), 10, 17, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                setSpan(
                                    ForegroundColorSpan(AndroidColor.rgb(0, 136, 255)),
                                    10, 17, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                                )
                                setSpan(AbsoluteSizeSpan(18, true), 10, 17, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            textSize = 14f
                            setPadding(0, (8 * density).toInt(), 0, (16 * density).toInt())
                        },
                    )

                    // Hairline divider — measurement mode snaps to these.
                    addView(
                        View(context).apply {
                            setBackgroundColor(AndroidColor.argb(60, 0, 0, 0))
                            layoutParams = LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                (1 * density).toInt().coerceAtLeast(1),
                            )
                        },
                    )

                    addView(
                        TextView(context).apply {
                            text = "Free delivery by Thursday"
                            textSize = 14f
                            setTextColor(AndroidColor.rgb(96, 93, 102))
                            setPadding(0, (16 * density).toInt(), 0, 0)
                        },
                    )

                    addView(
                        android.widget.Button(context).apply {
                            text = "Checkout"
                            gravity = Gravity.CENTER
                        },
                    )
                }
            },
        )
    }
}
