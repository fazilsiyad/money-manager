package com.fazilsiyad.moneymanager.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF00897B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2DFDB),
    onPrimaryContainer = Color(0xFF00382F),
    secondary = Color(0xFF5C6BC0),
    secondaryContainer = Color(0xFFE0E4F7),
    tertiary = Color(0xFFFB8C00)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4DB6AC),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF00574B),
    onPrimaryContainer = Color(0xFFB2DFDB),
    secondary = Color(0xFF9FA8DA),
    secondaryContainer = Color(0xFF2F3770),
    tertiary = Color(0xFFFFB74D)
)

object AppColors {
    val Overdue = Color(0xFFE53935)
    val Upcoming = Color(0xFFFB8C00)
    val Paid = Color(0xFF43A047)
    val Saving = Color(0xFF1E88E5)
    val Expense = Color(0xFFD84343)
    val Income = Color(0xFF2E9E5B)

    val chart = listOf(
        Color(0xFF00897B), Color(0xFFFB8C00), Color(0xFF5C6BC0), Color(0xFFE53935),
        Color(0xFF8E24AA), Color(0xFF43A047), Color(0xFFFDD835), Color(0xFF6D4C41),
        Color(0xFF1E88E5), Color(0xFFD81B60), Color(0xFF00ACC1), Color(0xFF757575)
    )
}

@Composable
fun MoneyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
