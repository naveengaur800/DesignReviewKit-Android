//
//  MainActivity.kt
//  DesignReviewKit Demo
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.demo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.naveengaur.designreviewkit.integration.DesignInspectorHost
import com.naveengaur.designreviewkit.integration.ShakeDetector

/** The demo's screens; simple state-based navigation keeps the focus on the kit. */
enum class DemoScreen {
    SHOWCASE,
    SETTINGS,
    CLASSIC_VIEWS,
}

class MainActivity : ComponentActivity() {

    private val inspector get() = (application as DemoApplication).inspector

    private lateinit var shakeDetector: ShakeDetector

    /** Deterministic trigger for scripted testing: `adb shell am broadcast -a …TRIGGER_INSPECTOR`. */
    private val triggerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            inspector.beginCapture(this@MainActivity)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        shakeDetector = ShakeDetector(this) { inspector.beginCapture(this) }

        val filter = IntentFilter(TRIGGER_ACTION)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(triggerReceiver, filter, RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(triggerReceiver, filter)
        }

        setContent {
            MaterialTheme {
                DesignInspectorHost(inspector) {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        var screen by androidx.compose.runtime.remember { mutableStateOf(DemoScreen.SHOWCASE) }
                        when (screen) {
                            DemoScreen.SHOWCASE -> ShowcaseScreen(onNavigate = { screen = it })
                            DemoScreen.SETTINGS -> SettingsScreen(onBack = { screen = DemoScreen.SHOWCASE })
                            DemoScreen.CLASSIC_VIEWS -> ClassicViewsScreen(onBack = { screen = DemoScreen.SHOWCASE })
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        shakeDetector.start()
    }

    override fun onPause() {
        shakeDetector.stop()
        super.onPause()
    }

    override fun onDestroy() {
        unregisterReceiver(triggerReceiver)
        super.onDestroy()
    }

    companion object {
        const val TRIGGER_ACTION = "com.naveengaur.designreviewkit.demo.TRIGGER_INSPECTOR"
    }
}
