package com.appdoon.deskday.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import androidx.core.content.ContextCompat
import com.appdoon.deskday.core.NetworkParsing
import com.appdoon.deskday.core.SignalSnapshot
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.URL
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Captures a [SignalSnapshot] from whatever the granted permissions allow:
 * connectivity + subnet need nothing beyond normal app permissions, the
 * Wi-Fi name needs fine location, the position fix needs (background)
 * location, and the public IP is an opt-in web request.
 */
class AndroidSignalSource(private val context: Context) : SignalSource {

    private val connectivity: ConnectivityManager
        get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private fun hasFineLocation(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override suspend fun collect(includePublicIP: Boolean): SignalSnapshot {
        val network = connectivity.activeNetwork
        val capabilities = network?.let { connectivity.getNetworkCapabilities(it) }
        val linkProperties = network?.let { connectivity.getLinkProperties(it) }

        val isOnline = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val vpnActive = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        val interfaceType = when {
            capabilities == null -> null
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
            else -> "other"
        }

        val (ssid, bssid) = if (interfaceType == "wifi" && hasFineLocation()) wifiIdentity() else null to null
        val subnet = linkProperties?.let(::subnetOf)
        val position = if (hasFineLocation()) lastPosition() else null
        val publicIP = if (includePublicIP && isOnline) fetchPublicIP() else null

        return SignalSnapshot(
            ssid = ssid,
            bssid = bssid,
            subnet = subnet,
            publicIP = publicIP,
            latitude = position?.latitude,
            longitude = position?.longitude,
            accuracyMeters = position?.accuracyMeters,
            positionAgeSeconds = position?.ageSeconds ?: 0,
            interfaceType = interfaceType,
            vpnActive = vpnActive,
            isOnline = isOnline,
        )
    }

    // MARK: Wi-Fi

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun wifiIdentity(): Pair<String?, String?> {
        val wifi = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null to null
        val info = wifi.connectionInfo ?: return null to null
        val rawSsid = info.ssid
        val ssid = when {
            rawSsid == null || rawSsid == WifiManager.UNKNOWN_SSID -> null
            rawSsid.startsWith("\"") && rawSsid.endsWith("\"") -> rawSsid.substring(1, rawSsid.length - 1)
            else -> rawSsid
        }
        val bssid = info.bssid?.takeIf { it != "02:00:00:00:00:00" }
        return ssid to bssid
    }

    // MARK: Subnet

    private fun subnetOf(link: LinkProperties): String? {
        val ipv4 = link.linkAddresses.firstOrNull { it.address is Inet4Address } ?: return null
        val address = ipv4.address.hostAddress ?: return null
        return NetworkParsing.subnetCIDR(address, ipv4.prefixLength)
    }

    // MARK: Position

    data class Position(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Double?,
        val ageSeconds: Long,
    )

    @SuppressLint("MissingPermission")
    private suspend fun lastPosition(): Position? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        // Prefer a fresh fix, but settle for the cached one quickly.
        val location: Location = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        } ?: suspendCancellableCoroutine<Location?> { cont ->
            client.lastLocation
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        } ?: return null

        val ageMillis = System.currentTimeMillis() - location.time
        return Position(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
            ageSeconds = (ageMillis / 1000).coerceAtLeast(0L),
        )
    }

    // MARK: Public IP (opt-in)

    private suspend fun fetchPublicIP(): String? = withContext(Dispatchers.IO) {
        try {
            val connection = URL("https://api.ipify.org").openConnection() as HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.inputStream.bufferedReader().use { it.readText().trim() }
                .takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}
