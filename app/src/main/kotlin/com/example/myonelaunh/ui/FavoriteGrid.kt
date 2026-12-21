package com.example.myonelaunh.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.myonelaunh.data.AppInfo
import com.example.myonelaunh.data.QuickApp
import kotlinx.coroutines.delay

@Composable
fun FavoriteGrid(
    favorites: List<QuickApp>,
    badges: Map<String, Int>,
    labelColor: Color = Color.White,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onClick: (QuickApp) -> Unit,
    onLongClick: (QuickApp) -> Unit,
    onMove: (from: QuickApp, to: QuickApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = 3
    val cols = 5
    val haptic = LocalHapticFeedback.current

    var draggingApp by remember { mutableStateOf<QuickApp?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val cellWidthPx = with(density) { (maxWidth / cols).toPx() }
        val cellHeightPx = with(density) { 84.dp.toPx() }

        fun checkSwap() {
            val from = draggingApp ?: return
            val fromIdx = favorites.indexOfFirst {
                it.packageName == from.packageName && it.activityName == from.activityName
            }
            if (fromIdx < 0) return

            val fromRow = fromIdx / cols
            val fromCol = fromIdx % cols

            val cx = (fromCol + 0.5f) * cellWidthPx + dragOffset.x
            val cy = (fromRow + 0.5f) * cellHeightPx + dragOffset.y

            val targetCol = (cx / cellWidthPx).toInt().coerceIn(0, cols - 1)
            val targetRow = (cy / cellHeightPx).toInt().coerceIn(0, rows - 1)
            val targetIdx = targetRow * cols + targetCol

            if (targetIdx in favorites.indices && targetIdx != fromIdx) {
                onMove(from, favorites[targetIdx])
                dragOffset = Offset.Zero
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    for (col in 0 until cols) {
                        val index = row * cols + col
                        if (index < favorites.size) {
                            val app = favorites[index]
                            key(app.packageName, app.activityName) {
                                val isDragging = draggingApp?.let {
                                    it.packageName == app.packageName && it.activityName == app.activityName
                                } == true

                                FavoriteCell(
                                    index = index,
                                    app = app,
                                    badgeCount = badges[app.packageName] ?: 0,
                                    labelColor = labelColor,
                                    iconProvider = iconProvider,
                                    isDragging = isDragging,
                                    dragOffset = if (isDragging) dragOffset else Offset.Zero,
                                    onClick = {
                                        if (draggingApp == null) onClick(app)
                                    },
                                    onLongClick = {
                                        if (draggingApp == null) onLongClick(app)
                                    },
                                    onDragStart = {
                                        draggingApp = app
                                        dragOffset = Offset.Zero
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { delta ->
                                        dragOffset += delta
                                        checkSwap()
                                    },
                                    onDragEnd = {
                                        draggingApp = null
                                        dragOffset = Offset.Zero
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .zIndex(if (isDragging) 10f else 0f)
                                )
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteCell(
    index: Int,
    app: QuickApp,
    badgeCount: Int,
    labelColor: Color,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    isDragging: Boolean,
    dragOffset: Offset,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.15f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "favDragScale"
    )

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(app.packageName, app.activityName) {
        entrance.snapTo(0f)
        delay((index * 30L).coerceAtMost(400L))
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow)
        )
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
                scaleX = dragScale * (0.7f + 0.3f * entrance.value)
                scaleY = dragScale * (0.7f + 0.3f * entrance.value)
                alpha = entrance.value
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
                            currentOnDrag(delta)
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
            }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val icon = iconProvider(AppInfo(app.packageName, app.activityName, app.label))
        Box(contentAlignment = Alignment.Center) {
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
                        .background(labelColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.label.take(1).uppercase(),
                        color = labelColor,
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
                        .offset(x = 6.dp, y = (-4).dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = labelColor.copy(alpha = 0.88f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}