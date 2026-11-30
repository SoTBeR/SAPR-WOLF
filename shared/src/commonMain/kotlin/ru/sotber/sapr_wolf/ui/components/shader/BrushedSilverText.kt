package ru.sotber.sapr_wolf.ui.components.shader

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import ru.sotber.sapr_wolf.ui.theme.MaterialThemeExtraColors

/**
 * Кроссплатформенный AGSL / SkSL-шейдер шлифованного металла в монохромной палитре приложения
 * с бегущим диагональным бликом и паузой между проходами.
 */
internal const val BRUSHED_SILVER_TEXT_SHADER: String = """
uniform float2 iResolution;
uniform float iTime;
uniform float3 iBaseColor;
uniform float3 iMidColor;
uniform float3 iGlintColor;

float hash12(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);

    float a = hash12(i);
    float b = hash12(i + float2(1.0, 0.0));
    float c = hash12(i + float2(0.0, 1.0));
    float d = hash12(i + float2(1.0, 1.0));

    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

half4 main(float2 fragCoord) {
    float2 res = max(iResolution, float2(1.0));
    float2 uv = fragCoord / res;

    // Анизотропная горизонтальная микротекстура шлифованного металла
    float grainFine = valueNoise(float2(uv.x * 10.0, fragCoord.y * 1.15));
    float grainBroad = valueNoise(float2(uv.x * 3.5 + 4.2, fragCoord.y * 0.42));
    float brushed = mix(grainBroad, grainFine, 0.55);

    // Спокойная матово-серая база с лёгким вертикальным объёмом и дрейфом тона
    float verticalBevel = smoothstep(0.0, 0.42, uv.y) * (1.0 - 0.55 * smoothstep(0.48, 1.0, uv.y));
    float ambientWave = 0.5 + 0.5 * sin(uv.x * 4.5 - uv.y * 1.4 + iTime * 0.65);

    float metalTone = clamp(0.24 + verticalBevel * 0.38 + (brushed - 0.5) * 0.20 + ambientWave * 0.14, 0.0, 1.0);
    float3 col = mix(iBaseColor, iMidColor, metalTone);

    // Цикл 3.8 с: плавный проход диагонального блика (~1.5 с) и спокойная пауза (~2.3 с)
    float cycle = mod(iTime, 3.8);
    float sweepPhase = clamp(cycle / 1.5, 0.0, 1.0);
    float easedSweep = sweepPhase * sweepPhase * (3.0 - 2.0 * sweepPhase);
    float sweepCenter = mix(-0.42, 1.42, easedSweep);
    float sweepActive = smoothstep(0.0, 0.08, sweepPhase) * (1.0 - smoothstep(0.92, 1.0, sweepPhase));

    float diagCoord = uv.x - (uv.y - 0.5) * 0.32;
    float dist = diagCoord - sweepCenter;

    // Широкий мягкий ореол + узкое контрастное ядро блика
    float broadGlint = exp(-(dist * dist) / 0.018);
    float sharpGlint = exp(-(dist * dist) / 0.0022);
    float brushedMod = 0.86 + 0.28 * brushed;

    float glintStrength = (broadGlint * 0.52 + sharpGlint * 0.96) * sweepActive * brushedMod;
    col = mix(col, iGlintColor, clamp(glintStrength, 0.0, 1.0));

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""

private const val FALLBACK_CYCLE_SECONDS = 3.8f
private const val FALLBACK_SWEEP_SECONDS = 1.5f
private const val NANOS_PER_SECOND = 1_000_000_000.0
private const val DARK_BASE_LERP_FRACTION = 0.74f
private const val LIGHT_BASE_LERP_FRACTION = 0.45f
private const val LIGHT_GLINT_LERP_FRACTION = 0.72f

internal data class SilverShaderPalette(
    val base: Color,
    val mid: Color,
    val glint: Color,
)

@Composable
internal fun rememberSilverShaderTime(): Float {
    var elapsedSeconds by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var startNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) {
                    startNanos = frameNanos
                }
                elapsedSeconds = ((frameNanos - startNanos) / NANOS_PER_SECOND).toFloat()
            }
        }
    }

    return elapsedSeconds
}

@Composable
fun BrushedSilverText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val extraColors = MaterialThemeExtraColors

    val palette = remember(colorScheme, extraColors) {
        if (extraColors.isDark) {
            SilverShaderPalette(
                base = lerp(colorScheme.background, extraColors.supportHatch, DARK_BASE_LERP_FRACTION),
                mid = colorScheme.onSurfaceVariant,
                glint = colorScheme.onSurface,
            )
        } else {
            SilverShaderPalette(
                base = lerp(colorScheme.onSurface, colorScheme.onSurfaceVariant, LIGHT_BASE_LERP_FRACTION),
                mid = colorScheme.onSurfaceVariant,
                glint = lerp(colorScheme.onSurfaceVariant, colorScheme.background, LIGHT_GLINT_LERP_FRACTION),
            )
        }
    }

    Text(
        text = text,
        style = style,
        color = Color.White,
        textAlign = textAlign,
        modifier = modifier.brushedSilverShader(palette = palette),
    )
}

internal expect fun Modifier.brushedSilverShader(palette: SilverShaderPalette): Modifier

/**
 * Программный fallback для платформ без поддержки runtime-шейдеров (например, Android < API 33).
 */
internal fun Modifier.brushedSilverFallback(
    palette: SilverShaderPalette,
    timeSeconds: Float,
): Modifier = composed {
    this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            if (size.width <= 0f || size.height <= 0f) return@drawWithContent

            val cycle = timeSeconds % FALLBACK_CYCLE_SECONDS
            val phase = (cycle / FALLBACK_SWEEP_SECONDS).coerceIn(0f, 1f)
            val eased = phase * phase * (3f - 2f * phase)
            val sweepX = (-0.35f + 1.7f * eased) * size.width
            val bandHalfWidth = size.width * 0.22f

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(palette.mid, palette.glint, palette.mid),
                    start = Offset(sweepX - bandHalfWidth, 0f),
                    end = Offset(sweepX + bandHalfWidth, size.height),
                ),
                blendMode = BlendMode.SrcIn,
            )
        }
}
