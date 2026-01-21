package com.example.tvrbooking;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.example.tvrbooking.helpers.FirebaseHelper;
import com.example.tvrbooking.models.Booking;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class BookingStatusActivity extends AppCompatActivity implements OnMapReadyCallback {
    private static final String TAG = "BookingStatusActivity";
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final long DRIVER_ARRIVAL_TIMEOUT = 15 * 60 * 1000; // 15 minutes timeout
    private static final long CANCELLATION_WINDOW = 5 * 60 * 1000; // 5 minutes
    
    private GoogleMap mMap;
    private String bookingId;
    private Booking currentBooking;
    private FirebaseHelper firebaseHelper;
    private FirebaseAuth mAuth;
    private String currentUserId;
    private Handler updateHandler;
    private Runnable updateRunnable;
    private Handler timeoutHandler;
    private Runnable timeoutRunnable;
    
    // UI elements
    private TextView statusText;
    private TextView driverNameText;
    private TextView plateNumberText;
    private TextView fareText;
    private TextView pickupAddressText;
    private TextView dropoffAddressText;
    private TextView etaText;
    private Button cancelButton;
    
    // Map markers
    private Marker driverMarker;
    private Marker pickupMarker;
    private Marker dropoffMarker;
    private Polyline routePolyline;
    
    // Location updates
    private ValueEventListener driverLocationListener;
    private ValueEventListener bookingStatusListener;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_status);
        
        try {
            // Initialize handlers
            updateHandler = new Handler(Looper.getMainLooper());
            timeoutHandler = new Handler(Looper.getMainLooper());

            // Initialize timeout runnable
            timeoutRunnable = () -> {
                if (currentBooking != null && "accepted".equals(currentBooking.getStatus())) {
                    // Handle driver not arriving in time
                    cancelBooking("Driver did not arrive within the timeout period");
                }
            };

            // Get booking ID from intent
            bookingId = getIntent().getStringExtra("bookingId");
            if (bookingId == null) {
                Toast.makeText(this, "No booking ID provided", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            // Initialize Firebase components
            firebaseHelper = FirebaseHelper.getInstance();
            mAuth = FirebaseAuth.getInstance();
            
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if (currentUser == null) {
                Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
                return;
            }
            currentUserId = currentUser.getUid();
            
            // Initialize UI elements
            setupUI();
            
            // Set up map
            SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                    .findFragmentById(R.id.map);
            if (mapFragment != null) {
                mapFragment.getMapAsync(this);
            }
            
            // Load booking details
            loadBookingDetails();
            
            // Set up recurring updates
            setupRecurringUpdates();
            
            startDriverArrivalTimeout();
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate: " + e.getMessage());
            Toast.makeText(this, "Error initializing booking status. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }
    
    private void setupUI() {
        // Set up action bar
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Booking Status");
        }
        
        // Initialize UI elements
        statusText = findViewById(R.id.statusText);
        driverNameText = findViewById(R.id.driverNameText);
        plateNumberText = findViewById(R.id.plateNumberText);
        fareText = findViewById(R.id.fareText);
        pickupAddressText = findViewById(R.id.pickupAddressText);
        dropoffAddressText = findViewById(R.id.dropoffAddressText);
        etaText = findViewById(R.id.etaText);
        cancelButton = findViewById(R.id.cancelButton);
        
        // Set up cancel button
        cancelButton.setOnClickListener(v -> cancelBooking());
    }
    
    private void loadBookingDetails() {
        if (bookingId == null || bookingId.isEmpty()) {
            Toast.makeText(this, "Invalid booking ID", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        DatabaseReference bookingRef = firebaseHelper.getBookingsReference().child(bookingId);
        
        // Listen for booking details
        bookingStatusListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                try {
                    if (dataSnapshot.exists()) {
                        currentBooking = dataSnapshot.getValue(Booking.class);
                        if (currentBooking != null) {
                            updateUI();
                            
                            // Start listening for driver location if booking is accepted
                            if (Booking.STATUS_ACCEPTED.equals(currentBooking.getStatus()) || 
                                Booking.STATUS_STARTED.equals(currentBooking.getStatus())) {
                                startDriverLocationUpdates();
                            }
                        } else {
                            Toast.makeText(BookingStatusActivity.this, 
                                "Error parsing booking data", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    } else {
                        Toast.makeText(BookingStatusActivity.this, 
                            "Booking not found", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Error in onDataChange: " + e.getMessage());
                    Toast.makeText(BookingStatusActivity.this, 
                        "Error loading booking details", Toast.LENGTH_SHORT).show();
                    finish();
                }
            }
            
            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e(TAG, "Database error: " + databaseError.getMessage());
                Toast.makeText(BookingStatusActivity.this, 
                    "Error loading booking details", Toast.LENGTH_SHORT).show();
                finish();
            }
        };
        
        bookingRef.addValueEventListener(bookingStatusListener);
    }
    
    private void updateUI() {
        if (currentBooking == null) return;
        
        String status = currentBooking.getStatus();
        switch (status) {
            case Booking.STATUS_ACCEPTED:
                // Start timeout when booking is accepted
                startDriverArrivalTimeout();
                break;
            
            case Booking.STATUS_ARRIVED:
                // Cancel timeout when driver arrives
                cancelDriverArrivalTimeout();
                break;
            
            case Booking.STATUS_COMPLETED:
            case Booking.STATUS_CANCELLED:
                // Cancel timeout when booking is completed or cancelled
                cancelDriverArrivalTimeout();
                break;
        }
        
        // Update status text
        statusText.setText(getReadableStatus(status));
        
        // Set pickup and dropoff addresses
        pickupAddressText.setText(currentBooking.getPickupAddress());
        dropoffAddressText.setText(currentBooking.getDropoffAddress());
        
        // Update fare
        fareText.setText(String.format(Locale.getDefault(), "₱%s", currentBooking.getFare()));
        
        // Update driver info if available
        if (currentBooking.getDriverId() != null && !currentBooking.getDriverId().isEmpty()) {
            String driverName = currentBooking.getDriverName();
            String plateNumber = currentBooking.getPlateNumber();
            
            if (driverName != null && !driverName.isEmpty()) {
                driverNameText.setText(driverName);
            }
            
            if (plateNumber != null && !plateNumber.isEmpty()) {
                plateNumberText.setText(plateNumber);
            }
            
            // Show driver info section
            findViewById(R.id.driverInfoContainer).setVisibility(View.VISIBLE);
        } else {
            findViewById(R.id.driverInfoContainer).setVisibility(View.GONE);
        }
        
        // Handle cancel button visibility
        if (Booking.STATUS_PENDING.equals(currentBooking.getStatus()) || 
            Booking.STATUS_ACCEPTED.equals(currentBooking.getStatus())) {
            cancelButton.setVisibility(View.VISIBLE);
        } else {
            cancelButton.setVisibility(View.GONE);
        }
        
        // Update markers on map if map is ready
        if (mMap != null) {
            updateMapMarkers();
        }
    }
    
    private String getReadableStatus(String status) {
        if (status == null) return "Unknown";
        
        switch (status) {
            case Booking.STATUS_PENDING:
                return "Waiting for driver...";
            case Booking.STATUS_ACCEPTED:
                return "Driver on the way";
            case Booking.STATUS_STARTED:
                return "Trip in progress";
            case Booking.STATUS_COMPLETED:
                return "Trip completed";
            case Booking.STATUS_CANCELLED:
                return "Trip cancelled";
            default:
                return status;
        }
    }
    
    private void startDriverLocationUpdates() {
        if (currentBooking == null || currentBooking.getDriverId() == null) return;
        
        // Stop previous listener if any
        stopDriverLocationUpdates();
        
        // Start listening for driver location updates
        DatabaseReference driverLocationRef = firebaseHelper
            .getLocationsReference()
            .child(currentBooking.getDriverId());
        
        driverLocationListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                if (dataSnapshot.exists()) {
                    Double lat = dataSnapshot.child("latitude").getValue(Double.class);
                    Double lng = dataSnapshot.child("longitude").getValue(Double.class);
                    
                    if (lat != null && lng != null) {
                        // Update driver marker on map
                        LatLng driverLocation = new LatLng(lat, lng);
                        updateDriverMarker(driverLocation);
                        
                        // Update ETA (simple calculation based on straight-line distance)
                        updateETA(driverLocation);
                    }
                }
            }
            
            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e(TAG, "Error getting driver location: " + databaseError.getMessage());
            }
        };
        
        driverLocationRef.addValueEventListener(driverLocationListener);
    }
    
    private void stopDriverLocationUpdates() {
        if (driverLocationListener != null && currentBooking != null && 
            currentBooking.getDriverId() != null) {
            
            firebaseHelper.getLocationsReference()
                .child(currentBooking.getDriverId())
                .removeEventListener(driverLocationListener);
                
            driverLocationListener = null;
        }
    }
    
    private void updateDriverMarker(LatLng location) {
        if (mMap == null) return;
        
        if (driverMarker == null) {
            // Create new marker
            MarkerOptions options = new MarkerOptions()
                .position(location)
                .title("Driver")
                .icon(BitmapDescriptorFactory.fromResource(R.drawable.ic_car_marker));
            
            driverMarker = mMap.addMarker(options);
        } else {
            // Update existing marker
            driverMarker.setPosition(location);
        }
        
        // Center map to include driver, pickup and dropoff
        updateMapBounds();
    }
    
    private void updateMapMarkers() {
        if (mMap == null || currentBooking == null) return;
        
        // Clear previous markers
        mMap.clear();
        driverMarker = null;
        pickupMarker = null;
        dropoffMarker = null;
        
        // Add pickup marker
        LatLng pickup = new LatLng(
            currentBooking.getPickup().getLatitude(),
            currentBooking.getPickup().getLongitude()
        );
        pickupMarker = mMap.addMarker(new MarkerOptions()
            .position(pickup)
            .title("Pickup")
            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        
        // Add dropoff marker
        LatLng dropoff = new LatLng(
            currentBooking.getDropoff().getLatitude(),
            currentBooking.getDropoff().getLongitude()
        );
        dropoffMarker = mMap.addMarker(new MarkerOptions()
            .position(dropoff)
            .title("Dropoff")
            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        
        // Draw route between pickup and dropoff
        drawRoute(pickup, dropoff);
        
        // Update bounds to show all markers
        updateMapBounds();
    }
    
    private void drawRoute(LatLng pickup, LatLng dropoff) {
        // In a real app, you would use the Directions API to get the route
        // For simplicity, we're just drawing a straight line
        if (routePolyline != null) {
            routePolyline.remove();
        }
        
        PolylineOptions options = new PolylineOptions()
            .add(pickup)
            .add(dropoff)
            .width(5)
            .color(ContextCompat.getColor(this, R.color.primary))
            .geodesic(true);
            
        routePolyline = mMap.addPolyline(options);
    }
    
    private void updateMapBounds() {
        if (mMap == null) return;
        
        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        boolean hasPoints = false;
        
        // Add driver location to bounds
        if (driverMarker != null) {
            builder.include(driverMarker.getPosition());
            hasPoints = true;
        }
        
        // Add pickup point to bounds
        if (pickupMarker != null) {
            builder.include(pickupMarker.getPosition());
            hasPoints = true;
        }
        
        // Add dropoff point to bounds
        if (dropoffMarker != null) {
            builder.include(dropoffMarker.getPosition());
            hasPoints = true;
        }
        
        if (hasPoints) {
            // Padding for the bounds
            int padding = 100; // pixels
            
            try {
                LatLngBounds bounds = builder.build();
                mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding));
            } catch (Exception e) {
                Log.e(TAG, "Error animating camera: " + e.getMessage());
            }
        }
    }
    
    private void updateETA(LatLng driverLocation) {
        if (currentBooking == null) return;
        
        // Get pickup location
        LatLng pickup = new LatLng(
            currentBooking.getPickup().getLatitude(),
            currentBooking.getPickup().getLongitude()
        );
        
        // Calculate distance
        float[] results = new float[1];
        Location.distanceBetween(
            driverLocation.latitude, driverLocation.longitude,
            pickup.latitude, pickup.longitude,
            results
        );
        
        // Convert distance to estimated time
        // Assuming average speed of 30 km/h
        float distanceKm = results[0] / 1000f;
        int minutes = Math.round((distanceKm / 30f) * 60);
        
        // Minimum ETA of 1 minute
        minutes = Math.max(1, minutes);
        
        // Update UI
        etaText.setText(String.format(Locale.getDefault(), "%d min", minutes));
    }
    
    private void cancelBooking() {
        if (currentBooking == null) return;
        
        String currentStatus = currentBooking.getStatus();
        if (!currentStatus.equals("pending") && !currentStatus.equals("accepted")) {
            Toast.makeText(this, 
                "Cannot cancel the booking at this stage", 
                Toast.LENGTH_SHORT).show();
            return;
        }

        // Check cancellation window if booking is accepted
        if (currentStatus.equals("accepted")) {
            long acceptedTime = currentBooking.getTimestamp();
            long currentTime = System.currentTimeMillis();
            if (currentTime - acceptedTime > CANCELLATION_WINDOW) {
                Toast.makeText(this,
                    "Cancellation window has expired (5 minutes after acceptance)",
                    Toast.LENGTH_SHORT).show();
                return;
            }
        }
        
        // Update booking status to cancelled
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "cancelled");
        updates.put("cancelledAt", System.currentTimeMillis());
        updates.put("cancellationReason", "Cancelled by passenger");
        
        // If there's a driver assigned, update their status
        if (currentBooking.getDriverId() != null && !currentBooking.getDriverId().isEmpty()) {
            // Update driver status to available
            firebaseHelper.getDriversReference()
                .child(currentBooking.getDriverId())
                .child("status")
                .setValue("online");
                
            // Add notification data to the booking update
            updates.put("notification/type", "booking_cancelled");
            updates.put("notification/message", "Booking was cancelled by passenger");
            updates.put("notification/timestamp", System.currentTimeMillis());
        }

        firebaseHelper.getBookingsReference()
            .child(bookingId)
            .updateChildren(updates)
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Booking cancelled", Toast.LENGTH_SHORT).show();
                
                // Navigate back to BookRideActivity
                Intent intent = new Intent(this, BookRideActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this,
                    "Error cancelling booking: " + e.getMessage(), 
                    Toast.LENGTH_SHORT).show();
            });
    }
    
    private void cancelBooking(String reason) {
        if (currentBooking == null) return;
        
        String currentStatus = currentBooking.getStatus();
        if (!currentStatus.equals("pending") && !currentStatus.equals("accepted")) {
            Toast.makeText(this, 
                "Cannot cancel the booking at this stage", 
                Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Update booking status to cancelled
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "cancelled");
        updates.put("cancelledAt", System.currentTimeMillis());
        updates.put("cancellationReason", reason);
        
        // If there's a driver assigned, update their status
        if (currentBooking.getDriverId() != null && !currentBooking.getDriverId().isEmpty()) {
            // Update driver status to available
            firebaseHelper.getDriversReference()
                .child(currentBooking.getDriverId())
                .child("status")
                .setValue("online");
                
            // Add notification data to the booking update
            updates.put("notification/type", "booking_cancelled");
            updates.put("notification/message", "Booking was cancelled: " + reason);
            updates.put("notification/timestamp", System.currentTimeMillis());
        }
        
        firebaseHelper.getBookingsReference()
            .child(bookingId)
            .updateChildren(updates)
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Booking cancelled: " + reason, Toast.LENGTH_SHORT).show();
                
                // Navigate back to BookRideActivity
                Intent intent = new Intent(this, BookRideActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this,
                    "Error cancelling booking: " + e.getMessage(), 
                    Toast.LENGTH_SHORT).show();
            });
    }
    
    private void setupRecurringUpdates() {
        // Set up periodic updates to refresh UI
        updateRunnable = new Runnable() {
            @Override
            public void run() {
                if (currentBooking != null && Booking.STATUS_COMPLETED.equals(currentBooking.getStatus())) {
                    // No need for updates if the booking is completed
                    return;
                }
                
                // Check if booking status has changed
                firebaseHelper.getBookingsReference()
                    .child(bookingId)
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                            if (dataSnapshot.exists()) {
                                Booking updatedBooking = dataSnapshot.getValue(Booking.class);
                                if (updatedBooking != null && !updatedBooking.getStatus().equals(currentBooking.getStatus())) {
                                    // Status has changed, update the UI
                                    currentBooking = updatedBooking;
                                    updateUI();
                                    
                                    // Check if we need to start/stop driver location updates
                                    if (Booking.STATUS_ACCEPTED.equals(currentBooking.getStatus()) || 
                                        Booking.STATUS_STARTED.equals(currentBooking.getStatus())) {
                                        startDriverLocationUpdates();
                                    } else {
                                        stopDriverLocationUpdates();
                                    }
                                }
                            }
                        }
                        
                        @Override
                        public void onCancelled(@NonNull DatabaseError databaseError) {
                            Log.e(TAG, "Error checking booking status: " + databaseError.getMessage());
                        }
                    });
                
                // Schedule next update
                updateHandler.postDelayed(this, 5000); // Every 5 seconds
            }
        };
        
        // Start updates
        updateHandler.postDelayed(updateRunnable, 5000);
    }
    
    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        
        // Enable my location if permission is granted
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
        } else {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        }
        
        // Update markers if booking is already loaded
        if (currentBooking != null) {
            updateMapMarkers();
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                          @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, enable location
                if (mMap != null) {
                    if (ActivityCompat.checkSelfPermission(this,
                            Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                        mMap.setMyLocationEnabled(true);
                    }
                }
            }
        }
    }
    
    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        
        // Remove listeners
        if (bookingStatusListener != null && firebaseHelper != null) {
            firebaseHelper.getBookingsReference()
                .child(bookingId)
                .removeEventListener(bookingStatusListener);
        }
        
        stopDriverLocationUpdates();
        
        // Remove update handler callbacks
        if (updateHandler != null && updateRunnable != null) {
            updateHandler.removeCallbacks(updateRunnable);
        }
        
        // Clean up timeout handler
        cancelDriverArrivalTimeout();
        
        // Clean up handlers
        if (updateHandler != null) {
            updateHandler.removeCallbacksAndMessages(null);
            updateHandler = null;
        }
        if (timeoutHandler != null) {
            timeoutHandler.removeCallbacksAndMessages(null);
            timeoutHandler = null;
        }
    }

    private void updateBookingStatus(String status) {
        if (currentBooking == null || bookingId == null) {
            Toast.makeText(this, "Invalid booking data", Toast.LENGTH_SHORT).show();
            return;
        }
        
        String currentStatus = currentBooking.getStatus();
        boolean isValidTransition = false;
        String errorMessage = null;
        
        // Validate status transition according to Firebase rules
        switch (currentStatus) {
            case "pending":
                isValidTransition = status.equals("accepted") || status.equals("cancelled");
                if (!isValidTransition) {
                    errorMessage = "Invalid status transition from pending";
                }
                break;
            case "accepted":
                isValidTransition = status.equals("started") || status.equals("cancelled");
                if (!isValidTransition) {
                    errorMessage = "Invalid status transition from accepted";
                }
                break;
            case "started":
                isValidTransition = status.equals("completed");
                if (!isValidTransition) {
                    errorMessage = "Invalid status transition from started";
                }
                break;
            default:
                errorMessage = "Invalid current status: " + currentStatus;
        }
        
        if (!isValidTransition) {
            Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Prepare updates
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);
        
        // Add timestamp based on status
        long currentTime = System.currentTimeMillis();
        switch (status) {
            case "accepted":
                updates.put("acceptedAt", currentTime);
                break;
            case "started":
                updates.put("startedAt", currentTime);
                break;
            case "completed":
                updates.put("completedAt", currentTime);
                updates.put("paymentStatus", "completed");
                break;
            case "cancelled":
                updates.put("cancelledAt", currentTime);
                break;
        }
        
        // Update booking using the correct path
        firebaseHelper.getBookingsReference()
            .child(bookingId)  // Direct child path
            .updateChildren(updates)
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Status updated successfully", Toast.LENGTH_SHORT).show();
                if (status.equals("completed")) {
                    finish();
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Failed to update status: " + e.getMessage());
                Toast.makeText(this, "Failed to update status: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            });
    }

    private void startDriverArrivalTimeout() {
        if (timeoutHandler != null && timeoutRunnable != null) {
            // Cancel any existing timeout
            timeoutHandler.removeCallbacks(timeoutRunnable);
            
            // Start new timeout
            timeoutHandler.postDelayed(timeoutRunnable, DRIVER_ARRIVAL_TIMEOUT);
        }
    }

    private void cancelDriverArrivalTimeout() {
        if (timeoutHandler != null && timeoutRunnable != null) {
            timeoutHandler.removeCallbacks(timeoutRunnable);
        }
    }
}
