package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale

sealed interface LocationResult {
    data class Success(val location: CapturedLocation) : LocationResult
    data class Failure(val reason: String) : LocationResult
}

object LocationHelper {

    fun isLocationServiceEnabled(context: Context): Boolean {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return try {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(context: Context): LocationResult {
        if (!isLocationServiceEnabled(context)) {
            return LocationResult.Failure(
                "Layanan GPS tidak aktif. Aktifkan lokasi di pengaturan HP lalu coba kembali."
            )
        }

        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val location: Location? = client.getCurrentLocation(
                Priority.PRIORITY_HIGH_ACCURACY,
                cts.token
            ).await() ?: client.lastLocation.await()

            if (location == null) {
                return LocationResult.Failure(
                    "Lokasi tidak berhasil diperoleh. Pastikan berada di area terbuka atau sinyal GPS aktif lalu coba kembali."
                )
            }

            // Honest mock-location indicator check (cannot guarantee 100% detection on all devices)
            val isMocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                location.isMock
            } else {
                @Suppress("DEPRECATION")
                location.isFromMockProvider
            }
            val mockReasons = mutableListOf<String>()
            if (isMocked) {
                mockReasons.add("Provider menandai lokasi sebagai simulasi/mock")
            }
            if (location.accuracy > 1500f) {
                mockReasons.add("Akurasi rendah (${location.accuracy.toInt()}m)")
            }

            val addressText = reverseGeocode(context, location.latitude, location.longitude)
            LocationResult.Success(
                CapturedLocation(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracy.toDouble().coerceAtLeast(0.0),
                    address = addressText.take(280),
                    mockLocationSuspected = isMocked,
                    mockReason = mockReasons.joinToString("; ").take(190)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: SecurityException) {
            LocationResult.Failure("Izin lokasi ditolak. Izinkan akses lokasi untuk melakukan absensi.")
        } catch (e: Exception) {
            LocationResult.Failure("Gagal membaca GPS: ${e.localizedMessage ?: "kesalahan tidak diketahui"}")
        }
    }

    private suspend fun reverseGeocode(context: Context, lat: Double, lon: Double): String =
        withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) {
                    return@withContext String.format(Locale.US, "Koordinat %.6f, %.6f", lat, lon)
                }
                val geocoder = Geocoder(context, Locale("id", "ID"))
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lon, 1)
                val first = list?.firstOrNull()
                if (first != null) {
                    val parts = listOfNotNull(
                        first.thoroughfare ?: first.featureName,
                        first.subLocality,
                        first.locality,
                        first.subAdminArea,
                        first.adminArea
                    ).distinct().filter { it.isNotBlank() }
                    if (parts.isNotEmpty()) parts.joinToString(", ")
                    else first.getAddressLine(0) ?: String.format(Locale.US, "%.6f, %.6f", lat, lon)
                } else {
                    String.format(Locale.US, "Koordinat %.6f, %.6f", lat, lon)
                }
            } catch (_: Exception) {
                String.format(Locale.US, "Koordinat %.6f, %.6f", lat, lon)
            }
        }
}
