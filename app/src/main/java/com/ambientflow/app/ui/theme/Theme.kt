package com.ambientflow.app.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ambientflow.app.R

val DeepNightBg = Color(0xFF000000)
val CardSurface = Color(0xFF090A0F)
val CardSurfaceDim = Color(0xFF06070B)
val CardSurfaceElevated = Color(0xFF10131C)
val ArcticCyan = Color(0xFF38BDF8)
val SoftIndigo = Color(0xFF818CF8)
val WarmAmber = Color(0xFFFB923C)
val NightMint = Color(0xFF4ADE80)
val BluetoothDeepBlue = Color(0xFF1D4ED8)
val BluetoothGlowBlue = Color(0xFF2563EB)
val PhoneAudioRed = Color(0xFFEF4444)
val SubtleBorder = Color(0xFF1B1F2C)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF8E9BB0)
val TextDimmed = Color(0xFF566074)

val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold)
)

private val AmbientTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        letterSpacing = 0.sp
    ),
    titleSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 14.sp
    ),
    bodySmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 12.sp
    ),
    labelLarge = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp
    ),
    labelMedium = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = OutfitFontFamily,
        fontWeight = FontWeight.Light,
        fontSize = 11.sp,
        letterSpacing = 0.25.sp
    )
)

private val AmbientDarkScheme = darkColorScheme(
    primary = ArcticCyan,
    onPrimary = Color(0xFF00111A),
    secondary = SoftIndigo,
    onSecondary = Color(0xFF080C1F),
    tertiary = NightMint,
    background = DeepNightBg,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = SubtleBorder
)

/**
 * Draws a smooth, steady Gaussian RGB glow behind a rounded container or circular icon
 * so highlighted controls radiate calmly against the pure #000000 OLED background.
 */
fun Modifier.steadyRgbGlow(
    color: Color,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    blurRadius: Dp = 18.dp,
    spread: Dp = 1.dp,
    alpha: Float = 0.52f
): Modifier {
    if (!enabled) return this
    return this.drawBehind {
        val blurPx = blurRadius.toPx().coerceAtLeast(1f)
        val spreadPx = spread.toPx()
        val radiusPx = cornerRadius.toPx()

        drawIntoCanvas { canvas ->
            // Outer atmospheric steady RGB halo
            val outerPaint = Paint().apply {
                isAntiAlias = true
                this.color = color.copy(alpha = alpha * 0.62f).toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawRoundRect(
                -spreadPx,
                -spreadPx,
                size.width + spreadPx,
                size.height + spreadPx,
                radiusPx,
                radiusPx,
                outerPaint
            )

            // Tighter inner luminous edge glow for rich neon depth
            val innerPaint = Paint().apply {
                isAntiAlias = true
                this.color = color.copy(alpha = alpha).toArgb()
                maskFilter = BlurMaskFilter(blurPx * 0.42f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.nativeCanvas.drawRoundRect(
                0f,
                0f,
                size.width,
                size.height,
                radiusPx,
                radiusPx,
                innerPaint
            )
        }
    }
}

@Composable
fun AmbientFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AmbientDarkScheme,
        typography = AmbientTypography,
        content = content
    )
}
