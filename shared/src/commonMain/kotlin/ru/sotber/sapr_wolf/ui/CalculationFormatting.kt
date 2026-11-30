package ru.sotber.sapr_wolf.ui

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

private const val ROUNDING_EPS = 1e-12
private const val CANVAS_ZERO_EPS = 1e-15
private const val CANVAS_SCIENTIFIC_LOWER_BOUND = 1e-3
private const val CANVAS_SCIENTIFIC_UPPER_BOUND = 1e4
private const val CANVAS_SCIENTIFIC_LOWER_EXP = -3
private const val CANVAS_SCIENTIFIC_UPPER_EXP = 4
private const val SUBNORMAL_SCALE_THRESHOLD = 300
private const val SUBNORMAL_SCALE_STEP = 150
private const val SUBNORMAL_SCALE_FACTOR = 1e150

private fun roundHalfAwayFromZeroScaled(absValue: Double, factor: Long): Long? {
    val scaledDouble = absValue * factor.toDouble()
    if (!scaledDouble.isFinite() || scaledDouble >= (Long.MAX_VALUE / 2).toDouble()) {
        return null
    }
    return floor(scaledDouble + 0.5 + ROUNDING_EPS).toLong()
}

internal fun formatCalculationValue(value: Double, decimals: Int = 3): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    require(decimals >= 0) { "decimals must be non-negative" }
    val factor = 10.0.pow(decimals).toLong()
    val scaled = roundHalfAwayFromZeroScaled(abs(value), factor) ?: return value.toString()
    if (scaled == 0L) return "0"
    val sign = if (value < 0.0) "-" else ""
    if (decimals == 0) return "$sign$scaled"
    val integerPart = scaled / factor
    val fractionalPart = (scaled % factor)
        .toString()
        .padStart(decimals, '0')
        .trimEnd('0')
    return if (fractionalPart.isEmpty()) {
        "$sign$integerPart"
    } else {
        "$sign$integerPart.$fractionalPart"
    }
}

private fun formatFixedDecimals(value: Double, decimals: Int): String {
    val factor = 10.0.pow(decimals).toLong()
    val scaled = roundHalfAwayFromZeroScaled(abs(value), factor) ?: return value.toString()
    if (scaled == 0L) {
        return if (decimals == 0) "0" else "0." + "0".repeat(decimals)
    }
    val sign = if (value < 0.0) "-" else ""
    if (decimals == 0) return "$sign$scaled"
    val integerPart = scaled / factor
    val fractionalPart = (scaled % factor).toString().padStart(decimals, '0')
    return "$sign$integerPart.$fractionalPart"
}

/**
 * Адаптивное форматирование чисел для таблиц процессора и постпроцессора:
 * значения в диапазоне [10^-3; 10^4) выводятся с фиксированным числом знаков после запятой,
 * остальные ненулевые значения — в компактной научной нотации через `E` без знака `+`.
 */
internal fun formatTableValue(
    value: Double,
    decimals: Int = 3,
    significantDigits: Int = 3,
): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    require(decimals >= 0) { "decimals must be non-negative" }
    require(significantDigits >= 1) { "significantDigits must be positive" }

    val absValue = abs(value)
    if (absValue <= CANVAS_ZERO_EPS) {
        return formatFixedDecimals(0.0, decimals)
    }

    if (absValue >= CANVAS_SCIENTIFIC_LOWER_BOUND && absValue < CANVAS_SCIENTIFIC_UPPER_BOUND) {
        val factor = 10.0.pow(decimals).toLong()
        val scaled = roundHalfAwayFromZeroScaled(absValue, factor)
        if (scaled != null && scaled < CANVAS_SCIENTIFIC_UPPER_BOUND.toLong() * factor) {
            return formatFixedDecimals(value, decimals)
        }
    }

    return formatScientificCompact(
        value = value,
        significantDigits = significantDigits,
        formatInNormalRange = { normalized -> formatFixedDecimals(normalized, decimals) },
    )
}

/**
 * Адаптивное форматирование чисел для холста, эпюр и графиков:
 * значения в диапазоне [10^-3; 10^4) выводятся в обычной десятичной форме,
 * остальные ненулевые значения — в компактной научной нотации через `E` без знака `+`.
 */
internal fun formatCanvasValue(
    value: Double,
    decimals: Int = 3,
    significantDigits: Int = 3,
): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    require(decimals >= 0) { "decimals must be non-negative" }
    require(significantDigits >= 1) { "significantDigits must be positive" }

    val absValue = abs(value)
    if (absValue <= CANVAS_ZERO_EPS) return "0"

    if (absValue >= CANVAS_SCIENTIFIC_LOWER_BOUND && absValue < CANVAS_SCIENTIFIC_UPPER_BOUND) {
        val factor = 10.0.pow(decimals).toLong()
        val scaled = roundHalfAwayFromZeroScaled(absValue, factor)
        if (scaled != null && scaled < CANVAS_SCIENTIFIC_UPPER_BOUND.toLong() * factor) {
            return formatCalculationValue(value, decimals)
        }
    }

    return formatScientificCompact(
        value = value,
        significantDigits = significantDigits,
        formatInNormalRange = { normalized -> formatCalculationValue(normalized, decimals) },
    )
}

internal fun formatCanvasLabeledValue(magnitude: Double, symbol: String): String {
    val formatted = formatCanvasValue(magnitude)
    return if (formatted == "1") symbol else "$formatted$symbol"
}

private fun formatScientificCompact(
    value: Double,
    significantDigits: Int,
    formatInNormalRange: (Double) -> String,
): String {
    val absValue = abs(value)
    val sign = if (value < 0.0) "-" else ""
    var exponent = floor(log10(absValue)).toInt()
    var mantissa = scaleByPowerOfTen(absValue, -exponent)

    while (mantissa >= 10.0) {
        mantissa /= 10.0
        exponent++
    }
    while (mantissa < 1.0) {
        mantissa *= 10.0
        exponent--
    }

    val mantissaDecimals = significantDigits - 1
    val factor = 10.0.pow(mantissaDecimals).toLong()
    var scaled = roundHalfAwayFromZeroScaled(mantissa, factor) ?: return value.toString()

    if (scaled >= 10L * factor) {
        scaled /= 10L
        exponent++
    }

    if (exponent in CANVAS_SCIENTIFIC_LOWER_EXP until CANVAS_SCIENTIFIC_UPPER_EXP) {
        val normalized = (scaled.toDouble() / factor.toDouble()) * 10.0.pow(exponent)
        return formatInNormalRange(if (value < 0.0) -normalized else normalized)
    }

    if (mantissaDecimals == 0) {
        return "${sign}${scaled}E$exponent"
    }

    val integerPart = scaled / factor
    val fractionalPart = (scaled % factor)
        .toString()
        .padStart(mantissaDecimals, '0')
        .trimEnd('0')

    val mantissaText = if (fractionalPart.isEmpty()) {
        "$integerPart"
    } else {
        "$integerPart.$fractionalPart"
    }
    return "${sign}${mantissaText}E$exponent"
}

private fun scaleByPowerOfTen(value: Double, power: Int): Double = when {
    power > SUBNORMAL_SCALE_THRESHOLD -> {
        (value * SUBNORMAL_SCALE_FACTOR) * 10.0.pow(power - SUBNORMAL_SCALE_STEP)
    }
    power < -SUBNORMAL_SCALE_THRESHOLD -> {
        (value / SUBNORMAL_SCALE_FACTOR) * 10.0.pow(power + SUBNORMAL_SCALE_STEP)
    }
    else -> value * 10.0.pow(power)
}
