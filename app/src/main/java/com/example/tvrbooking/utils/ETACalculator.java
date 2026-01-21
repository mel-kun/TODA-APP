package com.example.tvrbooking.utils;

import android.location.Location;
import com.google.android.gms.maps.model.LatLng;
import java.util.concurrent.TimeUnit;

public class ETACalculator {
    private static final double AVERAGE_SPEED_KMH = 30.0; // Average speed in km/h

    public static int calculateETA(LatLng origin, LatLng destination) {
        float[] results = new float[1];
        Location.distanceBetween(
                origin.latitude, origin.longitude,
                destination.latitude, destination.longitude,
                results
        );

        double distanceKm = results[0] / 1000.0; // Convert meters to kilometers
        double timeHours = distanceKm / AVERAGE_SPEED_KMH;
        return (int) Math.ceil(timeHours * 60); // Convert hours to minutes
    }

    public static String getETAText(int minutes) {
        if (minutes < 1) {
            return "Arriving now";
        } else if (minutes == 1) {
            return "Arriving in 1 minute";
        } else if (minutes < 60) {
            return String.format("Arriving in %d minutes", minutes);
        } else {
            int hours = (int) TimeUnit.MINUTES.toHours(minutes);
            int remainingMinutes = minutes - (int) TimeUnit.HOURS.toMinutes(hours);
            if (remainingMinutes == 0) {
                return String.format("Arriving in %d hour%s", 
                        hours, hours > 1 ? "s" : "");
            } else {
                return String.format("Arriving in %d hour%s %d minute%s",
                        hours, hours > 1 ? "s" : "",
                        remainingMinutes, remainingMinutes > 1 ? "s" : "");
            }
        }
    }
} 