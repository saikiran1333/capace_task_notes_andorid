package com.capace.notepad.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val lightTints = listOf(
    Color(0xFFFFE8D6), Color(0xFFDFF5E3), Color(0xFFE3E8FF), Color(0xFFFDE2EC),
    Color(0xFFFFF4C7), Color(0xFFDCF2F7), Color(0xFFEDE3FF)
)

private val darkTints = listOf(
    Color(0xFF4A3426), Color(0xFF233B2A), Color(0xFF2A3157), Color(0xFF4A2635),
    Color(0xFF4A4020), Color(0xFF1F3D44), Color(0xFF3A2D52)
)

private val dotColors = listOf(
    Color(0xFFF28C38), Color(0xFF3DB35C), Color(0xFF5B6CF0), Color(0xFFE5508A),
    Color(0xFFE0B21B), Color(0xFF26A7C4), Color(0xFF9363E8)
)

// each category gets its own soft card color, notes without one stay neutral
@Composable
fun categoryCardColor(categoryId: Long?): Color {
    if (categoryId == null) return MaterialTheme.colorScheme.surfaceContainerHigh
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tints = if (isDark) darkTints else lightTints
    return tints[(categoryId % tints.size).toInt()]
}

fun categoryDotColor(categoryId: Long): Color = dotColors[(categoryId % dotColors.size).toInt()]
