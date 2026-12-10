package com.example.carbontracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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

@Composable
internal fun ManualFoodEntryScreen(
    onReview: (SampleFood, Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    initialEntry: FoodEntry? = null
) {
    val editing = initialEntry != null
    var selectedFood by rememberSaveable(initialEntry?.id) {
        mutableStateOf(initialEntry?.manualFood ?: SampleFood.ProteinBar)
    }
    var servingsInput by rememberSaveable(initialEntry?.id) {
        mutableStateOf((initialEntry?.servings ?: 1).toString())
    }
    val servings = servingsInput.toIntOrNull()?.takeIf { it in 1..9 }

    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            title = stringResource(if (editing) R.string.food_edit_title else R.string.manual_food_title),
            description = stringResource(if (editing) R.string.food_edit_description else R.string.manual_food_description),
            onBack = onCancel
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.manual_food_choose))
            SampleFood.entries.forEach { food ->
                FilterChip(
                    selected = food == selectedFood,
                    onClick = { selectedFood = food },
                    label = { Text(stringResource(food.labelRes)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                )
            }
            OutlinedTextField(
                value = servingsInput,
                onValueChange = { value ->
                    if (value.length <= 2 && value.all { it in '0'..'9' }) servingsInput = value
                },
                label = { Text(stringResource(R.string.manual_food_servings)) },
                supportingText = { Text(stringResource(R.string.manual_food_servings_hint)) },
                isError = servings == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.manual_food_sample_notice))
            if (servings != null) {
                Text(stringResource(
                    R.string.food_sample_estimate,
                    footprintLabel(selectedFood.tenthsKgPerServing * servings)
                ))
            }
            Button(
                onClick = { servings?.let { onReview(selectedFood, it) } },
                enabled = servings != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(if (editing) R.string.food_edit_save else R.string.manual_food_review))
            }
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(if (editing) R.string.food_edit_cancel else R.string.food_scan_back))
            }
        }
    }
}
