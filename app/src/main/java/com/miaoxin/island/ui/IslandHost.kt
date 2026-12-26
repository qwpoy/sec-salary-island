package com.miaoxin.island.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 悬浮窗内的岛：点一下展开 / 收起，拖动改位置，展开 8 秒后自动收起。
 */
@Composable
fun IslandHost(
    state: IslandState,
    onDragBy: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // 展开后自动收起
    LaunchedEffect(state.expanded) {
        if (state.expanded) {
            delay(8_000)
            state.expanded = false
        }
    }

    Box(
        modifier = Modifier
            .padding(10.dp)
            .pointerInput(Unit) {
                detectTapGestures {
                    state.expanded = !state.expanded
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() }
                ) { change, dragAmount ->
                    change.consume()
                    onDragBy(dragAmount.y)
                }
            }
    ) {
        IslandCard(
            config = state.config,
            nowSecondOfDay = state.nowSec,
            expanded = state.expanded
        )
    }
}
