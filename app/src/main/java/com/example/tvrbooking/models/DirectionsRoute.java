package com.example.tvrbooking.models;

import java.util.List;

public class DirectionsRoute {
    private List<DirectionsLeg> legs;
    private String overviewPolyline;
    private String summary;
    private String copyrights;
    private String warnings;
    private String waypointOrder;
    private Bounds bounds;

    public DirectionsRoute(List<DirectionsLeg> legs, String overviewPolyline, String summary,
                         String copyrights, String warnings, String waypointOrder, Bounds bounds) {
        this.legs = legs;
        this.overviewPolyline = overviewPolyline;
        this.summary = summary;
        this.copyrights = copyrights;
        this.warnings = warnings;
        this.waypointOrder = waypointOrder;
        this.bounds = bounds;
    }

    public List<DirectionsLeg> getLegs() {
        return legs;
    }

    public String getOverviewPolyline() {
        return overviewPolyline;
    }

    public String getSummary() {
        return summary;
    }

    public String getCopyrights() {
        return copyrights;
    }

    public String getWarnings() {
        return warnings;
    }

    public String getWaypointOrder() {
        return waypointOrder;
    }

    public Bounds getBounds() {
        return bounds;
    }

    public static class Bounds {
        private double northeastLat;
        private double northeastLng;
        private double southwestLat;
        private double southwestLng;

        public Bounds(double northeastLat, double northeastLng, double southwestLat, double southwestLng) {
            this.northeastLat = northeastLat;
            this.northeastLng = northeastLng;
            this.southwestLat = southwestLat;
            this.southwestLng = southwestLng;
        }

        public double getNortheastLat() {
            return northeastLat;
        }

        public double getNortheastLng() {
            return northeastLng;
        }

        public double getSouthwestLat() {
            return southwestLat;
        }

        public double getSouthwestLng() {
            return southwestLng;
        }
    }
} 