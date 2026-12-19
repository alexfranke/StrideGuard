package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Prevents accidental single-tap stops while checking distance or locking the phone mid-run.
 * Requires dragging the thumb past 82% of the track width to stop monitoring.
 */
@Composable
fun SlideToStopControl(
    onStopConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val trackHeight = 68.dp
    val thumbSize = 56.dp
    val padding = 6.dp
    val triggerThreshold = 0.82f

    val errorColor = MaterialTheme.colorScheme.error
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val onErrorContainer = MaterialTheme.colorScheme.onErrorContainer
    val onError = MaterialTheme.colorScheme.onError

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(trackHeight)
            .clip(RoundedCornerShape(34.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        errorContainer.copy(alpha = 0.85f),
                        errorContainer
                    )
                )
            )
            .border(
                width = 1.5.dp,
                color = errorColor.copy(alpha = 0.45f),
                shape = RoundedCornerShape(34.dp)
            )
            .semantics {
                contentDescription = "Slide to stop monitoring"
                customActions = listOf(
                    CustomAccessibilityAction("Stop monitoring") {
                        onStopConfirmed()
                        true
                    }
                )
            }
            .testTag("stop_monitoring_slider")
    ) {
        val maxDragPx = with(density) {
            (maxWidth - thumbSize - padding * 2).toPx().coerceAtLeast(1f)
        }
        var rawOffsetPx by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }
        val animatedOffsetPx by animateFloatAsState(
            targetValue = rawOffsetPx,
            animationSpec = if (isDragging) {
                spring(stiffness = Spring.StiffnessHigh)
            } else {
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            },
            label = "slideOffset"
        )
        val progress = (animatedOffsetPx / maxDragPx).coerceIn(0f, 1f)

        // Progressive active fill trailing behind the thumb
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(with(density) { (animatedOffsetPx + thumbSize.toPx() + padding.toPx()).toDp() })
                .clip(RoundedCornerShape(34.dp))
                .background(errorColor.copy(alpha = 0.18f + progress * 0.42f))
        )

        // Center instructional label with subtle directional chevrons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = thumbSize + 8.dp, end = 16.dp)
                .alpha((1f - progress * 1.45f).coerceIn(0f, 1f))
        ) {
            Text(
                text = "Slide to Stop",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = onErrorContainer
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = onErrorContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = onErrorContainer.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp)
            )
        }

        // Draggable thumb
        val draggableState = rememberDraggableState { delta ->
            rawOffsetPx = (rawOffsetPx + delta).coerceIn(0f, maxDragPx)
        }

        Surface(
            shape = RoundedCornerShape(28.dp),
            color = errorColor,
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = padding)
                .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = { isDragging = true },
                    onDragStopped = {
                        isDragging = false
                        if (rawOffsetPx >= maxDragPx * triggerThreshold) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            rawOffsetPx = 0f
                            onStopConfirmed()
                        } else {
                            rawOffsetPx = 0f
                        }
                    }
                )
                .testTag("stop_monitoring_button")
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Drag right to stop monitoring",
                    tint = onError,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}
