package ru.sotber.sapr_wolf.ui.components.shader

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

internal actual fun Modifier.brushedSilverShader(palette: SilverShaderPalette): Modifier = composed {
    val timeSeconds = rememberSilverShaderTime()
    val runtimeEffect = remember {
        runCatching { RuntimeEffect.makeForShader(BRUSHED_SILVER_TEXT_SHADER) }.getOrNull()
    }

    if (runtimeEffect == null) {
        return@composed brushedSilverFallback(
            palette = palette,
            timeSeconds = timeSeconds,
        )
    }

    val shaderBuilder = remember(runtimeEffect) { RuntimeShaderBuilder(runtimeEffect) }
    val skiaPaint = remember {
        Paint().apply {
            isAntiAlias = true
            blendMode = BlendMode.SRC_IN
        }
    }

    DisposableEffect(runtimeEffect, skiaPaint) {
        onDispose {
            skiaPaint.close()
            runtimeEffect.close()
        }
    }

    this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            if (size.width <= 0f || size.height <= 0f) return@drawWithContent

            shaderBuilder.uniform("iResolution", size.width, size.height)
            shaderBuilder.uniform("iTime", timeSeconds)
            shaderBuilder.uniform("iBaseColor", palette.base.red, palette.base.green, palette.base.blue)
            shaderBuilder.uniform("iMidColor", palette.mid.red, palette.mid.green, palette.mid.blue)
            shaderBuilder.uniform("iGlintColor", palette.glint.red, palette.glint.green, palette.glint.blue)
            val shader = shaderBuilder.makeShader()
            try {
                skiaPaint.shader = shader
                drawIntoCanvas { canvas ->
                    canvas.skiaCanvas.drawRect(
                        Rect.makeWH(size.width, size.height),
                        skiaPaint,
                    )
                }
            } finally {
                skiaPaint.shader = null
                shader.close()
            }
        }
}
