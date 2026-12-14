package com.promulticam.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import java.util.Locale

/* Where a phone is, as "area, town" only (never the exact spot). Shared inside the studio only; never saved in a video. */
object Loc {
    fun allowed(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    fun get(c: Context, cb: (String?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        if (!allowed(c)) { cb(null); return }
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        fun name(l: Location?) { Thread { val s = l?.let { area(c, it) }; main.post { cb(s) } }.start() }
        val last = try { lm.getProviders(true).mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (e: SecurityException) { null } }.maxByOrNull { it.time } } catch (e: Exception) { null }
        if (last != null && System.currentTimeMillis() - last.time < 30 * 60_000L) { name(last); return }
        val prov = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else LocationManager.GPS_PROVIDER
        try {
            if (Build.VERSION.SDK_INT >= 30) lm.getCurrentLocation(prov, null, c.mainExecutor) { l -> name(l ?: last) }
            else @Suppress("DEPRECATION") lm.requestSingleUpdate(prov, { l -> name(l) }, Looper.getMainLooper())
        } catch (e: Exception) { name(last) }
    }
    private fun area(c: Context, l: Location): String? = try {
        @Suppress("DEPRECATION") val a = Geocoder(c, Locale.getDefault()).getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()
        if (a == null) null else listOfNotNull(a.subLocality ?: a.thoroughfare?.let { null }, a.locality ?: a.subAdminArea ?: a.adminArea).distinct().joinToString(", ").ifEmpty { null }
    } catch (e: Exception) { null }
}
