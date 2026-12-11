package com.aurafit.app.domain.nutrition

import kotlin.math.roundToInt

data class ParsedNutritionLabel(
    val productName: String = "",
    val servingSize: String = "1 serving",
    val caloriesKcal: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Int = 0,
    val rawText: String = "",
    val fieldsDetected: Int = 0,
    val enhancedByAi: Boolean = false
)

/**
 * Pure offline Nutrition Facts OCR parser.
 * Handles FDA US labels, international kJ/kcal labels, and multi-line OCR text from ML Kit.
 */
object NutritionLabelParser {

    private val headerSkipRegex = Regex(
        "(?i)^(nutrition\\s*facts?|amount\\s*per|serving|%\\s*daily\\s*value|daily\\s*value|calories|energy|total\\s*fat|sodium|protein|carbohydrate).*"
    )

    fun parse(rawText: String): ParsedNutritionLabel {
        if (rawText.isBlank()) return ParsedNutritionLabel(rawText = rawText)

        val lines = rawText
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() }

        val fullText = lines.joinToString("\n")

        val productName = lines.firstOrNull { line ->
            line.length in 3..45 &&
                !headerSkipRegex.matches(line) &&
                !line.all { it.isDigit() || it == '.' || it == '%' || it == 'g' || it == ' ' }
        }.orEmpty()

        val servingSize = extractServingSize(lines).ifBlank { "1 serving" }
        val calories = extractCalories(lines, fullText)
        val fat = extractTotalFat(lines, fullText)
        val carbs = extractTotalCarbs(lines, fullText)
        val protein = extractGramNutrient(lines, fullText, listOf("protein", "prot\\.?"))
        val fiber = extractGramNutrient(lines, fullText, listOf("dietary\\s*fib(?:er|re)", "fib(?:er|re)"))
        val sugar = extractGramNutrient(lines, fullText, listOf("total\\s*sugars?", "sugars?"))
        val sodium = extractSodiumMg(lines, fullText)

        val coreDetected = listOf(calories > 0, protein > 0.0, carbs > 0.0, fat > 0.0).count { it }

        return ParsedNutritionLabel(
            productName = productName,
            servingSize = servingSize,
            caloriesKcal = calories,
            proteinG = round1(protein),
            carbsG = round1(carbs),
            fatG = round1(fat),
            fiberG = round1(fiber),
            sugarG = round1(sugar),
            sodiumMg = sodium,
            rawText = rawText.trim(),
            fieldsDetected = coreDetected,
            enhancedByAi = false
        )
    }

    private fun extractServingSize(lines: List<String>): String {
        val inlineRegex = Regex("(?i)serving\\s*size[:\\s]+(.+)")
        val perRegex = Regex("(?i)^per\\s+(100\\s*g|100\\s*ml|serving.*)")
        for (i in lines.indices) {
            val m = inlineRegex.find(lines[i])
            if (m != null) {
                val value = m.groupValues[1].trim()
                if (value.isNotBlank()) return value.take(40)
            }
            if (lines[i].equals("serving size", ignoreCase = true) && i + 1 < lines.size) {
                return lines[i + 1].take(40)
            }
            val pm = perRegex.find(lines[i])
            if (pm != null) return pm.value.take(40)
        }
        return ""
    }

    private fun extractCalories(lines: List<String>, fullText: String): Int {
        // 1. Explicit kcal pattern (handles "Energy 960 kJ / 230 kcal" or "230 kcal")
        val kcalRegex = Regex("(?i)(\\d{1,4})\\s*k?cal\\b")
        kcalRegex.find(fullText)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
            if (it in 1..4000) return it
        }

        // 2. "Calories 230" or "Calories: 230" (avoid "Calories from Fat")
        val sameLineRegex = Regex("(?i)\\bcalories(?!\\s+from\\s+fat)[:\\s]*(\\d{1,4})\\b")
        for (i in lines.indices) {
            val line = lines[i]
            val m = sameLineRegex.find(line)
            if (m != null) {
                val v = m.groupValues[1].toIntOrNull()
                if (v != null && v in 0..4000) return v
            }
            // 3. Multi-line: "Calories" on one line, standalone number on next line
            if (Regex("(?i)^calories$").matches(line) && i + 1 < lines.size) {
                val nextNum = Regex("^(\\d{1,4})$").find(lines[i + 1])?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (nextNum != null && nextNum in 0..4000) return nextNum
            }
        }

        // 4. Fallback kJ -> kcal conversion if only kJ is printed ("Energy 840 kJ")
        val kjRegex = Regex("(?i)energy[:\\s]*(\\d{2,5})\\s*kj\\b")
        kjRegex.find(fullText)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let { kj ->
            val converted = (kj / 4.184).roundToInt()
            if (converted in 1..4000) return converted
        }
        return 0
    }

    private fun extractTotalFat(lines: List<String>, fullText: String): Double {
        val totalFatRegex = Regex("(?i)total\\s*fat[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*g?\\b")
        totalFatRegex.find(fullText)?.groupValues?.getOrNull(1)?.replace(",", ".")?.toDoubleOrNull()?.let {
            if (it in 0.0..200.0) return it
        }
        // Fallback: line starting with "Fat" (strictly excluding Saturated / Trans fat)
        val fatLineRegex = Regex("(?i)^fat[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*g?\\b")
        for (line in lines) {
            if (line.contains("saturated", ignoreCase = true) || line.contains("trans", ignoreCase = true)) continue
            fatLineRegex.find(line)?.groupValues?.getOrNull(1)?.replace(",", ".")?.toDoubleOrNull()?.let {
                if (it in 0.0..200.0) return it
            }
        }
        return 0.0
    }

    private fun extractTotalCarbs(lines: List<String>, fullText: String): Double {
        val patterns = listOf(
            Regex("(?i)total\\s*carb(?:ohydrate)?s?[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*g?\\b"),
            Regex("(?i)\\bcarb(?:ohydrate)?s?[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*g?\\b")
        )
        for (p in patterns) {
            p.find(fullText)?.groupValues?.getOrNull(1)?.replace(",", ".")?.toDoubleOrNull()?.let {
                if (it in 0.0..400.0) return it
            }
        }
        for (i in lines.indices) {
            if (Regex("(?i)^total\\s*carb(?:ohydrate)?s?$").matches(lines[i]) && i + 1 < lines.size) {
                Regex("^(\\d+(?:[.,]\\d+)?)\\s*g?").find(lines[i + 1])?.groupValues?.getOrNull(1)
                    ?.replace(",", ".")?.toDoubleOrNull()?.let { if (it in 0.0..400.0) return it }
            }
        }
        return 0.0
    }

    private fun extractGramNutrient(lines: List<String>, fullText: String, labels: List<String>): Double {
        for (lbl in labels) {
            val regex = Regex("(?i)\\b$lbl[:\\s]*(\\d+(?:[.,]\\d+)?)\\s*g?\\b")
            regex.find(fullText)?.groupValues?.getOrNull(1)?.replace(",", ".")?.toDoubleOrNull()?.let {
                if (it in 0.0..300.0) return it
            }
            val headerOnly = Regex("(?i)^$lbl$")
            for (i in lines.indices) {
                if (headerOnly.matches(lines[i]) && i + 1 < lines.size) {
                    Regex("^(\\d+(?:[.,]\\d+)?)\\s*g?").find(lines[i + 1])?.groupValues?.getOrNull(1)
                        ?.replace(",", ".")?.toDoubleOrNull()?.let { if (it in 0.0..300.0) return it }
                }
            }
        }
        return 0.0
    }

    private fun extractSodiumMg(lines: List<String>, fullText: String): Int {
        val mgRegex = Regex("(?i)\\bsodium[:\\s]*(\\d{1,5})\\s*mg\\b")
        mgRegex.find(fullText)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
            if (it in 0..10000) return it
        }
        val bareRegex = Regex("(?i)\\bsodium[:\\s]*(\\d{1,5})\\b")
        for (line in lines) {
            bareRegex.find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                if (it in 0..10000) return it
            }
        }
        return 0
    }

    private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0
}
