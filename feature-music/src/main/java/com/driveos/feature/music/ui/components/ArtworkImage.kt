package com.driveos.feature.music.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.driveos.core.ui.theme.LocalDriveOsTheme
import com.driveos.feature.music.data.ArtworkLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ArtworkImage(
    contentUri: String?,
    artworkUri: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    iconSize: Dp = 28.dp,
    sizePx: Int = 512
) {
    val context = LocalContext.current
    val palette = LocalDriveOsTheme.current.palette
    val bitmap by produceState<Bitmap?>(initialValue = null, contentUri, artworkUri, sizePx) {
        value = withContext(Dispatchers.IO) {
            ArtworkLoader.loadArtworkBitmap(
                context = context,
                contentUri = contentUri?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                artworkUri = artworkUri?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                sizePx = sizePx
            )
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null && !loaded.isRecycled) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = palette.textTertiary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
