//
//  DesignReviewFileProvider.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.pdf

import androidx.core.content.FileProvider

/**
 * Kit-owned [FileProvider] subclass with its own manifest authority, so the
 * merged manifest never collides with a host app's provider declaration.
 */
internal class DesignReviewFileProvider : FileProvider()
