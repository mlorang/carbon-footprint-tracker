package com.example.carbontracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.provider.Settings
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Calendar
import java.util.UUID

@Composable
internal fun FoodScanScreen(
    previewFood: DemoScanFood,
    nextDemoScan: DemoScanFood,
    onDemoScan: (DemoScanFood) -> Unit,
    onAddToReport: (FoodEntry, Int) -> String,
    onUndoAdd: (String, String) -> Unit,
    onViewReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    // Defaults to the time bucket for the current hour; the user can pick another.
    var timeBucket by rememberSaveable {
        mutableStateOf(timeBucketIndex(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)))
    }
    var showCamera by rememberSaveable { mutableStateOf(false) }
    var selectedPreview by rememberSaveable(previewFood) { mutableStateOf(previewFood) }
    var demoScanFood by rememberSaveable { mutableStateOf<DemoScanFood?>(null) }
    var showManualEntry by rememberSaveable { mutableStateOf(false) }
    var manualFood by rememberSaveable { mutableStateOf<SampleFood?>(null) }
    var manualServings by rememberSaveable { mutableStateOf(1) }
    var addedDay by rememberSaveable { mutableStateOf<String?>(null) }
    var addedTenthsKg by rememberSaveable { mutableStateOf(0) }
    var addedFoodLabel by rememberSaveable { mutableStateOf(R.string.food_report_default) }
    var entryId by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var addedScanName by rememberSaveable { mutableStateOf<String?>(null) }
    var capturedPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var captureFailed by remember { mutableStateOf(false) }
    val reviewing = demoScanFood != null || manualFood != null
    val entryAdded = addedDay != null
    val reviewedEntry = FoodEntry(
        id = entryId,
        captured = false,
        manualFood = manualFood,
        servings = manualServings,
        demoScanFood = demoScanFood
    )

    fun closeCamera() {
        showCamera = false
        imageCapture = null
        capturing = false
        captureFailed = false
    }

    fun closeReview() {
        addedDay = null
        entryId = UUID.randomUUID().toString()
        demoScanFood = null
        addedScanName = null
        capturedPhoto = null
        manualFood = null
        manualServings = 1
    }

    fun scanDemoFood() {
        val food = if (demoScanFood == null) selectedPreview else nextDemoScan
        closeCamera()
        closeReview()
        demoScanFood = food
        onDemoScan(food)
    }

    fun captureFood() {
        val capture = imageCapture ?: return
        if (capturing) return
        capturing = true
        captureFailed = false
        view.display?.let { capture.targetRotation = it.rotation }
        capture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        if (imageCapture !== capture) return
                        capturedPhoto = runCatching { image.toUprightBitmap() }.getOrNull()
                        if (capturedPhoto != null) {
                            closeCamera()
                        } else {
                            capturing = false
                            captureFailed = true
                        }
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    if (imageCapture !== capture) return
                    capturing = false
                    captureFailed = true
                }
            }
        )
    }

    BackHandler(enabled = showCamera || reviewing || capturedPhoto != null || entryAdded || showManualEntry) {
        when {
            showManualEntry -> showManualEntry = false
            showCamera -> closeCamera()
            else -> closeReview()
        }
    }

    capturedPhoto?.let { photo ->
        FoodPhotoReview(
            photo = photo,
            onConfirm = { estimate ->
                val entry = FoodEntry(entryId, captured = true, scanEstimate = estimate)
                addedDay = onAddToReport(entry, timeBucketStartHours[timeBucket])
                addedTenthsKg = entry.footprintTenthsKg
                addedScanName = estimate.foodName
                capturedPhoto = null
            },
            onCancel = ::closeReview,
            modifier = modifier,
            beforeConfirm = { TimeOfDayPicker(timeBucket) { timeBucket = it } }
        )
        return
    }

    if (showManualEntry) {
        ManualFoodEntryScreen(
            onReview = { food, servings ->
                manualFood = food
                manualServings = servings
                showManualEntry = false
            },
            onCancel = { showManualEntry = false },
            modifier = modifier,
            initialEntry = reviewedEntry.takeIf { manualFood != null }
        )
        return
    }

    if (entryAdded) {
        Column(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ScreenHeader(
                onBack = ::closeReview,
                title = stringResource(R.string.food_scan_added),
                description = stringResource(
                    if (addedScanName == null) R.string.food_scan_added_description
                    else R.string.food_scan_api_added_description,
                    addedScanName ?: stringResource(addedFoodLabel),
                    footprintLabel(addedTenthsKg),
                    timeBucketLabel(timeBucket)
                )
            )
            Button(
                onClick = onViewReport,
                modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.food_scan_view_report))
            }
            TextButton(onClick = {
                addedDay?.let { day ->
                    onUndoAdd(entryId, day)
                    if (addedScanName != null) closeReview() else addedDay = null
                }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.food_scan_undo))
            }
            TextButton(onClick = {
                closeReview()
                selectedPreview = nextDemoScan
            }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.food_scan_scan_another))
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            onBack = if (reviewing) ::closeReview else null,
            title = stringResource(
                if (reviewing) R.string.food_scan_review else R.string.food_scan_title
            ),
            description = stringResource(
                when {
                    manualFood != null -> R.string.manual_food_review_description
                    demoScanFood != null -> R.string.food_scan_review_description
                    else -> R.string.food_scan_description
                }
            ),
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        if (manualFood == null) Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .aspectRatio(342f / 339f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF142B25)),
            contentAlignment = Alignment.Center
        ) {
            if (showCamera) {
                CameraPreview(onCaptureReady = { imageCapture = it })
            } else {
                val food = demoScanFood ?: selectedPreview
                Image(
                    painter = painterResource(food.photoRes),
                    contentDescription = stringResource(
                        if (food == DemoScanFood.ProteinBar) R.string.food_scan_protein_bar else food.labelRes
                    ),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (reviewing) {
                Text(stringResource(reviewedEntry.labelRes()))
                if (manualFood != null) {
                    Text(stringResource(R.string.manual_food_serving_count, manualServings))
                    TextButton(onClick = { showManualEntry = true }) {
                        Text(stringResource(R.string.food_scan_edit_food))
                    }
                } else {
                    ScanReviewMenu(
                        buttonLabel = stringResource(R.string.food_scan_change_food),
                        options = DemoScanFood.entries,
                        label = { stringResource(it.labelRes) },
                        onSelect = { demoScanFood = it }
                    )
                    ScanReviewMenu(
                        buttonLabel = stringResource(R.string.manual_food_serving_count, manualServings),
                        options = (1..9).toList(),
                        label = { it.toString() },
                        onSelect = { manualServings = it }
                    )
                }
                Text(stringResource(R.string.food_sample_estimate, footprintLabel(reviewedEntry.footprintTenthsKg)))
                TimeOfDayPicker(selected = timeBucket, onSelect = { timeBucket = it })
                Button(
                    onClick = {
                        if (addedDay == null) {
                            addedDay = onAddToReport(reviewedEntry, timeBucketStartHours[timeBucket])
                            addedTenthsKg = reviewedEntry.footprintTenthsKg
                            addedFoodLabel = reviewedEntry.labelRes()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.food_scan_add_to_report))
                }
                if (demoScanFood != null) {
                    TextButton(onClick = ::scanDemoFood) {
                        Text(stringResource(R.string.food_scan_demo_again))
                    }
                }
                TextButton(onClick = ::closeReview) {
                    Text(stringResource(R.string.food_scan_back))
                }
            } else {
                if (showCamera) {
                    Text(stringResource(R.string.food_scan_upload_notice))
                    Button(
                        onClick = ::captureFood,
                        enabled = imageCapture != null && !capturing,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(when {
                            capturing -> R.string.food_scan_capturing
                            captureFailed -> R.string.food_scan_try_again
                            else -> R.string.food_scan_capture
                        }))
                    }
                    if (captureFailed) {
                        Text(stringResource(R.string.food_scan_capture_failed))
                    }
                }
                Button(
                    onClick = ::scanDemoFood,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF19664C))
                ) {
                    Text(stringResource(R.string.food_scan_start_demo), color = Color.White)
                }
                TextButton(
                    onClick = { if (showCamera) closeCamera() else showCamera = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            if (showCamera) R.string.food_scan_close_camera else R.string.food_scan_open_camera
                        )
                    )
                }
                TextButton(
                    onClick = {
                        closeCamera()
                        showManualEntry = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.manual_food_enter))
                }
            }
        }
    }
}

@Composable
private fun <T> ScanReviewMenu(
    buttonLabel: String,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(buttonLabel)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** Dropdown for the time of day a scanned food is logged under. Options match the Report's time buckets. */
@Composable
private fun TimeOfDayPicker(selected: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.food_scan_time_of_day))
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(timeBucketLabel(selected))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                timeBucketStartHours.indices.forEach { index ->
                    DropdownMenuItem(
                        text = { Text(timeBucketLabel(index)) },
                        onClick = {
                            onSelect(index)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(onCaptureReady: (ImageCapture?) -> Unit) {
    val context = LocalContext.current
    val hasRearCamera = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)
    }
    fun hasCameraPermission() = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    var permissionGranted by remember { mutableStateOf(hasCameraPermission()) }
    var requestedPermission by rememberSaveable { mutableStateOf(false) }
    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
    }
    val openSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        permissionGranted = hasCameraPermission()
    }

    LaunchedEffect(hasRearCamera) {
        if (hasRearCamera && !permissionGranted && !requestedPermission) {
            requestedPermission = true
            requestPermission.launch(Manifest.permission.CAMERA)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        permissionGranted = hasCameraPermission()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when {
            !hasRearCamera -> CameraUnavailableMessage()
            permissionGranted -> RearCameraPreview(onCaptureReady, Modifier.fillMaxSize())
            requestedPermission -> Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.food_scan_camera_permission),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                TextButton(onClick = {
                    openSettings.launch(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri()
                        )
                    )
                }) {
                    Text(stringResource(R.string.food_scan_camera_settings), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun CameraUnavailableMessage() {
    Text(
        text = stringResource(R.string.food_scan_camera_unavailable),
        modifier = Modifier.padding(16.dp),
        color = Color.White,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun RearCameraPreview(
    onCaptureReady: (ImageCapture?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val preview = remember { Preview.Builder().build() }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    )
                    .build()
            )
            .build()
    }
    var cameraUnavailable by remember { mutableStateOf(false) }

    DisposableEffect(context, lifecycleOwner, preview, imageCapture) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null
        var disposed = false
        cameraUnavailable = false
        providerFuture.addListener({
            if (!disposed) {
                cameraUnavailable = runCatching {
                    val provider = providerFuture.get()
                    provider.bindToLifecycle(
                        lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture
                    )
                    boundProvider = provider
                    onCaptureReady(imageCapture)
                }.isFailure
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed = true
            onCaptureReady(null)
            boundProvider?.unbind(preview, imageCapture)
        }
    }

    if (cameraUnavailable) {
        CameraUnavailableMessage()
    } else {
        AndroidView(
            factory = { viewContext ->
                PreviewView(viewContext).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    preview.setSurfaceProvider(surfaceProvider)
                }
            },
            modifier = modifier,
            onReset = null,
            onRelease = { preview.setSurfaceProvider(null) }
        )
    }
}

private fun ImageProxy.toUprightBitmap(): Bitmap {
    val bitmap = toBitmap()
    val rotation = imageInfo.rotationDegrees
    if (rotation == 0) return bitmap
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
