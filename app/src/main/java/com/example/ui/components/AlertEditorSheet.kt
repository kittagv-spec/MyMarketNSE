package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AlertConditionType
import com.example.data.remote.NseUniverse
import com.example.ui.theme.LocalMarketColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlertEditorSheet(
    symbol: String,
    displayName: String,
    currentPrice: Double?,
    initialCondition: AlertConditionType = AlertConditionType.PRICE_ABOVE,
    initialTarget: Double? = null,
    onDismiss: () -> Unit,
    onSave: (AlertConditionType, Double, String) -> Unit
) {
    val marketColors = LocalMarketColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCondition by remember { mutableStateOf(initialCondition) }
    val defaultValue = initialTarget
        ?: when (initialCondition) {
            AlertConditionType.PRICE_ABOVE -> currentPrice?.let { it * 1.03 } ?: 0.0
            AlertConditionType.PRICE_BELOW -> currentPrice?.let { it * 0.97 } ?: 0.0
            AlertConditionType.PCT_CHANGE_UP -> 2.5
            AlertConditionType.PCT_CHANGE_DOWN -> 2.5
            AlertConditionType.RSI_OVERBOUGHT -> 70.0
            AlertConditionType.RSI_OVERSOLD -> 30.0
        }
    var targetInput by remember {
        mutableStateOf(
            if (defaultValue > 0.0) "%.2f".format(Locale.ENGLISH, defaultValue) else ""
        )
    }
    var noteInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Set Alert • ${NseUniverse.toShortSymbol(symbol)}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = displayName + (currentPrice?.let { " • Live ${Formatters.formatInr(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = marketColors.mutedText
                )
            }

            Text(
                text = "TRIGGER CONDITION",
                style = MaterialTheme.typography.labelSmall,
                color = marketColors.mutedText
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AlertConditionType.entries.forEach { condition ->
                    FilterChip(
                        selected = selectedCondition == condition,
                        onClick = {
                            selectedCondition = condition
                            validationError = null
                            val preset = when (condition) {
                                AlertConditionType.PRICE_ABOVE -> currentPrice?.let { it * 1.03 }
                                AlertConditionType.PRICE_BELOW -> currentPrice?.let { it * 0.97 }
                                AlertConditionType.PCT_CHANGE_UP -> 2.5
                                AlertConditionType.PCT_CHANGE_DOWN -> 2.5
                                AlertConditionType.RSI_OVERBOUGHT -> 70.0
                                AlertConditionType.RSI_OVERSOLD -> 30.0
                            }
                            if (preset != null) {
                                targetInput = "%.2f".format(Locale.ENGLISH, preset)
                            }
                        },
                        label = { Text(condition.label) },
                        modifier = Modifier.testTag("alert_condition_${condition.name.lowercase()}")
                    )
                }
            }

            OutlinedTextField(
                value = targetInput,
                onValueChange = {
                    targetInput = it
                    validationError = null
                },
                label = {
                    val unitHint = when (selectedCondition) {
                        AlertConditionType.PRICE_ABOVE, AlertConditionType.PRICE_BELOW -> "Target Price (₹)"
                        AlertConditionType.PCT_CHANGE_UP, AlertConditionType.PCT_CHANGE_DOWN -> "Move Threshold (%)"
                        AlertConditionType.RSI_OVERBOUGHT, AlertConditionType.RSI_OVERSOLD -> "RSI Level (0–100)"
                    }
                    Text(unitHint)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alert_target_input")
            )

            OutlinedTextField(
                value = noteInput,
                onValueChange = { noteInput = it.take(300) },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g., Breakout watch above resistance") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alert_note_input")
            )

            if (!validationError.isNullOrBlank()) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = marketColors.bearish
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("alert_cancel_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val parsed = targetInput.trim().toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0 || parsed > 10_000_000.0) {
                            validationError = "Enter a valid positive target value."
                            return@Button
                        }
                        if ((selectedCondition == AlertConditionType.RSI_OVERBOUGHT ||
                                    selectedCondition == AlertConditionType.RSI_OVERSOLD) &&
                            parsed > 100.0
                        ) {
                            validationError = "RSI target must be between 1 and 100."
                            return@Button
                        }
                        onSave(selectedCondition, parsed, noteInput.trim())
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("alert_save_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Save Alert")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
