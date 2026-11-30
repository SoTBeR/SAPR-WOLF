package ru.sotber.sapr_wolf.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class CalculationFormattingTest {

    @Test
    fun formatCalculationValueRoundsHalfAwayFromZeroUpToThreeDecimals() {
        assertEquals("0", formatCalculationValue(0.0))
        assertEquals("0", formatCalculationValue(-0.0))
        assertEquals("0", formatCalculationValue(0.0004))
        assertEquals("0", formatCalculationValue(-0.0004))
        assertEquals("0", formatCalculationValue(1e-5))
        assertEquals("0.001", formatCalculationValue(0.0005))
        assertEquals("-0.001", formatCalculationValue(-0.0005))
        assertEquals("0.003", formatCalculationValue(0.0025))
        assertEquals("-0.003", formatCalculationValue(-0.0025))
        assertEquals("1.001", formatCalculationValue(1.0005))
        assertEquals("2.346", formatCalculationValue(2.3455))
        assertEquals("0.667", formatCalculationValue(2.0 / 3.0))
        assertEquals("1.5", formatCalculationValue(1.5))
        assertEquals("2", formatCalculationValue(2.0))
        assertEquals("-8", formatCalculationValue(-8.0))
        assertEquals("NaN", formatCalculationValue(Double.NaN))
        assertEquals("∞", formatCalculationValue(Double.POSITIVE_INFINITY))
        assertEquals("-∞", formatCalculationValue(Double.NEGATIVE_INFINITY))
    }

    @Test
    fun formatTableValueUsesFixedDecimalsInRangeAndCompactScientificOutside() {
        assertEquals("0.000", formatTableValue(0.0))
        assertEquals("0.000", formatTableValue(-0.0))
        assertEquals("0.000", formatTableValue(1e-16))
        assertEquals("0.000", formatTableValue(-5e-16))
        assertEquals("NaN", formatTableValue(Double.NaN))
        assertEquals("∞", formatTableValue(Double.POSITIVE_INFINITY))
        assertEquals("-∞", formatTableValue(Double.NEGATIVE_INFINITY))

        // Обычный диапазон [1e-3; 1e4) — фиксированные 3 знака после запятой
        assertEquals("0.001", formatTableValue(0.001))
        assertEquals("-0.001", formatTableValue(-0.001))
        assertEquals("0.003", formatTableValue(0.0025))
        assertEquals("-0.003", formatTableValue(-0.0025))
        assertEquals("1.001", formatTableValue(1.0005))
        assertEquals("1.500", formatTableValue(1.5))
        assertEquals("-8.000", formatTableValue(-8.0))
        assertEquals("0.667", formatTableValue(2.0 / 3.0))
        assertEquals("9999.000", formatTableValue(9999.0))

        // Малые и большие числа — компактная запись через E без знака '+'
        assertEquals("4E-4", formatTableValue(0.0004))
        assertEquals("-4E-4", formatTableValue(-0.0004))
        assertEquals("5E-4", formatTableValue(0.0005))
        assertEquals("-5E-4", formatTableValue(-0.0005))
        assertEquals("1.25E-4", formatTableValue(0.000125))
        assertEquals("5E-13", formatTableValue(5e-13))
        assertEquals("1E4", formatTableValue(10_000.0))
        assertEquals("1.5E6", formatTableValue(1_500_000.0))
        assertEquals("-2.35E8", formatTableValue(-2.345e8))

        // Переход через границу при округлении
        assertEquals("0.001", formatTableValue(0.0009996))
        assertEquals("-0.001", formatTableValue(-0.0009996))
        assertEquals("1E4", formatTableValue(9999.9996))
        assertEquals("-1E4", formatTableValue(-9999.9996))
    }

    @Test
    fun formatCanvasValueUsesNormalFormInRangeAndCompactScientificOutside() {
        assertEquals("0", formatCanvasValue(0.0))
        assertEquals("0", formatCanvasValue(-0.0))
        assertEquals("0", formatCanvasValue(1e-16))
        assertEquals("0", formatCanvasValue(-5e-16))
        assertEquals("NaN", formatCanvasValue(Double.NaN))
        assertEquals("∞", formatCanvasValue(Double.POSITIVE_INFINITY))
        assertEquals("-∞", formatCanvasValue(Double.NEGATIVE_INFINITY))

        // Обычный диапазон [1e-3; 1e4)
        assertEquals("0.001", formatCanvasValue(0.001))
        assertEquals("-0.001", formatCanvasValue(-0.001))
        assertEquals("0.25", formatCanvasValue(0.25))
        assertEquals("2", formatCanvasValue(2.0))
        assertEquals("15.5", formatCanvasValue(15.5))
        assertEquals("9999", formatCanvasValue(9999.0))
        assertEquals("9999.999", formatCanvasValue(9999.999))

        // Малые числа (< 1e-3) — компактная запись через E
        assertEquals("1.25E-4", formatCanvasValue(0.000125))
        assertEquals("-5E-4", formatCanvasValue(-0.0005))
        assertEquals("1.26E-7", formatCanvasValue(1.256e-7))
        assertEquals("5E-13", formatCanvasValue(5e-13))

        // Большие числа (>= 1e4) — компактная запись через E без знака '+'
        assertEquals("1E4", formatCanvasValue(10_000.0))
        assertEquals("1.5E6", formatCanvasValue(1_500_000.0))
        assertEquals("-2.35E8", formatCanvasValue(-2.345e8))
        assertEquals("1E6", formatCanvasValue(9.996e5))

        // Переход через границу при округлении
        assertEquals("0.001", formatCanvasValue(0.0009996))
        assertEquals("-0.001", formatCanvasValue(-0.0009996))
        assertEquals("1E4", formatCanvasValue(9999.9996))
        assertEquals("-1E4", formatCanvasValue(-9999.9996))

        // Экстремальные порядки Double
        assertEquals("1E305", formatCanvasValue(1e305))
    }

    @Test
    fun formatCanvasLabeledValueOmitsUnitCoefficient() {
        assertEquals("L", formatCanvasLabeledValue(1.0, "L"))
        assertEquals("F", formatCanvasLabeledValue(1.0, "F"))
        assertEquals("q", formatCanvasLabeledValue(1.0, "q"))
        assertEquals("2L", formatCanvasLabeledValue(2.0, "L"))
        assertEquals("1.5q", formatCanvasLabeledValue(1.5, "q"))
        assertEquals("1.5E6F", formatCanvasLabeledValue(1_500_000.0, "F"))
    }
}
