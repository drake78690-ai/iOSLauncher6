package com.example.ioslauncher.search

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class SpotlightAppEntry(
    val packageName: String,
    val label: String,
    val isHidden: Boolean = false
)

enum class SystemActionType {
    WIFI,
    TORCH
}

sealed interface SpotlightResult {
    data class SystemAction(
        val type: SystemActionType,
        val title: String,
        val subtitle: String
    ) : SpotlightResult
    data class MathAnswer(val expression: String, val formatted: String) : SpotlightResult
    data class UnitConversion(val query: String, val formatted: String) : SpotlightResult
    data class AppMatch(val entry: SpotlightAppEntry, val score: Int) : SpotlightResult
    data class WebFallback(val query: String) : SpotlightResult
}

object SpotlightEngine {

    private val wifiExactTerms = setOf(
        "wifi", "wi-fi", "wi fi", "wlan", "toggle wifi", "turn on wifi",
        "turn off wifi", "wifi settings", "open wifi", "wi-fi settings"
    )

    private val torchExactTerms = setOf(
        "torch", "flashlight", "flash light", "flash",
        "toggle torch", "turn on torch", "turn off torch",
        "toggle flashlight", "turn on flashlight", "turn off flashlight"
    )

    fun search(
        rawQuery: String,
        apps: List<SpotlightAppEntry>,
        includeHidden: Boolean = false,
        maxApps: Int = 8
    ): List<SpotlightResult> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return emptyList()

        val results = mutableListOf<SpotlightResult>()

        // 0. System quick actions (e.g. "wifi", "wi-fi", "torch", "flashlight")
        tryMatchSystemAction(query).forEach { results.add(it) }

        // 1. Inline unit conversion (e.g. "5 km to mi", "100f in c", "2.5 gb to mb", "100 sqm to sqft")
        val unitHit = tryConvertUnit(query)
        if (unitHit != null) results.add(unitHit)

        // 2. Inline math evaluator (e.g. "18% of 250", "(12+8)*3.5", "sqrt(144)+pi")
        if ((unitHit == null && results.isEmpty()) || looksLikeMath(query)) {
            tryEvaluateMath(query)?.let { results.add(it) }
        }

        // 3. Fuzzy app matching
        val qLower = query.lowercase()
        val matched = apps
            .asSequence()
            .filter { includeHidden || !it.isHidden }
            .mapNotNull { entry ->
                val score = scoreMatch(qLower, entry.label.lowercase())
                if (score > 0) SpotlightResult.AppMatch(entry, score) else null
            }
            .sortedByDescending { it.score }
            .take(maxApps)
            .toList()
        results.addAll(matched)

        // 4. Web fallback action
        results.add(SpotlightResult.WebFallback(query))
        return results
    }

    private fun tryMatchSystemAction(query: String): List<SpotlightResult.SystemAction> {
        val q = query.lowercase().replace(Regex("\\s+"), " ").trim()
        if (q.length < 3) return emptyList()

        val actions = mutableListOf<SpotlightResult.SystemAction>()
        if (q in wifiExactTerms || q.startsWith("wifi ") || q.startsWith("wi-fi ")) {
            actions.add(
                SpotlightResult.SystemAction(
                    type = SystemActionType.WIFI,
                    title = "Wi-Fi",
                    subtitle = "Open Wi-Fi toggle panel"
                )
            )
        }
        if (q in torchExactTerms || q.startsWith("torch ") || q.startsWith("flashlight ")) {
            actions.add(
                SpotlightResult.SystemAction(
                    type = SystemActionType.TORCH,
                    title = "Flashlight",
                    subtitle = "Tap to toggle torch"
                )
            )
        }
        return actions
    }

    private fun scoreMatch(query: String, label: String): Int = when {
        label == query -> 100
        label.startsWith(query) -> 90 - (label.length - query.length).coerceAtMost(20)
        label.split(' ', '-', '_').any { it.startsWith(query) } -> 75
        label.contains(query) -> 60
        isSubsequence(query, label) -> 40
        else -> 0
    }

    private fun isSubsequence(q: String, text: String): Boolean {
        var i = 0
        for (ch in text) {
            if (i < q.length && ch == q[i]) i++
        }
        return i == q.length && q.length >= 2
    }

    private fun looksLikeMath(q: String): Boolean =
        q.any { it.isDigit() } && q.any { it in "+-*/^%()" }

    private fun formatNumber(value: Double): String {
        if (!value.isFinite()) return value.toString()
        val rounded = if (kotlin.math.abs(value - kotlin.math.rint(value)) < 1e-9 && kotlin.math.abs(value) < 1e12) {
            kotlin.math.rint(value).toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
        return rounded
    }

    // ---------- Unit Converter ----------
    private val unitRegex = Regex(
        """^\s*(-?\d+(?:\.\d+)?)\s*((?:sq\s+)?[a-zA-Z°/²2]+)\s+(?:to|in|as)\s+((?:sq\s+)?[a-zA-Z°/²2]+)\s*$""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeUnit(raw: String): String =
        raw.lowercase()
            .replace("°", "")
            .replace("²", "2")
            .replace(Regex("\\s+"), "")

    private fun tryConvertUnit(query: String): SpotlightResult.UnitConversion? {
        val match = unitRegex.matchEntire(query) ?: return null
        val amount = match.groupValues[1].toDoubleOrNull() ?: return null
        val fromRaw = normalizeUnit(match.groupValues[2])
        val toRaw = normalizeUnit(match.groupValues[3])

        convertTemperature(amount, fromRaw, toRaw)?.let { out ->
            return SpotlightResult.UnitConversion(query, "${formatNumber(amount)} $fromRaw = ${formatNumber(out)} $toRaw")
        }

        val tables = listOf(
            // Length (base: meter)
            mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0, "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344),
            // Area (base: square meter)
            mapOf(
                "sqmm" to 1e-6, "mm2" to 1e-6,
                "sqcm" to 1e-4, "cm2" to 1e-4,
                "sqm" to 1.0, "m2" to 1.0,
                "sqkm" to 1e6, "km2" to 1e6,
                "sqin" to 0.00064516, "in2" to 0.00064516,
                "sqft" to 0.09290304, "ft2" to 0.09290304,
                "sqyd" to 0.83612736, "yd2" to 0.83612736,
                "sqmi" to 2_589_988.110336, "mi2" to 2_589_988.110336,
                "acre" to 4046.8564224, "acres" to 4046.8564224,
                "ha" to 10_000.0, "hectare" to 10_000.0, "hectares" to 10_000.0
            ),
            // Mass (base: gram)
            mapOf("mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.349523125, "lb" to 453.59237, "lbs" to 453.59237),
            // Data (base: byte, SI/binary standard)
            mapOf("b" to 1.0, "kb" to 1024.0, "mb" to 1024.0 * 1024.0, "gb" to 1024.0.pow(3), "tb" to 1024.0.pow(4)),
            // Speed (base: m/s)
            mapOf("m/s" to 1.0, "km/h" to 1.0 / 3.6, "kmh" to 1.0 / 3.6, "kph" to 1.0 / 3.6, "mph" to 0.44704),
            // Time (base: sec)
            mapOf("ms" to 0.001, "s" to 1.0, "sec" to 1.0, "min" to 60.0, "h" to 3600.0, "hr" to 3600.0, "day" to 86400.0),
            // Volume (base: ml)
            mapOf("ml" to 1.0, "l" to 1000.0, "gal" to 3785.411784)
        )

        for (table in tables) {
            val f = table[fromRaw]
            val t = table[toRaw]
            if (f != null && t != null) {
                val converted = amount * f / t
                return SpotlightResult.UnitConversion(
                    query = query,
                    formatted = "${formatNumber(amount)} $fromRaw = ${formatNumber(converted)} $toRaw"
                )
            }
        }
        return null
    }

    private fun convertTemperature(v: Double, from: String, to: String): Double? {
        val c = when (from) {
            "c", "celsius" -> v
            "f", "fahrenheit" -> (v - 32.0) * 5.0 / 9.0
            "k", "kelvin" -> v - 273.15
            else -> return null
        }
        return when (to) {
            "c", "celsius" -> c
            "f", "fahrenheit" -> c * 9.0 / 5.0 + 32.0
            "k", "kelvin" -> c + 273.15
            else -> null
        }
    }

    // ---------- Recursive-Descent Math Evaluator ----------
    private val percentOfRegex = Regex("""^\s*(-?\d+(?:\.\d+)?)\s*%\s+of\s+(-?\d+(?:\.\d+)?)\s*$""", RegexOption.IGNORE_CASE)

    fun tryEvaluateMath(raw: String): SpotlightResult.MathAnswer? {
        val percentMatch = percentOfRegex.matchEntire(raw)
        if (percentMatch != null) {
            val pct = percentMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = percentMatch.groupValues[2].toDoubleOrNull() ?: return null
            return SpotlightResult.MathAnswer(raw, formatNumber((pct / 100.0) * base))
        }

        // Skip plain integers/app names with no operators or functions
        val normalized = raw.replace("×", "*").replace("÷", "/").replace("−", "-")
        if (normalized.all { it.isDigit() || it == '.' || it.isWhitespace() }) return null

        return runCatching {
            val parser = MathParser(normalized)
            val result = parser.parseExpression()
            parser.skipSpaces()
            if (!parser.isEnd()) return null
            if (!result.isFinite()) return null
            SpotlightResult.MathAnswer(raw, formatNumber(result))
        }.getOrNull()
    }

    private class MathParser(private val input: String) {
        private var pos = 0

        fun isEnd(): Boolean = pos >= input.length
        fun skipSpaces() { while (pos < input.length && input[pos].isWhitespace()) pos++ }

        private fun consume(expected: Char): Boolean {
            skipSpaces()
            if (pos < input.length && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    consume('+') -> x + parseTerm()
                    consume('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when {
                    consume('*') -> x * parsePower()
                    consume('/') -> x / parsePower()
                    consume('%') -> x % parsePower()
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            return if (consume('^')) base.pow(parsePower()) else base
        }

        private fun parseUnary(): Double {
            if (consume('+')) return parseUnary()
            if (consume('-')) return -parseUnary()
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            skipSpaces()
            if (consume('(')) {
                val v = parseExpression()
                require(consume(')')) { "Unclosed parenthesis" }
                return v
            }
            if (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                val start = pos
                while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
                return input.substring(start, pos).toDouble()
            }
            if (pos < input.length && input[pos].isLetter()) {
                val start = pos
                while (pos < input.length && input[pos].isLetter()) pos++
                val name = input.substring(start, pos).lowercase()
                return when (name) {
                    "pi" -> PI
                    "e" -> Math.E
                    else -> {
                        require(consume('(')) { "Unknown identifier: $name" }
                        val arg = parseExpression()
                        require(consume(')')) { "Unclosed function call: $name" }
                        when (name) {
                            "sqrt" -> sqrt(arg)
                            "sin" -> sin(Math.toRadians(arg))
                            "cos" -> cos(Math.toRadians(arg))
                            "tan" -> tan(Math.toRadians(arg))
                            "log" -> log10(arg)
                            "ln" -> ln(arg)
                            else -> error("Unsupported function: $name")
                        }
                    }
                }
            }
            error("Unexpected token at $pos")
        }
    }
}
