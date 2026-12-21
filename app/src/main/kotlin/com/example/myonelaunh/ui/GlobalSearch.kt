package com.example.myonelaunh.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myonelaunh.data.AppInfo
import kotlinx.coroutines.delay

@Composable
fun GlobalSearchOverlay(
    allApps: List<AppInfo>,
    badges: Map<String, Int>,
    notificationAccessGranted: Boolean,
    accentColor: Color = Color(0xFF1BA1E2),
    isLight: Boolean = false,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchWebSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val bgColor = if (isLight) Color(0xF5E8EDF4) else Color(0xF20A0E17)
    val fieldBg = if (isLight) Color(0xFFFFFFFF) else Color(0xFF161B24)
    val textPrimary = if (isLight) Color(0xFF11151C) else Color.White
    val textSecondary = if (isLight) Color(0xFF11151C).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.45f)

    LaunchedEffect(Unit) {
        delay(180)
        runCatching { focusRequester.requestFocus() }
    }

    val filteredApps = remember(query, allApps) {
        if (query.isBlank()) emptyList()
        else allApps.filter {
            it.label.contains(query.trim(), ignoreCase = true) ||
                it.packageName.contains(query.trim(), ignoreCase = true)
        }
    }

    val trimmed = query.trim()
    val showSettings = trimmed.isNotEmpty() &&
        ("настрой".contains(trimmed, ignoreCase = true) || trimmed.lowercase().startsWith("set"))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(fieldBg)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔍", fontSize = 16.sp, color = accentColor)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Поиск приложений, команд, интернета…",
                            color = textSecondary,
                            fontSize = 15.sp
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (trimmed.isNotEmpty()) {
                                onLaunchWebSearch(trimmed)
                                onDismiss()
                            }
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "×",
                        color = textPrimary.copy(alpha = 0.75f),
                        fontSize = 20.sp,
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

            Spacer(Modifier.height(12.dp))

            if (trimmed.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Начните вводить название приложения",
                        color = textSecondary,
                        fontSize = 13.sp
                    )
                    if (!notificationAccessGranted) {
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(fieldBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onOpenNotificationSettings() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🔔", fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Включить бейджи уведомлений",
                                color = accentColor,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (showSettings) {
                        item(key = "action_settings") {
                            SearchActionRow(
                                icon = "⚙",
                                title = "Системные настройки Android",
                                subtitle = "Открыть настройки устройства",
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                onClick = {
                                    keyboard?.hide()
                                    onOpenSettings()
                                    onDismiss()
                                }
                            )
                        }
                    }

                    items(
                        items = filteredApps,
                        key = { "app_${it.packageName}/${it.activityName}" }
                    ) { app ->
                        SearchAppRow(
                            app = app,
                            badgeCount = badges[app.packageName] ?: 0,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            iconProvider = iconProvider,
                            onClick = {
                                keyboard?.hide()
                                onLaunchApp(app)
                                onDismiss()
                            }
                        )
                    }

                    if (filteredApps.isEmpty()) {
                        item(key = "empty_hint") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Приложения не найдены",
                                    color = textSecondary,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    item(key = "action_web") {
                        SearchActionRow(
                            icon = "🌐",
                            title = "Найти в интернете: «$trimmed»",
                            subtitle = "Открыть в браузере",
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            onClick = {
                                keyboard?.hide()
                                onLaunchWebSearch(trimmed)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchActionRow(
    icon: String,
    title: String,
    subtitle: String,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(textPrimary.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = icon, fontSize = 18.sp, color = textPrimary)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = textSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchAppRow(
    app: AppInfo,
    badgeCount: Int,
    textPrimary: Color,
    textSecondary: Color,
    iconProvider: @Composable (AppInfo) -> ImageBitmap?,
    onClick: () -> Unit
) {
    val icon = iconProvider(app)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = app.label,
                modifier = Modifier.size(40.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(textPrimary.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = app.label.take(1).uppercase(),
                    color = textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                color = textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = app.packageName,
                color = textSecondary,
                fontSize = 11.sp
            )
        }
        if (badgeCount > 0) {
            Spacer(Modifier.width(8.dp))
            CountBadge(count = badgeCount)
        }
    }
}