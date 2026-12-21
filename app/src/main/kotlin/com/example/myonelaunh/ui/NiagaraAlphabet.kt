package com.example.myonelaunh.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun NiagaraAlphabet(
    sections: List<Pair<Char, List<com.example.myonelaunh.data.AppInfo>>>,
    listState: LazyListState,
    letterToIndex: Map<Char, Int>,
    modifier: Modifier = Modifier
) {
    if (sections.isEmpty()) return

    val scope = rememberCoroutineScope()
    val letters = remember(sections) { sections.map { it.first } }
    var containerHeight by remember { mutableStateOf(0) }
    var activeLetter by remember { mutableStateOf<Char?>(null) }
    var isDragging by remember { mutableStateOf(false) }

    val bubbleScale by animateFloatAsState(
        targetValue = if (activeLetter != null && isDragging) 1f else 0.4f,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "niagaraScale"
    )
    val bubbleAlpha by animateFloatAsState(
        targetValue = if (activeLetter != null && isDragging) 1f else 0f,
        animationSpec = tween(160),
        label = "niagaraAlpha"
    )

    // Адаптивный размер шрифта: чем больше букв, тем мельче
    val fontSize = when {
        letters.size > 60 -> 5.sp
        letters.size > 45 -> 6.sp
        letters.size > 30 -> 7.sp
        letters.size > 20 -> 8.sp
        else -> 9.sp
    }

    fun letterAtY(y: Float): Char? {
        if (containerHeight <= 0 || letters.isEmpty()) return null
        val ratio = (y / containerHeight).coerceIn(0f, 0.9999f)
        val idx = (ratio * letters.size).toInt().coerceIn(0, letters.size - 1)
        return letters[idx]
    }

    fun jumpTo(letter: Char, smooth: Boolean) {
        val target = letterToIndex[letter] ?: return
        scope.launch {
            if (smooth) {
                listState.animateScrollToItem(target)
            } else {
                listState.scrollToItem(target)
            }
        }
    }

    Box(modifier = modifier.fillMaxHeight()) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp, top = 16.dp, bottom = 16.dp)
                .fillMaxHeight()
                .onSizeChanged { containerHeight = it.height }
                .pointerInput(letters, containerHeight) {
                    detectTapGestures { offset ->
                        val l = letterAtY(offset.y) ?: return@detectTapGestures
                        activeLetter = l
                        isDragging = false
                        jumpTo(l, smooth = true)
                    }
                }
                .pointerInput(letters, containerHeight) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val l = letterAtY(offset.y)
                            if (l != null) {
                                activeLetter = l
                                jumpTo(l, smooth = false)
                            }
                        },
                        onVerticalDrag = { change, _ ->
                            isDragging = true
                            val l = letterAtY(change.position.y)
                            if (l != null && l != activeLetter) {
                                activeLetter = l
                                jumpTo(l, smooth = false)
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
                .padding(vertical = 4.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            letters.forEachIndexed { idx, letter ->
                val startIndex = letterToIndex[letter] ?: 0
                val nextStart = letters.getOrNull(idx + 1)?.let { letterToIndex[it] } ?: Int.MAX_VALUE
                val isCurrent = listState.firstVisibleItemIndex >= startIndex &&
                    listState.firstVisibleItemIndex < nextStart

                Text(
                    text = letter.toString(),
                    color = when {
                        activeLetter == letter -> Color(0xFF1BA1E2)
                        isCurrent -> Color.White.copy(alpha = 0.85f)
                        else -> Color.White.copy(alpha = 0.4f)
                    },
                    fontSize = fontSize,
                    fontWeight = if (activeLetter == letter) FontWeight.Bold else FontWeight.SemiBold
                )
            }
        }

        if (activeLetter != null && bubbleAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = (-48).dp)
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = bubbleScale
                        scaleY = bubbleScale
                        alpha = bubbleAlpha
                    }
                    .clip(CircleShape)
                    .background(Color(0xFF161B24))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeLetter.toString(),
                    color = Color(0xFF1BA1E2),
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp
                )
            }
        }
    }
}