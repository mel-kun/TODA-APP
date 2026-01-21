package com.example.application

import android.content.Context
import android.graphics.Color
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.*
import com.google.maps.android.SphericalUtil
import kotlin.math.roundToInt

class RouteDrawer(private val context: Context) {
    private var currentPolyline: Polyline? = null
    private var pickupMarker: Marker? = null
    private var dropoffMarker: Marker? = null

    companion object {
        private const val AVERAGE_SPEED_KMH = 30.0
        private const val FALLBACK_PADDING = 1.3 // 30% padding for straight-line distance
        private const val PHILIPPINES_BOUNDS = LatLngBounds(
            LatLng(4.5870, 116.9284), // Southwest corner
            LatLng(19.5740, 126.6043)  // Northeast corner
        )
        private const val CAMERA_PADDING = 100 // pixels
    }

    fun drawRoute(
        map: GoogleMap,
        pickup: LatLng,
        dropoff: LatLng,
        onRouteDrawn: (distance: Double, duration: Int) -> Unit,
        onError: (String) -> Unit
    ) {
        clearPreviousRoute()

        if (!isWithinPhilippines(pickup) || !isWithinPhilippines(dropoff)) {
            onError("Location must be within the Philippines")
            return
        }

        // Add markers
        addMarkers(map, pickup, dropoff)

        try {
            // For now, we'll use a straight-line route as a placeholder
            // This will be replaced with actual route data from the API
            drawStraightLineRoute(map, pickup, dropoff)
            
            // Calculate distance and estimated duration
            val distance = calculateDistance(pickup, dropoff)
            val duration = estimateDuration(distance)
            
            // Move camera to show the entire route
            moveCamera(map, pickup, dropoff)
            
            onRouteDrawn(distance, duration)
        } catch (e: Exception) {
            onError("Failed to draw route: ${e.message}")
        }
    }

    private fun clearPreviousRoute() {
        currentPolyline?.remove()
        pickupMarker?.remove()
        dropoffMarker?.remove()
    }

    private fun isWithinPhilippines(location: LatLng): Boolean {
        return PHILIPPINES_BOUNDS.contains(location)
    }

    private fun addMarkers(map: GoogleMap, pickup: LatLng, dropoff: LatLng) {
        pickupMarker = map.addMarker(
            MarkerOptions()
                .position(pickup)
                .title("Pickup")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
        )

        dropoffMarker = map.addMarker(
            MarkerOptions()
                .position(dropoff)
                .title("Dropoff")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
        )
    }

    private fun drawStraightLineRoute(map: GoogleMap, pickup: LatLng, dropoff: LatLng) {
        val polylineOptions = PolylineOptions()
            .add(pickup, dropoff)
            .color(context.getColor(R.color.route_color_fallback))
            .width(10f)
            .geodesic(true)

        currentPolyline = map.addPolyline(polylineOptions)
    }

    private fun calculateDistance(pickup: LatLng, dropoff: LatLng): Double {
        val distanceInMeters = SphericalUtil.computeDistanceBetween(pickup, dropoff)
        return (distanceInMeters * FALLBACK_PADDING) / 1000 // Convert to kilometers with padding
    }

    private fun estimateDuration(distanceKm: Double): Int {
        return (distanceKm / AVERAGE_SPEED_KMH * 60).roundToInt() // Convert to minutes
    }

    private fun moveCamera(map: GoogleMap, pickup: LatLng, dropoff: LatLng) {
        val bounds = LatLngBounds.Builder()
            .include(pickup)
            .include(dropoff)
            .build()

        map.animateCamera(
            CameraUpdateFactory.newLatLngBounds(
                bounds,
                CAMERA_PADDING
            )
        )
    }
} 