package dev.ebb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minimo.launcher.ui.theme.Dimens
import dev.ebb.calendar.parseHex
import dev.ebb.calendar.toHex

/** Any colour, by hue, saturation and brightness or as #RRGGBB. */
@Composable
fun ColorPickerDialog(
    title: String,
    initial: Color,
    onPick: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    val start = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var saturation by remember { mutableFloatStateOf(start[1]) }
    var brightness by remember { mutableFloatStateOf(start[2]) }
    var hex by remember { mutableStateOf(initial.toHex()) }
    val color = parseHex(hex) ?: Color.hsv(hue.coerceIn(0f, 360f), saturation, brightness)

    fun slid() {
        hex = Color.hsv(hue.coerceIn(0f, 360f), saturation, brightness).toHex()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                )
                Text("Hue")
                Slider(hue, { hue = it; slid() }, valueRange = 0f..360f)
                Text("Saturation")
                Slider(saturation, { saturation = it; slid() })
                Text("Brightness")
                Slider(brightness, { brightness = it; slid() })
                OutlinedTextField(
                    value = hex,
                    onValueChange = { typed ->
                        hex = typed.trim().take(7)
                        parseHex(hex)?.let {
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(it.toArgb(), hsv)
                            hue = hsv[0]; saturation = hsv[1]; brightness = hsv[2]
                        }
                    },
                    isError = parseHex(hex) == null,
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(enabled = parseHex(hex) != null, onClick = { onPick(color); onDismiss() }) {
                Text("Done")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** A settings row with a colour on the right; tapping it opens the picker. */
@Composable
fun ColorRow(title: String, color: Color, onPick: (Color) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { picking = true }
            .padding(horizontal = Dimens.APP_HORIZONTAL_SPACING, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 20.sp, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        )
    }
    if (picking) ColorPickerDialog(title, color, onPick, onDismiss = { picking = false })
}

/** A settings row with a slider under its title. */
@Composable
fun SliderRow(
    title: String,
    value: Int,
    range: IntRange,
    unit: String = "",
    step: Int = 1,
    onChange: (Int) -> Unit
) {
    Column(Modifier.padding(horizontal = Dimens.APP_HORIZONTAL_SPACING, vertical = 8.dp)) {
        Row {
            Text(title, fontSize = 20.sp, modifier = Modifier.weight(1f))
            Text("$value$unit", fontSize = 20.sp)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { moved ->
                val snapped = range.first + Math.round((moved - range.first) / step) * step
                if (snapped != value) onChange(snapped)
            },
            valueRange = range.first.toFloat()..range.last.toFloat()
        )
    }
}
