package com.aurafit.app.domain.unit

import kotlin.math.roundToInt

/**
 * Canonical storage in Room is always kilograms (kg).
 * All UI inputs and outputs convert through WeightFormatter so kg/lb settings apply everywhere.
 */
object WeightFormatter {
    const val LB_PER_KG = 2.20462262

    fun toDisplay(kg: Double, unit: String): Double =
        if (unit.equals("lb", ignoreCase = true)) {
            ((kg * LB_PER_KG) * 2.0).roundToInt() / 2.0
        } else {
            (kg * 4.0).roundToInt() / 4.0
        }

    fun toCanonicalKg(displayValue: Double, unit: String): Double =
        if (unit.equals("lb", ignoreCase = true)) {
            ((displayValue / LB_PER_KG) * 100.0).roundToInt() / 100.0
        } else {
            displayValue
        }

    fun formatValue(kg: Double, unit: String): String {
        val v = toDisplay(kg, unit)
        return if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)
    }

    fun format(kg: Double, unit: String): String = "${formatValue(kg, unit)} $unit"

    fun formatVolume(volumeKg: Double, unit: String): String {
        val v = if (unit.equals("lb", ignoreCase = true)) volumeKg * LB_PER_KG else volumeKg
        return "${v.roundToInt()} $unit"
    }

    fun defaultStepDisplay(unit: String): Double = if (unit.equals("lb", ignoreCase = true)) 5.0 else 2.5

    /**
     * Barbell plate breakdown per side (assumes standard 20 kg / 45 lb barbell).
     */
    fun calculatePlatesPerSide(totalDisplayWeight: Double, unit: String): List<Double> {
        val bar = if (unit.equals("lb", ignoreCase = true)) 45.0 else 20.0
        if (totalDisplayWeight <= bar) return emptyList()
        var remainingPerSide = (totalDisplayWeight - bar) / 2.0
        val plates = if (unit.equals("lb", ignoreCase = true)) {
            listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
        } else {
            listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
        }
        val result = mutableListOf<Double>()
        for (plate in plates) {
            while (remainingPerSide + 0.01 >= plate) {
                result += plate
                remainingPerSide -= plate
            }
        }
        return result
    }
}
