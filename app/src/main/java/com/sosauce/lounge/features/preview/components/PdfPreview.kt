package com.sosauce.lounge.features.preview.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.lounge.features.preview.PdfDocument

private const val MAX_ZOOM = 4f
private const val RENDER_SCALE = 2
private const val A4_RATIO = 0.707f

@Composable
fun PdfPreview(document: PdfDocument) {
    var zoom by remember { mutableFloatStateOf(1f) }
    val transformState = rememberTransformableState { _, zoomChange, _, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, MAX_ZOOM)
    }
    val systemBars = WindowInsets.systemBars.asPaddingValues()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .transformable(transformState, canPan = { false })
    ) {
        val renderWidth = constraints.maxWidth * RENDER_SCALE
        val pageWidth = maxWidth * zoom
        Box(Modifier.horizontalScroll(rememberScrollState())) {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    top = systemBars.calculateTopPadding() + 8.dp,
                    bottom = systemBars.calculateBottomPadding() + 88.dp
                ),
                modifier = Modifier
                    .width(pageWidth)
                    .fillMaxHeight()
            ) {
                items(document.pageCount) { index -> PdfPage(document, index, renderWidth) }
            }
        }
    }
}

@Composable
private fun PdfPage(document: PdfDocument, index: Int, renderWidth: Int) {
    val bitmap by produceState<Bitmap?>(null, document, index, renderWidth) {
        value = document.render(index, renderWidth)
    }
    val shape = RoundedCornerShape(12.dp)
    bitmap?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = stringResource(R.string.pdf_page, index + 1, document.pageCount),
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
        )
    } ?: Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(A4_RATIO)
            .clip(shape)
            .background(Color.White)
    )
}
