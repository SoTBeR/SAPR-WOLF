package ru.sotber.sapr_wolf.ui.components.shader

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer

internal actual fun Modifier.brushedSilverShader(palette: SilverShaderPalette): Modifier = composed {
    val timeSeconds = rememberSilverShaderTime()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val runtimeShader = remember {
            runCatching { RuntimeShader(BRUSHED_SILVER_TEXT_SHADER) }.getOrNull()
        }
        if (runtimeShader != null) {
            val shaderBrush = remember(runtimeShader) { ShaderBrush(runtimeShader) }
            return@composed this
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    if (size.width <= 0f || size.height <= 0f) return@drawWithContent

                    runtimeShader.setFloatUniform("iResolution", size.width, size.height)
                    runtimeShader.setFloatUniform("iTime", timeSeconds)
                    runtimeShader.setFloatUniform("iBaseColor", palette.base.red, palette.base.green, palette.base.blue)
                    runtimeShader.setFloatUniform("iMidColor", palette.mid.red, palette.mid.green, palette.mid.blue)
                    runtimeShader.setFloatUniform("iGlintColor", palette.glint.red, palette.glint.green, palette.glint.blue)
                    drawRect(
                        brush = shaderBrush,
                        blendMode = BlendMode.SrcIn,
                    )
                }
        }
    }

    brushedSilverFallback(
        palette = palette,
        timeSeconds = timeSeconds,
    )
}
