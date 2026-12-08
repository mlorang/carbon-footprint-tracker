package com.example.carbontracker

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import java.math.BigDecimal
import java.math.RoundingMode

private const val METERS_PER_MILE = 1609.344
private const val MAX_FIX_ACCURACY_METERS = 35f
private const val MIN_MOVEMENT_METERS = 5f
private const val MAX_FIX_GAP_SECONDS = 60.0
private const val MAX_SPEED_METERS_PER_SECOND = 65.0

@Composable
@SuppressLint("MissingPermission") // Checked before registering and again on resume.
internal fun GpsTripScreen(
    onStop: (BigDecimal) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val manager = remember(context) { context.getSystemService(LocationManager::class.java) }
    val gpsAvailable = manager?.allProviders?.contains(LocationManager.GPS_PROVIDER) == true
    fun hasPreciseLocation() = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPreciseLocation()) }
    var permissionRequested by rememberSaveable { mutableStateOf(false) }
    var gpsEnabled by remember { mutableStateOf(false) }
    var waitingForFix by remember { mutableStateOf(true) }
    var meters by rememberSaveable { mutableDoubleStateOf(0.0) }
    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = hasPreciseLocation() }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        granted = hasPreciseLocation()
    }

    LaunchedEffect(gpsAvailable) {
        if (gpsAvailable && !granted && !permissionRequested) {
            permissionRequested = true
            permissions.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = hasPreciseLocation()
    }
    if (manager != null && gpsAvailable && granted) {
        LifecycleStartEffect(manager, view) {
            var previousFix: Location? = null
            gpsEnabled = manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            waitingForFix = true
            val keepScreenOn = view.keepScreenOn
            view.keepScreenOn = true
            val startedAtNanos = SystemClock.elapsedRealtimeNanos()
            val listener = object : LocationListenerCompat {
                override fun onLocationChanged(location: Location) {
                    if (location.elapsedRealtimeNanos < startedAtNanos ||
                        !location.hasAccuracy() || location.accuracy > MAX_FIX_ACCURACY_METERS
                    ) return

                    waitingForFix = false
                    val previous = previousFix
                    if (previous != null) {
                        val seconds = (location.elapsedRealtimeNanos - previous.elapsedRealtimeNanos) / 1e9
                        if (seconds <= 0) return
                        if (seconds <= MAX_FIX_GAP_SECONDS) {
                            val distance = previous.distanceTo(location)
                            if (distance < MIN_MOVEMENT_METERS || distance / seconds > MAX_SPEED_METERS_PER_SECOND) return
                            meters += distance
                        }
                    }
                    previousFix = location
                }

                override fun onProviderEnabled(provider: String) {
                    gpsEnabled = true
                    waitingForFix = true
                }

                override fun onProviderDisabled(provider: String) {
                    gpsEnabled = false
                    previousFix = null
                }
            }
            try {
                manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            } catch (_: SecurityException) {
                granted = false
            }
            onStopOrDispose {
                manager.removeUpdates(listener)
                view.keepScreenOn = keepScreenOn
            }
        }
    }

    val miles = BigDecimal.valueOf(meters / METERS_PER_MILE).setScale(3, RoundingMode.HALF_UP)
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(stringResource(R.string.gps_trip_title), stringResource(R.string.gps_trip_description))
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.gps_trip_distance, miles.stripTrailingZeros().toPlainString()))
            Text(stringResource(when {
                !gpsAvailable -> R.string.gps_trip_unavailable
                !granted -> R.string.gps_trip_permission
                !gpsEnabled -> R.string.gps_trip_disabled
                waitingForFix -> R.string.gps_trip_waiting
                else -> R.string.gps_trip_recording
            }))
            if (gpsAvailable && (!granted || !gpsEnabled)) {
                TextButton(onClick = {
                    settings.launch(
                        if (granted) Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                    )
                }) {
                    Text(stringResource(R.string.gps_trip_open_settings))
                }
            }
            Button(
                onClick = { onStop(miles) },
                enabled = miles.signum() > 0,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gps_trip_stop))
            }
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gps_trip_cancel))
            }
        }
    }
}
