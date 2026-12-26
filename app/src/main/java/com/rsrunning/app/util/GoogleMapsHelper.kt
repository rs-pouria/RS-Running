package com.rsrunning.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.rsrunning.app.domain.RouteLatLon

object GoogleMapsHelper {
    /**
     * Opens the exact live coordinate or workout start point inside Google Maps
     * (falling back cleanly to browser or generic geo URI if Google Maps isn't installed).
     */
    fun openLocationInGoogleMaps(context: Context, lat: Double, lon: Double, label: String = "RS Running") {
        val encodedLabel = Uri.encode(label)
        val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($encodedLabel)&z=16")
        val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mapsIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, geoUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: ActivityNotFoundException) {
                val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=$lat,$lon")
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        }
    }

    /**
     * Opens a saved workout route's start → mid → finish waypoints in Google Maps directions mode.
     */
    fun openRouteInGoogleMaps(context: Context, points: List<RouteLatLon>, label: String) {
        if (points.isEmpty()) return
        if (points.size == 1) {
            openLocationInGoogleMaps(context, points.first().lat, points.first().lon, label)
            return
        }
        val start = points.first()
        val end = points.last()
        val mid = points[points.size / 2]
        val url = "https://www.google.com/maps/dir/?api=1" +
            "&origin=${start.lat},${start.lon}" +
            "&destination=${end.lat},${end.lon}" +
            "&waypoints=${mid.lat},${mid.lon}" +
            "&travelmode=walking"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openLocationSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
