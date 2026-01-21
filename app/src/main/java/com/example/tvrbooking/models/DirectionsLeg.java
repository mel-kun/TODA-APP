package com.example.tvrbooking.models;

import com.google.android.gms.maps.model.LatLng;
import java.util.List;

public class DirectionsLeg {
    private String startAddress;
    private String endAddress;
    private LatLng startLocation;
    private LatLng endLocation;
    private String duration;
    private String distance;
    private List<DirectionsStep> steps;

    public DirectionsLeg(String startAddress, String endAddress, LatLng startLocation,
                        LatLng endLocation, String duration, String distance,
                        List<DirectionsStep> steps) {
        this.startAddress = startAddress;
        this.endAddress = endAddress;
        this.startLocation = startLocation;
        this.endLocation = endLocation;
        this.duration = duration;
        this.distance = distance;
        this.steps = steps;
    }

    public String getStartAddress() {
        return startAddress;
    }

    public String getEndAddress() {
        return endAddress;
    }

    public LatLng getStartLocation() {
        return startLocation;
    }

    public LatLng getEndLocation() {
        return endLocation;
    }

    public String getDuration() {
        return duration;
    }

    public String getDistance() {
        return distance;
    }

    public List<DirectionsStep> getSteps() {
        return steps;
    }
} 