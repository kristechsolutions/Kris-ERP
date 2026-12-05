package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HrmsFormatters
import com.example.ui.theme.MonoFontFamily
import com.example.util.CalculatorEngine
import java.util.Locale

enum class CalculatorMode(val label: String, val testTag: String) {
    STANDARD("Standard", "calc_mode_standard"),
    SCIENTIFIC("Scientific", "calc_mode_scientific"),
    BUSINESS("GST & Margin", "calc_mode_business"),
    EMI("Loan EMI", "calc_mode_emi"),
    SALARY("Salary", "calc_mode_salary"),
    UNITS("Unit Converter", "calc_mode_units")
}

@Composable
fun CalculatorHubScreen() {
    var selectedMode by rememberSaveable { mutableStateOf(CalculatorMode.STANDARD) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.calculator_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.calculator_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(CalculatorMode.entries) { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag(mode.testTag)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedMode) {
            CalculatorMode.STANDARD -> StandardScientificCalculator(isScientific = false)
            CalculatorMode.SCIENTIFIC -> StandardScientificCalculator(isScientific = true)
            CalculatorMode.BUSINESS -> BusinessGstMarginCalculator()
            CalculatorMode.EMI -> EmiLoanCalculator()
            CalculatorMode.SALARY -> SalaryPayrollCalculator()
            CalculatorMode.UNITS -> UnitConverterCalculator()
        }
    }
}

@Composable
private fun StandardScientificCalculator(isScientific: Boolean) {
    var expression by rememberSaveable { mutableStateOf("") }
    var displayResult by rememberSaveable { mutableStateOf("0") }
    var useDegrees by rememberSaveable { mutableStateOf(true) }
    var memoryValue by rememberSaveable { mutableDoubleStateOf(0.0) }
    val history = remember { mutableStateListOf<String>() }

    fun evaluateNow(commitToHistory: Boolean) {
        if (expression.isBlank()) {
            displayResult = "0"
            return
        }
        val res = CalculatorEngine.evaluateExpression(expression, useDegrees)
        res.fold(
            onSuccess = { v ->
                val formatted = CalculatorEngine.formatNumber(v)
                displayResult = formatted
                if (commitToHistory) {
                    history.add(0, "$expression = $formatted")
                    if (history.size > 12) history.removeAt(history.lastIndex)
                    expression = formatted
                }
            },
            onFailure = {
                if (commitToHistory) displayResult = "Error"
            }
        )
    }

    fun appendToken(token: String) {
        expression += token
        evaluateNow(commitToHistory = false)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (memoryValue != 0.0) "M: ${CalculatorEngine.formatNumber(memoryValue)}" else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        if (isScientific) {
                            FilterChip(
                                selected = useDegrees,
                                onClick = { useDegrees = !useDegrees; evaluateNow(false) },
                                label = { Text(if (useDegrees) "DEG" else "RAD") }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = expression.ifBlank { "0" },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = displayResult,
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("calc_result_display")
                    )
                }
            }
        }

        // Memory bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("MC", "MR", "M+", "M-").forEach { memKey ->
                    CalcKeyButton(
                        label = memKey,
                        isSecondary = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                        onClick = {
                            val currentVal = displayResult.toDoubleOrNull() ?: 0.0
                            when (memKey) {
                                "MC" -> memoryValue = 0.0
                                "MR" -> appendToken(CalculatorEngine.formatNumber(memoryValue))
                                "M+" -> memoryValue += currentVal
                                "M-" -> memoryValue -= currentVal
                            }
                        }
                    )
                }
            }
        }

        if (isScientific) {
            val sciRows = listOf(
                listOf("sin(", "cos(", "tan(", "π", "e"),
                listOf("log(", "ln(", "sqrt(", "^", "("),
                listOf(")", "abs(", "x²", "1/x", "%")
            )
            items(sciRows) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { key ->
                        CalcKeyButton(
                            label = key.removeSuffix("("),
                            isSecondary = true,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            onClick = {
                                when (key) {
                                    "x²" -> appendToken("^2")
                                    "1/x" -> {
                                        expression = "1/($expression)"
                                        evaluateNow(false)
                                    }
                                    else -> appendToken(key)
                                }
                            }
                        )
                    }
                }
            }
        }

        val standardRows = listOf(
            listOf("C", "⌫", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("00", "0", ".", "=")
        )
        items(standardRows) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val isPrimary = key == "="
                    val isOp = key in listOf("÷", "×", "−", "+", "C", "⌫", "%")
                    CalcKeyButton(
                        label = key,
                        isPrimary = isPrimary,
                        isSecondary = isOp && !isPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("calc_key_$key"),
                        onClick = {
                            when (key) {
                                "C" -> {
                                    expression = ""
                                    displayResult = "0"
                                }
                                "⌫" -> {
                                    if (expression.isNotEmpty()) {
                                        expression = expression.dropLast(1)
                                        evaluateNow(false)
                                    }
                                }
                                "=" -> evaluateNow(commitToHistory = true)
                                else -> appendToken(key)
                            }
                        }
                    )
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Recent Calculations",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(history) { entry ->
                Text(
                    text = entry,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CalcKeyButton(
    label: String,
    isPrimary: Boolean = false,
    isSecondary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = when {
        isPrimary -> MaterialTheme.colorScheme.primary
        isSecondary -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val content = when {
        isPrimary -> MaterialTheme.colorScheme.onPrimary
        isSecondary -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = if (!isPrimary && !isSecondary) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = content
            )
        }
    }
}

@Composable
private fun BusinessGstMarginCalculator() {
    var unitCostText by rememberSaveable { mutableStateOf("250") }
    var markupText by rememberSaveable { mutableStateOf("35") }
    var discountText by rememberSaveable { mutableStateOf("5") }
    var taxText by rememberSaveable { mutableStateOf("18") }
    var qtyText by rememberSaveable { mutableStateOf("10") }

    val result = remember(unitCostText, markupText, discountText, taxText, qtyText) {
        CalculatorEngine.calculateBusiness(
            unitCost = unitCostText.toDoubleOrNull() ?: 0.0,
            markupPercent = markupText.toDoubleOrNull() ?: 0.0,
            discountPercent = discountText.toDoubleOrNull() ?: 0.0,
            taxPercent = taxText.toDoubleOrNull() ?: 0.0,
            quantity = qtyText.toIntOrNull() ?: 1
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ResultSummaryCard(
                headline = "Final Total (Incl. Tax)",
                value = formatMoney(result.finalTotal),
                subtitle = "Net Profit ${formatMoney(result.profit)} (${String.format(Locale.US, "%.1f", result.effectiveMarginPercent)}% margin)"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Unit Cost (₹)", unitCostText, { unitCostText = it }, Modifier.weight(1f))
                NumericField("Quantity", qtyText, { qtyText = it.filter(Char::isDigit) }, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Markup %", markupText, { markupText = it }, Modifier.weight(1f))
                NumericField("Discount %", discountText, { discountText = it }, Modifier.weight(1f))
                NumericField("GST / Tax %", taxText, { taxText = it }, Modifier.weight(1f))
            }
        }
        item {
            BreakdownCard(
                rows = listOf(
                    "Net Cost" to formatMoney(result.netCost),
                    "Gross Selling Price" to formatMoney(result.baseSelling),
                    "Discount" to "-${formatMoney(result.discountAmount)}",
                    "Taxable Subtotal" to formatMoney(result.taxableSubtotal),
                    "Tax / GST Amount" to "+${formatMoney(result.taxAmount)}",
                    "Net Profit" to formatMoney(result.profit)
                )
            )
        }
    }
}

@Composable
private fun EmiLoanCalculator() {
    var principalText by rememberSaveable { mutableStateOf("50000") }
    var rateText by rememberSaveable { mutableStateOf("9.5") }
    var monthsText by rememberSaveable { mutableStateOf("36") }

    val result = remember(principalText, rateText, monthsText) {
        CalculatorEngine.calculateEmi(
            principal = principalText.toDoubleOrNull() ?: 0.0,
            annualRatePercent = rateText.toDoubleOrNull() ?: 0.0,
            tenureMonths = monthsText.toIntOrNull() ?: 12
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ResultSummaryCard(
                headline = "Monthly EMI",
                value = formatMoney(result.monthlyEmi),
                subtitle = "Total Payable ${formatMoney(result.totalPayable)} • Interest ${formatMoney(result.totalInterest)}"
            )
        }
        item {
            NumericField("Loan Principal (₹)", principalText, { principalText = it }, Modifier.fillMaxWidth())
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Annual Interest (%)", rateText, { rateText = it }, Modifier.weight(1f))
                NumericField("Tenure (Months)", monthsText, { monthsText = it.filter(Char::isDigit) }, Modifier.weight(1f))
            }
        }
        item {
            // Visual Principal vs Interest Split Bar
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Principal vs Interest Split", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(result.principalShare.coerceAtLeast(0.01f))
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Box(
                            modifier = Modifier
                                .weight((1f - result.principalShare).coerceAtLeast(0.01f))
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Principal ${(result.principalShare * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Interest ${((1f - result.principalShare) * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SalaryPayrollCalculator() {
    var annualGrossText by rememberSaveable { mutableStateOf("96000") }
    var bonusText by rememberSaveable { mutableStateOf("6000") }
    var taxPercentText by rememberSaveable { mutableStateOf("22") }
    var deductionsText by rememberSaveable { mutableStateOf("350") }

    val result = remember(annualGrossText, bonusText, taxPercentText, deductionsText) {
        CalculatorEngine.calculateSalary(
            annualGross = annualGrossText.toDoubleOrNull() ?: 0.0,
            annualBonus = bonusText.toDoubleOrNull() ?: 0.0,
            taxRatePercent = taxPercentText.toDoubleOrNull() ?: 0.0,
            monthlyDeductions = deductionsText.toDoubleOrNull() ?: 0.0
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ResultSummaryCard(
                headline = "Monthly Net Take-Home",
                value = formatMoney(result.monthlyNet),
                subtitle = "Annual Net ${formatMoney(result.annualNet)}"
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Annual Base (₹)", annualGrossText, { annualGrossText = it }, Modifier.weight(1f))
                NumericField("Annual Bonus (₹)", bonusText, { bonusText = it }, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumericField("Tax Rate (%)", taxPercentText, { taxPercentText = it }, Modifier.weight(1f))
                NumericField("Monthly Deductions (₹)", deductionsText, { deductionsText = it }, Modifier.weight(1f))
            }
        }
        item {
            BreakdownCard(
                rows = listOf(
                    "Monthly Gross" to formatMoney(result.monthlyGross),
                    "Estimated Monthly Tax" to "-${formatMoney(result.monthlyTax)}",
                    "Monthly Take-Home" to formatMoney(result.monthlyNet),
                    "Effective Daily Rate" to formatMoney(result.dailyRate),
                    "Effective Hourly Rate" to formatMoney(result.hourlyRate)
                )
            )
        }
    }
}

@Composable
private fun UnitConverterCalculator() {
    var category by rememberSaveable { mutableStateOf(CalculatorEngine.UnitCategory.LENGTH) }
    var inputText by rememberSaveable { mutableStateOf("100") }
    var fromUnit by rememberSaveable(category) { mutableStateOf(category.units.first()) }
    var toUnit by rememberSaveable(category) { mutableStateOf(category.units.getOrElse(1) { category.units.first() }) }

    val converted = remember(inputText, fromUnit, toUnit, category) {
        val v = inputText.toDoubleOrNull() ?: 0.0
        CalculatorEngine.convertUnit(v, fromUnit, toUnit, category)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CalculatorEngine.UnitCategory.entries) { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            fromUnit = cat.units.first()
                            toUnit = cat.units.getOrElse(1) { cat.units.first() }
                        },
                        label = { Text(cat.label) }
                    )
                }
            }
        }
        item {
            ResultSummaryCard(
                headline = "$fromUnit → $toUnit",
                value = "${CalculatorEngine.formatNumber(converted)} $toUnit",
                subtitle = "${inputText.ifBlank { "0" }} $fromUnit equals ${CalculatorEngine.formatNumber(converted)} $toUnit"
            )
        }
        item {
            NumericField("Value in $fromUnit", inputText, { inputText = it }, Modifier.fillMaxWidth())
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("From: $fromUnit", style = MaterialTheme.typography.labelLarge)
                IconButton(
                    onClick = {
                        val tmp = fromUnit
                        fromUnit = toUnit
                        toUnit = tmp
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap units")
                }
                Text("To: $toUnit", style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            Text("Select Source Unit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(category.units) { u ->
                    FilterChip(selected = fromUnit == u, onClick = { fromUnit = u }, label = { Text(u) })
                }
            }
        }
        item {
            Text("Select Target Unit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(category.units) { u ->
                    FilterChip(selected = toUnit == u, onClick = { toUnit = u }, label = { Text(u) })
                }
            }
        }
    }
}

@Composable
private fun ResultSummaryCard(headline: String, value: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = headline,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { it.isDigit() || it == '.' || it == '-' }
            onValueChange(filtered)
        },
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun BreakdownCard(rows: List<Pair<String, String>>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEachIndexed { idx, (label, amount) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        amount,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (idx != rows.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

private fun formatMoney(amount: Double): String =
    HrmsFormatters.formatRupees(amount)
