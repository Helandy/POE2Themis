package com.poe2themis.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poe2themis.presentation.theme.ThemisColors
import com.poe2themis.presentation.theme.ThemisMonospaceFont

/**
 * Слайдер процентного порога (мин. прибыль, порог спреда или аномалии).
 *
 * При перетаскивании значение держится локально, а в [onCommit] уходит
 * только при отпускании — иначе каждый тик пересчитывал бы списки.
 * [value] берётся из настроек и пересинхронизируется, когда меняется извне.
 */
@Composable
internal fun PercentThresholdSlider(
    value: Double,
    onCommit: (Double) -> Unit,
    modifier: Modifier = Modifier,
    maxValue: Double = 100.0,
    steps: Int = 99,
    testTag: String = "percent_threshold_slider",
) {
    var dragValue by remember(value) { mutableStateOf(value.coerceIn(0.0, maxValue)) }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Slider(
            value = dragValue.toFloat(),
            onValueChange = { dragValue = it.toDouble() },
            onValueChangeFinished = {
                if (dragValue != value.coerceIn(0.0, maxValue)) onCommit(dragValue)
            },
            valueRange = 0f..maxValue.toFloat(),
            steps = steps,
            modifier = Modifier.width(170.dp).testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = ThemisColors.Gold,
                activeTrackColor = ThemisColors.Gold.copy(alpha = 0.55f),
                inactiveTrackColor = ThemisColors.Border,
                disabledThumbColor = ThemisColors.TextSecondary,
                disabledActiveTrackColor = ThemisColors.Border,
                disabledInactiveTrackColor = ThemisColors.SurfaceVariant,
            ),
        )
        Text(
            text = "≥ ${dragValue.toInt()}%",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = ThemisMonospaceFont,
            color = ThemisColors.Gold,
        )
        Spacer(Modifier.width(2.dp))
    }
}
