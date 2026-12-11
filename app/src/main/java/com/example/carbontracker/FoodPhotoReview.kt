package com.example.carbontracker

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale

@Composable
internal fun FoodPhotoReview(
    photo: Bitmap,
    onConfirm: (ScanEstimate) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    beforeConfirm: @Composable () -> Unit = {},
    api: FoodScanApi = remember {
        FoodScanApi(BuildConfig.LOGMEAL_API_TOKEN, BuildConfig.CLIMATIQ_API_KEY)
    }
) {
    val scope = rememberCoroutineScope()
    var foods by remember { mutableStateOf<List<RecognizedFood>>(emptyList()) }
    var selectedFood by remember { mutableStateOf<RecognizedFood?>(null) }
    var query by remember { mutableStateOf("") }
    var factors by remember { mutableStateOf<List<FoodEmissionFactor>>(emptyList()) }
    var factor by remember { mutableStateOf<FoodEmissionFactor?>(null) }
    var grams by remember { mutableStateOf("") }
    var estimate by remember { mutableStateOf<ScanEstimate?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var searched by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    suspend fun request(block: suspend () -> Unit) {
        busy = true
        error = null
        try { block() }
        catch (e: CancellationException) { throw e }
        catch (e: FoodApiException) { error = e.message }
        catch (e: IOException) { error = "Couldn’t reach the food service. Check your connection and try again." }
        catch (e: Exception) { error = "Couldn’t read the service response. Please try again." }
        finally { busy = false }
    }

    suspend fun search() {
        factor = null
        estimate = null
        factors = emptyList()
        searched = false
        request {
            factors = withContext(Dispatchers.IO) { api.searchFactors(query) }
            searched = true
        }
    }

    LaunchedEffect(photo, retry) {
        request {
            foods = withContext(Dispatchers.IO) {
                val jpeg = ByteArrayOutputStream().use {
                    check(photo.compress(Bitmap.CompressFormat.JPEG, 85, it))
                    it.toByteArray()
                }
                api.recognize(jpeg)
            }
            selectedFood = foods.first()
            query = foods.first().name
        }
        if (selectedFood != null) search()
    }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenHeader(stringResource(R.string.food_scan_review), stringResource(R.string.food_photo_review_description), onBack = onCancel)
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(photo.asImageBitmap(), stringResource(R.string.food_scan_captured_photo),
                Modifier.fillMaxWidth().height(180.dp))
            if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(R.string.food_photo_analyzing))
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                if (foods.isEmpty()) TextButton(onClick = { retry++ }, enabled = !busy) {
                    Text(stringResource(R.string.food_photo_retry))
                }
            }
            if (foods.isNotEmpty()) {
                Text(stringResource(R.string.food_photo_choose_food))
                foods.forEach { food ->
                    Row {
                        RadioButton(selected = selectedFood == food, enabled = !busy,
                            onClick = {
                                selectedFood = food
                                query = food.name
                                scope.launch { search() }
                            })
                        TextButton(enabled = !busy, onClick = {
                            selectedFood = food
                            query = food.name
                            scope.launch { search() }
                        }) { Text("${food.name} (${(food.confidence * 100).toInt()}%)") }
                    }
                }
                OutlinedTextField(query, onValueChange = {
                    query = it; factor = null; factors = emptyList(); estimate = null; searched = false
                }, enabled = !busy, label = { Text(stringResource(R.string.food_photo_search_label)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { scope.launch { search() } }, enabled = !busy && query.isNotBlank()) {
                    Text(stringResource(R.string.food_photo_search))
                }
                if (searched && factors.isEmpty()) Text(stringResource(R.string.food_photo_no_factor))
                if (factors.isNotEmpty()) Text(stringResource(R.string.food_photo_choose_factor))
                factors.forEach { candidate ->
                    OutlinedButton(onClick = { factor = candidate; estimate = null }, enabled = !busy,
                        modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text((if (factor == candidate) "✓ " else "") + candidate.name)
                            Text("${candidate.source} · ${candidate.region} · ${candidate.year}")
                        }
                    }
                }
                factor?.let {
                    Text(it.description)
                    Text(stringResource(R.string.food_photo_boundary, it.boundary))
                }
                OutlinedTextField(grams, onValueChange = { grams = it; estimate = null }, enabled = !busy,
                    label = { Text(stringResource(R.string.food_photo_weight)) },
                    supportingText = { Text(stringResource(R.string.food_photo_weight_help)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                val weight = grams.toIntOrNull()?.takeIf { it in 1..10000 }
                Button(onClick = {
                    val selected = factor ?: return@Button
                    val food = selectedFood ?: return@Button
                    val portion = weight ?: return@Button
                    scope.launch { request {
                        estimate = withContext(Dispatchers.IO) { api.estimate(food.name, portion, selected) }
                    } }
                }, enabled = !busy && weight != null && factor != null, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.food_photo_calculate))
                }
                estimate?.let { result ->
                    Text(stringResource(R.string.food_photo_result, String.format(Locale.US, "%.3f", result.co2eKg)))
                    Text(stringResource(R.string.food_photo_estimate_notice))
                    if (result.notices.isNotBlank()) Text(result.notices)
                    beforeConfirm()
                    Button(onClick = { if (!submitted) { submitted = true; onConfirm(result) } },
                        enabled = !busy && !submitted, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.food_scan_add_to_report))
                    }
                }
            }
            TextButton(onClick = onCancel) { Text(stringResource(R.string.food_photo_retake)) }
        }
    }
}
