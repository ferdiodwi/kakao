package id.ac.cocoavision.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import java.io.Closeable

class PhoneGps(context: Context, private val onFix: (Location) -> Unit, private val onError: (String) -> Unit) : Closeable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(LocationManager::class.java)
    private var started = false
    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) { onFix(Location(location)) }
        override fun onProviderDisabled(provider: String) { onError("GPS dimatikan. Aktifkan Lokasi di pengaturan HP.") }
        override fun onProviderEnabled(provider: String) { }
        @Deprecated("Compatibility with Android 8")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) { }
    }
    fun start() {
        if (started) return
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            onError("Izinkan lokasi presisi agar GPS dapat dicatat."); return
        }
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) { onError("Aktifkan GPS di pengaturan Lokasi HP."); return }
        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
            started = true
        } catch (error: SecurityException) { onError("Izin lokasi tidak tersedia: ${error.message.orEmpty()}") }
    }
    override fun close() {
        if (started) manager.removeUpdates(listener)
        started = false
    }
}

fun gpsAgeMs(location: Location): Long = ((SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000).coerceAtLeast(0)

