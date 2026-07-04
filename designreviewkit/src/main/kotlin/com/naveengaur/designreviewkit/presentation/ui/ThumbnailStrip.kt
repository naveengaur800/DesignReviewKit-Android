//
//  ThumbnailStrip.kt
//  DesignReviewKit
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.presentation.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.naveengaur.designreviewkit.presentation.ThumbnailItem
import java.util.UUID

/** Switch between the session's captured screens. */
@Composable
internal fun ThumbnailStrip(
    thumbnails: List<ThumbnailItem>,
    onThumbnailTap: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, alignment = androidx.compose.ui.Alignment.CenterHorizontally),
        contentPadding = PaddingValues(horizontal = 24.dp),
    ) {
        items(thumbnails, key = { it.id }) { item ->
            val shape = RoundedCornerShape(8.dp)
            val borderColor = if (item.isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            }
            val baseModifier = Modifier
                .height(64.dp)
                .width(32.dp)
                .clip(shape)
                .border(width = if (item.isActive) 2.dp else 1.dp, color = borderColor, shape = shape)
                .clickable { onThumbnailTap(item.id) }

            if (item.image != null) {
                Image(
                    bitmap = item.image,
                    contentDescription = "Captured screen",
                    modifier = baseModifier,
                    contentScale = ContentScale.Crop,
                )
            } else {
                androidx.compose.foundation.layout.Box(
                    modifier = baseModifier.background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }
    }
}
