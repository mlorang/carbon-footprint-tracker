package com.example.carbontracker

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.math.BigDecimal
import java.math.MathContext

private val mpgPattern = Regex("[0-9]*[.,]?[0-9]*")

// EPA tailpipe CO₂ per US gallon. Electricity and upstream emissions are outside this estimate.
internal enum class VehicleFuel(val labelRes: Int, val kgPerGallon: BigDecimal) {
    Gasoline(R.string.vehicle_gasoline, BigDecimal("8.887")),
    Diesel(R.string.vehicle_diesel, BigDecimal("10.180"))
}

internal data class VehicleProfile(val name: String, val fuel: VehicleFuel, val milesPerGallon: BigDecimal) {
    val kgPerMile: BigDecimal get() = fuel.kgPerGallon.divide(milesPerGallon, MathContext.DECIMAL64)
}

internal class VehicleSettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("vehicle_settings", Context.MODE_PRIVATE)

    fun load(): VehicleProfile? {
        val name = preferences.getString("name", null) ?: return null
        val fuel = VehicleFuel.entries.find { it.name == preferences.getString("fuel", null) } ?: return null
        val mpg = preferences.getString("mpg", null)?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
            ?: return null
        return VehicleProfile(name, fuel, mpg)
    }

    fun save(vehicle: VehicleProfile?) {
        val editor = preferences.edit()
        if (vehicle == null) {
            editor.remove("name").remove("fuel").remove("mpg")
        } else {
            editor.putString("name", vehicle.name)
                .putString("fuel", vehicle.fuel.name)
                .putString("mpg", vehicle.milesPerGallon.toPlainString())
        }
        editor.apply()
    }
}

@Composable
internal fun VehicleSettingsScreen(
    vehicle: VehicleProfile?,
    onSave: (VehicleProfile?) -> Unit,
    modifier: Modifier = Modifier
) {
    var name by rememberSaveable { mutableStateOf(vehicle?.name.orEmpty()) }
    var fuel by rememberSaveable { mutableStateOf(vehicle?.fuel ?: VehicleFuel.Gasoline) }
    var mpgInput by rememberSaveable { mutableStateOf(vehicle?.milesPerGallon?.toPlainString().orEmpty()) }
    val mpg = mpgInput.replace(',', '.').toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        ScreenHeader(stringResource(R.string.settings_title), stringResource(R.string.vehicle_settings_description))
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text(stringResource(R.string.vehicle_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.vehicle_fuel))
            VehicleFuel.entries.forEach { option ->
                FilterChip(
                    selected = option == fuel,
                    onClick = { fuel = option },
                    label = { Text(stringResource(option.labelRes)) }
                )
            }
            OutlinedTextField(
                value = mpgInput,
                onValueChange = { if (it.length <= 8 && mpgPattern.matches(it)) mpgInput = it },
                label = { Text(stringResource(R.string.vehicle_mpg)) },
                isError = mpgInput.isNotEmpty() && mpg == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                enabled = name.isNotBlank() && mpg != null,
                onClick = { mpg?.let { onSave(VehicleProfile(name.trim(), fuel, it)) } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.vehicle_save))
            }
            if (vehicle != null) {
                TextButton(onClick = { onSave(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.vehicle_clear))
                }
            }
        }
    }
}
