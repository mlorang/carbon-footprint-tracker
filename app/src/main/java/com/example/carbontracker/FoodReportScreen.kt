package com.example.carbontracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FoodReportScreen(
    entries: List<FoodEntry>,
    removedEntry: FoodEntry?,
    onRemove: (FoodEntry) -> Unit,
    onUndoRemove: () -> Unit,
    onEdit: (String, SampleFood, Int) -> Unit,
    onScanFood: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingEntry = entries.find { it.id == editingId && it.manualFood != null }
    BackHandler(enabled = editingEntry != null) { editingId = null }
    if (editingEntry != null) {
        ManualFoodEntryScreen(
            initialEntry = editingEntry,
            onReview = { food, servings ->
                onEdit(editingEntry.id, food, servings)
                editingId = null
            },
            onCancel = { editingId = null },
            modifier = modifier
        )
        return
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            title = stringResource(R.string.food_report_title),
            description = stringResource(R.string.food_report_description)
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.food_report_total), color = Color(0xFFCEE57D))
                    Text(
                        stringResource(
                            R.string.food_report_footprint,
                            footprintLabel(entries.sumOf { it.footprintTenthsKg })
                        ),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp
                    )
                }
            }
            Text(stringResource(R.string.food_report_sample_notice))
            if (removedEntry != null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.food_report_removed, foodEntryName(removedEntry)))
                        TextButton(onClick = onUndoRemove, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.food_report_undo))
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                Text(stringResource(R.string.food_report_empty))
            }
            entries.forEach { entry ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val manualFood = entry.manualFood
                        val name = foodEntryName(entry)
                        Text(
                            name,
                            fontWeight = FontWeight.Bold
                        )
                        if (manualFood != null) {
                            Text(stringResource(R.string.manual_food_serving_count, entry.servings))
                        }
                        val scan = entry.scanEstimate
                        if (scan != null) {
                            Text(stringResource(R.string.food_photo_result,
                                java.lang.String.format(java.util.Locale.US, "%.3f", scan.co2eKg)))
                            Text(stringResource(R.string.food_photo_saved_details,
                                scan.grams, scan.factor.source, scan.factor.region, scan.factor.year))
                            Text(scan.factor.name)
                            Text(stringResource(R.string.food_photo_boundary, scan.factor.boundary))
                            if (scan.notices.isNotBlank()) Text(scan.notices)
                        } else {
                            Text(stringResource(R.string.food_sample_estimate, footprintLabel(entry.footprintTenthsKg)))
                        }
                        val removeDescription = stringResource(R.string.food_report_remove_description, name)
                        val editDescription = stringResource(R.string.food_edit_description_accessibility, name)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (manualFood != null) {
                                TextButton(
                                    onClick = { editingId = entry.id },
                                    modifier = Modifier.heightIn(min = 48.dp).semantics {
                                        contentDescription = editDescription
                                    }
                                ) {
                                    Text(stringResource(R.string.food_edit_action))
                                }
                            }
                            TextButton(
                                onClick = { onRemove(entry) },
                                modifier = Modifier.heightIn(min = 48.dp).semantics {
                                    contentDescription = removeDescription
                                }
                            ) {
                                Text(stringResource(R.string.food_report_remove))
                            }
                        }
                    }
                }
            }
            Button(
                onClick = onScanFood,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.food_scan_scan_another))
            }
        }
    }
}

@Composable
private fun foodEntryName(entry: FoodEntry): String = when {
    entry.scanEstimate != null -> entry.scanEstimate.foodName
    entry.manualFood != null -> stringResource(entry.manualFood.labelRes)
    entry.defaultScanFood != null -> stringResource(
        R.string.food_report_named_default, stringResource(entry.defaultScanFood.labelRes)
    )
    entry.captured -> stringResource(R.string.food_report_captured)
    else -> stringResource(R.string.food_report_default)
}
