//
//  DemoApplication.kt
//  DesignReviewKit Demo
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.demo

import android.app.Application
import com.naveengaur.designreviewkit.DesignInspector
import com.naveengaur.designreviewkit.DesignInspectorConfiguration

/** Composition root: create the one [DesignInspector] the demo owns and injects. */
class DemoApplication : Application() {

    /** The demo's inspector; activities and triggers borrow it from here. */
    lateinit var inspector: DesignInspector
        private set

    override fun onCreate() {
        super.onCreate()
        inspector = DesignInspector(
            DesignInspectorConfiguration(tokenResolver = DemoDesignTokens),
        )
    }
}
