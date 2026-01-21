package com.example.tvrbooking.models;

import com.google.android.gms.maps.model.LatLng;

public class DirectionsStep {
    private String htmlInstructions;
    private String distance;
    private String duration;
    private LatLng startLocation;
    private LatLng endLocation;
    private String polyline;
    private String travelMode;
    private String maneuver;

    public DirectionsStep(String htmlInstructions, String distance, String duration,
                         LatLng startLocation, LatLng endLocation, String polyline,
                         String travelMode, String maneuver) {
        this.htmlInstructions = htmlInstructions;
        this.distance = distance;
        this.duration = duration;
        this.startLocation = startLocation;
        this.endLocation = endLocation;
        this.polyline = polyline;
        this.travelMode = travelMode;
        this.maneuver = maneuver;
    }

    public String getHtmlInstructions() {
        return htmlInstructions;
    }

    public String getDistance() {
        return distance;
    }

    public String getDuration() {
        return duration;
    }

    public LatLng getStartLocation() {
        return startLocation;
    }

    public LatLng getEndLocation() {
        return endLocation;
    }

    public String getPolyline() {
        return polyline;
    }

    public String getTravelMode() {
        return travelMode;
    }

    public String getManeuver() {
        return maneuver;
    }
} 