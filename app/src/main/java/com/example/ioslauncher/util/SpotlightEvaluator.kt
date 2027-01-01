package com.example.ioslauncher.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow

data class EvalResult(val label: String, val valueText: String)

object SpotlightEvaluator {

    private val pctOfRegex = Regex("""^([+-]?\d+(?:\.\d+)?)\s*%\s*of\s*([+-]?\d+(?:\.\d+)?)$""", RegexOption.IGNORE_CASE)
    private val unitRegex = Regex("""^([+-]?\d+(?:\.\d+)?)\s*°?([a-zA-Z]+)\s+(?:to|in)\s+°?([a-zA-Z]+)$""", RegexOption.IGNORE_CASE)
    private val mathCharRegex = Regex("""^[\d\s+\-*/×÷^().%]+$""")

    fun evaluate(rawQuery: String): EvalResult? {
        val q = rawQuery.trim()
        if (q.length < 2) return null

        pctOfRegex.matchEntire(q)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val base = m.groupValues[2].toDoubleOrNull() ?: return null
            return EvalResult("$q =", formatNum((pct / 100.0) * base))
        }

        unitRegex.matchEntire(q)?.let { m ->
            val value = m.groupValues[1].toDoubleOrNull() ?: return null
            val from = m.groupValues[2].lowercase(Locale.US)
            val to = m.groupValues[3].lowercase(Locale.US)
            convertUnit(value, from, to)?.let { (out, unitLabel) ->
                return EvalResult("${formatNum(value)} $from → $to", "${formatNum(out)} $unitLabel")
            }
        }

        if (mathCharRegex.matches(q) && q.any { it in "+-*/×÷^%" }) {
            val normalized = q.replace('×', '*').replace('÷', '/')
            val parser = MathParser(normalized)
            val result = parser.parse() ?: return null
            if (!result.isFinite()) return null
            return EvalResult("$q =", formatNum(result))
        }

        return null
    }

    private fun convertUnit(v: Double, from: String, to: String): Pair<Double, String>? {
        val f = canonUnit(from)
        val t = canonUnit(to)
        if (f == t) return null
        return when ("$f->$t") {
            "c->f" -> (v * 9.0 / 5.0 + 32.0) to "°F"
            "f->c" -> ((v - 32.0) * 5.0 / 9.0) to "°C"
            "c->k" -> (v + 273.15) to "K"
            "k->c" -> (v - 273.15) to "°C"
            "f->k" -> ((v - 32.0) * 5.0 / 9.0 + 273.15) to "K"
            "k->f" -> ((v - 273.15) * 9.0 / 5.0 + 32.0) to "°F"

            "km->mi" -> (v * 0.621371) to "mi"
            "mi->km" -> (v / 0.621371) to "km"
            "m->ft" -> (v * 3.28084) to "ft"
            "ft->m" -> (v / 3.28084) to "m"
            "cm->in" -> (v / 2.54) to "in"
            "in->cm" -> (v * 2.54) to "cm"
            "cm->ft" -> (v / 30.48) to "ft"
            "ft->cm" -> (v * 30.48) to "cm"
            "km->m" -> (v * 1000.0) to "m"
            "m->km" -> (v / 1000.0) to "km"

            "kg->lb" -> (v * 2.20462) to "lb"
            "lb->kg" -> (v / 2.20462) to "kg"
            "g->oz" -> (v / 28.3495) to "oz"
            "oz->g" -> (v * 28.3495) to "g"
            "kg->g" -> (v * 1000.0) to "g"
            "g->kg" -> (v / 1000.0) to "kg"

            "l->gal" -> (v * 0.264172) to "gal"
            "gal->l" -> (v / 0.264172) to "L"
            "l->ml" -> (v * 1000.0) to "mL"
            "ml->l" -> (v / 1000.0) to "L"
            else -> null
        }
    }

    private fun canonUnit(u: String): String = when (u) {
        "celsius", "centigrade", "c" -> "c"
        "fahrenheit", "f" -> "f"
        "kelvin", "k" -> "k"
        "kilometer", "kilometers", "km" -> "km"
        "mile", "miles", "mi" -> "mi"
        "meter", "meters", "m" -> "m"
        "foot", "feet", "ft" -> "ft"
        "centimeter", "centimeters", "cm" -> "cm"
        "inch", "inches", "in" -> "in"
        "kilogram", "kilograms", "kgs", "kg" -> "kg"
        "pound", "pounds", "lbs", "lb" -> "lb"
        "gram", "grams", "gm", "g" -> "g"
        "ounce", "ounces", "oz" -> "oz"
        "liter", "liters", "litre", "litres", "l" -> "l"
        "milliliter", "milliliters", "ml" -> "ml"
        "gallon", "gallons", "gal" -> "gal"
        else -> u
    }

    private fun formatNum(v: Double): String {
        return if (abs(v - v.toLong()) < 1e-9 && abs(v) < 1e12) {
            v.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", v).trimEnd('0').trimEnd('.')
        }
    }

    private class MathParser(private val str: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Char): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat.code) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double? = try {
            nextChar()
            val x = parseExpression()
            while (ch == ' '.code) nextChar()
            if (pos < str.length) null else x
        } catch (_: Exception) {
            null
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+') -> x + parseTerm()
                    eat('-') -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when {
                    eat('*') -> x * parsePower()
                    eat('/') -> x / parsePower()
                    eat('%') -> x % parsePower()
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val x = parseFactor()
            return if (eat('^')) x.pow(parsePower()) else x
        }

        private fun parseFactor(): Double {
            if (eat('+')) return parseFactor()
            if (eat('-')) return -parseFactor()
            val startPos = pos
            val x: Double
            if (eat('(')) {
                x = parseExpression()
                if (!eat(')')) throw IllegalArgumentException("Missing )")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else {
                throw IllegalArgumentException("Unexpected char")
            }
            return x
        }
    }
}
