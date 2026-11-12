package com.zouhu.speedlimit.data.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import com.zouhu.speedlimit.domain.model.GpsSample
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class GnssLocationSource(context: Context) {
    private val appContext = context.applicationContext
    private val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    @SuppressLint("MissingPermission")
    fun samples(): Flow<GpsSample> = callbackFlow {
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.toSample())
            }
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {
                trySend(GpsSample())
            }
            @Deprecated("Android framework deprecated")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        val fine = appContext.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (fine && lm.allProviders.contains(LocationManager.GPS_PROVIDER)) {
            try {
                // Must supply a Looper: the no-Looper overload builds a Handler on the calling
                // thread, which crashes when collected on Dispatchers.Default (no Looper).
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, android.os.Looper.getMainLooper())
            } catch (e: SecurityException) {
                // Permission revoked mid-session: emit no fix rather than crash.
            }
        }
        awaitClose { lm.removeUpdates(listener) }
    }

    private fun Location.toSample() = GpsSample(
        latitude = latitude,
        longitude = longitude,
        speedMps = if (hasSpeed()) speed.toDouble() else 0.0,
        bearingDeg = if (hasBearing()) bearing.toDouble() else 0.0,
        accuracyM = if (hasAccuracy()) accuracy else 0f,
        timestampMs = time,
        hasFix = true,
    )
}