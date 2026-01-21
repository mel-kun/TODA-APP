package com.example.tvrbooking.models;

import com.google.firebase.database.IgnoreExtraProperties;
import android.location.Location;

@IgnoreExtraProperties
public class Driver {
    private String userId;
    private String requestId;
    private String name;
    private String email;
    private String phone;
    private String plateNumber;
    private String status;
    private Location currentLocation;
    private boolean isAvailable;
    private long lastLocationUpdate;
    private long timestamp;

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";
    public static final String STATUS_OFFLINE = "offline";
    public static final String STATUS_ONLINE = "online";
    public static final String STATUS_BUSY = "busy";
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "approved";
    public static final String STATUS_REJECTED = "rejected";

    // Default constructor required for Firebase
    public Driver() {
        this.currentLocation = new Location("network");
        this.isAvailable = false;
    }

    public Driver(String userId, String name, String email, String phone, String plateNumber) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.phone = phone;
        this.plateNumber = plateNumber;
        this.status = STATUS_ACTIVE;
        this.currentLocation = new Location("network");
        this.isAvailable = true;
        this.lastLocationUpdate = System.currentTimeMillis();
        this.timestamp = System.currentTimeMillis();
    }

    // Getters and Setters
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getPlateNumber() { return plateNumber; }
    public void setPlateNumber(String plateNumber) { this.plateNumber = plateNumber; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Location getCurrentLocation() { return currentLocation; }
    public void setCurrentLocation(Location location) {
        this.currentLocation = location;
        this.lastLocationUpdate = System.currentTimeMillis();
    }

    public boolean isAvailable() { return isAvailable; }
    public void setAvailable(boolean available) { isAvailable = available; }

    public long getLastLocationUpdate() { return lastLocationUpdate; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
} 