@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.sosauce.lounge.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sosauce.lounge.R
import com.sosauce.lounge.core.network.Item
import com.sosauce.lounge.core.utils.details
import com.sosauce.lounge.core.utils.kind
import com.sosauce.nekobites.animations.bouncySpec
import com.sosauce.nekobites.components.AnimatedSelectedIcon
import com.sosauce.nekobites.helpers.rememberInteractionSource

@Composable
fun ItemGrid(
    items: List<Item>,
    isGrid: Boolean,
    isSelected: (Item) -> Boolean,
    onClick: (Item) -> Unit,
    onLongClick: (Item) -> Unit,
    contentPadding: PaddingValues,
    header: @Composable () -> Unit,
    placeholder: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    hasThumbnails: Boolean = true
) {
    LazyVerticalGrid(
        columns = if (isGrid) GridCells.Adaptive(150.dp) else GridCells.Fixed(1),
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize()
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) { header() }
        if (placeholder != null) {
            item(key = "placeholder", span = { GridItemSpan(maxLineSpan) }) { placeholder() }
        } else {
            items(items, key = { it.id }) { item ->
                if (isGrid) {
                    ItemTile(
                        item = item,
                        isSelected = isSelected(item),
                        hasThumbnails = hasThumbnails,
                        onClick = { onClick(item) },
                        onLongClick = { onLongClick(item) },
                        modifier = Modifier.animateItem()
                    )
                } else {
                    ItemRow(
                        item = item,
                        isSelected = isSelected(item),
                        hasThumbnails = hasThumbnails,
                        onClick = { onClick(item) },
                        onLongClick = { onLongClick(item) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
        item(key = "footer", span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun ItemRow(
    item: Item,
    isSelected: Boolean,
    hasThumbnails: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CuteListItem(
        modifier = modifier.semantics { selected = isSelected },
        onClick = onClick,
        onLongClick = onLongClick,
        onLongClickLabel = stringResource(R.string.select),
        backgroundColor = animateColorAsState(
            if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background
        ).value,
        leadingContent = {
            AnimatedSelectedIcon(isSelected) {
                ItemThumbnail(
                    item = item,
                    hasThumbnail = hasThumbnails && item.kind.hasThumbnail,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        }
    ) { ItemLabels(item) }
}

@Composable
private fun ItemTile(
    item: Item,
    isSelected: Boolean,
    hasThumbnails: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = rememberInteractionSource()
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(if (isPressed || isSelected) 0.95f else 1f, bouncySpec())
    val corner by animateDpAsState(if (isSelected) 44.dp else 24.dp, bouncySpec())
    val container by animateColorAsState(
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(5.dp)
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(container)
            .semantics { selected = isSelected }
            .combinedClickable(
                interactionSource = interactionSource,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = stringResource(R.string.select)
            )
    ) {
        Column {
            ItemThumbnail(
                item = item,
                hasThumbnail = hasThumbnails && item.kind.hasThumbnail,
                iconSize = 44.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) { ItemLabels(item, isOnPrimary = isSelected) }
        }
        if (isSelected) SelectedBadge(Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun SelectedBadge(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .padding(12.dp)
            .size(36.dp)
            .background(MaterialTheme.colorScheme.primary, MaterialShapes.Cookie9Sided.toShape())
    ) {
        Icon(
            painter = painterResource(R.drawable.check),
            contentDescription = null,
            tint = contentColorFor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun ItemLabels(item: Item, isOnPrimary: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = item.name,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = if (isOnPrimary) colors.onPrimary else colors.onSurface,
        maxLines = 1,
        modifier = Modifier.basicMarquee()
    )
    Text(
        text = item.details(),
        style = MaterialTheme.typography.bodySmallEmphasized,
        color = if (isOnPrimary) colors.onPrimary else colors.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier.basicMarquee()
    )
}
