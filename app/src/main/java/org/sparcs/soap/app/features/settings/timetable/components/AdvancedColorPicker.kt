package org.sparcs.soap.app.features.settings.timetable.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import org.sparcs.soap.R
import org.sparcs.soap.app.theme.ui.Theme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import android.graphics.Color as AndroidColor

private fun Color.toHsv(): FloatArray =
    FloatArray(3).also { AndroidColor.colorToHSV(toArgb(), it) }

@Composable
fun AdvancedColorPicker(
    initialHex: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var hex by rememberSaveable { mutableStateOf(initialHex.uppercase()) }
    var hsv by rememberSaveable {
        val initialColor = initialHex.toIntOrNull(16)?.let { Color(it or 0xFF000000.toInt()) } ?: Color.Black
        mutableStateOf(initialColor.toHsv())
    }
    val color = Color.hsv(hsv[0], hsv[1], hsv[2])

    fun selectRgb(newColor: Color) {
        val next = newColor.toHsv()
        if (next[1] == 0f) next[0] = hsv[0]
        if (next[2] == 0f) next[1] = hsv[1]
        hsv = next
        hex = newColor.toHex()
    }

    fun selectHsv(hue: Float, saturation: Float, brightness: Float) {
        hsv = floatArrayOf(hue, saturation, brightness)
        hex = Color.hsv(hue, saturation, brightness).toHex()
    }

    // Grid, spectrum or sliders, as SwiftUI's picker offers; the sliders read HSB or RGB.
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var sliderModel by rememberSaveable { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.theme_change_color)) },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.background,
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("selectedColorPreview")
                        .clip(MaterialTheme.shapes.large)
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                )

                ConnectedChoiceGroup(
                    labels = listOf(
                        stringResource(R.string.theme_color_grid),
                        stringResource(R.string.theme_color_spectrum),
                        stringResource(R.string.theme_color_sliders),
                    ),
                    selected = mode,
                    onSelect = { mode = it },
                )

                when (mode) {
                    0 -> ColorGrid(selected = color, onSelect = ::selectRgb)
                    1 -> HsvPickerComponent(hsv[0], hsv[1], hsv[2], ::selectHsv)
                    else -> {
                        ConnectedChoiceGroup(
                            labels = listOf(stringResource(R.string.theme_color_hsb), stringResource(R.string.theme_color_rgb)),
                            selected = sliderModel,
                            onSelect = { sliderModel = it },
                        )
                        if (sliderModel == 0) HsbSliders(hsv[0], hsv[1], hsv[2], ::selectHsv) else RgbSliders(color, ::selectRgb)
                    }
                }

                OutlinedTextField(
                    value = hex,
                    onValueChange = { input ->
                        val cleaned = input.removePrefix("#").take(6).uppercase()
                        if (cleaned.matches(Regex("[0-9A-F]{0,6}"))) {
                            if (cleaned.length == 6) selectRgb(Color("#$cleaned".toColorInt()))
                            else hex = cleaned
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.theme_hex)) },
                    prefix = { Text(stringResource(R.string.theme_hex_prefix)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )


                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(R.string.theme_remove_color),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(hex) },
                enabled = hex.length == 6,
                shapes = ButtonDefaults.shapes()
            ) {
                Text(stringResource(R.string.theme_apply), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun Modifier.colorPickerInput(
    ringWidth: Dp? = null,
    onPosition: (Offset, IntSize) -> Unit,
): Modifier {
    val currentOnPosition by rememberUpdatedState(onPosition)
    return pointerInput(ringWidth) {
        awaitEachGesture {
            val down = awaitFirstDown()
            if (ringWidth != null) {
                val radius = minOf(size.width, size.height) / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val distance = (down.position - center).getDistance()
                if (distance !in (radius - ringWidth.toPx())..radius) return@awaitEachGesture
            }
            down.consume()
            currentOnPosition(down.position, size)
            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (change.position != change.previousPosition) {
                    currentOnPosition(change.position, size)
                }
                change.consume()
            } while (change.pressed)
        }
    }
}

@Composable
private fun HsvPickerComponent(
    hue: Float,
    saturation: Float,
    value: Float,
    onHsvChange: (Float, Float, Float) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.size(220.dp)) {

            val ringWidth = 24.dp
            Canvas(modifier = Modifier.fillMaxSize().testTag("hueRing").colorPickerInput(ringWidth) { offset, bounds ->
                val pos = offset - Offset(bounds.width / 2f, bounds.height / 2f)
                val angle = Math.toDegrees(atan2(pos.y.toDouble(), pos.x.toDouble())).toFloat()
                onHsvChange((angle + 360f) % 360f, saturation, value)
            }) {
                val radius = size.minDimension / 2
                val thickness = ringWidth.toPx()
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = List(360) { Color.hsv(it.toFloat(), 1f, 1f) }
                    ),
                    radius = radius - thickness / 2,
                    style = Stroke(width = thickness)
                )

                val angleRad = Math.toRadians(hue.toDouble())
                val handleRadius = radius - thickness / 2
                val handleCenter = Offset(
                    (handleRadius * cos(angleRad)).toFloat() + size.width / 2,
                    (handleRadius * sin(angleRad)).toFloat() + size.height / 2
                )
                drawCircle(Color.White, radius = 10.dp.toPx(), center = handleCenter)
                drawCircle(Color.Black, radius = 10.dp.toPx(), center = handleCenter, style = Stroke(2.dp.toPx()))
            }

            Box(
                modifier = Modifier
                    .size(110.dp)
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(4.dp))
                    .colorPickerInput { offset, bounds ->
                        val newSaturation = (offset.x / bounds.width).coerceIn(0f, 1f)
                        val brightness = (1f - offset.y / bounds.height).coerceIn(0f, 1f)
                        onHsvChange(hue, newSaturation, brightness)
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {

                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.White, Color.hsv(hue, 1f, 1f))
                        )
                    )

                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black)
                        )
                    )

                    val handleX = saturation * size.width
                    val handleY = (1f - value) * size.height
                    drawCircle(
                        if (value > 0.5f) Color.Black else Color.White,
                        radius = 8.dp.toPx(),
                        center = Offset(handleX, handleY),
                        style = Stroke(2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun HsbSliders(
    hue: Float,
    saturation: Float,
    value: Float,
    onHsvChange: (Float, Float, Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorSliderWithButtons(
            value = hue,
            range = 0f..360f,
            unit = stringResource(R.string.theme_unit_degrees),
            onValueChange = { onHsvChange(it, saturation, value) },
            backgroundBrush = Brush.horizontalGradient(
                colors = List(360) { Color.hsv(it.toFloat(), 1f, 1f) }
            )
        )
        ColorSliderWithButtons(
            value = saturation * 100f,
            range = 0f..100f,
            unit = stringResource(R.string.theme_unit_percent),
            onValueChange = { onHsvChange(hue, it / 100f, value) },
            backgroundBrush = Brush.horizontalGradient(
                colors = listOf(Color.hsv(hue, 0f, value), Color.hsv(hue, 1f, value))
            )
        )
        ColorSliderWithButtons(
            value = value * 100f,
            range = 0f..100f,
            unit = stringResource(R.string.theme_unit_percent),
            onValueChange = { onHsvChange(hue, saturation, it / 100f) },
            backgroundBrush = Brush.horizontalGradient(
                colors = listOf(Color.Black, Color.hsv(hue, saturation, 1f))
            )
        )
    }
}

@Composable
fun RgbSliders(color: Color, onColorChange: (Color) -> Unit) {
    val r = (color.red * 255).roundToInt()
    val g = (color.green * 255).roundToInt()
    val b = (color.blue * 255).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ColorSliderWithButtons(
            value = r.toFloat(),
            range = 0f..255f,
            onValueChange = { onColorChange(Color(it.roundToInt(), g, b)) },
            backgroundBrush = Brush.horizontalGradient(
                colors = listOf(Color(0, g, b), Color(255, g, b))
            )
        )
        ColorSliderWithButtons(
            value = g.toFloat(),
            range = 0f..255f,
            onValueChange = { onColorChange(Color(r, it.roundToInt(), b)) },
            backgroundBrush = Brush.horizontalGradient(
                colors = listOf(Color(r, 0, b), Color(r, 255, b))
            )
        )
        ColorSliderWithButtons(
            value = b.toFloat(),
            range = 0f..255f,
            onValueChange = { onColorChange(Color(r, g, it.roundToInt())) },
            backgroundBrush = Brush.horizontalGradient(
                colors = listOf(Color(r, g, 0), Color(r, g, 255))
            )
        )
    }
}

@Composable
fun ColorSliderWithButtons(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    backgroundBrush: Brush,
    unit: String = "",
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.theme_color_value_unit, value.roundToInt(), unit),
            modifier = Modifier.width(40.dp),
            style = MaterialTheme.typography.labelMedium,
            fontSize = 12.sp
        )
        
        IconButton(
            onClick = { onValueChange((value - 1f).coerceIn(range)) },
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(24.dp)
        ) {
            Icon(Icons.Default.Remove, null, modifier = Modifier.size(16.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .clip(CircleShape)
                .background(backgroundBrush)
                .border(1.dp, Color.LightGray.copy(alpha = 0.3f), CircleShape)
        ) {
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = range,
                modifier = Modifier.fillMaxSize(),
                colors = SliderDefaults.colors(
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    thumbColor = Color.White
                )
            )
        }

        IconButton(
            onClick = { onValueChange((value + 1f).coerceIn(range)) },
            shapes = IconButtonDefaults.shapes(),
            modifier = Modifier.size(24.dp)
        ) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
        }
    }
}

private fun Color.toHex(): String = "%06X".format(toArgb() and 0xFFFFFF)

/** One of [labels], as a connected group of toggle buttons; one is always chosen. */
@Composable
private fun ConnectedChoiceGroup(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = Modifier.fillMaxWidth()
    ) {
        labels.forEachIndexed { index, label ->
            ToggleButton(
                checked = selected == index,
                onCheckedChange = { onSelect(index) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                // The default container would vanish into the dialog's.
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                // Three labels share a dialog's width, so keep the side padding small.
                contentPadding = PaddingValues(horizontal = 4.dp),
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
            ) {
                Text(label, maxLines = 1)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AdvancedColorPickerPreview() {
    var show by remember { mutableStateOf(true) }
    Theme {
        Box(Modifier.fillMaxSize().padding(16.dp)) {
            TextButton(onClick = { show = true }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.theme_change_color))
            }
            if (show) {
                AdvancedColorPicker(
                    initialHex = "FF5722",
                    onDismiss = { show = false },
                    onApply = { show = false },
                    onRemove = {}
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HsbSlidersPreview() {
    Theme {
        Column(Modifier.padding(16.dp).width(300.dp)) {
            HsbSliders(0f, 1f, 1f) { _, _, _ -> }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun RgbSlidersPreview() {
    Theme {
        Column(Modifier.padding(16.dp).width(300.dp)) {
            RgbSliders(color = Color.Blue) {}
        }
    }
}
