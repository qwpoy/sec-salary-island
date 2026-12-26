package com.miaoxin.island.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF06060A)
val Panel = Color(0xFF121218)
val PanelHi = Color(0xFF1B1B23)
val Accent = Color(0xFF00E6A8)
val AccentDim = Color(0xFF00B183)
val TextMain = Color(0xFFF7F7FA)
val TextDim = Color(0xFF8C8C99)

@Composable
fun MiaoXinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            onPrimary = Color(0xFF00281D),
            background = Ink,
            onBackground = TextMain,
            surface = Panel,
            onSurface = TextMain,
            surfaceVariant = PanelHi,
            onSurfaceVariant = TextDim
        ),
        content = content
    )
}
