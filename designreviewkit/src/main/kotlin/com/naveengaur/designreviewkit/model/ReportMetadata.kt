//
//  ReportMetadata.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.model

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.ui.geometry.Size

/** Host app identity captured at session start, shown on the report cover. */
internal data class AppMetadata(
    val name: String,
    val version: String,
    val build: String,
) {
    companion object {

        /** Read the host app's identity from its package. */
        fun current(context: Context): AppMetadata {
            val packageManager = context.packageManager
            val packageInfo = runCatching {
                packageManager.getPackageInfo(context.packageName, 0)
            }.getOrNull()

            val buildNumber = packageInfo?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    it.longVersionCode.toString()
                } else {
                    @Suppress("DEPRECATION")
                    it.versionCode.toString()
                }
            }

            return AppMetadata(
                name = context.applicationInfo.loadLabel(packageManager).toString(),
                version = packageInfo?.versionName ?: "?",
                build = buildNumber ?: "?",
            )
        }
    }
}

/** Device context captured at session start — layout feedback depends on it. */
internal data class DeviceMetadata(
    val model: String,
    val system: String,
    val screenSizeDp: Size,
    val density: Float,
) {
    companion object {

        /** Read device context from the activity the session was started in. */
        fun current(activity: Activity): DeviceMetadata {
            val decorView = activity.window.decorView
            val density = activity.resources.displayMetrics.density
            return DeviceMetadata(
                model = "${Build.MANUFACTURER} ${Build.MODEL}",
                system = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                screenSizeDp = Size(decorView.width / density, decorView.height / density),
                density = density,
            )
        }
    }
}
