@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.session.LocalSession
import com.sosauce.lounge.core.utils.kind

fun Item.thumbnailCacheKey(): String = "thumbnail-$id-$updatedAt"

@Composable
fun ItemThumbnail(
    item: Item,
    modifier: Modifier = Modifier,
    iconSize: Dp = 26.dp,
    hasThumbnail: Boolean = item.kind.hasThumbnail
) {
    val kind = item.kind
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(
            if (item.isFolder) colors.primaryContainer else colors.surfaceContainerHighest
        )
    ) {
        Icon(
            painter = painterResource(kind.icon),
            contentDescription = null,
            tint = if (item.isFolder) colors.onPrimaryContainer else colors.tertiary,
            modifier = Modifier.size(iconSize)
        )
        if (hasThumbnail) {
            val context = LocalContext.current
            val url = LocalSession.current.thumbnailUrl(item.id)
            val request = remember(url, item.updatedAt) {
                ImageRequest.Builder(context)
                    .data(url)
                    .memoryCacheKey(item.thumbnailCacheKey())
                    .diskCacheKey(item.thumbnailCacheKey())
                    .crossfade(true)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
