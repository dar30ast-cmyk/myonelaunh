package com.example.myonelaunh.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.myonelaunh.data.AppInfo
import com.example.myonelaunh.data.QuickApp
import kotlin.math.roundToInt

@Composable
fun MacDock(
    apps: List<QuickApp>,
    badges: Map<String, Int>,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onClick: (QuickApp) -> Unit,
    onLongClick: (QuickApp) -> Unit,
    onMove: (from: QuickApp, to: QuickApp) -> Unit,
    modifier: Modifier = Modifier
) {
    if (apps.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    var draggingApp by remember { mutableStateOf<QuickApp?>(null) }
    var dragOffsetX by remember { mutableStateOf(0f) }

    val density = LocalDensity.current
    val iconSizePx = with(density) { 52.dp.toPx() }
    val spacingPx = with(density) { 18.dp.toPx() }
    val stepPx = iconSizePx + spacingPx

    fun checkSwap() {
        val from = draggingApp ?: return
        val fromIdx = apps.indexOfFirst {
            it.packageName == from.packageName && it.activityName == from.activityName
        }
        if (fromIdx < 0) return

        val centerX = fromIdx * stepPx + iconSizePx / 2f + dragOffsetX
        val targetIdx = ((centerX - iconSizePx / 2f) / stepPx).roundToInt()
            .coerceIn(0, apps.size - 1)

        if (targetIdx != fromIdx) {
            onMove(from, apps[targetIdx])
            dragOffsetX = 0f
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xCC2A2A2E), Color(0xCC1A1A1D))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(26.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            apps.forEach { app ->
                key(app.packageName, app.activityName) {
                    val isDragging = draggingApp?.let {
                        it.packageName == app.packageName && it.activityName == app.activityName
                    } == true

                    DockIcon(
                        app = app,
                        badgeCount = badges[app.packageName] ?: 0,
                        iconProvider = iconProvider,
                        isDragging = isDragging,
                        dragOffsetX = if (isDragging) dragOffsetX else 0f,
                        onClick = {
                            if (draggingApp == null) onClick(app)
                        },
                        onLongClick = {
                            if (draggingApp == null) onLongClick(app)
                        },
                        onDragStart = {
                            draggingApp = app
                            dragOffsetX = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDrag = { deltaX ->
                            dragOffsetX += deltaX
                            checkSwap()
                        },
                        onDragEnd = {
                            draggingApp = null
                            dragOffsetX = 0f
                        },
                        modifier = Modifier.zIndex(if (isDragging) 10f else 0f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockIcon(
    app: QuickApp,
    badgeCount: Int,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    isDragging: Boolean,
    dragOffsetX: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.2f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "dockDragScale"
    )

    val icon = iconProvider(AppInfo(app.packageName, app.activityName, app.label))
    Box(
        modifier = modifier
            .size(52.dp)
            .graphicsLayer {
                translationX = dragOffsetX
                translationY = if (isDragging) -8f else 0f
                scaleX = dragScale
                scaleY = dragScale
            }
            .pointerInput(app.packageName, app.activityName) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val longPress = awaitLongPressOrCancellation(down.id)
                    if (longPress != null) {
                        currentOnDragStart()
                        var totalDrag = 0f
                        drag(down.id) { change ->
                            val delta = change.positionChange()
                            totalDrag += delta.getDistance()
                            currentOnDrag(delta.x)
                            change.consume()
                        }
                        currentOnDragEnd()
                        if (totalDrag < 16.dp.toPx()) {
                            currentOnLongClick()
                        }
                    } else {
                        val event = currentEvent
                        if (event.changes.all { it.changedToUp() && !it.isConsumed }) {
                            currentOnClick()
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.label,
                modifier = Modifier.size(48.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }
        if (badgeCount > 0) {
            CountBadge(
                count = badgeCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-4).dp)
            )
        }
    }
}