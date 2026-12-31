package com.example.tempo

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val Foreground = Color(0xffcccccc)
internal val Secondary = Color(0xff8a8a8a)
internal val Card = Color(0xff121212)
internal val Divider = Color(0xff292929)
internal val WinColor = Color(0xff8fbfa8)
internal val LossColor = Color(0xffc99a9a)
internal val CardBorder = BorderStroke(1.dp, Divider)

@OptIn(ExperimentalTextApi::class)
@Composable
internal fun TempoTheme(content: @Composable () -> Unit) {
    val assets = LocalContext.current.assets
    val outfit = remember(assets) {
        FontFamily(listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
            Font("outfit_variable.ttf", assets, weight = it,
                variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
        })
    }
    val base = MaterialTheme.typography
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Foreground, onPrimary = Color.Black, background = Color.Black, onBackground = Foreground,
            surface = Color.Black, onSurface = Foreground, onSurfaceVariant = Secondary,
            secondary = Secondary, secondaryContainer = Foreground, onSecondaryContainer = Color.Black,
            surfaceContainerHighest = Card, outline = Color(0xff4a4a4a), outlineVariant = Divider,
        ),
        typography = base.copy(
            headlineMedium = base.headlineMedium.copy(fontFamily = outfit, fontWeight = FontWeight.Bold),
            titleLarge = base.titleLarge.copy(fontFamily = outfit, fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontFamily = outfit, fontWeight = FontWeight.SemiBold),
            bodyLarge = base.bodyLarge.copy(fontFamily = outfit),
            bodyMedium = base.bodyMedium.copy(fontFamily = outfit),
            bodySmall = base.bodySmall.copy(fontFamily = outfit),
            labelLarge = base.labelLarge.copy(fontFamily = outfit, fontWeight = FontWeight.SemiBold),
        ),
    ) {
        Surface(color = Color.Black, contentColor = Foreground, content = content)
    }
}
