package com.poe2themis.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

val LocalThemisSansFont = staticCompositionLocalOf<FontFamily?> { null }
val LocalThemisMonoFont = staticCompositionLocalOf<FontFamily> { FontFamily.Monospace }

val ThemisMonospaceFont: FontFamily
    @Composable get() = LocalThemisMonoFont.current

object ThemisColors {
    val Background = Color(0xFF0F1216)
    val Surface = Color(0xFF171C23)
    val SurfaceVariant = Color(0xFF202731)
    val Border = Color(0xFF2D3644)
    val Gold = Color(0xFFD8A84E)
    val GoldMuted = Color(0xFF8C6E34)
    val Profit = Color(0xFF3CCB7F)
    val ProfitBg = Color(0xFF163526)
    val Warning = Color(0xFFF0A742)
    val Danger = Color(0xFFE66464)
    val DangerBg = Color(0xFF3B1D1D)
    val TextPrimary = Color(0xFFEAECEF)
    val TextSecondary = Color(0xFF9AA5B4)
    // Hover / pressed feedback for interactive surfaces (web mouse).
    val Hover = Color(0xFF2A3342)
    val GoldHover = Color(0xFFD8A84E).copy(alpha = 0.28f)
    val GoldBorderHover = Color(0xFFC79A45)
}

/** Единые радиусы: карточка, компактный элемент, пилюля. */
object ThemisShapes {
    val Card = RoundedCornerShape(12.dp)
    val Surface = RoundedCornerShape(10.dp)
    val Chip = RoundedCornerShape(6.dp)
    val Pill = RoundedCornerShape(8.dp)
}

/** Единые отступы и интервалы вместо разбросанных литералов. */
object ThemisSpacing {
    val Xs = 4.dp
    val Sm = 6.dp
    val Md = 8.dp
    val Lg = 10.dp
    val Xl = 12.dp
    val Xxl = 14.dp
    val Xxxl = 16.dp
}

/** Брейкпоинты оболочки: ниже — верхняя навигация и горизонтальные чипы категорий. */
object ThemisBreakpoints {
    val CompactNav = 880.dp
    val CompactCategories = 860.dp
    val CompactBanner = 720.dp
    val Wide = 1400.dp
}

private val ThemisDarkColorScheme = darkColorScheme(
    primary = ThemisColors.Gold,
    onPrimary = Color(0xFF14110B),
    secondary = ThemisColors.Profit,
    background = ThemisColors.Background,
    onBackground = ThemisColors.TextPrimary,
    surface = ThemisColors.Surface,
    onSurface = ThemisColors.TextPrimary,
    surfaceVariant = ThemisColors.SurfaceVariant,
    onSurfaceVariant = ThemisColors.TextSecondary,
    error = ThemisColors.Danger,
    outline = ThemisColors.Border,
)

@Composable
fun ThemisTheme(content: @Composable () -> Unit) {
    val sansFont = LocalThemisSansFont.current
    val base = MaterialTheme.typography
    val typography = remember(sansFont, base) {
        if (sansFont == null) {
            base
        } else {
            Typography(
                displayLarge = base.displayLarge.copy(fontFamily = sansFont),
                displayMedium = base.displayMedium.copy(fontFamily = sansFont),
                displaySmall = base.displaySmall.copy(fontFamily = sansFont),
                headlineLarge = base.headlineLarge.copy(fontFamily = sansFont),
                headlineMedium = base.headlineMedium.copy(fontFamily = sansFont),
                headlineSmall = base.headlineSmall.copy(fontFamily = sansFont),
                titleLarge = base.titleLarge.copy(fontFamily = sansFont),
                titleMedium = base.titleMedium.copy(fontFamily = sansFont),
                titleSmall = base.titleSmall.copy(fontFamily = sansFont),
                bodyLarge = base.bodyLarge.copy(fontFamily = sansFont),
                bodyMedium = base.bodyMedium.copy(fontFamily = sansFont),
                bodySmall = base.bodySmall.copy(fontFamily = sansFont),
                labelLarge = base.labelLarge.copy(fontFamily = sansFont),
                labelMedium = base.labelMedium.copy(fontFamily = sansFont),
                labelSmall = base.labelSmall.copy(fontFamily = sansFont),
            )
        }
    }

    MaterialTheme(
        colorScheme = ThemisDarkColorScheme,
        typography = typography,
        content = content,
    )
}
