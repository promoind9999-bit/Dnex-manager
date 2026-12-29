package com.nexvault.files.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nexvault.files.data.cache.ThumbnailCache
import com.nexvault.files.domain.model.FileCategory
import com.nexvault.files.domain.model.FileItem

private val thumbnailCategories = setOf(
    FileCategory.IMAGE,
    FileCategory.VIDEO,
    FileCategory.APK,
    FileCategory.PDF
)

@Composable
fun FileThumbnail(
    item: FileItem,
    thumbnailCache: ThumbnailCache,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    cornerRadius: Dp = 12.dp
) {
    val supportsThumb = !item.isDirectory && !item.isSafUri && item.category in thumbnailCategories
    val targetPx = with(LocalDensity.current) { size.roundToPx().coerceIn(96, 320) }

    var bitmap by remember(item.path, targetPx) {
        mutableStateOf<Bitmap?>(
            if (supportsThumb) thumbnailCache.getCached(item.path, targetPx) else null
        )
    }

    LaunchedEffect(item.path, item.lastModifiedMillis, targetPx) {
        if (supportsThumb && bitmap == null) {
            bitmap = thumbnailCache.loadThumbnail(item.path, item.category, targetPx)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(targetState = bitmap, label = "thumb_fade") { bmp ->
            if (bmp != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = item.name,
                        contentScale = if (item.category == FileCategory.APK) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (item.category == FileCategory.APK) Modifier.padding(3.dp)
                                else Modifier
                            )
                    )
                    if (item.category == FileCategory.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            } else {
                FileTypeIcon(
                    category = item.category,
                    size = size,
                    extensionOverride = item.extension
                )
            }
        }
    }
}
