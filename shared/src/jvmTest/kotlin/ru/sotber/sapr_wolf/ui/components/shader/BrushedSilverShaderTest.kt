package ru.sotber.sapr_wolf.ui.components.shader

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BrushedSilverShaderTest {

    @Test
    fun brushedSilverShaderDefinesExpectedUniformsAndEntryPoint() {
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("uniform float2 iResolution;"))
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("uniform float iTime;"))
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("uniform float3 iBaseColor;"))
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("uniform float3 iMidColor;"))
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("uniform float3 iGlintColor;"))
        assertTrue(BRUSHED_SILVER_TEXT_SHADER.contains("half4 main(float2 fragCoord)"))
        assertFalse(BRUSHED_SILVER_TEXT_SHADER.contains("gl_FragCoord"))
    }
}
