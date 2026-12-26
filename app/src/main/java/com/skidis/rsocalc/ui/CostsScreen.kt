package com.skidis.rsocalc.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.skidis.rsocalc.domain.CostSettings
import com.skidis.rsocalc.service.CostSettingsRepository
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

@Composable
fun CostsScreen(
    repository: CostSettingsRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val initial = remember { repository.load() }

    var fuelCentsText by remember { mutableStateOf(formatCentsInput(initial.fuelPerMile)) }
    var otherCentsText by remember { mutableStateOf(formatCentsInput(initial.otherPerMile)) }
    var timePerRideText by remember { mutableStateOf(formatInput(initial.addedTimePerRideMinutes)) }
    var timePerStopText by remember { mutableStateOf(formatInput(initial.addedTimePerStopMinutes)) }
    var timePerScheduledText by remember { mutableStateOf(formatInput(initial.addedTimePerScheduledMinutes)) }
    var taxRateText by remember { mutableStateOf(formatInput(initial.marginalTaxRatePercent)) }
    var deductionCentsText by remember { mutableStateOf(formatCentsInput(initial.mileageDeductionPerMile)) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val parsedFuelCents = fuelCentsText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedOtherCents = otherCentsText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedRideMin = timePerRideText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedStopMin = timePerStopText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedScheduledMin = timePerScheduledText.toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedTaxRate = taxRateText.toDoubleOrNull()?.takeIf { it in 0.0..100.0 }
    val parsedDeductionCents = deductionCentsText.toDoubleOrNull()?.takeIf { it >= 0.0 }

    val allValid = parsedFuelCents != null &&
        parsedOtherCents != null &&
        parsedRideMin != null &&
        parsedStopMin != null &&
        parsedScheduledMin != null &&
        parsedTaxRate != null &&
        parsedDeductionCents != null

    val hasUnsavedChanges = if (allValid) {
        isDifferent(parsedFuelCents!! / 100.0, initial.fuelPerMile) ||
            isDifferent(parsedOtherCents!! / 100.0, initial.otherPerMile) ||
            isDifferent(parsedRideMin!!, initial.addedTimePerRideMinutes) ||
            isDifferent(parsedStopMin!!, initial.addedTimePerStopMinutes) ||
            isDifferent(parsedScheduledMin!!, initial.addedTimePerScheduledMinutes) ||
            isDifferent(parsedTaxRate!!, initial.marginalTaxRatePercent) ||
            isDifferent(parsedDeductionCents!! / 100.0, initial.mileageDeductionPerMile)
    } else {
        // An invalid edit still counts as a change from the saved state.
        true
    }

    val canSave = allValid && hasUnsavedChanges

    fun requestBack() {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showDiscardDialog = true
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("Going back now will lose all unsaved changes on this screen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    }
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep Editing")
                }
            }
        )
    }

    val combinedPerMile = if (parsedFuelCents != null && parsedOtherCents != null) {
        val totalCents = parsedFuelCents + parsedOtherCents
        "${"%.1f".format(totalCents)}¢/mi ($${"%.3f".format(totalCents / 100.0)}/mi) combined"
    } else {
        "Enter valid ¢/mi values"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(onClick = { requestBack() }) {
                Text("← Back")
            }
            Text(
                text = "Costs",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. Vehicle Costs
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Vehicle Costs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                DecimalInputField(
                    label = "Fuel / Energy cost (¢/mi)",
                    value = fuelCentsText,
                    onValueChange = { fuelCentsText = it },
                    isError = parsedFuelCents == null
                )
                DecimalInputField(
                    label = "Other cost (¢/mi — depr., tires, maint.)",
                    value = otherCentsText,
                    onValueChange = { otherCentsText = it },
                    isError = parsedOtherCents == null
                )
                Text(
                    text = combinedPerMile,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. Friction Costs
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Friction Costs (Time Added)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                DecimalInputField(
                    label = "Added time per ride (min)",
                    value = timePerRideText,
                    onValueChange = { timePerRideText = it },
                    isError = parsedRideMin == null
                )
                DecimalInputField(
                    label = "Added time per stop (min)",
                    value = timePerStopText,
                    onValueChange = { timePerStopText = it },
                    isError = parsedStopMin == null
                )
                DecimalInputField(
                    label = "Added time for scheduled ride (min)",
                    value = timePerScheduledText,
                    onValueChange = { timePerScheduledText = it },
                    isError = parsedScheduledMin == null
                )
            }
        }

        // 3. Taxes
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Taxes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                DecimalInputField(
                    label = "Marginal tax rate (%)",
                    value = taxRateText,
                    onValueChange = { taxRateText = it },
                    isError = parsedTaxRate == null
                )
                DecimalInputField(
                    label = "IRS mileage deduction (¢/mi)",
                    value = deductionCentsText,
                    onValueChange = { deductionCentsText = it },
                    isError = parsedDeductionCents == null
                )
                Text(
                    text = "Tax is unclamped: high-deadhead rides can show a small negative tax offset.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    val defaults = CostSettings()
                    fuelCentsText = formatCentsInput(defaults.fuelPerMile)
                    otherCentsText = formatCentsInput(defaults.otherPerMile)
                    timePerRideText = formatInput(defaults.addedTimePerRideMinutes)
                    timePerStopText = formatInput(defaults.addedTimePerStopMinutes)
                    timePerScheduledText = formatInput(defaults.addedTimePerScheduledMinutes)
                    taxRateText = formatInput(defaults.marginalTaxRatePercent)
                    deductionCentsText = formatCentsInput(defaults.mileageDeductionPerMile)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Reset Defaults")
            }
            Button(
                enabled = canSave,
                onClick = {
                    repository.save(
                        CostSettings(
                            fuelPerMile = parsedFuelCents!! / 100.0,
                            otherPerMile = parsedOtherCents!! / 100.0,
                            addedTimePerRideMinutes = parsedRideMin!!,
                            addedTimePerStopMinutes = parsedStopMin!!,
                            addedTimePerScheduledMinutes = parsedScheduledMin!!,
                            marginalTaxRatePercent = parsedTaxRate!!,
                            mileageDeductionPerMile = parsedDeductionCents!! / 100.0
                        )
                    )
                    Toast.makeText(context, "Cost settings saved", Toast.LENGTH_SHORT).show()
                    onBack()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Save")
            }
        }
    }
}

@Composable
private fun DecimalInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun formatCentsInput(dollarsPerMile: Double): String {
    return BigDecimal.valueOf(dollarsPerMile)
        .multiply(BigDecimal.valueOf(100))
        .setScale(4, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}

private fun formatInput(value: Double): String {
    return BigDecimal.valueOf(value)
        .setScale(4, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
}

private fun isDifferent(a: Double, b: Double): Boolean {
    return abs(a - b) > 1e-6
}