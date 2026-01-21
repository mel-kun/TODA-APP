package com.example.tvrbooking.helpers;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.Query;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.DatabaseException;

import android.util.Log;

import androidx.annotation.NonNull;

import com.example.tvrbooking.models.Booking;
import com.example.tvrbooking.models.User;
import com.example.tvrbooking.models.Driver;
import com.example.tvrbooking.models.Location;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Calendar;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public class FirebaseHelper {
    private static FirebaseHelper instance;
    private final DatabaseReference database;
    private DatabaseReference dbRef;
    private FirebaseAuth mAuth;

    private FirebaseHelper() {
        database = FirebaseDatabase.getInstance().getReference();
        dbRef = FirebaseDatabase.getInstance().getReference();
        mAuth = FirebaseAuth.getInstance();
    }

    public static synchronized FirebaseHelper getInstance() {
        if (instance == null) {
            instance = new FirebaseHelper();
        }
        return instance;
    }

    public DatabaseReference getBookingsReference() {
        return database.child("bookings");
    }

    public DatabaseReference getUsersReference() {
        return database.child("users");
    }

    public DatabaseReference getDriversReference() {
        return database.child("drivers");
    }

    public DatabaseReference getLocationsReference() {
        return database.child("locations");
    }

    public DatabaseReference getPaymentsReference() {
        return database.child("payments");
    }

    public DatabaseReference getRatingsReference() {
        return database.child("ratings");
    }

    public DatabaseReference getNotificationsReference() {
        return dbRef.child("notifications");
    }

    // Booking methods
    public List<Booking> getPendingBookings() {
        final List<Booking> bookings = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        
        Query query = getBookingsReference().orderByChild("status").equalTo("PENDING");
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    Booking booking = snapshot.getValue(Booking.class);
                    if (booking != null) {
                        bookings.add(booking);
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return bookings;
    }

    public void updateBookingStatus(String bookingId, String status, String driverId, 
                                   String driverName, String plateNumber) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);
        
        if (driverId != null) {
            updates.put("driverId", driverId);
        }
        
        if (driverName != null) {
            updates.put("driverName", driverName);
        }
        
        if (plateNumber != null) {
            updates.put("plateNumber", plateNumber);
        }
        
        // Add timestamp based on status
        long currentTime = System.currentTimeMillis();
        switch (status) {
            case "ACCEPTED":
                updates.put("acceptedTime", currentTime);
                break;
            case "ARRIVED":
                updates.put("arrivedTime", currentTime);
                break;
            case "STARTED":
                updates.put("startTime", currentTime);
                break;
            case "COMPLETED":
                updates.put("completedTime", currentTime);
                break;
        }
        
        getBookingsReference().child(bookingId).updateChildren(updates);
    }

    public void updateUserLocation(String bookingId, String userId, 
                                  double latitude, double longitude, boolean isDriver) {
        Location location = new Location();
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        location.setTimestamp(System.currentTimeMillis());
        
        String locationPath = isDriver ? "driverLocation" : "passengerLocation";
        getBookingsReference().child(bookingId).child(locationPath).setValue(location);
    }

    public List<Booking> getBookingHistory(String userId) {
        final List<Booking> bookings = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        
        Query query = getBookingsReference().orderByChild("passengerId").equalTo(userId);
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    Booking booking = snapshot.getValue(Booking.class);
                    if (booking != null) {
                        bookings.add(booking);
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return bookings;
    }

    public double getTotalPayments(String userId) {
        final double[] total = {0.0};
        final CountDownLatch latch = new CountDownLatch(1);
        
        Query query = getPaymentsReference().orderByChild("userId").equalTo(userId);
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    if (snapshot.hasChild("amount")) {
                        Double amount = snapshot.child("amount").getValue(Double.class);
                        if (amount != null) {
                            total[0] += amount;
                        }
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return total[0];
    }

    public Map<String, Double> getMonthlyPayments(String userId) {
        final Map<String, Double> monthlyPayments = new HashMap<>();
        final CountDownLatch latch = new CountDownLatch(1);
        
        Query query = getPaymentsReference().orderByChild("userId").equalTo(userId);
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                Calendar cal = Calendar.getInstance();
                
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    if (snapshot.hasChild("amount") && snapshot.hasChild("timestamp")) {
                        Double amount = snapshot.child("amount").getValue(Double.class);
                        Long timestamp = snapshot.child("timestamp").getValue(Long.class);
                        
                        if (amount != null && timestamp != null) {
                            cal.setTimeInMillis(timestamp);
                            String monthYear = String.format("%02d/%d", 
                                    cal.get(Calendar.MONTH) + 1, 
                                    cal.get(Calendar.YEAR));
                            
                            monthlyPayments.put(monthYear, 
                                    monthlyPayments.getOrDefault(monthYear, 0.0) + amount);
                        }
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return monthlyPayments;
    }

    public List<String> getAvailableDrivers() {
        final List<String> drivers = new ArrayList<>();
        final CountDownLatch latch = new CountDownLatch(1);
        
        Query query = getDriversReference().orderByChild("status").equalTo("AVAILABLE");
        query.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    String driverId = snapshot.getKey();
                    if (driverId != null) {
                        drivers.add(driverId);
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return drivers;
    }

    public String getFullName(String userId) {
        final String[] fullName = {""};
        final CountDownLatch latch = new CountDownLatch(1);
        
        getUsersReference().child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    User user = dataSnapshot.getValue(User.class);
                    if (user != null) {
                        fullName[0] = user.getName();
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return fullName[0];
    }

    public String getPlateNumber(String driverId) {
        final String[] plateNumber = {""};
        final CountDownLatch latch = new CountDownLatch(1);
        
        getDriversReference().child(driverId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    Driver driver = dataSnapshot.getValue(Driver.class);
                    if (driver != null) {
                        plateNumber[0] = driver.getPlateNumber();
                    }
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return plateNumber[0];
    }

    public Booking getBookingById(String bookingId) {
        final Booking[] booking = {null};
        final CountDownLatch latch = new CountDownLatch(1);
        
        getBookingsReference().child(bookingId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    booking[0] = dataSnapshot.getValue(Booking.class);
                }
                latch.countDown();
            }

            @Override
            public void onCancelled(DatabaseError databaseError) {
                latch.countDown();
            }
        });
        
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        
        return booking[0];
    }

    public void updateDriverStatus(String userId, boolean isOnline) {
        DatabaseReference driverStatusRef = FirebaseDatabase.getInstance().getReference("drivers").child(userId).child("status");
        driverStatusRef.setValue(isOnline ? "online" : "offline");
    }
    
    // Save a new booking
    public void saveBooking(Booking booking, OnBookingSavedListener listener) {
        if (booking == null) {
            if (listener != null) {
                listener.onError("Invalid booking data");
            }
            return;
        }

        try {
            DatabaseReference bookingsRef = FirebaseDatabase.getInstance()
                .getReference("bookings")
                .child(booking.getBookingId());
            
            bookingsRef.setValue(booking)
                .addOnSuccessListener(aVoid -> {
                    // Also add to available bookings node for drivers to see
                    DatabaseReference availableRef = FirebaseDatabase.getInstance()
                        .getReference("available_bookings")
                        .child(booking.getBookingId());
                    
                    availableRef.setValue(booking)
                        .addOnSuccessListener(aVoid2 -> {
                            if (listener != null) {
                                listener.onBookingSaved();
                            }
                        })
                        .addOnFailureListener(e -> {
                            Log.e("FirebaseHelper", "Error saving to available bookings: " + e.getMessage());
                            if (listener != null) {
                                listener.onError("Error creating booking: " + e.getMessage());
                            }
                        });
                })
                .addOnFailureListener(e -> {
                    Log.e("FirebaseHelper", "Error saving booking: " + e.getMessage());
                    if (listener != null) {
                        listener.onError("Error creating booking: " + e.getMessage());
                    }
                });
        } catch (Exception e) {
            Log.e("FirebaseHelper", "Error in saveBooking: " + e.getMessage());
            if (listener != null) {
                listener.onError("Error creating booking: " + e.getMessage());
            }
        }
    }

    // Generate a unique booking ID
    public String generateBookingId() {
        try {
            DatabaseReference newRef = getBookingsReference().push();
            if (newRef != null) {
                return newRef.getKey();
            }
            return null;
        } catch (Exception e) {
            Log.e("FirebaseHelper", "Error generating booking ID: " + e.getMessage());
            return null;
        }
    }

    // Fetch available bookings for drivers
    public void fetchAvailableBookings(OnBookingsLoadedListener listener) {
        try {
            DatabaseReference availableRef = FirebaseDatabase.getInstance()
                .getReference("available_bookings");
            
            availableRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                    try {
                        List<Booking> bookings = new ArrayList<>();
                        for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                            Booking booking = snapshot.getValue(Booking.class);
                            if (booking != null && Booking.STATUS_PENDING.equals(booking.getStatus())) {
                                bookings.add(booking);
                            }
                        }
                        if (listener != null) {
                            listener.onBookingsLoaded(bookings);
                        }
                    } catch (Exception e) {
                        Log.e("FirebaseHelper", "Error parsing bookings: " + e.getMessage());
                        if (listener != null) {
                            listener.onError("Error loading bookings: " + e.getMessage());
                        }
                    }
                }
                
                @Override
                public void onCancelled(@NonNull DatabaseError databaseError) {
                    Log.e("FirebaseHelper", "Database error: " + databaseError.getMessage());
                    if (listener != null) {
                        listener.onError("Error loading bookings: " + databaseError.getMessage());
                    }
                }
            });
        } catch (Exception e) {
            Log.e("FirebaseHelper", "Error in fetchAvailableBookings: " + e.getMessage());
            if (listener != null) {
                listener.onError("Error loading bookings: " + e.getMessage());
            }
        }
    }

    // Update booking when a driver accepts it
    public void acceptBooking(String bookingId, String driverId, String driverName, String plateNumber, OnBookingAcceptedListener listener) {
        DatabaseReference bookingRef = FirebaseDatabase.getInstance()
            .getReference("bookings")
            .child(bookingId);
        
        // Update booking with driver info and status
        Map<String, Object> updates = new HashMap<>();
        updates.put("driverId", driverId);
        updates.put("driverName", driverName);
        updates.put("plateNumber", plateNumber);
        updates.put("status", Booking.STATUS_ACCEPTED);
        updates.put("updatedAt", new java.util.Date());
        
        bookingRef.updateChildren(updates)
            .addOnSuccessListener(aVoid -> {
                // Remove from available bookings
                DatabaseReference availableRef = FirebaseDatabase.getInstance()
                    .getReference("available_bookings")
                    .child(bookingId);
                
                availableRef.removeValue()
                    .addOnSuccessListener(aVoid2 -> {
                        if (listener != null) listener.onBookingAccepted();
                    })
                    .addOnFailureListener(e -> {
                        if (listener != null) listener.onError(e.getMessage());
                    });
            })
            .addOnFailureListener(e -> {
                if (listener != null) listener.onError(e.getMessage());
            });
    }
    
    // Get driver details (name and plate number)
    public void getDriverDetails(String driverId, OnDriverDetailsListener listener) {
        DatabaseReference driverRef = FirebaseDatabase.getInstance()
            .getReference("drivers")
            .child(driverId);
            
        driverRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    String driverName = "";
                    String plateNumber = "";
                    
                    if (dataSnapshot.child("name").exists()) {
                        driverName = dataSnapshot.child("name").getValue(String.class);
                    }
                    
                    if (dataSnapshot.child("plateNumber").exists()) {
                        plateNumber = dataSnapshot.child("plateNumber").getValue(String.class);
                    }
                    
                    if (listener != null) {
                        listener.onDetailsLoaded(driverName, plateNumber);
                    }
                } else {
                    if (listener != null) {
                        listener.onError("Driver not found");
                    }
                }
            }
            
            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                if (listener != null) {
                    listener.onError(databaseError.getMessage());
                }
            }
        });
    }

    // Interface for booking operations
    public interface OnBookingSavedListener {
        void onBookingSaved();
        void onError(String error);
    }

    public interface OnBookingsLoadedListener {
        void onBookingsLoaded(List<Booking> bookings);
        void onError(String error);
    }

    public interface OnBookingAcceptedListener {
        void onBookingAccepted();
        void onError(String error);
    }
    
    public interface OnDriverDetailsListener {
        void onDetailsLoaded(String driverName, String plateNumber);
        void onError(String error);
    }

    // Save driver registration request
    public void saveDriverRequest(Driver driverRequest, OnDriverRequestSavedListener listener) {
        String requestId = FirebaseDatabase.getInstance().getReference("driver_requests").push().getKey();
        if (requestId != null) {
            driverRequest.setRequestId(requestId);
            driverRequest.setStatus(Driver.STATUS_PENDING);
            driverRequest.setTimestamp(System.currentTimeMillis());

            DatabaseReference requestRef = FirebaseDatabase.getInstance()
                .getReference("driver_requests")
                .child(requestId);

            requestRef.setValue(driverRequest)
                .addOnSuccessListener(aVoid -> {
                    if (listener != null) {
                        listener.onRequestSaved();
                    }
                })
                .addOnFailureListener(e -> {
                    if (listener != null) {
                        listener.onError(e.getMessage());
                    }
                });
        } else {
            if (listener != null) {
                listener.onError("Failed to generate request ID");
            }
        }
    }

    public interface OnDriverRequestSavedListener {
        void onRequestSaved();
        void onError(String error);
    }
}

