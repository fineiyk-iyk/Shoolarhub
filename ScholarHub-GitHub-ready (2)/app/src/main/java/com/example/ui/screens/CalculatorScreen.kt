package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.ScientificCalculatorParser
import com.example.ui.components.ScholarCard
import com.example.ui.theme.MonoFontFamily

@Composable
fun CalculatorScreen(
    savedMemory: Double,
    savedDegreeMode: Boolean,
    savedHistory: List<String>,
    onSaveState: (Double, Boolean, List<String>) -> Unit
) {
    var expression by remember { mutableStateOf("") }
    var displayResult by remember { mutableStateOf("0") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isDegree by remember(savedDegreeMode) { mutableStateOf(savedDegreeMode) }
    var memory by remember(savedMemory) { mutableDoubleStateOf(savedMemory) }
    var history by remember(savedHistory) { mutableStateOf(savedHistory) }
    var showInverse by remember { mutableStateOf(false) }

    fun evaluateNow(commitToHistory: Boolean) {
        if (expression.isBlank()) {
            displayResult = "0"
            errorText = null
            return
        }
        ScientificCalculatorParser.evaluate(expression, isDegree).fold(
            onSuccess = { value ->
                val formatted = ScientificCalculatorParser.formatResult(value)
                displayResult = formatted
                errorText = null
                if (commitToHistory) {
                    val entry = "$expression = $formatted"
                    history = (listOf(entry) + history).take(25)
                    expression = formatted
                    onSaveState(memory, isDegree, history)
                }
            },
            onFailure = { err ->
                if (commitToHistory) {
                    errorText = err.message ?: "Syntax error"
                }
            }
        )
    }

    fun appendToken(token: String) {
        errorText = null
        expression += token
        evaluateNow(commitToHistory = false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Display Card
        ScholarCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isDegree,
                        onClick = {
                            isDegree = !isDegree
                            onSaveState(memory, isDegree, history)
                            evaluateNow(false)
                        },
                        label = { Text(if (isDegree) "DEG" else "RAD") }
                    )
                    FilterChip(
                        selected = showInverse,
                        onClick = { showInverse = !showInverse },
                        label = { Text("2nd") }
                    )
                }
                Text(
                    text = "M: ${ScientificCalculatorParser.formatResult(memory)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = expression.ifBlank { "0" },
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                textAlign = TextAlign.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_expression"),
                maxLines = 2
            )
            Text(
                text = errorText ?: displayResult,
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                color = if (errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calc_result"),
                maxLines = 1
            )
        }

        // Memory Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalcKey("MC", Modifier.weight(1f), isSecondary = true) {
                memory = 0.0
                onSaveState(memory, isDegree, history)
            }
            CalcKey("MR", Modifier.weight(1f), isSecondary = true) {
                appendToken(ScientificCalculatorParser.formatResult(memory))
            }
            CalcKey("M+", Modifier.weight(1f), isSecondary = true) {
                val curr = displayResult.toDoubleOrNull() ?: 0.0
                memory += curr
                onSaveState(memory, isDegree, history)
            }
            CalcKey("M-", Modifier.weight(1f), isSecondary = true) {
                val curr = displayResult.toDoubleOrNull() ?: 0.0
                memory -= curr
                onSaveState(memory, isDegree, history)
            }
        }

        // Scientific Functions Row 1 & 2
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalcKey(if (showInverse) "asin" else "sin", Modifier.weight(1f), isSecondary = true) {
                appendToken(if (showInverse) "asin(" else "sin(")
            }
            CalcKey(if (showInverse) "acos" else "cos", Modifier.weight(1f), isSecondary = true) {
                appendToken(if (showInverse) "acos(" else "cos(")
            }
            CalcKey(if (showInverse) "atan" else "tan", Modifier.weight(1f), isSecondary = true) {
                appendToken(if (showInverse) "atan(" else "tan(")
            }
            CalcKey("log", Modifier.weight(1f), isSecondary = true) { appendToken("log(") }
            CalcKey("ln", Modifier.weight(1f), isSecondary = true) { appendToken("ln(") }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CalcKey("√", Modifier.weight(1f), isSecondary = true) { appendToken("sqrt(") }
            CalcKey("x^y", Modifier.weight(1f), isSecondary = true) { appendToken("^") }
            CalcKey("exp", Modifier.weight(1f), isSecondary = true) { appendToken("exp(") }
            CalcKey("n!", Modifier.weight(1f), isSecondary = true) { appendToken("!") }
            CalcKey("π", Modifier.weight(1f), isSecondary = true) { appendToken("pi") }
        }

        // Main Keypad Grid
        val rows = listOf(
            listOf("C", "(", ")", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("e", "0", ".", "%")
        )
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { label ->
                    val isOp = label in listOf("÷", "×", "−", "+", "%", "(", ")")
                    val isClear = label == "C"
                    CalcKey(
                        label = label,
                        modifier = Modifier.weight(1f),
                        isAccent = isOp,
                        isDanger = isClear
                    ) {
                        when (label) {
                            "C" -> {
                                expression = ""
                                displayResult = "0"
                                errorText = null
                            }
                            else -> appendToken(label)
                        }
                    }
                }
            }
        }

        // Bottom Backspace & Equals Row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = {
                    if (expression.isNotEmpty()) {
                        expression = expression.dropLast(1)
                        evaluateNow(false)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace")
                Spacer(Modifier.width(6.dp))
                Text("DEL")
            }
            Button(
                onClick = { evaluateNow(commitToHistory = true) },
                modifier = Modifier
                    .weight(2f)
                    .height(48.dp)
                    .testTag("calc_equals_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("=", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        // History Section
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Calculation History", style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = {
                    history = emptyList()
                    onSaveState(memory, isDegree, history)
                }) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear history")
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(history) { entry ->
                    Surface(
                        onClick = {
                            expression = entry.substringBefore(" = ").trim()
                            evaluateNow(false)
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = entry,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    modifier: Modifier = Modifier,
    isSecondary: Boolean = false,
    isAccent: Boolean = false,
    isDanger: Boolean = false,
    onClick: () -> Unit
) {
    val container = when {
        isDanger -> MaterialTheme.colorScheme.errorContainer
        isAccent -> MaterialTheme.colorScheme.secondaryContainer
        isSecondary -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }
    val content = when {
        isDanger -> MaterialTheme.colorScheme.onErrorContainer
        isAccent -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .testTag("calc_key_$label"),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(2.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = container,
            contentColor = content
        )
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}
