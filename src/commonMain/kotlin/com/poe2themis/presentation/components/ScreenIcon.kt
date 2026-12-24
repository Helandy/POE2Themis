package com.poe2themis.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.poe2themis.presentation.i18n.LocalThemisStrings
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisShapes
import com.poe2themis.presentation.viewmodel.ThemisScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Векторная иконка раздела, нарисованная на Canvas (Material Icons в проекте нет):
 * тренд для рынка, слои для лиг механик, пульс для аномалий, часы для истории,
 * шестерёнка для настроек.
 */
@Composable
internal fun ScreenIcon(screen: ThemisScreen, color: Color, sizeDp: Int = 22) {
    Canvas(modifier = Modifier.size(sizeDp.dp).testTag("screen_icon_${screen.name.lowercase()}")) {
        val s = size.minDimension
        val w = s * 0.09f
        val strokeStyle = Stroke(width = w, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (screen) {
            ThemisScreen.RECOMMENDATIONS -> {
                val p = Path().apply {
                    moveTo(s * 0.1f, s * 0.75f)
                    lineTo(s * 0.35f, s * 0.5f)
                    lineTo(s * 0.55f, s * 0.65f)
                    lineTo(s * 0.9f, s * 0.25f)
                }
                drawPath(p, color, style = strokeStyle)
                drawLine(color, Offset(s * 0.9f, s * 0.25f), Offset(s * 0.68f, s * 0.25f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.9f, s * 0.25f), Offset(s * 0.9f, s * 0.47f), w, StrokeCap.Round)
            }
            ThemisScreen.LEAGUE_MECHANICS -> {
                val top = s * 0.32f
                val h = s * 0.16f
                drawLine(color, Offset(s * 0.12f, top), Offset(s * 0.5f, top - h), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.5f, top - h), Offset(s * 0.88f, top), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.88f, top), Offset(s * 0.5f, top + h), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.5f, top + h), Offset(s * 0.12f, top), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.12f, top + h * 1.6f), Offset(s * 0.5f, top + h * 0.6f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.5f, top + h * 0.6f), Offset(s * 0.88f, top + h * 1.6f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.88f, top + h * 1.6f), Offset(s * 0.5f, top + h * 2.6f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.5f, top + h * 2.6f), Offset(s * 0.12f, top + h * 1.6f), w, StrokeCap.Round)
            }
            ThemisScreen.ANALYTICS -> {
                val p = Path().apply {
                    moveTo(s * 0.08f, s * 0.55f)
                    lineTo(s * 0.3f, s * 0.55f)
                    lineTo(s * 0.42f, s * 0.25f)
                    lineTo(s * 0.58f, s * 0.8f)
                    lineTo(s * 0.68f, s * 0.55f)
                    lineTo(s * 0.92f, s * 0.55f)
                }
                drawPath(p, color, style = strokeStyle)
            }
            ThemisScreen.HISTORY -> {
                drawCircle(color, radius = s * 0.4f, style = strokeStyle)
                drawLine(color, Offset(s * 0.5f, s * 0.5f), Offset(s * 0.5f, s * 0.28f), w, StrokeCap.Round)
                drawLine(color, Offset(s * 0.5f, s * 0.5f), Offset(s * 0.68f, s * 0.58f), w, StrokeCap.Round)
            }
            ThemisScreen.SETTINGS -> {
                drawCircle(color, radius = s * 0.18f, style = strokeStyle)
                for (k in 0 until 8) {
                    val a = (k * 45).toFloat() * PI / 180f
                    drawLine(
                        color,
                        Offset(s * 0.5f + cos(a.toDouble()).toFloat() * s * 0.26f, s * 0.5f + sin(a.toDouble()).toFloat() * s * 0.26f),
                        Offset(s * 0.5f + cos(a.toDouble()).toFloat() * s * 0.4f, s * 0.5f + sin(a.toDouble()).toFloat() * s * 0.4f),
                        w, StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/**
 * Диалог выбора языка при первом запуске. Предвыбран язык браузера;
 * выбор сохраняется в localStorage и диалог больше не показывается.
 */
@Composable
internal fun LanguagePickerDialog(
    initialPreferRussian: Boolean,
    onSelect: (preferRussian: Boolean) -> Unit,
) {
    val strings = LocalThemisStrings.current
    Dialog(onDismissRequest = { }) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.92f)
                .clip(ThemisShapes.Card)
                .background(ThemisColors.Surface)
                .border(1.dp, ThemisColors.GoldMuted, ThemisShapes.Card)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AppLogo(sizeDp = 48)
            Spacer(Modifier.height(12.dp))
            Text(
                text = strings.languagePickerTitle,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = ThemisColors.TextPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.languagePickerBody,
                fontSize = 13.sp,
                color = ThemisColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LanguageOption(
                    label = "Русский",
                    code = "RU",
                    selected = initialPreferRussian,
                    onClick = { onSelect(true) },
                )
                Spacer(Modifier.width(8.dp))
                LanguageOption(
                    label = "English",
                    code = "EN",
                    selected = !initialPreferRussian,
                    onClick = { onSelect(false) },
                )
            }
        }
    }
}

@Composable
private fun LanguageOption(label: String, code: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(ThemisShapes.Chip)
            .background(if (selected) ThemisColors.Gold.copy(alpha = 0.18f) else ThemisColors.SurfaceVariant)
            .border(1.dp, if (selected) ThemisColors.GoldMuted else ThemisColors.Border, ThemisShapes.Chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = code,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) ThemisColors.Gold else ThemisColors.TextPrimary,
        )
        Text(text = label, fontSize = 11.sp, color = ThemisColors.TextSecondary)
    }
}

