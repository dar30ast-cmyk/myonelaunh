package com.example.myonelaunh.ui

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.example.myonelaunh.data.AppInfo
import com.example.myonelaunh.data.MediaState
import com.example.myonelaunh.data.SystemStats
import com.example.myonelaunh.data.TileItem
import com.example.myonelaunh.data.TileSize
import com.example.myonelaunh.data.TileType
import com.example.myonelaunh.data.WeatherData
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class TilePlacement(
    val tileId: String,
    val row: Int,
    val col: Int,
    val w: Int,
    val h: Int
)

@Composable
fun MetroTileGrid(
    tiles: List<TileItem>,
    stats: SystemStats,
    weather: WeatherData,
    media: MediaState,
    badges: Map<String, Int>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onTileClick: (TileItem) -> Unit,
    onTileLongClick: (TileItem) -> Unit,
    onTileMove: (fromId: String, toId: String) -> Unit,
    onMediaToggle: () -> Unit,
    onMediaNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (tiles.isEmpty()) return

    val haptic = LocalHapticFeedback.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val spacing = 8.dp
        val spacingPx = with(density) { spacing.toPx() }
        val cellSize = (maxWidth - spacing * 3) / 4
        val cellPx = with(density) { cellSize.toPx() }
        val stepPx = cellPx + spacingPx

        val placements = remember(tiles) {
            val colCount = 4
            val occupied = mutableSetOf<Pair<Int, Int>>()
            val result = mutableListOf<TilePlacement>()

            tiles.forEach { tile ->
                val colSpan = when (tile.size) {
                    TileSize.S1x1 -> 1
                    TileSize.S2x1, TileSize.S2x2 -> 2
                    TileSize.S4x1, TileSize.S4x2 -> 4
                }
                val rowSpan = when (tile.size) {
                    TileSize.S1x1, TileSize.S2x1, TileSize.S4x1 -> 1
                    TileSize.S2x2, TileSize.S4x2 -> 2
                }
                var placed = false
                var r = 0
                while (!placed) {
                    for (c in 0..(colCount - colSpan)) {
                        var fits = true
                        loop@ for (dr in 0 until rowSpan) {
                            for (dc in 0 until colSpan) {
                                if ((r + dr) to (c + dc) in occupied) {
                                    fits = false
                                    break@loop
                                }
                            }
                        }
                        if (fits) {
                            for (dr in 0 until rowSpan) for (dc in 0 until colSpan)
                                occupied.add((r + dr) to (c + dc))
                            result.add(TilePlacement(tile.id, r, c, colSpan, rowSpan))
                            placed = true
                            break
                        }
                    }
                    if (!placed) r++
                }
            }
            result
        }

        val placementById = remember(placements) { placements.associateBy { it.tileId } }
        val totalRows = remember(placements) {
            placements.maxOfOrNull { it.row + it.h } ?: 1
        }
        val totalHeight = with(density) {
            (totalRows * cellPx + (totalRows - 1) * spacingPx).toDp()
        }

        var draggingId by remember { mutableStateOf<String?>(null) }
        var dragOffset by remember { mutableStateOf(Offset.Zero) }

        fun checkSwap() {
            val currentId = draggingId ?: return
            val fromPlacement = placementById[currentId] ?: return

            val fromLeft = fromPlacement.col * stepPx
            val fromTop = fromPlacement.row * stepPx
            val fromWidth = fromPlacement.w * cellPx + (fromPlacement.w - 1) * spacingPx
            val fromHeight = fromPlacement.h * cellPx + (fromPlacement.h - 1) * spacingPx
            val cx = fromLeft + fromWidth / 2f + dragOffset.x
            val cy = fromTop + fromHeight / 2f + dragOffset.y

            var targetId: String? = null
            for (p in placements) {
                if (p.tileId == currentId) continue
                val left = p.col * stepPx
                val top = p.row * stepPx
                val right = left + p.w * cellPx + (p.w - 1) * spacingPx
                val bottom = top + p.h * cellPx + (p.h - 1) * spacingPx
                if (cx in left..right && cy in top..bottom) {
                    targetId = p.tileId
                    break
                }
            }

            if (targetId != null && targetId != currentId) {
                onTileMove(currentId, targetId)
                dragOffset = Offset.Zero
            }
        }

        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight),
            content = {
                tiles.forEachIndexed { index, tile ->
                    key(tile.id) {
                        val isDragging = draggingId == tile.id
                        TileCell(
                            index = index,
                            tile = tile,
                            stats = stats,
                            weather = weather,
                            media = media,
                            badges = badges,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            iconProvider = iconProvider,
                            isDragging = isDragging,
                            onClick = {
                                if (draggingId == null) onTileClick(tile)
                            },
                            onLongClick = {
                                if (draggingId == null) onTileLongClick(tile)
                            },
                            onDragStart = {
                                draggingId = tile.id
                                dragOffset = Offset.Zero
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDrag = { delta ->
                                dragOffset += delta
                                checkSwap()
                            },
                            onDragEnd = {
                                draggingId = null
                                dragOffset = Offset.Zero
                            },
                            onMediaToggle = onMediaToggle,
                            onMediaNext = onMediaNext,
                            modifier = Modifier
                                .zIndex(if (isDragging) 10f else 0f)
                        )
                    }
                }
            }
        ) { measurables, constraints ->
            val placeables: List<Pair<TilePlacement, Placeable>> = tiles.mapIndexed { index, tile ->
                val p = placementById[tile.id] ?: TilePlacement(tile.id, 0, 0, 1, 1)
                val w = (p.w * cellPx + (p.w - 1) * spacingPx).roundToInt()
                val h = (p.h * cellPx + (p.h - 1) * spacingPx).roundToInt()
                val placeable = measurables[index].measure(Constraints.fixed(w, h))
                p to placeable
            }

            layout(constraints.maxWidth, totalHeight.roundToPx()) {
                placeables.forEach { (p, placeable) ->
                    val baseX = (p.col * stepPx).roundToInt()
                    val baseY = (p.row * stepPx).roundToInt()
                    if (p.tileId == draggingId) {
                        placeable.place(
                            baseX + dragOffset.x.roundToInt(),
                            baseY + dragOffset.y.roundToInt(),
                            zIndex = 10f
                        )
                    } else {
                        placeable.placeRelative(baseX, baseY)
                    }
                }
            }
        }
    }
}

@Composable
private fun TileCell(
    index: Int,
    tile: TileItem,
    stats: SystemStats,
    weather: WeatherData,
    media: MediaState,
    badges: Map<String, Int>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    isDragging: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onMediaToggle: () -> Unit,
    onMediaNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    val density = LocalDensity.current.density

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "dragScale"
    )

    val entrance = remember { Animatable(0f) }
    LaunchedEffect(tile.id) {
        entrance.snapTo(0f)
        delay((index * 45L).coerceAtMost(450L))
        entrance.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)
        )
    }

    val shape = RoundedCornerShape(4.dp)

    // Для виджетов не применяем 3D-наклон и масштабирование, чтобы AndroidView не обрезался
    val isWidget = tile.type == TileType.WIDGET

    val baseModifier = modifier
        .fillMaxSize()
        .then(
            if (isWidget) {
                Modifier.clip(shape)
            } else {
                Modifier.graphicsLayer {
                    scaleX = dragScale * (0.82f + 0.18f * entrance.value)
                    scaleY = dragScale * (0.82f + 0.18f * entrance.value)
                    rotationX = if (isDragging) 6f else 0f
                    alpha = entrance.value
                    translationY = (1f - entrance.value) * 50f
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    cameraDistance = 12f * density
                }.clip(shape)
            }
        )

    val gestureModifier = baseModifier.pointerInput(tile.id) {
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

    when (tile.type) {
        TileType.CLOCK -> ClockTile(tile.size, gestureModifier)
        TileType.APP -> AppTile(
            tile = tile,
            iconProvider = iconProvider,
            badgeCount = badges[tile.packageName] ?: 0,
            modifier = gestureModifier
        )
        TileType.FOLDER -> FolderTile(
            tile = tile,
            iconProvider = iconProvider,
            modifier = gestureModifier
        )
        TileType.BATTERY -> BatteryTile(stats, gestureModifier)
        TileType.RAM -> RamTile(stats, gestureModifier)
        TileType.STORAGE -> StorageTile(stats, gestureModifier)
        TileType.NETWORK -> NetworkTile(stats, gestureModifier)
        TileType.CPU -> CpuTile(stats, gestureModifier)
        TileType.WEATHER -> WeatherTile(weather, gestureModifier)
        TileType.MEDIA -> MediaTile(
            media = media,
            modifier = gestureModifier,
            onTogglePlay = onMediaToggle,
            onNext = onMediaNext
        )
        TileType.WIDGET -> WidgetTile(
            tile = tile,
            appWidgetHost = appWidgetHost,
            appWidgetManager = appWidgetManager,
            modifier = baseModifier,
            onMenuClick = currentOnLongClick
        )
    }
}

@Composable
private fun WidgetTile(
    tile: TileItem,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    modifier: Modifier,
    onMenuClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val density = context.resources.displayMetrics.density

    Box(
        modifier = modifier
            .background(Color(0xFF11151C))
    ) {
        if (tile.appWidgetId >= 0) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { size ->
                        val wDp = (size.width / density).roundToInt().coerceAtLeast(50)
                        val hDp = (size.height / density).roundToInt().coerceAtLeast(50)
                        val options = Bundle().apply {
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, wDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, hDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, wDp)
                            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, hDp)
                        }
                        runCatching {
                            appWidgetManager.updateAppWidgetOptions(tile.appWidgetId, options)
                        }
                    },
                factory = { ctx ->
                    val info = appWidgetManager.getAppWidgetInfo(tile.appWidgetId)
                    if (info != null) {
                        appWidgetHost.createView(ctx, tile.appWidgetId, info).apply {
                            setPadding(0, 0, 0, 0)
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            for (i in 0 until childCount) {
                                getChildAt(i)?.setPadding(0, 0, 0, 0)
                            }
                        }
                    } else {
                        android.view.View(ctx)
                    }
                },
                update = { view ->
                    if (view is AppWidgetHostView) {
                        view.setPadding(0, 0, 0, 0)
                        for (i in 0 until view.childCount) {
                            view.getChildAt(i)?.setPadding(0, 0, 0, 0)
                        }
                    }
                }
            )
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Виджет удалён",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable { onMenuClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "⋮",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun MetroTileSurface(
    baseColor: Color,
    modifier: Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        baseColor.copy(alpha = 0.96f),
                        baseColor.copy(alpha = 0.78f),
                        baseColor.copy(alpha = 0.92f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
        )
        content()
    }
}

@Composable
private fun FolderTile(
    tile: TileItem,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    modifier: Modifier
) {
    MetroTileSurface(baseColor = Color(0xFF3A3F4B), modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val preview = tile.folderItems.take(4)
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                val rows = preview.chunked(2)
                for (rowApps in rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        rowApps.forEach { app ->
                            val icon = iconProvider(app)
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(26.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = app.label.take(1).uppercase(),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Text(
                text = "${tile.label} (${tile.folderItems.size})",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeatherTile(weather: WeatherData, modifier: Modifier) {
    val color = when {
        weather.code in listOf(61, 63, 65, 80, 81, 82, 95, 96, 99) -> Color(0xFF1F3A5F)
        weather.code in listOf(71, 73, 75, 77, 85, 86) -> Color(0xFF3B6E8F)
        weather.code == 0 -> Color(0xFF1B6CA8)
        else -> Color(0xFF2C5F7A)
    }

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = if (weather.isLoaded) "${weather.temperature.roundToInt()}°" else "—",
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 40.sp
                )
                Text(
                    text = weather.emoji,
                    fontSize = 32.sp
                )
            }
            Column {
                Text(
                    text = weather.city.uppercase(Locale.getDefault()),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = if (weather.isLoaded) {
                        "${weather.description} · ${weather.windSpeed.roundToInt()} м/с"
                    } else {
                        "Обновление…"
                    },
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun MediaTile(
    media: MediaState,
    modifier: Modifier,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    MetroTileSurface(baseColor = Color(0xFF2D2A54), modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "♫",
                    color = Color(0xFFB388FF),
                    fontSize = 22.sp
                )
                Text(
                    text = if (media.hasSession) "СЕЙЧАС" else "МЕДИА",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    letterSpacing = 1.sp
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = if (media.hasSession) media.title else "Нет трека",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    maxLines = 1
                )
                Text(
                    text = if (media.hasSession && media.artist.isNotBlank()) media.artist else "Запустите музыку",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { onTogglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (media.isPlaying) "⏸" else "▶",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable { onNext() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⏭",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTile(
    tile: TileItem,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    badgeCount: Int,
    modifier: Modifier
) {
    val app = AppInfo(tile.packageName, tile.activityName, tile.label)
    val icon = iconProvider(app)
    val baseColor = metroColorFor(tile.packageName)

    MetroTileSurface(baseColor = baseColor, modifier = modifier) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().padding(10.dp)) {
                when (tile.size) {
                    TileSize.S1x1 -> {
                        if (icon != null) {
                            Image(
                                bitmap = icon,
                                contentDescription = tile.label,
                                modifier = Modifier.size(44.dp).align(Alignment.Center)
                            )
                        } else {
                            Text(
                                text = tile.label.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                    TileSize.S2x1, TileSize.S4x1 -> {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = tile.label,
                                    modifier = Modifier.size(38.dp)
                                )
                            } else {
                                Text(
                                    text = tile.label.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tile.label,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 2
                            )
                        }
                    }
                    TileSize.S2x2, TileSize.S4x2 -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = tile.label,
                                    modifier = Modifier.size(56.dp)
                                )
                            } else {
                                Text(
                                    text = tile.label.take(1).uppercase(),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp
                                )
                            }
                            Text(
                                text = tile.label,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
            if (badgeCount > 0) {
                CountBadge(
                    count = badgeCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                )
            }
        }
    }
}

@Composable
private fun ClockTile(size: TileSize, modifier: Modifier) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var secondsFraction by remember { mutableStateOf(0f) }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            val cal = Calendar.getInstance()
            cal.time = now
            val sec = cal.get(Calendar.SECOND)
            val ms = cal.get(Calendar.MILLISECOND)
            secondsFraction = (sec + ms / 1000f) / 60f
            delay(250)
        }
    }

    val animatedSeconds by animateFloatAsState(
        targetValue = secondsFraction,
        animationSpec = tween(durationMillis = 260, easing = LinearEasing),
        label = "seconds"
    )

    val big = size == TileSize.S2x2 || size == TileSize.S4x2

    MetroTileSurface(baseColor = Color(0xFF1B4F8A), modifier = modifier) {
        Box(Modifier.fillMaxSize().padding(12.dp)) {
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = timeText,
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = if (big) 46.sp else 26.sp
                )
                Text(
                    text = dateText.uppercase(Locale.getDefault()),
                    color = Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Normal,
                    fontSize = if (big) 11.sp else 9.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(Color.White.copy(alpha = 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedSeconds.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(Color.White.copy(alpha = 0.9f))
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryTile(stats: SystemStats, modifier: Modifier) {
    val pct = stats.batteryPercent
    val color = when {
        pct <= 15 -> Color(0xFFD32F2F)
        pct <= 35 -> Color(0xFFF57C00)
        else -> Color(0xFF2E7D32)
    }
    val animatedPct by animateFloatAsState(
        targetValue = pct / 100f,
        animationSpec = tween(600),
        label = "batteryPct"
    )

    val infinite = rememberInfiniteTransition(label = "batteryPulse")
    val chargePulse by infinite.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "chargePulse"
    )

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "$pct%",
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 36.sp
                )
                Column(horizontalAlignment = Alignment.End) {
                    if (stats.batteryCharging) {
                        Text(
                            text = "⚡",
                            color = Color.White.copy(alpha = chargePulse),
                            fontSize = 20.sp
                        )
                    }
                    Text(
                        text = "%.0f°C".format(stats.batteryTempC),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                }
            }
            Column {
                Text(
                    text = "БАТАРЕЯ",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(5.dp))
                MetroProgressBar(progress = animatedPct)
            }
        }
    }
}

@Composable
private fun RamTile(stats: SystemStats, modifier: Modifier) {
    val color = Color(0xFF0078D7)
    val usedGb = stats.ramUsedMb / 1024f
    val totalGb = stats.ramTotalMb / 1024f
    val animatedProgress by animateFloatAsState(
        targetValue = stats.ramPercent / 100f,
        animationSpec = tween(600),
        label = "ramProgress"
    )

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "%.1f".format(usedGb),
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp
                )
                Text(
                    text = "/ %.0f GB".format(totalGb),
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.sp
                )
            }
            Column {
                Text(
                    text = "RAM",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                MetroProgressBar(progress = animatedProgress)
            }
        }
    }
}

@Composable
private fun StorageTile(stats: SystemStats, modifier: Modifier) {
    val color = Color(0xFF6A00FF)
    val animatedProgress by animateFloatAsState(
        targetValue = stats.storagePercent / 100f,
        animationSpec = tween(600),
        label = "storageProgress"
    )

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "%.0f".format(stats.storageUsedGb),
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp
                )
                Text(
                    text = "/ %.0f GB".format(stats.storageTotalGb),
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 10.sp
                )
            }
            Column {
                Text(
                    text = "ПАМЯТЬ",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(4.dp))
                MetroProgressBar(progress = animatedProgress)
            }
        }
    }
}

@Composable
private fun NetworkTile(stats: SystemStats, modifier: Modifier) {
    val color = Color(0xFF008272)
    val speedText = when {
        stats.networkSpeedKbps >= 1024 -> "%.1f MB/s".format(stats.networkSpeedKbps / 1024f)
        else -> "${stats.networkSpeedKbps} KB/s"
    }

    val infinite = rememberInfiniteTransition(label = "netPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "netPulse"
    )

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.White.copy(alpha = pulse))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stats.networkType,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp
                    )
                }
                Text(
                    text = speedText,
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 16.sp
                )
            }
            Text(
                text = "СЕТЬ",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 10.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun CpuTile(stats: SystemStats, modifier: Modifier) {
    val color = Color(0xFFD84315)
    val loadPercent = if (stats.cpuCores > 0) {
        ((stats.loadAvg / stats.cpuCores) * 100f).coerceIn(0f, 100f).roundToInt()
    } else 0
    val animatedProgress by animateFloatAsState(
        targetValue = loadPercent / 100f,
        animationSpec = tween(600),
        label = "cpuProgress"
    )

    MetroTileSurface(baseColor = color, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${stats.cpuCores} ЯДЕР",
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "$loadPercent%",
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp
                )
            }
            Column {
                Text(
                    text = "CPU",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(5.dp))
                MetroProgressBar(progress = animatedProgress)
            }
        }
    }
}

@Composable
private fun MetroProgressBar(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.25f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(Color.White.copy(alpha = 0.95f))
        )
    }
}

private fun metroColorFor(packageName: String): Color {
    val palette = listOf(
        Color(0xFF1BA1E2),
        Color(0xFF0078D7),
        Color(0xFF60A917),
        Color(0xFFD80073),
        Color(0xFFFA6800),
        Color(0xFF6A00FF),
        Color(0xFFE51400),
        Color(0xFF008272)
    )
    val idx = (packageName.hashCode() and 0x7fffffff) % palette.size
    return palette[idx]
}