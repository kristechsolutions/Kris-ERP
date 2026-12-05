package com.example.util

import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object CalculatorEngine {

    fun evaluateExpression(raw: String, useDegrees: Boolean = true): Result<Double> {
        val expr = raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", PI.toString())
            .replace(" ", "")
        if (expr.isEmpty()) return Result.success(0.0)
        return try {
            val parser = ExpressionParser(expr, useDegrees)
            val result = parser.parse()
            if (result.isNaN() || result.isInfinite()) {
                Result.failure(ArithmeticException("Undefined result"))
            } else {
                Result.success(result)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        if (value == -0.0) return "0"
        val rounded = kotlin.math.round(value)
        return if (abs(value - rounded) < 1e-10 && abs(value) < 1e12) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.8f", value)
                .trimEnd('0')
                .trimEnd('.')
        }
    }

    private class ExpressionParser(
        private val str: String,
        private val useDegrees: Boolean
    ) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            ch = if (++pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) throw IllegalArgumentException("Unexpected character")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val divisor = parseFactor()
                        if (divisor == 0.0) throw ArithmeticException("Divide by zero")
                        x / divisor
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing closing parenthesis")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code) {
                while (ch in 'a'.code..'z'.code) nextChar()
                val func = str.substring(startPos, pos)
                if (func == "e") {
                    x = E
                } else {
                    val arg = if (eat('('.code)) {
                        val inner = parseExpression()
                        if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                        inner
                    } else {
                        parseFactor()
                    }
                    val angle = if (useDegrees) Math.toRadians(arg) else arg
                    x = when (func) {
                        "sqrt" -> sqrt(arg)
                        "sin" -> sin(angle)
                        "cos" -> cos(angle)
                        "tan" -> tan(angle)
                        "log" -> log10(arg)
                        "ln" -> ln(arg)
                        "abs" -> abs(arg)
                        else -> throw IllegalArgumentException("Unknown function: $func")
                    }
                }
            } else {
                throw IllegalArgumentException("Unexpected token")
            }

            if (eat('%'.code)) {
                x /= 100.0
            }
            if (eat('^'.code)) {
                x = x.pow(parseFactor())
            }
            return x
        }
    }

    // --- BUSINESS GST & MARGIN ---
    data class BusinessCalcResult(
        val netCost: Double,
        val baseSelling: Double,
        val discountAmount: Double,
        val taxableSubtotal: Double,
        val taxAmount: Double,
        val finalTotal: Double,
        val profit: Double,
        val effectiveMarginPercent: Double
    )

    fun calculateBusiness(
        unitCost: Double,
        markupPercent: Double,
        discountPercent: Double,
        taxPercent: Double,
        quantity: Int
    ): BusinessCalcResult {
        val qty = quantity.coerceAtLeast(1)
        val netCost = unitCost.coerceAtLeast(0.0) * qty
        val baseSelling = netCost * (1.0 + markupPercent.coerceAtLeast(0.0) / 100.0)
        val discountAmount = baseSelling * (discountPercent.coerceIn(0.0, 100.0) / 100.0)
        val taxableSubtotal = (baseSelling - discountAmount).coerceAtLeast(0.0)
        val taxAmount = taxableSubtotal * (taxPercent.coerceAtLeast(0.0) / 100.0)
        val finalTotal = taxableSubtotal + taxAmount
        val profit = taxableSubtotal - netCost
        val margin = if (taxableSubtotal > 0.0) (profit / taxableSubtotal) * 100.0 else 0.0
        return BusinessCalcResult(
            netCost = netCost,
            baseSelling = baseSelling,
            discountAmount = discountAmount,
            taxableSubtotal = taxableSubtotal,
            taxAmount = taxAmount,
            finalTotal = finalTotal,
            profit = profit,
            effectiveMarginPercent = margin
        )
    }

    // --- EMI / LOAN ---
    data class EmiResult(
        val monthlyEmi: Double,
        val totalInterest: Double,
        val totalPayable: Double,
        val principalShare: Float
    )

    fun calculateEmi(principal: Double, annualRatePercent: Double, tenureMonths: Int): EmiResult {
        val p = principal.coerceAtLeast(0.0)
        val n = tenureMonths.coerceAtLeast(1)
        val monthlyRate = annualRatePercent.coerceAtLeast(0.0) / 12.0 / 100.0
        val emi = if (monthlyRate == 0.0) {
            p / n
        } else {
            val factor = (1.0 + monthlyRate).pow(n)
            p * monthlyRate * factor / (factor - 1.0)
        }
        val totalPayable = emi * n
        val totalInterest = (totalPayable - p).coerceAtLeast(0.0)
        val share = if (totalPayable > 0.0) (p / totalPayable).toFloat().coerceIn(0f, 1f) else 1f
        return EmiResult(emi, totalInterest, totalPayable, share)
    }

    // --- SALARY / PAYROLL ---
    data class SalaryResult(
        val monthlyGross: Double,
        val monthlyTax: Double,
        val monthlyNet: Double,
        val annualNet: Double,
        val dailyRate: Double,
        val hourlyRate: Double
    )

    fun calculateSalary(
        annualGross: Double,
        annualBonus: Double,
        taxRatePercent: Double,
        monthlyDeductions: Double
    ): SalaryResult {
        val totalAnnualGross = (annualGross + annualBonus).coerceAtLeast(0.0)
        val monthlyGross = totalAnnualGross / 12.0
        val monthlyTax = monthlyGross * (taxRatePercent.coerceIn(0.0, 80.0) / 100.0)
        val monthlyNet = (monthlyGross - monthlyTax - monthlyDeductions.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        return SalaryResult(
            monthlyGross = monthlyGross,
            monthlyTax = monthlyTax,
            monthlyNet = monthlyNet,
            annualNet = monthlyNet * 12.0,
            dailyRate = monthlyNet / 22.0,
            hourlyRate = monthlyNet / 176.0
        )
    }

    // --- UNIT CONVERTER ---
    enum class UnitCategory(val label: String, val units: List<String>) {
        LENGTH("Length", listOf("m", "km", "cm", "ft", "in", "mi")),
        WEIGHT("Weight", listOf("kg", "g", "lb", "oz")),
        TEMP("Temperature", listOf("°C", "°F", "K")),
        AREA("Area", listOf("m²", "ft²", "acre", "ha")),
        VOLUME("Volume", listOf("L", "mL", "gal", "fl oz")),
        DATA("Data", listOf("B", "KB", "MB", "GB", "TB"))
    }

    fun convertUnit(value: Double, from: String, to: String, category: UnitCategory): Double {
        if (from == to) return value
        if (category == UnitCategory.TEMP) {
            val celsius = when (from) {
                "°F" -> (value - 32.0) * 5.0 / 9.0
                "K" -> value - 273.15
                else -> value
            }
            return when (to) {
                "°F" -> celsius * 9.0 / 5.0 + 32.0
                "K" -> celsius + 273.15
                else -> celsius
            }
        }
        val toBaseFactor: (String) -> Double = when (category) {
            UnitCategory.LENGTH -> { u ->
                when (u) {
                    "km" -> 1000.0
                    "cm" -> 0.01
                    "ft" -> 0.3048
                    "in" -> 0.0254
                    "mi" -> 1609.344
                    else -> 1.0
                }
            }
            UnitCategory.WEIGHT -> { u ->
                when (u) {
                    "g" -> 0.001
                    "lb" -> 0.45359237
                    "oz" -> 0.02834952
                    else -> 1.0
                }
            }
            UnitCategory.AREA -> { u ->
                when (u) {
                    "ft²" -> 0.09290304
                    "acre" -> 4046.8564224
                    "ha" -> 10000.0
                    else -> 1.0
                }
            }
            UnitCategory.VOLUME -> { u ->
                when (u) {
                    "mL" -> 0.001
                    "gal" -> 3.785411784
                    "fl oz" -> 0.0295735296
                    else -> 1.0
                }
            }
            UnitCategory.DATA -> { u ->
                when (u) {
                    "KB" -> 1024.0
                    "MB" -> 1024.0 * 1024.0
                    "GB" -> 1024.0 * 1024.0 * 1024.0
                    "TB" -> 1024.0 * 1024.0 * 1024.0 * 1024.0
                    else -> 1.0
                }
            }
            UnitCategory.TEMP -> { _ -> 1.0 }
        }
        val base = value * toBaseFactor(from)
        return base / toBaseFactor(to)
    }
}
