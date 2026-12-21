package com.example.myonelaunh

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.myonelaunh.data.AppInfo
import com.example.myonelaunh.data.AppRepository
import com.example.myonelaunh.data.LauncherSettings
import com.example.myonelaunh.data.LauncherSettingsStore
import com.example.myonelaunh.data.MediaRepository
import com.example.myonelaunh.data.MediaState
import com.example.myonelaunh.data.MetroAccentColors
import com.example.myonelaunh.data.QuickAccessStore
import com.example.myonelaunh.data.QuickApp
import com.example.myonelaunh.data.SystemStats
import com.example.myonelaunh.data.SystemStatsProvider
import com.example.myonelaunh.data.TileItem
import com.example.myonelaunh.data.TileSize
import com.example.myonelaunh.data.TileStore
import com.example.myonelaunh.data.TileType
import com.example.myonelaunh.data.WeatherData
import com.example.myonelaunh.data.WeatherRepository
import com.example.myonelaunh.service.NotificationBadgeState
import com.example.myonelaunh.service.isNotificationAccessGranted
import com.example.myonelaunh.ui.CountBadge
import com.example.myonelaunh.ui.FavoriteGrid
import com.example.myonelaunh.ui.FolderSheet
import com.example.myonelaunh.ui.GlobalSearchOverlay
import com.example.myonelaunh.ui.MacDock
import com.example.myonelaunh.ui.MetroTileGrid
import com.example.myonelaunh.ui.NiagaraAlphabet
import com.example.myonelaunh.ui.SettingsOverlay
import com.example.myonelaunh.ui.WidgetPickerDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private object IconCache {
    private val cache = mutableMapOf<String, ImageBitmap>()
    fun get(app: AppInfo): ImageBitmap? = cache[app.packageName + "/" + app.activityName]
    fun put(app: AppInfo, b: ImageBitmap) { cache[app.packageName + "/" + app.activityName] = b }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LauncherHome()
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherHome() {
    val context = LocalContext.current
    val repo = remember { AppRepository(context.applicationContext) }
    val mediaRepo = remember { MediaRepository(context.applicationContext) }
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }

    val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
    val appWidgetHost = remember { AppWidgetHost(context, 1024) }

    DisposableEffect(Unit) {
        runCatching { appWidgetHost.startListening() }
        mediaRepo.start()
        onDispose {
            runCatching { appWidgetHost.stopListening() }
            mediaRepo.stop()
        }
    }

    var reloadKey by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var settings by remember { mutableStateOf(LauncherSettingsStore.load(context)) }

    var allApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var sections by remember { mutableStateOf<List<Pair<Char, List<AppInfo>>>>(emptyList()) }
    var tiles by remember { mutableStateOf<List<TileItem>>(emptyList()) }
    var favorites by remember { mutableStateOf<List<QuickApp>>(emptyList()) }
    var dockApps by remember { mutableStateOf<List<QuickApp>>(emptyList()) }

    var appDialog by remember { mutableStateOf<AppInfo?>(null) }
    var tileDialog by remember { mutableStateOf<TileItem?>(null) }
    var favDialog by remember { mutableStateOf<QuickApp?>(null) }
    var dockDialog by remember { mutableStateOf<QuickApp?>(null) }
    var folderDialog by remember { mutableStateOf<TileItem?>(null) }
    var createFolderWithApp by remember { mutableStateOf<AppInfo?>(null) }
    var newFolderName by remember { mutableStateOf("Папка") }
    var renameFolderTarget by remember { mutableStateOf<TileItem?>(null) }
    var renameFolderName by remember { mutableStateOf("") }

    var showApps by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    var widgetPickerVisible by remember { mutableStateOf(false) }
    var installedWidgets by remember { mutableStateOf<List<AppWidgetProviderInfo>>(emptyList()) }
    var pendingWidgetId by remember { mutableStateOf(-1) }
    var pendingWidgetProvider by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }
    var pendingWidgetStep by remember { mutableStateOf("") }

    val badges by NotificationBadgeState.badges.collectAsState()
    val media by mediaRepo.state.collectAsState()
    var notifAccessGranted by remember { mutableStateOf(isNotificationAccessGranted(context)) }

    val weather by produceState(initialValue = WeatherData(), context) {
        while (true) {
            value = WeatherRepository.fetch()
            delay(30 * 60 * 1000L)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAccessGranted = isNotificationAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val scope = rememberCoroutineScope()
    val sheetOffset = remember { Animatable(screenHeightPx) }
    val listState = rememberLazyListState()
    val homeScroll = rememberScrollState()
    val widgetsScroll = rememberScrollState()
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 2 })

    val canScrollBackwardState = remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }

    val stats by produceSystemStats(context)
    val accent = MetroAccentColors.getOrElse(settings.accentIndex) { MetroAccentColors[0] }
    val isLight = settings.isLight

    // Launchers для обоев и бэкапа
    val pickWallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val updated = settings.copy(wallpaperUri = uri.toString())
            settings = updated
            LauncherSettingsStore.save(context, updated)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = LauncherSettingsStore.exportBackupJson(context)
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "Резервная копия сохранена", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Ошибка сохранения", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                Toast.makeText(context, "Не удалось прочитать файл", Toast.LENGTH_SHORT).show()
            } else {
                val ok = LauncherSettingsStore.importBackupJson(context, text)
                if (ok) {
                    settings = LauncherSettingsStore.load(context)
                    reloadKey++
                    Toast.makeText(context, "Настройки восстановлены", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Некорректный JSON", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val launcherHolder = remember { mutableStateOf<ActivityResultLauncher<Intent>?>(null) }

    fun launchWidgetConfigure(
        appWidgetId: Int,
        provider: AppWidgetProviderInfo,
        launcher: ActivityResultLauncher<Intent>
    ) {
        val configComponent: ComponentName? = provider.configure
        if (configComponent == null) return
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configComponent
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        runCatching { launcher.launch(intent) }
    }

    val widgetResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val id = pendingWidgetId
        val provider = pendingWidgetProvider
        val step = pendingWidgetStep
        if (id >= 0 && provider != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                if (step == "bind" && provider.configure != null) {
                    pendingWidgetStep = "configure"
                    launcherHolder.value?.let { launchWidgetConfigure(id, provider, it) }
                } else {
                    val label = runCatching {
                        provider.loadLabel(context.packageManager).toString()
                    }.getOrDefault("Виджет")
                    val defaultSize = if (provider.minWidth > 250) TileSize.S4x2 else TileSize.S2x2
                    tiles = TileStore.addWidgetTile(context, tiles, id, label, defaultSize)
                    pendingWidgetId = -1
                    pendingWidgetProvider = null
                    pendingWidgetStep = ""
                    scope.launch { pagerState.animateScrollToPage(0) }
                }
            } else {
                runCatching { appWidgetHost.deleteAppWidgetId(id) }
                pendingWidgetId = -1
                pendingWidgetProvider = null
                pendingWidgetStep = ""
            }
        }
    }

    SideEffect {
        launcherHolder.value = widgetResultLauncher
    }

    fun startAddWidget(provider: AppWidgetProviderInfo) {
        val id = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrDefault(-1)
        if (id < 0) return
        pendingWidgetId = id
        pendingWidgetProvider = provider
        pendingWidgetStep = "bind"

        val bound = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(id, provider.provider)
        }.getOrDefault(false)

        if (bound) {
            if (provider.configure != null) {
                pendingWidgetStep = "configure"
                launcherHolder.value?.let { launchWidgetConfigure(id, provider, it) }
            } else {
                val label = runCatching {
                    provider.loadLabel(context.packageManager).toString()
                }.getOrDefault("Виджет")
                val defaultSize = if (provider.minWidth > 250) TileSize.S4x2 else TileSize.S2x2
                tiles = TileStore.addWidgetTile(context, tiles, id, label, defaultSize)
                pendingWidgetId = -1
                pendingWidgetProvider = null
                pendingWidgetStep = ""
                scope.launch { pagerState.animateScrollToPage(0) }
            }
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
            }
            runCatching { launcherHolder.value?.launch(bindIntent) }.onFailure {
                runCatching { appWidgetHost.deleteAppWidgetId(id) }
                pendingWidgetId = -1
                pendingWidgetProvider = null
                pendingWidgetStep = ""
            }
        }
    }

    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = showSearch && !showSettings) { showSearch = false }
    BackHandler(enabled = showApps && !showSearch && !showSettings) { showApps = false }
    BackHandler(enabled = !showApps && !showSearch && !showSettings) {
        if (pagerState.currentPage == 0) {
            scope.launch { pagerState.animateScrollToPage(1) }
        }
    }

    LaunchedEffect(showApps) {
        if (showApps) {
            sheetOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            )
        } else {
            sheetOffset.animateTo(
                targetValue = screenHeightPx,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
        }
    }

    LaunchedEffect(reloadKey) {
        settings = LauncherSettingsStore.load(context)
        val apps = repo.loadApps()
        allApps = apps
        sections = apps
            .groupBy { it.label.firstOrNull()?.uppercaseChar() ?: '#' }
            .toSortedMap()
            .map { (l, list) -> l to list }

        val saved = TileStore.loadTiles(context)
        tiles = if (saved == null) {
            val initial = mutableListOf(
                TileItem(id = "clock", type = TileType.CLOCK, size = TileSize.S2x2, label = "Часы")
            )
            val withSys = TileStore.ensureSystemTiles(initial)
            TileStore.saveTiles(context, withSys)
            withSys
        } else {
            val withSys = TileStore.ensureSystemTiles(saved)
            if (withSys.size != saved.size) TileStore.saveTiles(context, withSys)
            withSys
        }

        favorites = QuickAccessStore.loadFavorites(context)
        dockApps = QuickAccessStore.autoFillDockIfNeeded(context, apps)
        installedWidgets = runCatching {
            appWidgetManager.getInstalledProviders()
        }.getOrDefault(emptyList())

        loading = false
    }

    val iconProvider: @Composable (AppInfo) -> ImageBitmap? = { app -> AppIconBitmap(app) }

    val widgetTiles = remember(tiles) { tiles.filter { it.type == TileType.WIDGET } }
    val homeTiles = remember(tiles) { tiles.filter { it.type != TileType.WIDGET } }
    val folderTiles = remember(tiles) { tiles.filter { it.type == TileType.FOLDER } }

    val sheetProgress = (1f - (sheetOffset.value / screenHeightPx)).coerceIn(0f, 1f)
    val sheetRendered by remember {
        derivedStateOf { showApps || sheetOffset.value < screenHeightPx - 2f }
    }

    val sheetNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && !canScrollBackwardState.value) {
                    scope.launch {
                        val newOffset = (sheetOffset.value + available.y).coerceIn(0f, screenHeightPx)
                        sheetOffset.snapTo(newOffset)
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (sheetOffset.value > 10f) {
                    if (sheetOffset.value > screenHeightPx * 0.22f || available.y > 800f) {
                        showApps = false
                    } else {
                        sheetOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (sheetOffset.value > 10f) {
                    if (sheetOffset.value > screenHeightPx * 0.22f || available.y > 800f) {
                        showApps = false
                    } else {
                        sheetOffset.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // Загрузка обоев
    val wallpaperBitmap by produceState<ImageBitmap?>(null, settings.wallpaperUri) {
        val uriStr = settings.wallpaperUri
        value = if (uriStr.isNullOrBlank()) null else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Фон: обои или градиент
        if (wallpaperBitmap != null) {
            Image(
                bitmap = wallpaperBitmap!!,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDim))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (isLight) {
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFDCE4EF), Color(0xFFB8C4D6))
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF0A0E17), Color(0xFF000000))
                            )
                        }
                    )
            )
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent)
            }
        } else {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - 0.05f * sheetProgress
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.45f * sheetProgress
                    }
            ) { page ->
                if (page == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(widgetsScroll)
                            .statusBarsPadding()
                            .padding(bottom = if (dockApps.isNotEmpty()) 130.dp else 24.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "ВИДЖЕТЫ",
                                color = if (isLight) Color(0xFF11151C) else Color.White,
                                fontWeight = FontWeight.Light,
                                fontSize = 20.sp,
                                letterSpacing = 1.5.sp
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isLight) Color(0xFF11151C).copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        installedWidgets = runCatching {
                                            appWidgetManager.getInstalledProviders()
                                        }.getOrDefault(emptyList())
                                        widgetPickerVisible = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "＋",
                                    color = accent,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Добавить",
                                    color = if (isLight) Color(0xFF11151C) else Color.White,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (widgetTiles.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Виджетов пока нет",
                                        color = if (isLight) Color(0xFF11151C).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.65f),
                                        fontSize = 16.sp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Нажмите «Добавить», чтобы выбрать виджет.\nРазмер плитки можно сменить на 4×1 или 4×2.",
                                        color = if (isLight) Color(0xFF11151C).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.4f),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            MetroTileGrid(
                                tiles = widgetTiles,
                                stats = stats,
                                weather = weather,
                                media = media,
                                badges = badges,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                iconProvider = iconProvider,
                                onTileClick = { },
                                onTileLongClick = { tile -> tileDialog = tile },
                                onTileMove = { fromId, toId ->
                                    tiles = TileStore.moveTileById(context, tiles, fromId, toId)
                                },
                                onMediaToggle = { mediaRepo.togglePlayPause() },
                                onMediaNext = { mediaRepo.next() },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(homeScroll)
                            .statusBarsPadding()
                            .padding(bottom = if (dockApps.isNotEmpty()) 130.dp else 24.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isLight) Color.White.copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.07f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isLight) Color(0xFF11151C).copy(alpha = 0.1f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .pointerInput(Unit) {
                                        var total = 0f
                                        detectVerticalDragGestures(
                                            onDragStart = { total = 0f },
                                            onVerticalDrag = { change, drag ->
                                                change.consume()
                                                total += drag
                                                if (total > 30f) {
                                                    total = 0f
                                                    showSearch = true
                                                }
                                            }
                                        )
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showSearch = true }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("🔍", fontSize = 14.sp, color = accent)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Поиск приложений и команд…",
                                        color = if (isLight) Color(0xFF11151C).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.45f),
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            Spacer(Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isLight) Color.White.copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.07f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isLight) Color(0xFF11151C).copy(alpha = 0.1f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (notifAccessGranted) {
                                            Toast.makeText(
                                                context,
                                                "Доступ к уведомлениям уже разрешён",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            openNotificationListenerSettings(context)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "🔔",
                                    color = if (isLight) Color(0xFF11151C).copy(alpha = 0.85f)
                                    else Color.White.copy(alpha = if (notifAccessGranted) 0.85f else 0.55f),
                                    fontSize = 17.sp
                                )
                                if (!notifAccessGranted) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(5.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE81123))
                                    )
                                }
                            }

                            Spacer(Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isLight) Color.White.copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.07f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isLight) Color(0xFF11151C).copy(alpha = 0.1f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        installedWidgets = runCatching {
                                            appWidgetManager.getInstalledProviders()
                                        }.getOrDefault(emptyList())
                                        widgetPickerVisible = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "＋",
                                    color = if (isLight) Color(0xFF11151C).copy(alpha = 0.85f)
                                    else Color.White.copy(alpha = 0.85f),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Light
                                )
                            }

                            Spacer(Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isLight) Color.White.copy(alpha = 0.65f)
                                        else Color.White.copy(alpha = 0.07f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isLight) Color(0xFF11151C).copy(alpha = 0.1f)
                                        else Color.White.copy(alpha = 0.08f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showSettings = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "⚙",
                                    color = if (isLight) Color(0xFF11151C).copy(alpha = 0.85f)
                                    else Color.White.copy(alpha = 0.85f),
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        MetroTileGrid(
                            tiles = homeTiles,
                            stats = stats,
                            weather = weather,
                            media = media,
                            badges = badges,
                            appWidgetHost = appWidgetHost,
                            appWidgetManager = appWidgetManager,
                            iconProvider = iconProvider,
                            onTileClick = { tile ->
                                when (tile.type) {
                                    TileType.APP -> repo.launch(
                                        AppInfo(tile.packageName, tile.activityName, tile.label)
                                    )
                                    TileType.FOLDER -> folderDialog = tile
                                    else -> { }
                                }
                            },
                            onTileLongClick = { tile -> tileDialog = tile },
                            onTileMove = { fromId, toId ->
                                tiles = TileStore.moveTileById(context, tiles, fromId, toId)
                            },
                            onMediaToggle = { mediaRepo.togglePlayPause() },
                            onMediaNext = { mediaRepo.next() },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )

                        Spacer(Modifier.height(16.dp))

                        if (favorites.isNotEmpty()) {
                            Text(
                                text = "ИЗБРАННОЕ",
                                color = if (isLight) Color(0xFF11151C).copy(alpha = 0.65f)
                                else Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                letterSpacing = 1.5.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                            )
                            FavoriteGrid(
                                favorites = favorites,
                                badges = badges,
                                labelColor = if (isLight) Color(0xFF11151C) else Color.White,
                                iconProvider = iconProvider,
                                onClick = { repo.launch(AppInfo(it.packageName, it.activityName, it.label)) },
                                onLongClick = { favDialog = it },
                                onMove = { from, to ->
                                    favorites = QuickAccessStore.moveFavorite(context, from, to)
                                },
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        SwipeUpHint(
                            isLight = isLight,
                            accent = accent,
                            onOpen = { showApps = true }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (dockApps.isNotEmpty()) 86.dp else 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (pageIndex in 0 until 2) {
                    val selected = pagerState.currentPage == pageIndex
                    Box(
                        modifier = Modifier
                            .size(if (selected) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) accent
                                else if (isLight) Color(0xFF11151C).copy(alpha = 0.3f)
                                else Color.White.copy(alpha = 0.35f)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                scope.launch { pagerState.animateScrollToPage(pageIndex) }
                            }
                    )
                }
            }
        }

        if (!loading && dockApps.isNotEmpty()) {
            MacDock(
                apps = dockApps,
                badges = badges,
                iconProvider = iconProvider,
                onClick = { repo.launch(AppInfo(it.packageName, it.activityName, it.label)) },
                onLongClick = { dockDialog = it },
                onMove = { from, to ->
                    dockApps = QuickAccessStore.moveDock(context, from, to)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onVerticalDrag = { change, drag ->
                                total += drag
                                if (total < -30f) {
                                    total = 0f
                                    showApps = true
                                }
                            }
                        )
                    }
            )
        }

        if (sheetProgress > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f * sheetProgress))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showApps = false }
            )
        }

        if (sheetRendered) {
            AppListSheet(
                sections = sections,
                badges = badges,
                accent = accent,
                listState = listState,
                nestedScrollConnection = sheetNestedScroll,
                offsetPx = { sheetOffset.value.roundToInt() },
                onHeaderDrag = { dragAmount ->
                    scope.launch {
                        val newOffset = (sheetOffset.value + dragAmount).coerceIn(0f, screenHeightPx)
                        sheetOffset.snapTo(newOffset)
                    }
                },
                onHeaderDragEnd = {
                    scope.launch {
                        if (sheetOffset.value > screenHeightPx * 0.22f) {
                            showApps = false
                        } else {
                            sheetOffset.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                    }
                },
                iconProvider = iconProvider,
                onAppClick = { app ->
                    showApps = false
                    repo.launch(app)
                },
                onAppLongClick = { app -> appDialog = app },
                onOpenGlobalSearch = {
                    showApps = false
                    showSearch = true
                },
                onOpenWebSearch = { query ->
                    launchWebSearch(context, query)
                },
                onOpenSettings = {
                    launchAndroidSettings(context)
                },
                onClose = { showApps = false }
            )
        }

        if (showSearch) {
            GlobalSearchOverlay(
                allApps = allApps,
                badges = badges,
                notificationAccessGranted = notifAccessGranted,
                accentColor = accent,
                isLight = isLight,
                iconProvider = iconProvider,
                onDismiss = { showSearch = false },
                onLaunchApp = { app -> repo.launch(app) },
                onLaunchWebSearch = { query -> launchWebSearch(context, query) },
                onOpenSettings = { launchAndroidSettings(context) },
                onOpenNotificationSettings = { openNotificationListenerSettings(context) }
            )
        }

        if (showSettings) {
            SettingsOverlay(
                settings = settings,
                notificationAccessGranted = notifAccessGranted,
                onSettingsChange = { updated ->
                    settings = updated
                    LauncherSettingsStore.save(context, updated)
                },
                onPickWallpaper = {
                    runCatching { pickWallpaperLauncher.launch(arrayOf("image/*")) }
                },
                onClearWallpaper = {
                    val updated = settings.copy(wallpaperUri = null)
                    settings = updated
                    LauncherSettingsStore.save(context, updated)
                },
                onResetLayout = {
                    LauncherSettingsStore.resetLayout(context)
                    reloadKey++
                    Toast.makeText(context, "Раскладка сброшена", Toast.LENGTH_SHORT).show()
                },
                onExportBackup = {
                    runCatching { exportBackupLauncher.launch("myonelauncher_backup.json") }
                },
                onImportBackup = {
                    runCatching { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                },
                onOpenNotificationSettings = {
                    openNotificationListenerSettings(context)
                },
                onDismiss = { showSettings = false }
            )
        }

        if (widgetPickerVisible) {
            WidgetPickerDialog(
                providers = installedWidgets,
                onDismiss = { widgetPickerVisible = false },
                onSelect = { provider ->
                    widgetPickerVisible = false
                    startAddWidget(provider)
                }
            )
        }

        folderDialog?.let { folder ->
            val fresh = tiles.firstOrNull { it.id == folder.id } ?: folder
            FolderSheet(
                folder = fresh,
                iconProvider = iconProvider,
                onAppClick = { app ->
                    folderDialog = null
                    repo.launch(app)
                },
                onAppRemove = { app ->
                    tiles = TileStore.removeAppFromFolder(context, tiles, fresh.id, app)
                    folderDialog = tiles.firstOrNull { it.id == fresh.id } ?: fresh
                },
                onRename = {
                    renameFolderTarget = fresh
                    renameFolderName = fresh.label
                    folderDialog = null
                },
                onDismiss = { folderDialog = null }
            )
        }
    }

    appDialog?.let { app ->
        val favExists = favorites.any { it.packageName == app.packageName && it.activityName == app.activityName }
        val dockExists = dockApps.any { it.packageName == app.packageName && it.activityName == app.activityName }
        val tileExists = tiles.any {
            it.type == TileType.APP &&
                it.packageName == app.packageName &&
                it.activityName == app.activityName
        }
        AlertDialog(
            onDismissRequest = { appDialog = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(app.label) },
            text = {
                Column {
                    Text("Плитка на старт:")
                    Spacer(Modifier.height(4.dp))
                    Row {
                        TextButton(onClick = {
                            tiles = TileStore.upsertAppTile(context, tiles, app, TileSize.S1x1)
                            appDialog = null
                        }) { Text("1×1", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.upsertAppTile(context, tiles, app, TileSize.S2x1)
                            appDialog = null
                        }) { Text("2×1", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.upsertAppTile(context, tiles, app, TileSize.S2x2)
                            appDialog = null
                        }) { Text("2×2", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.upsertAppTile(context, tiles, app, TileSize.S4x1)
                            appDialog = null
                        }) { Text("4×1", color = accent) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Быстрый доступ:")
                    Spacer(Modifier.height(4.dp))
                    Row {
                        if (favExists) {
                            TextButton(onClick = {
                                favorites = QuickAccessStore.removeFavorite(
                                    context, QuickApp(app.packageName, app.activityName, app.label)
                                )
                                appDialog = null
                            }) { Text("Из избранного", color = Color(0xFFFF6B6B)) }
                        } else if (favorites.size < QuickAccessStore.MAX_FAVORITES) {
                            TextButton(onClick = {
                                favorites = QuickAccessStore.addFavorite(context, app)
                                appDialog = null
                            }) { Text("В избранное", color = Color(0xFF60A917)) }
                        }
                        if (dockExists) {
                            TextButton(onClick = {
                                dockApps = QuickAccessStore.removeDock(
                                    context, QuickApp(app.packageName, app.activityName, app.label)
                                )
                                appDialog = null
                            }) { Text("Из дока", color = Color(0xFFFF6B6B)) }
                        } else if (dockApps.size < QuickAccessStore.MAX_DOCK) {
                            TextButton(onClick = {
                                dockApps = QuickAccessStore.addDock(context, app)
                                appDialog = null
                            }) { Text("В док", color = Color(0xFF60A917)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("В папку:")
                    Spacer(Modifier.height(4.dp))
                    Row {
                        if (folderTiles.isNotEmpty()) {
                            TextButton(onClick = {
                                val f = folderTiles.first()
                                tiles = TileStore.addAppToFolder(context, tiles, f.id, app)
                                appDialog = null
                            }) { Text(folderTiles.first().label, color = accent) }
                        }
                        TextButton(onClick = {
                            createFolderWithApp = app
                            newFolderName = "Папка"
                            appDialog = null
                        }) { Text("Новая папка", color = Color(0xFF60A917)) }
                    }
                    if (tileExists) {
                        TextButton(onClick = {
                            tiles = TileStore.removeTile(context, tiles, TileStore.appTileId(app))
                            appDialog = null
                        }) { Text("Убрать плитку", color = Color(0xFFFF6B6B)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { appDialog = null }) {
                    Text("Закрыть", color = Color.White)
                }
            }
        )
    }

    createFolderWithApp?.let { app ->
        AlertDialog(
            onDismissRequest = { createFolderWithApp = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Новая папка") },
            text = {
                Column {
                    Text("Название папки:")
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = newFolderName,
                            onValueChange = { newFolderName = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                            cursorBrush = SolidColor(accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    tiles = TileStore.createFolder(
                        context,
                        tiles,
                        newFolderName.ifBlank { "Папка" },
                        listOf(app)
                    )
                    createFolderWithApp = null
                }) { Text("Создать", color = Color(0xFF60A917)) }
            },
            dismissButton = {
                TextButton(onClick = { createFolderWithApp = null }) {
                    Text("Отмена", color = Color.White)
                }
            }
        )
    }

    renameFolderTarget?.let { folder ->
        AlertDialog(
            onDismissRequest = { renameFolderTarget = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text("Переименовать папку") },
            text = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = renameFolderName,
                        onValueChange = { renameFolderName = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    tiles = TileStore.renameFolder(context, tiles, folder.id, renameFolderName)
                    renameFolderTarget = null
                }) { Text("Сохранить", color = Color(0xFF60A917)) }
            },
            dismissButton = {
                TextButton(onClick = { renameFolderTarget = null }) {
                    Text("Отмена", color = Color.White)
                }
            }
        )
    }

    tileDialog?.let { tile ->
        AlertDialog(
            onDismissRequest = { tileDialog = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(tileTitle(tile)) },
            text = {
                Column {
                    Text("Размер плитки:")
                    Spacer(Modifier.height(8.dp))
                    Row {
                        TextButton(onClick = {
                            tiles = TileStore.updateTileSize(context, tiles, tile.id, TileSize.S1x1)
                            tileDialog = null
                        }) { Text("1×1", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.updateTileSize(context, tiles, tile.id, TileSize.S2x1)
                            tileDialog = null
                        }) { Text("2×1", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.updateTileSize(context, tiles, tile.id, TileSize.S2x2)
                            tileDialog = null
                        }) { Text("2×2", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.updateTileSize(context, tiles, tile.id, TileSize.S4x1)
                            tileDialog = null
                        }) { Text("4×1", color = accent) }
                        TextButton(onClick = {
                            tiles = TileStore.updateTileSize(context, tiles, tile.id, TileSize.S4x2)
                            tileDialog = null
                        }) { Text("4×2", color = accent) }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Совет: зажмите плитку и перетащите, чтобы изменить порядок",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp
                    )
                    if (tile.type == TileType.APP || tile.type == TileType.WIDGET ||
                        tile.type == TileType.FOLDER || tile.type == TileType.WEATHER ||
                        tile.type == TileType.MEDIA
                    ) {
                        TextButton(onClick = {
                            if (tile.type == TileType.WIDGET && tile.appWidgetId >= 0) {
                                runCatching { appWidgetHost.deleteAppWidgetId(tile.appWidgetId) }
                            }
                            tiles = TileStore.removeTile(context, tiles, tile.id)
                            tileDialog = null
                        }) { Text("Убрать плитку", color = Color(0xFFFF6B6B)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { tileDialog = null }) {
                    Text("Закрыть", color = Color.White)
                }
            }
        )
    }

    favDialog?.let { app ->
        val dockExists = dockApps.any { it.packageName == app.packageName && it.activityName == app.activityName }
        AlertDialog(
            onDismissRequest = { favDialog = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(app.label) },
            text = {
                Column {
                    TextButton(onClick = {
                        favorites = QuickAccessStore.removeFavorite(context, app)
                        favDialog = null
                    }) { Text("Убрать из избранного", color = Color(0xFFFF6B6B)) }
                    if (!dockExists && dockApps.size < QuickAccessStore.MAX_DOCK) {
                        TextButton(onClick = {
                            dockApps = QuickAccessStore.addDock(context, app)
                            favDialog = null
                        }) { Text("В док", color = Color(0xFF60A917)) }
                    } else if (dockExists) {
                        TextButton(onClick = {
                            dockApps = QuickAccessStore.removeDock(context, app)
                            favDialog = null
                        }) { Text("Убрать из дока", color = Color(0xFFFF6B6B)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { favDialog = null }) {
                    Text("Закрыть", color = Color.White)
                }
            }
        )
    }

    dockDialog?.let { app ->
        val favExists = favorites.any { it.packageName == app.packageName && it.activityName == app.activityName }
        AlertDialog(
            onDismissRequest = { dockDialog = null },
            containerColor = Color(0xFF161616),
            titleContentColor = Color.White,
            textContentColor = Color.White.copy(alpha = 0.85f),
            title = { Text(app.label) },
            text = {
                Column {
                    TextButton(onClick = {
                        dockApps = QuickAccessStore.removeDock(context, app)
                        dockDialog = null
                    }) { Text("Убрать из дока", color = Color(0xFFFF6B6B)) }
                    if (favExists) {
                        TextButton(onClick = {
                            favorites = QuickAccessStore.removeFavorite(context, app)
                            dockDialog = null
                        }) { Text("Убрать из избранного", color = Color(0xFFFF6B6B)) }
                    } else if (favorites.size < QuickAccessStore.MAX_FAVORITES) {
                        TextButton(onClick = {
                            favorites = QuickAccessStore.addFavorite(context, app)
                            dockDialog = null
                        }) { Text("В избранное", color = Color(0xFF60A917)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dockDialog = null }) {
                    Text("Закрыть", color = Color.White)
                }
            }
        )
    }
}

private fun launchWebSearch(context: Context, query: String) {
    runCatching {
        val url = "https://www.google.com/search?q=" + Uri.encode(query)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

private fun launchAndroidSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

private fun openNotificationListenerSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}

@Composable
private fun SwipeUpHint(
    isLight: Boolean,
    accent: Color,
    onOpen: () -> Unit
) {
    val baseColor = if (isLight) Color(0xFF11151C) else Color.White
    val infinite = rememberInfiniteTransition(label = "swipeHint")
    val arrowOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowOffset"
    )
    val arrowAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onVerticalDrag = { change, drag ->
                        change.consume()
                        total += drag
                        if (total < -28f) {
                            total = 0f
                            onOpen()
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onOpen() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "▲",
                color = accent.copy(alpha = arrowAlpha),
                fontSize = 14.sp,
                modifier = Modifier.graphicsLayer { translationY = arrowOffset }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "ВСЕ ПРИЛОЖЕНИЯ",
                color = baseColor.copy(alpha = 0.6f),
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun AppListSheet(
    sections: List<Pair<Char, List<AppInfo>>>,
    badges: Map<String, Int>,
    accent: Color,
    listState: androidx.compose.foundation.lazy.LazyListState,
    nestedScrollConnection: NestedScrollConnection,
    offsetPx: () -> Int,
    onHeaderDrag: (Float) -> Unit,
    onHeaderDragEnd: () -> Unit,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onAppClick: (AppInfo) -> Unit,
    onAppLongClick: (AppInfo) -> Unit,
    onOpenGlobalSearch: () -> Unit,
    onOpenWebSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val filteredSections = remember(query, sections) {
        if (query.isBlank()) sections
        else {
            val q = query.trim()
            sections.mapNotNull { (letter, apps) ->
                val filtered = apps.filter {
                    it.label.contains(q, ignoreCase = true) ||
                        it.packageName.contains(q, ignoreCase = true)
                }
                if (filtered.isEmpty()) null else letter to filtered
            }
        }
    }

    val letterToIndex = remember(filteredSections) {
        var idx = 0
        val map = mutableMapOf<Char, Int>()
        filteredSections.forEach { (letter, apps) ->
            map[letter] = idx
            idx += 1 + apps.size
        }
        map
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(0, offsetPx()) }
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(Color(0xFF101216))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            )
            .navigationBarsPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, drag ->
                                change.consume()
                                onHeaderDrag(drag)
                            },
                            onDragEnd = { onHeaderDragEnd() },
                            onDragCancel = { onHeaderDragEnd() }
                        )
                    }
                    .padding(top = 10.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.28f))
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "ПРИЛОЖЕНИЯ",
                        color = Color.White,
                        fontWeight = FontWeight.Light,
                        fontSize = 20.sp,
                        letterSpacing = 1.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "🔍",
                            fontSize = 18.sp,
                            color = accent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onOpenGlobalSearch() }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "×",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Light,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onClose() }
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔍", fontSize = 13.sp, color = accent)
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Фильтр по приложениям…",
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 14.sp
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Text(
                        text = "×",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 18.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { query = "" }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Box(Modifier.fillMaxSize()) {
                if (filteredSections.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Ничего не найдено",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            TextButton(onClick = { onOpenWebSearch(query) }) {
                                Text("Найти в интернете", color = accent)
                            }
                            val showSettings = query.contains("настр", ignoreCase = true)
                            if (showSettings) {
                                TextButton(onClick = { onOpenSettings() }) {
                                    Text("Настройки Android", color = Color(0xFF60A917))
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(nestedScrollConnection),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        filteredSections.forEach { (letter, apps) ->
                            item(key = "hdr_$letter") {
                                Text(
                                    text = letter.toString(),
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                )
                            }
                            items(
                                items = apps,
                                key = { it.packageName + "/" + it.activityName }
                            ) { app ->
                                AppRow(
                                    app = app,
                                    badgeCount = badges[app.packageName] ?: 0,
                                    iconProvider = iconProvider,
                                    onClick = { onAppClick(app) },
                                    onLongClick = { onAppLongClick(app) }
                                )
                            }
                        }
                    }

                    if (filteredSections.size >= 2) {
                        NiagaraAlphabet(
                            sections = filteredSections,
                            listState = listState,
                            letterToIndex = letterToIndex,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .fillMaxHeight()
                                .padding(top = 24.dp, bottom = 24.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppInfo,
    badgeCount: Int,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val icon = iconProvider(app)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(start = 20.dp, top = 10.dp, end = 36.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.label,
                modifier = Modifier.size(42.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = Color.White.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = app.label,
            color = Color.White,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f)
        )
        if (badgeCount > 0) {
            Spacer(Modifier.width(8.dp))
            CountBadge(count = badgeCount)
        }
    }
}

@Composable
private fun AppIconBitmap(app: AppInfo): ImageBitmap? {
    val context = LocalContext.current
    var icon by remember(app.packageName, app.activityName) { mutableStateOf(IconCache.get(app)) }
    LaunchedEffect(app.packageName, app.activityName) {
        if (icon == null) {
            val loaded = withContext(Dispatchers.IO) { loadAppIcon(context, app) }
            if (loaded != null) {
                IconCache.put(app, loaded)
                icon = loaded
            }
        }
    }
    return icon
}

private fun loadAppIcon(context: Context, app: AppInfo): ImageBitmap? = runCatching {
    val la = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    val info = la.getActivityList(app.packageName, Process.myUserHandle())
        .firstOrNull { it.name == app.activityName } ?: return@runCatching null
    val d = info.getIcon(0) ?: return@runCatching null
    d.toBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

@Composable
private fun produceSystemStats(context: Context): State<SystemStats> {
    return produceState(initialValue = SystemStats(), context) {
        while (true) {
            value = SystemStatsProvider.read(context)
            delay(2000)
        }
    }
}

private fun tileTitle(tile: TileItem): String = when (tile.type) {
    TileType.CLOCK -> "Часы"
    TileType.BATTERY -> "Батарея"
    TileType.RAM -> "RAM"
    TileType.STORAGE -> "Память"
    TileType.NETWORK -> "Сеть"
    TileType.CPU -> "CPU"
    TileType.WIDGET -> tile.label.ifBlank { "Виджет" }
    TileType.FOLDER -> tile.label.ifBlank { "Папка" }
    TileType.WEATHER -> "Погода"
    TileType.MEDIA -> "Медиа"
    TileType.APP -> tile.label
}