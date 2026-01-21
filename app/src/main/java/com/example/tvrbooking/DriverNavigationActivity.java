package com.example.tvrbooking;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.maps.DirectionsApi;
import com.google.maps.GeoApiContext;
import com.google.maps.model.DirectionsResult;
import com.google.maps.model.TravelMode;
import com.google.android.gms.maps.model.Marker;

import java.util.HashMap;
import java.util.Map;

public class DriverNavigationActivity extends AppCompatActivity implements OnMapReadyCallback {
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private DatabaseReference dbRef;
    private FirebaseAuth mAuth;
    private String bookingId;
    private LatLng pickupLocation;
    private LatLng dropoffLocation;
    private LatLng currentLocation;
    private GeoApiContext geoApiContext;
    private TextView distanceText;
    private TextView durationText;
    private Button startTripButton;
    private Button completeTripButton;
    private boolean isAtPickup = false;
    private Marker pickupMarker, dropoffMarker, driverMarker;
    private TextView passengerNameText, fareText;
    private String passengerName;
    private double fare, distance;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_driver_navigation);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();

        // Get booking ID from intent
        bookingId = getIntent().getStringExtra("bookingId");
        if (bookingId == null) {
            Toast.makeText(this, "Invalid booking", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // Initialize views
        distanceText = findViewById(R.id.distanceText);
        durationText = findViewById(R.id.durationText);
        startTripButton = findViewById(R.id.startTripButton);
        completeTripButton = findViewById(R.id.completeTripButton);
        passengerNameText = findViewById(R.id.passengerNameText);
        fareText = findViewById(R.id.fareText);

        // Initialize Firebase
        dbRef = FirebaseDatabase.getInstance().getReference();

        // Initialize Google Maps
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        mapFragment.getMapAsync(this);

        // Initialize location services
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Initialize GeoApiContext for Directions API
        geoApiContext = new GeoApiContext.Builder()
                .apiKey(getString(R.string.google_maps_key))
                .build();

        // Load booking details
        loadBookingDetails();

        // Setup buttons
        startTripButton.setOnClickListener(v -> startTrip());
        completeTripButton.setOnClickListener(v -> completeTrip());
    }

    private void loadBookingDetails() {
        dbRef.child("bookings").child(bookingId).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Double pickupLat = snapshot.child("pickupLat").getValue(Double.class);
                    Double pickupLng = snapshot.child("pickupLng").getValue(Double.class);
                    Double dropoffLat = snapshot.child("dropoffLat").getValue(Double.class);
                    Double dropoffLng = snapshot.child("dropoffLng").getValue(Double.class);
                    passengerName = snapshot.child("passengerName").getValue(String.class);
                    fare = snapshot.child("fare").getValue(Double.class) != null ? snapshot.child("fare").getValue(Double.class) : 0.0;
                    distance = snapshot.child("distance").getValue(Double.class) != null ? snapshot.child("distance").getValue(Double.class) : 0.0;

                    if (pickupLat != null && pickupLng != null) {
                        pickupLocation = new LatLng(pickupLat, pickupLng);
                    }
                    if (dropoffLat != null && dropoffLng != null) {
                        dropoffLocation = new LatLng(dropoffLat, dropoffLng);
                    }
                    // Set booking details UI
                    if (passengerNameText != null) passengerNameText.setText("Passenger: " + passengerName);
                    if (fareText != null) fareText.setText("Fare: ₱" + String.format("%.2f", fare));
                    if (distanceText != null) distanceText.setText("Distance: " + String.format("%.2f", distance) + " km");
                    setupLocationUpdates(); // Start tracking driver location
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(DriverNavigationActivity.this, 
                    "Error loading booking details", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateNavigation() {
        if (currentLocation == null || mMap == null) return;

        // Clear previous markers
        mMap.clear();

        // Add current location marker
        mMap.addMarker(new MarkerOptions()
                .position(currentLocation)
                .title("Your Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)));

        if (!isAtPickup) {
            // Navigation to pickup
            if (pickupLocation != null) {
                mMap.addMarker(new MarkerOptions()
                        .position(pickupLocation)
                        .title("Pickup Location")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));

                // Draw straight line to pickup
                mMap.addPolyline(new PolylineOptions()
                        .add(currentLocation, pickupLocation)
                        .width(5)
                        .color(ContextCompat.getColor(this, R.color.route_color)));

                // Check if driver has reached pickup
                float[] results = new float[1];
                Location.distanceBetween(
                    currentLocation.latitude, currentLocation.longitude,
                    pickupLocation.latitude, pickupLocation.longitude,
                    results
                );

                if (results[0] < 100) { // Within 100 meters
                    isAtPickup = true;
                    startTripButton.setVisibility(View.VISIBLE);
                }
            }
        } else {
            // Navigation to dropoff
            if (dropoffLocation != null) {
                mMap.addMarker(new MarkerOptions()
                        .position(dropoffLocation)
                        .title("Dropoff Location")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));

                // Draw straight line to dropoff
                mMap.addPolyline(new PolylineOptions()
                        .add(currentLocation, dropoffLocation)
                        .width(5)
                        .color(ContextCompat.getColor(this, R.color.route_color)));

                // Check if driver has reached dropoff
                float[] results = new float[1];
                Location.distanceBetween(
                    currentLocation.latitude, currentLocation.longitude,
                    dropoffLocation.latitude, dropoffLocation.longitude,
                    results
                );

                if (results[0] < 100) { // Within 100 meters
                    completeTripButton.setVisibility(View.VISIBLE);
                }
            }
        }

        // Move camera to show both locations
        LatLngBounds.Builder bounds = new LatLngBounds.Builder()
            .include(currentLocation);
        if (pickupLocation != null) bounds.include(pickupLocation);
        if (dropoffLocation != null) bounds.include(dropoffLocation);
        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds.build(), 100));
    }

    private void startTrip() {
        // Update booking status to "IN_PROGRESS"
        dbRef.child("bookings").child(bookingId).child("status").setValue("IN_PROGRESS")
            .addOnSuccessListener(aVoid -> {
                startTripButton.setVisibility(View.GONE);
                Toast.makeText(this, "Trip started! Heading to dropoff location", Toast.LENGTH_SHORT).show();
                updateNavigation();
            })
            .addOnFailureListener(e -> 
                Toast.makeText(this, "Error starting trip", Toast.LENGTH_SHORT).show());
    }

    private void completeTrip() {
        // Update booking status to "COMPLETED"
        dbRef.child("bookings").child(bookingId).child("status").setValue("COMPLETED")
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Trip completed successfully", Toast.LENGTH_SHORT).show();
                // Update driver status back to online
                if (mAuth.getCurrentUser() != null) {
                    dbRef.child("drivers").child(mAuth.getCurrentUser().getUid())
                        .child("status").setValue("online");
                }
                finish();
            })
            .addOnFailureListener(e -> 
                Toast.makeText(this, "Error completing trip", Toast.LENGTH_SHORT).show());
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        checkLocationPermission();
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            setupLocationUpdates();
        }
    }

    private void setupLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);

            LocationRequest locationRequest = new LocationRequest.Builder(3000)
                .setMinUpdateIntervalMillis(1500)
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .build();

            LocationCallback locationCallback = new LocationCallback() {
                @Override
                public void onLocationResult(LocationResult locationResult) {
                    if (locationResult == null) return;
                    Location location = locationResult.getLastLocation();
                    if (location != null) {
                        currentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                        updateNavigation();
                        // Update driver location in Firebase
                        updateDriverLocationInFirebase(location);
                    }
                }
            };

            fusedLocationClient.requestLocationUpdates(locationRequest, 
                locationCallback, 
                Looper.getMainLooper());
        }
    }

    private void updateDriverLocationInFirebase(Location location) {
        if (mAuth.getCurrentUser() != null) {
            Map<String, Object> locationUpdate = new HashMap<>();
            locationUpdate.put("latitude", location.getLatitude());
            locationUpdate.put("longitude", location.getLongitude());
            locationUpdate.put("timestamp", ServerValue.TIMESTAMP);

            dbRef.child("drivers")
                .child(mAuth.getCurrentUser().getUid())
                .child("location")
                .setValue(locationUpdate);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                         @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                setupLocationUpdates();
            } else {
                Toast.makeText(this, "Location permission required", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (geoApiContext != null) {
            geoApiContext.shutdown();
        }
    }
} 