@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@file:androidx.annotation.OptIn(UnstableApi::class)

package com.sosauce.lounge.features.preview.components

import android.text.format.DateUtils
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import androidx.media3.ui.compose.state.rememberProgressStateWithTickInterval
import com.sosauce.lounge.R
import com.sosauce.nekobites.animations.AnimatedFab

@Composable
fun VideoPreview(player: Player, onTap: () -> Unit) {
    ContentFrame(
        player = player,
        modifier = Modifier
            .fillMaxSize()
            .keepScreenOn()
            .pointerInput(Unit) { detectTapGestures(onTap = { onTap() }) }
    )
}

@Composable
fun MediaControls(player: Player) {
    val playPause = rememberPlayPauseButtonState(player)
    val progress = rememberProgressStateWithTickInterval(player, tickIntervalMs = 250)
    val duration = progress.durationMs.coerceAtLeast(0)
    var seekPosition by remember { mutableStateOf<Float?>(null) }
    val position = seekPosition?.toLong() ?: progress.currentPositionMs
    val playPauseLabel = stringResource(if (playPause.showPlay) R.string.play else R.string.pause)
    val seekLabel = stringResource(R.string.seek)

    LifecycleStartEffect(player) { onStopOrDispose { player.pause() } }

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 8.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)
        ) {
            AnimatedFab(
                onClick = playPause::onClick,
                icon = if (playPause.showPlay) R.drawable.play_filled else R.drawable.pause_filled,
                containerColor = MaterialTheme.colorScheme.primary,
                enabled = playPause.isEnabled,
                modifier = Modifier.semantics { contentDescription = playPauseLabel }
            )
            val range = 0f..duration.coerceAtLeast(1).toFloat()
            val sliderState = remember(range) { SliderState(value = 0f, trackRange = range) }
            sliderState.value = position.toFloat()
            Slider(
                state = sliderState,
                onValueChange = { seekPosition = it },
                onValueChangeFinished = {
                    seekPosition?.let { player.seekTo(it.toLong()) }
                    seekPosition = null
                },
                enabled = duration > 0,
                track = {
                    LinearWavyProgressIndicator(
                        progress = { position / range.endInclusive },
                        amplitude = { if (playPause.showPlay) 0f else 1f },
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = seekLabel }
            )
            Text(
                text = "${formatTime(position)} / ${formatTime(duration)}",
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatTime(milliseconds: Long): String = DateUtils.formatElapsedTime(milliseconds / 1_000)
