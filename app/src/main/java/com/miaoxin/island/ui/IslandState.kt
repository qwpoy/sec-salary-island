package com.miaoxin.island.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.miaoxin.island.data.SalaryConfig

/**
 * 悬浮窗与界面共享的实时状态。Compose 直接读取这些 SnapshotState，
 * 跳过跨进程 / 广播，改动后立即重绘。
 */
class IslandState {
    var config by mutableStateOf(SalaryConfig())
    var nowSec by mutableStateOf(0.0)
    var expanded by mutableStateOf(false)
    var scale by mutableStateOf(1f)
}
