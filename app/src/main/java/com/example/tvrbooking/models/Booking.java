package com.example.tvrbooking.models;

import java.io.Serializable;
import java.util.Date;
import android.location.Location;
import com.google.firebase.database.PropertyName;

public class Booking implements Serializable {
    private String bookingId;
    private String userId;
    private String passengerId;
    private String passengerName;
    private String driverId;
    private String driverName;
    private String plateNumber;
    private double pickupLat;
    private double pickupLng;
    private double dropoffLat;
    private double dropoffLng;
    private String pickupAddress;
    private String dropoffAddress;
    private double fare;
    private String status;
    private long timestamp;
    private String notes;
    private String type;
    private String paymentStatus;
    private Date createdAt;
    private Date updatedAt;
    private double driverLat;
    private double driverLng;
    private boolean isDriverLocationUpdated;
    private String pickupLocation;
    private String destinationLocation;
    private Float distance;
    private float distanceToPassenger;

    // Default constructor required for Firebase
    public Booking() {
        this.isDriverLocationUpdated = false;
        this.notes = "";
        this.type = "standard";
        this.paymentStatus = "pending";
        this.createdAt = new Date();
        this.updatedAt = new Date();
    }

    public Booking(String bookingId, String passengerId, String passengerName,
                  Location pickup, Location dropoff,
                  String pickupAddress, String dropoffAddress) {
        this.bookingId = bookingId;
        this.passengerId = passengerId;
        this.userId = passengerId; // For backward compatibility
        this.passengerName = passengerName;
        this.pickupLat = pickup.getLatitude();
        this.pickupLng = pickup.getLongitude();
        this.dropoffLat = dropoff.getLatitude();
        this.dropoffLng = dropoff.getLongitude();
        this.pickupAddress = pickupAddress;
        this.dropoffAddress = dropoffAddress;
        this.status = STATUS_PENDING;
        this.timestamp = System.currentTimeMillis();
        this.createdAt = new Date();
        this.updatedAt = new Date();
        this.isDriverLocationUpdated = false;
        this.notes = "";
        this.type = "standard";
        this.paymentStatus = "pending";
        calculateFare();
    }

    private void calculateFare() {
        // Calculate distance in kilometers
        float[] results = new float[1];
        Location.distanceBetween(
            pickupLat, pickupLng,
            dropoffLat, dropoffLng,
            results
        );
        double distanceKm = results[0] / 1000.0;

        // Base fare: ₱50
        // Per kilometer: ₱15
        this.fare = 50 + (distanceKm * 15);

        // Minimum fare of ₱50
        this.fare = Math.max(50.0, this.fare);

        // Round to nearest peso
        this.fare = Math.ceil(this.fare);
    }

    // Status constants
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_ARRIVED = "arrived";    // Driver arrived at pickup
    public static final String STATUS_STARTED = "started";    // Trip started
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_CANCELLED = "cancelled";

    // Getters and Setters
    @PropertyName("booking_id")
    public String getBookingId() { return bookingId; }
    @PropertyName("booking_id")
    public void setBookingId(String bookingId) { this.bookingId = bookingId; }
    public void setId(String id) { this.bookingId = id; } // Alias for backward compatibility

    @PropertyName("user_id")
    public String getUserId() { return userId; }
    @PropertyName("user_id")
    public void setUserId(String userId) { this.userId = userId; }

    public String getPassengerId() { return passengerId; }
    public void setPassengerId(String passengerId) { 
        this.passengerId = passengerId;
        this.userId = passengerId; // Keep userId in sync
    }

    public String getPassengerName() { return passengerName; }
    public void setPassengerName(String passengerName) { this.passengerName = passengerName; }

    public String getDriverId() { return driverId; }
    public void setDriverId(String driverId) { this.driverId = driverId; }

    public String getDriverName() { return driverName; }
    public void setDriverName(String driverName) { this.driverName = driverName; }

    public String getPlateNumber() { return plateNumber; }
    public void setPlateNumber(String plateNumber) { this.plateNumber = plateNumber; }

    public double getPickupLat() { return pickupLat; }
    public void setPickupLat(double pickupLat) { 
        this.pickupLat = pickupLat;
        calculateFare();
    }

    public double getPickupLng() { return pickupLng; }
    public void setPickupLng(double pickupLng) { 
        this.pickupLng = pickupLng;
        calculateFare();
    }

    public double getDropoffLat() { return dropoffLat; }
    public void setDropoffLat(double dropoffLat) { 
        this.dropoffLat = dropoffLat;
        calculateFare();
    }

    public double getDropoffLng() { return dropoffLng; }
    public void setDropoffLng(double dropoffLng) { 
        this.dropoffLng = dropoffLng;
        calculateFare();
    }

    public String getPickupAddress() { return pickupAddress; }
    public void setPickupAddress(String pickupAddress) { this.pickupAddress = pickupAddress; }

    public String getDropoffAddress() { return dropoffAddress; }
    public void setDropoffAddress(String dropoffAddress) { this.dropoffAddress = dropoffAddress; }

    public double getFare() { return fare; }
    public void setFare(Object fare) {
        if (fare instanceof String) {
            this.fare = Double.parseDouble((String) fare);
        } else if (fare instanceof Number) {
            this.fare = ((Number) fare).doubleValue();
        } else {
            this.fare = 0.0;
        }
    }

    @PropertyName("status")
    public String getStatus() { return status; }
    @PropertyName("status")
    public void setStatus(String status) {
        this.status = status;
        this.updatedAt = new Date();
    }

    @PropertyName("timestamp")
    public long getTimestamp() { return timestamp; }
    @PropertyName("timestamp")
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public double getDriverLat() { return driverLat; }
    public void setDriverLat(double driverLat) {
        this.driverLat = driverLat;
        this.isDriverLocationUpdated = true;
    }

    public double getDriverLng() { return driverLng; }
    public void setDriverLng(double driverLng) {
        this.driverLng = driverLng;
        this.isDriverLocationUpdated = true;
    }

    public boolean isDriverLocationUpdated() { return isDriverLocationUpdated; }

    @PropertyName("pickup_location")
    public String getPickupLocation() {
        return pickupLocation;
    }

    @PropertyName("pickup_location")
    public void setPickupLocation(String pickupLocation) {
        this.pickupLocation = pickupLocation;
    }

    @PropertyName("destination_location")
    public String getDestinationLocation() {
        return destinationLocation;
    }

    @PropertyName("destination_location")
    public void setDestinationLocation(String destinationLocation) {
        this.destinationLocation = destinationLocation;
    }

    public Float getDistance() {
        return distance;
    }

    public void setDistance(Float distance) {
        this.distance = distance;
    }

    public float getDistanceToPassenger() {
        return distanceToPassenger;
    }

    public void setDistanceToPassenger(float distanceToPassenger) {
        this.distanceToPassenger = distanceToPassenger;
    }

    @PropertyName("notes")
    public String getNotes() { return notes; }
    @PropertyName("notes")
    public void setNotes(String notes) { this.notes = notes; }

    @PropertyName("type")
    public String getType() { return type; }
    @PropertyName("type")
    public void setType(String type) { this.type = type; }

    @PropertyName("payment_status")
    public String getPaymentStatus() { return paymentStatus; }
    @PropertyName("payment_status")
    public void setPaymentStatus(String paymentStatus) { this.paymentStatus = paymentStatus; }

    @PropertyName("created_at")
    public Date getCreatedAt() { return createdAt; }
    @PropertyName("created_at")
    public void setCreatedAt(Date createdAt) { this.createdAt = createdAt; }

    @PropertyName("updated_at")
    public Date getUpdatedAt() { return updatedAt; }
    @PropertyName("updated_at")
    public void setUpdatedAt(Date updatedAt) { this.updatedAt = updatedAt; }

    // Helper methods for backward compatibility
    public Location getPickup() {
        Location location = new Location("");
        location.setLatitude(pickupLat);
        location.setLongitude(pickupLng);
        return location;
    }

    public Location getDropoff() {
        Location location = new Location("");
        location.setLatitude(dropoffLat);
        location.setLongitude(dropoffLng);
        return location;
    }

    public void setPickup(Location location) {
        if (location != null) {
            this.pickupLat = location.getLatitude();
            this.pickupLng = location.getLongitude();
            calculateFare();
        }
    }

    public void setDropoff(Location location) {
        if (location != null) {
            this.dropoffLat = location.getLatitude();
            this.dropoffLng = location.getLongitude();
            calculateFare();
        }
    }
}