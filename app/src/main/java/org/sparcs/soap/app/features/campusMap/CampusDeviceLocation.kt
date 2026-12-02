package org.sparcs.soap.app.features.campusMap

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.location.LocationRequestCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
internal fun rememberCampusLocationRequest(model: CampusMapViewModel): () -> Unit {
    val context = LocalContext.current
    val permissions = remember { arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION) }
    fun allowed(permission: String) = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var generation by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { generation++ }
    LifecycleResumeEffect(model, generation) {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = LocationListenerCompat { location: Location -> model.updateLocation(location) }
        model.updateLocation(null)
        if (permissions.any(::allowed)) {
            val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .filter { it in manager.allProviders && manager.isProviderEnabled(it) }
            val request = LocationRequestCompat.Builder(10_000).setMinUpdateDistanceMeters(5f).build()
            for (provider in providers) {
                runCatching {
                    LocationManagerCompat.requestLocationUpdates(manager, provider, request,
                        ContextCompat.getMainExecutor(context), listener)
                }
            }
            providers.mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.elapsedRealtimeNanos }?.let(model::updateLocation)
        }
        onPauseOrDispose { LocationManagerCompat.removeUpdates(manager, listener) }
    }
    return { if (permissions.none(::allowed)) launcher.launch(permissions) }
}
