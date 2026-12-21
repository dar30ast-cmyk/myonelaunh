package com.example.myonelaunh.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myonelaunh.data.LauncherSettings
import com.example.myonelaunh.data.MetroAccentColors

@Composable
fun SettingsOverlay(
    settings: LauncherSettings,
    notificationAccessGranted: Boolean,
    onSettingsChange: (LauncherSettings) -> Unit,
    onPickWallpaper: () -> Unit,
    onClearWallpaper: () -> Unit,
    onResetLayout: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val accent = MetroAccentColors.getOrElse(settings.accentIndex) { MetroAccentColors[0] }
    val bg = Color(0xFA0A0E17)
    val card = Color(0xFF141924)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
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
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "НАСТРОЙКИ",
                    color = Color.White,
                    fontWeight = FontWeight.Light,
                    fontSize = 20.sp,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "×",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 26.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onDismiss() }
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Тема
                SectionCard(title = "Тема оформления", cardColor = card) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModeChip(
                            label = "Тёмная",
                            selected = settings.themeMode == "DARK",
                            accent = accent,
                            onClick = { onSettingsChange(settings.copy(themeMode = "DARK")) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeChip(
                            label = "Светлая",
                            selected = settings.themeMode == "LIGHT",
                            accent = accent,
                            onClick = { onSettingsChange(settings.copy(themeMode = "LIGHT")) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Акцент
                SectionCard(title = "Акцентный цвет Metro", cardColor = card) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetroAccentColors.forEachIndexed { index, color ->
                            val selected = settings.accentIndex == index
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        onSettingsChange(settings.copy(accentIndex = index))
                                    }
                            )
                        }
                    }
                }

                // Обои
                SectionCard(title = "Обои рабочего стола", cardColor = card) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActionChip(
                                label = "Выбрать из памяти",
                                accent = accent,
                                onClick = onPickWallpaper,
                                modifier = Modifier.weight(1f)
                            )
                            if (!settings.wallpaperUri.isNullOrBlank()) {
                                ActionChip(
                                    label = "Сбросить",
                                    accent = Color(0xFFE81123),
                                    onClick = onClearWallpaper,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Text(
                            text = "Затемнение фона: ${(settings.wallpaperDim * 100).toInt()}%",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 13.sp
                        )
                        Slider(
                            value = settings.wallpaperDim,
                            onValueChange = { onSettingsChange(settings.copy(wallpaperDim = it)) },
                            valueRange = 0f..0.75f,
                            colors = SliderDefaults.colors(
                                thumbColor = accent,
                                activeTrackColor = accent
                            )
                        )
                    }
                }

                // Уведомления
                SectionCard(title = "Бейджи уведомлений", cardColor = card) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (notificationAccessGranted) "Доступ разрешён" else "Доступ не выдан",
                            color = if (notificationAccessGranted) Color(0xFF60A917) else Color(0xFFFF6B6B),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        ActionChip(
                            label = "Настроить",
                            accent = accent,
                            onClick = onOpenNotificationSettings
                        )
                    }
                }

                // Раскладка
                SectionCard(title = "Рабочий стол", cardColor = card) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ActionChip(
                            label = "Сбросить раскладку",
                            accent = Color(0xFFFF6B6B),
                            onClick = onResetLayout,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Бэкап
                SectionCard(title = "Резервная копия", cardColor = card) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Сохраняет плитки, папки, избранное, док, обои и тему в один JSON-файл.",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ActionChip(
                                label = "Экспорт JSON",
                                accent = accent,
                                onClick = onExportBackup,
                                modifier = Modifier.weight(1f)
                            )
                            ActionChip(
                                label = "Импорт JSON",
                                accent = Color(0xFF60A917),
                                onClick = onImportBackup,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    cardColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp
        )
        content()
    }
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
            .border(
                width = 1.dp,
                color = if (selected) accent else Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.75f),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun ActionChip(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}