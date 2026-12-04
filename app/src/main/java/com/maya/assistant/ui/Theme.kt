package com.maya.assistant.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MayaPurple = Color(0xFF8B5CF6)
val MayaBlue = Color(0xFF38BDF8)
val MayaBg = Color(0xFF0A0614)
val MayaSurface = Color(0xFF16102A)

private val Colors = darkColorScheme(
    primary = MayaPurple,
    secondary = MayaBlue,
    background = MayaBg,
    surface = MayaSurface,
    onBackground = Color.White,
    onSurface = Color.White,
)

@Composable
fun MayaTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors) {
        Surface(color = MayaBg, contentColor = Color.White, content = content)
    }
