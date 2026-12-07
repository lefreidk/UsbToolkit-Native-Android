package com.lefreidkhalil.usbtoolkit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object UsbColors {
    val Bg = Color(0xFF0B0F12)
    val Surface = Color(0xFF12191F)
    val Surface2 = Color(0xFF182129)
    val Surface3 = Color(0xFF202B34)
    val Line = Color(0xFF293640)
    val Text = Color(0xFFF0F4F6)
    val Muted = Color(0xFF8795A1)
    val Lime = Color(0xFFC1F477)
    val LimeDarkText = Color(0xFF18210F)
    val LimeContainer = Color(0xFF202C25)
    val Blue = Color(0xFF8BBCFF)
    val BlueContainer = Color(0xFF1D2B3A)
    val Amber = Color(0xFFE7BD79)
    val Red = Color(0xFFF08080)
    val NavBg = Color(0xFF10161C)
}

private val UsbDarkScheme = darkColorScheme(
    primary = UsbColors.Lime,
    onPrimary = UsbColors.LimeDarkText,
    secondary = UsbColors.Blue,
    background = UsbColors.Bg,
    onBackground = UsbColors.Text,
    surface = UsbColors.Surface,
    onSurface = UsbColors.Text,
    surfaceVariant = UsbColors.Surface2,
    onSurfaceVariant = UsbColors.Muted,
    outline = UsbColors.Line,
    error = UsbColors.Red
)

@Composable
fun UsbToolkitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UsbDarkScheme,
        content = content
    )
}
