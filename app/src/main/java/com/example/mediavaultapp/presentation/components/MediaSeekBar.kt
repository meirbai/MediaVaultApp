package com.example.mediavaultapp.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Clean YouTube / Spotify-style thin media scrub bar with a circular thumb
 * that expands smoothly while dragging, avoiding Material 3's thick pill track.
 */
@Composable
fun MediaSeekBar(
    progress: Float,
    onProgressChanged: (Float) -> Unit,
    onProgressChangeFinished: (Float) -> Unit,
    activeTrackColor: Color,
    inactiveTrackColor: Color,
    thumbColor: Color = activeTrackColor,
    trackHeight: Dp = 3.5.dp,
    activeTrackHeight: Dp = 5.5.dp,
    thumbRadius: Dp = 6.dp,
    activeThumbRadius: Dp = 8.5.dp,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(clampedProgress) }

    val latestOnChanged by rememberUpdatedState(onProgressChanged)
    val latestOnFinished by rememberUpdatedState(onProgressChangeFinished)

    val displayedFraction = if (isScrubbing) scrubFraction else clampedProgress

    val animatedTrackHeight by animateDpAsState(
        targetValue = if (isScrubbing) activeTrackHeight else trackHeight,
        animationSpec = tween(durationMillis = 120),
        label = "seekTrackHeight"
    )
    val animatedThumbRadius by animateDpAsState(
        targetValue = if (isScrubbing) activeThumbRadius else thumbRadius,
        animationSpec = tween(durationMillis = 120),
        label = "seekThumbRadius"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val target = (offset.x / widthPx).coerceIn(0f, 1f)
                    scrubFraction = target
                    latestOnChanged(target)
                    latestOnFinished(target)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val target = (startOffset.x / widthPx).coerceIn(0f, 1f)
                        isScrubbing = true
                        scrubFraction = target
                        latestOnChanged(target)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val target = (change.position.x / widthPx).coerceIn(0f, 1f)
                        scrubFraction = target
                        latestOnChanged(target)
                    },
                    onDragEnd = {
                        val finalFraction = scrubFraction
                        isScrubbing = false
                        latestOnFinished(finalFraction)
                    },
                    onDragCancel = {
                        val finalFraction = scrubFraction
                        isScrubbing = false
                        latestOnFinished(finalFraction)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val padPx = activeThumbRadius.toPx()
            val trackStart = padPx
            val trackEnd = (size.width - padPx).coerceAtLeast(trackStart + 1f)
            val usableWidth = trackEnd - trackStart
            val centerY = size.height / 2f
            val barH = animatedTrackHeight.toPx()
            val corner = CornerRadius(barH / 2f, barH / 2f)

            // Inactive background track
            drawRoundRect(
                color = inactiveTrackColor,
                topLeft = Offset(trackStart, centerY - barH / 2f),
                size = Size(usableWidth, barH),
                cornerRadius = corner
            )

            // Active progress track
            val activeWidth = (usableWidth * displayedFraction).coerceIn(0f, usableWidth)
            if (activeWidth > 0f) {
                drawRoundRect(
                    color = activeTrackColor,
                    topLeft = Offset(trackStart, centerY - barH / 2f),
                    size = Size(activeWidth, barH),
                    cornerRadius = corner
                )
            }

            val thumbX = trackStart + activeWidth
            if (isScrubbing) {
                drawCircle(
                    color = thumbColor.copy(alpha = 0.24f),
                    radius = animatedThumbRadius.toPx() * 1.65f,
                    center = Offset(thumbX, centerY)
                )
            }
            drawCircle(
                color = thumbColor,
                radius = animatedThumbRadius.toPx(),
                center = Offset(thumbX, centerY)
            )
        }
    }
}
