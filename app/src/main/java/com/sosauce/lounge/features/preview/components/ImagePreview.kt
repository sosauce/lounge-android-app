package com.sosauce.lounge.features.preview.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.session.LocalSession
import com.sosauce.lounge.core.ui.components.thumbnailCacheKey

private const val MAX_ZOOM = 6f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val DECODE_SIZE = 3072

@Composable
fun ImagePreview(item: Item, onTap: () -> Unit, onError: () -> Unit) {
    val context = LocalContext.current
    val url = LocalSession.current.contentUrl(item.id)
    val request = remember(url) {
        val cacheKey = "content-${item.id}-${item.updatedAt}"
        ImageRequest.Builder(context)
            .data(url)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .placeholderMemoryCacheKey(item.thumbnailCacheKey())
            .size(DECODE_SIZE)
            .build()
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    fun transform(newZoom: Float, newOffset: Offset) {
        zoom = newZoom.coerceIn(1f, MAX_ZOOM)
        val limitX = viewport.width * (zoom - 1) / 2
        val limitY = viewport.height * (zoom - 1) / 2
        offset = Offset(newOffset.x.coerceIn(-limitX, limitX), newOffset.y.coerceIn(-limitY, limitY))
    }

    val transformState = rememberTransformableState { centroid, zoomChange, panChange, _ ->
        val pivot = if (centroid.isSpecified) centroid - viewport.center.toOffset() else Offset.Zero
        val effectiveZoomChange = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM) / zoom
        transform(zoom * effectiveZoomChange, (offset - pivot) * effectiveZoomChange + pivot + panChange)
    }

    AsyncImage(
        model = request,
        contentDescription = item.name,
        contentScale = ContentScale.Fit,
        onError = { onError() },
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { transform(if (zoom > 1f) 1f else DOUBLE_TAP_ZOOM, Offset.Zero) }
                )
            }
            .transformable(transformState)
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = offset.x
                translationY = offset.y
            }
    )
}
