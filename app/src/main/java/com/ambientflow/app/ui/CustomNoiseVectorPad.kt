package com.ambientflow.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambientflow.app.audio.CustomNoiseSpectrum
import com.ambientflow.app.ui.theme.SubtleBorder
import com.ambientflow.app.ui.theme.TextSecondary
import com.ambientflow.app.ui.theme.steadyRgbGlow
import java.util.Locale

private data class ColorPreset(
    val name: String,
    val x: Float,
    val y: Float,
    val tint: Color
)

/**
 * Interactive 2D spectrum control pad for morphing smoothly through the full
 * color noise spectrum:
 * - Horizontal: Brown (-6 dB/oct) -> Pink (-3 dB/oct) -> White (0 dB/oct) -> Blue (+3 dB/oct) -> Violet (+6 dB/oct)
 * - Vertical: Deep Low-Pass (0.0) -> Mid / Green Focus (0.5) -> Full Open Spectrum (1.0)
 *
 * Highlight border, puck core, and crosshairs dynamically match the chosen noise color.
 */
@Composable
fun CustomNoiseVectorPad(
    x: Float,
    y: Float,
    isHighlighted: Boolean,
    onVectorChange: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
    padHeight: Dp = 186.dp
) {
    val latestOnChange by rememberUpdatedState(onVectorChange)
    val slopeDb = CustomNoiseSpectrum.slopeDbPerOctave(x)
    val description = CustomNoiseSpectrum.describe(x, y)
    val chosenColor = Color(CustomNoiseSpectrum.colorArgb(x, y))

    val presets = remember {
        listOf(
            ColorPreset("Brown", 0.00f, 0.94f, Color(0xFFD97706)),
            ColorPreset("Pink", 0.25f, 0.94f, Color(0xFFF472B6)),
            ColorPreset("Green", 0.38f, 0.50f, Color(0xFF4ADE80)),
            ColorPreset("White", 0.50f, 0.94f, Color(0xFFF1F5F9)),
            ColorPreset("Blue", 0.75f, 0.94f, Color(0xFF3B82F6)),
            ColorPreset("Violet", 1.00f, 0.94f, Color(0xFFA855F7)),
            ColorPreset("Sub", 0.05f, 0.08f, Color(0xFFB45309))
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Normal,
                    color = if (isHighlighted) chosenColor else chosenColor.copy(alpha = 0.65f)
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "Slope %+.1f dB/oct • Focus %d%%",
                        slopeDb,
                        (y * 100).toInt()
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Text(
                text = "Tap or drag",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2D Interactive Spectrum Pad — glows and tints dynamically to match chosen noise color
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF040508),
            border = BorderStroke(
                width = if (isHighlighted) 1.25.dp else 0.8.dp,
                color = if (isHighlighted) chosenColor.copy(alpha = 0.80f) else SubtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(padHeight)
                .steadyRgbGlow(
                    color = chosenColor,
                    enabled = isHighlighted,
                    cornerRadius = 14.dp,
                    blurRadius = 12.dp,
                    spread = 0.5.dp,
                    alpha = 0.32f
                )
                .alpha(if (isHighlighted) 1f else 0.72f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val ny = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                            latestOnChange(nx, ny)
                        }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val nx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val ny = (1f - offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                                latestOnChange(nx, ny)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                val nx = (pos.x / size.width.toFloat()).coerceIn(0f, 1f)
                                val ny = (1f - pos.y / size.height.toFloat()).coerceIn(0f, 1f)
                                latestOnChange(nx, ny)
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Horizontal acoustic color spectrum wash
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to Color(0xFF92400E).copy(alpha = 0.56f), // Brown
                            0.25f to Color(0xFFDB2777).copy(alpha = 0.48f), // Pink
                            0.50f to Color(0xFFCBD5E1).copy(alpha = 0.36f), // White
                            0.75f to Color(0xFF2563EB).copy(alpha = 0.52f), // Blue
                            1.00f to Color(0xFF7C3AED).copy(alpha = 0.58f)  // Violet
                        )
                    )

                    // Central Green mid-band glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF22C55E).copy(alpha = 0.42f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.38f, h * 0.50f),
                            radius = w * 0.32f
                        ),
                        radius = w * 0.32f,
                        center = Offset(w * 0.38f, h * 0.50f)
                    )

                    // Vertical depth shading (deep dark bottom -> open bright top)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.06f),
                            0.5f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.65f)
                        )
                    )

                    // Subtle vector grid lines
                    val gridColor = Color.White.copy(alpha = 0.11f)
                    for (step in 1..3) {
                        val gx = w * (step / 4f)
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    }
                    for (step in 1..3) {
                        val gy = h * (step / 4f)
                        drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    }

                    // Active puck coordinates
                    val px = x.coerceIn(0f, 1f) * w
                    val py = (1f - y.coerceIn(0f, 1f)) * h
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                    // Crosshair vector lines tinted to chosen noise color
                    val crosshairColor = chosenColor.copy(alpha = if (isHighlighted) 0.72f else 0.38f)
                    drawLine(
                        color = crosshairColor,
                        start = Offset(px, 0f),
                        end = Offset(px, h),
                        strokeWidth = 1.5f,
                        pathEffect = dash
                    )
                    drawLine(
                        color = crosshairColor,
                        start = Offset(0f, py),
                        end = Offset(w, py),
                        strokeWidth = 1.5f,
                        pathEffect = dash
                    )

                    // Steady radiant glow around the puck matching chosen color
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                chosenColor.copy(alpha = if (isHighlighted) 0.65f else 0.30f),
                                Color.Transparent
                            ),
                            center = Offset(px, py),
                            radius = 30.dp.toPx()
                        ),
                        radius = 30.dp.toPx(),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = Color(0xFF05060A),
                        radius = 12.dp.toPx(),
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = chosenColor,
                        radius = 12.dp.toPx(),
                        center = Offset(px, py),
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                    drawCircle(
                        color = chosenColor,
                        radius = 5.dp.toPx(),
                        center = Offset(px, py)
                    )
                }

                // Spectrum edge labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PadLabel("Brown")
                    PadLabel("Pink")
                    PadLabel("White")
                    PadLabel("Blue")
                    PadLabel("Violet")
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(end = 36.dp)
                ) {
                    PadLabel("Green / Mid")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PadLabel("Deep / Sub")
                    PadLabel("Muffled")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick jump color chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(presets) { preset ->
                Surface(
                    onClick = { onVectorChange(preset.x, preset.y) },
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF090B10),
                    border = BorderStroke(1.dp, preset.tint.copy(alpha = 0.50f))
                ) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = preset.tint,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PadLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Normal,
        color = Color.White.copy(alpha = 0.72f)
    )
}
