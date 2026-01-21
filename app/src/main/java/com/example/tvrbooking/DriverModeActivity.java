package com.example.tvrbooking;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.PopupMenu;
import android.widget.Toast;
import android.view.MenuItem;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.ToggleButton;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.Polyline;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;

import com.example.tvrbooking.adapters.BookingAdapter;
import com.example.tvrbooking.models.Booking;
import com.example.tvrbooking.models.Driver;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;

import com.example.tvrbooking.utils.TripManager;
import com.example.tvrbooking.helpers.FirebaseHelper;

import java.util.ArrayList;
import java.util.List;
import android.os.AsyncTask;
import android.graphics.Color;
import android.util.Log;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import android.view.View;
import android.app.AlertDialog;
import java.util.HashMap;
import java.util.Map;
import android.location.Location;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class DriverModeActivity extends AppCompatActivity implements OnMapReadyCallback, 
        BookingAdapter.OnBookingActionListener {
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final String TAG = "DriverModeActivity";
    private static final int LOCATION_UPDATE_INTERVAL = 10000; // Increased to 10 seconds
    private static final float LOCATION_UPDATE_DISTANCE = 10.0f; // Update only if moved 10 meters
    private static final double MAX_BOOKING_DISTANCE_KM = 30.0; // 30km radius
    
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private String currentUserId;
    private RecyclerView bookingsRecyclerView;
    private BookingAdapter bookingAdapter;
    private List<Booking> bookings = new ArrayList<>();
    private Marker pickupMarker, dropoffMarker;
    private Polyline routePolyline;
    private FirebaseHelper firebaseHelper;
    private TripManager tripManager;
    private FirebaseAuth mAuth;
    private ToggleButton availabilityToggle;
    private Handler locationHandler;
    private Runnable locationRunnable;
    private boolean isOnline = false;
    private DatabaseReference dbRef;
    private Location lastLocation;
    private boolean isLocationUpdatesActive = false;
    private boolean isProcessingLocation = false;
    private ExecutorService executorService;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            Log.d(TAG, "Starting onCreate");
            super.onCreate(savedInstanceState);
            
            // Initialize ExecutorService
            executorService = Executors.newFixedThreadPool(4);
            
            // Initialize Firebase first
            mAuth = FirebaseAuth.getInstance();
            
            // Check authentication
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if (currentUser == null) {
                Log.d(TAG, "No active session, redirecting to login");
                Intent loginIntent = new Intent(this, LoginActivity.class);
                loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(loginIntent);
                finish();
                return;
            }

            // Verify user is a driver
            dbRef = FirebaseDatabase.getInstance().getReference();
            dbRef.child("users").child(currentUser.getUid()).child("role").get()
                .addOnSuccessListener(snapshot -> {
                    String userType = snapshot.getValue(String.class);
                    if (!"driver".equals(userType)) {
                        Log.d(TAG, "User is not a driver, redirecting to appropriate screen");
                        redirectToAppropriateScreen(userType);
                        return;
                    }
                    
                    // Continue with driver activity initialization
                    initializeDriverActivity(currentUser.getUid());
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking user type: " + e.getMessage());
                    Toast.makeText(this, "Error verifying user type", Toast.LENGTH_SHORT).show();
                    redirectToLogin();
                });

        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate", e);
            Toast.makeText(this, "Error initializing driver mode", Toast.LENGTH_LONG).show();
            redirectToLogin();
        }
    }

    private void redirectToAppropriateScreen(String userType) {
        Intent intent;
        if ("admin".equals(userType)) {
            intent = new Intent(this, AdminActivity.class);
        } else {
            intent = new Intent(this, BookRideActivity.class);
        }
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void initializeDriverActivity(String userId) {
        currentUserId = userId;
        setContentView(R.layout.activity_driver_mode);

        // Initialize location services
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        firebaseHelper = FirebaseHelper.getInstance();
        
        // Initialize handler
        locationHandler = new Handler(Looper.getMainLooper());
        
        // Initialize location runnable
        locationRunnable = new Runnable() {
            @Override
            public void run() {
                updateLocation();
                if (isLocationUpdatesActive && locationHandler != null) {
                    locationHandler.postDelayed(this, LOCATION_UPDATE_INTERVAL);
                }
            }
        };
        
        Log.d(TAG, "Setting up views");
        setupViews();
        
        // Initialize BookingAdapter before loading bookings
        bookingsRecyclerView = findViewById(R.id.bookingsRecyclerView);
        if (bookingsRecyclerView != null) {
            bookingsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
            bookingAdapter = new BookingAdapter(this);
            bookingsRecyclerView.setAdapter(bookingAdapter);
        }

        Log.d(TAG, "Loading booking requests");
        loadBookingRequests();

        // Check and request location permissions
        checkLocationPermission();

        // Setup location button
        View locationButton = findViewById(R.id.locationButton);
        if (locationButton != null) {
            locationButton.setOnClickListener(v -> getLastLocation());
        }

        // Setup menu button
        View menuButton = findViewById(R.id.menuButton);
        if (menuButton != null) {
            menuButton.setOnClickListener(v -> showMenu(v));
        }

        // Setup availability toggle
        availabilityToggle = findViewById(R.id.availabilityToggle);
        availabilityToggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
            setDriverAvailability(isChecked);
            String status = isChecked ? "online" : "offline";
            Toast.makeText(this, "You are now " + status, Toast.LENGTH_SHORT).show();
        });
        
        startBookingUpdates();
        Log.d(TAG, "onCreate completed");
    }

    private void redirectToLogin() {
        Intent loginIntent = new Intent(this, LoginActivity.class);
        loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(loginIntent);
        finish();
    }

    private void setupViews() {
        try {
            Log.d(TAG, "Setting up toolbar");
            Toolbar toolbar = findViewById(R.id.toolbar);
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                getSupportActionBar().setTitle("Available Rides");
            }

            Log.d(TAG, "Setting up TripManager");
            View tripStatusView = findViewById(R.id.tripStatusView);
            if (tripStatusView != null) {
                tripManager = new TripManager(this, tripStatusView, true, 
                    new TripManager.TripStatusListener() {
                        @Override
                        public void onTripStatusChanged(String status) {
                            if (status.equals("COMPLETED")) {
                                loadBookingRequests();
                            }
                        }

                        @Override
                        public void onTripCompleted() {
                            loadBookingRequests();
                            Toast.makeText(DriverModeActivity.this, 
                                "Trip completed successfully", Toast.LENGTH_SHORT).show();
                        }
                    });
            } else {
                Log.e(TAG, "tripStatusView is null");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in setupViews", e);
        }
    }

    private void loadBookingRequests() {
        try {
            Log.d(TAG, "Loading booking requests");
            
            // Show loading indicator
            runOnUiThread(() -> {
                View loadingView = findViewById(R.id.loadingView);
                if (loadingView != null) {
                    loadingView.setVisibility(View.VISIBLE);
                }
            });

            // Check location availability
            if (lastLocation == null) {
                Log.d(TAG, "No location available yet, requesting location update");
                requestLocationUpdate();
                return;
            }

            // Query for pending bookings with detailed logging
            DatabaseReference bookingsRef = FirebaseDatabase.getInstance().getReference().child("bookings");
            bookingsRef.orderByChild("status")
                    .equalTo("pending")
                    .addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    Log.d(TAG, "Received booking data. Number of bookings: " + snapshot.getChildrenCount());
                    
                    // Process data in background thread
                    executorService.execute(() -> {
                        List<Booking> newBookings = new ArrayList<>();
                        for (DataSnapshot bookingSnapshot : snapshot.getChildren()) {
                            try {
                                Log.d(TAG, "Processing booking: " + bookingSnapshot.getKey());
                                
                                // Try both location structures
                                Double pickupLat = null;
                                Double pickupLng = null;
                                
                                // Try new structure first
                                pickupLat = bookingSnapshot.child("pickupLat").getValue(Double.class);
                                pickupLng = bookingSnapshot.child("pickupLng").getValue(Double.class);
                                
                                if (pickupLat == null || pickupLng == null) {
                                    Log.d(TAG, "Pickup location not found in new structure, trying old structure");
                                    DataSnapshot pickupLocSnapshot = bookingSnapshot.child("pickupLocation");
                                    if (pickupLocSnapshot.exists()) {
                                        pickupLat = pickupLocSnapshot.child("latitude").getValue(Double.class);
                                        pickupLng = pickupLocSnapshot.child("longitude").getValue(Double.class);
                                    }
                                }
                                
                                // If we have valid coordinates
                                if (pickupLat != null && pickupLng != null) {
                                    Log.d(TAG, "Found pickup location: " + pickupLat + ", " + pickupLng);
                                    
                                    // Calculate distance to pickup (for information only)
                                    float[] results = new float[1];
                                    Location.distanceBetween(
                                        lastLocation.getLatitude(), lastLocation.getLongitude(),
                                        pickupLat, pickupLng,
                                        results
                                    );
                                    
                                    // Create booking object
                                    Booking booking = new Booking();
                                    booking.setBookingId(bookingSnapshot.getKey());
                                    booking.setPassengerId(bookingSnapshot.child("userId").getValue(String.class));
                                    booking.setPickupAddress(bookingSnapshot.child("pickupAddress").getValue(String.class));
                                    booking.setDropoffAddress(bookingSnapshot.child("dropoffAddress").getValue(String.class));
                                    booking.setStatus(bookingSnapshot.child("status").getValue(String.class));
                                    
                                    // Handle fare with proper type conversion
                                    Object fareObj = bookingSnapshot.child("fare").getValue();
                                    if (fareObj instanceof Long) {
                                        booking.setFare(String.valueOf(fareObj));
                                    } else if (fareObj instanceof Double) {
                                        booking.setFare(String.format("%.2f", fareObj));
                                    } else {
                                        booking.setFare("0.00");
                                    }
                                    
                                    // Handle distance with proper type conversion
                                    Object distanceObj = bookingSnapshot.child("distance").getValue();
                                    if (distanceObj instanceof Long) {
                                        booking.setDistance(((Long) distanceObj).floatValue());
                                    } else if (distanceObj instanceof Double) {
                                        booking.setDistance(((Double) distanceObj).floatValue());
                                    } else {
                                        booking.setDistance(0f);
                                    }
                                    
                                    // Set pickup location
                                    Location pickup = new Location("pickup");
                                    pickup.setLatitude(pickupLat);
                                    pickup.setLongitude(pickupLng);
                                    booking.setPickup(pickup);
                                    
                                    // Get dropoff location (try both structures)
                                    Double dropoffLat = bookingSnapshot.child("dropoffLat").getValue(Double.class);
                                    Double dropoffLng = bookingSnapshot.child("dropoffLng").getValue(Double.class);
                                    
                                    if (dropoffLat == null || dropoffLng == null) {
                                        DataSnapshot dropoffLocSnapshot = bookingSnapshot.child("dropoffLocation");
                                        if (dropoffLocSnapshot.exists()) {
                                            dropoffLat = dropoffLocSnapshot.child("latitude").getValue(Double.class);
                                            dropoffLng = dropoffLocSnapshot.child("longitude").getValue(Double.class);
                                        }
                                    }
                                    
                                    if (dropoffLat != null && dropoffLng != null) {
                                        Location dropoff = new Location("dropoff");
                                        dropoff.setLatitude(dropoffLat);
                                        dropoff.setLongitude(dropoffLng);
                                        booking.setDropoff(dropoff);
                                    }

                                    // Calculate distance to passenger (for display purposes)
                                    float distanceToPassenger = results[0] / 1000; // Convert to km
                                    booking.setDistanceToPassenger(distanceToPassenger);

                                    newBookings.add(booking);
                                    Log.d(TAG, "Added booking: " + booking.getBookingId());
                                } else {
                                    Log.e(TAG, "Invalid location data for booking: " + bookingSnapshot.getKey());
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Error parsing booking: " + e.getMessage());
                            }
                        }
                        
                        // Update UI on main thread
                        runOnUiThread(() -> {
                            // Hide loading indicator
                            View loadingView = findViewById(R.id.loadingView);
                            if (loadingView != null) {
                                loadingView.setVisibility(View.GONE);
                            }

                            // Update bookings list
                            bookings.clear();
                            bookings.addAll(newBookings);
                            if (bookingAdapter != null) {
                                bookingAdapter.updateBookings(newBookings);
                                Log.d(TAG, "Updated adapter with " + newBookings.size() + " bookings");
                            } else {
                                Log.e(TAG, "BookingAdapter is null");
                            }
                        
                            // Update empty state visibility
                            View emptyStateView = findViewById(R.id.empty_state);
                            if (emptyStateView != null) {
                                if (bookings.isEmpty()) {
                                    emptyStateView.setVisibility(View.VISIBLE);
                                    bookingsRecyclerView.setVisibility(View.GONE);
                                    Log.d(TAG, "Showing empty state");
                                } else {
                                    emptyStateView.setVisibility(View.GONE);
                                    bookingsRecyclerView.setVisibility(View.VISIBLE);
                                    Log.d(TAG, "Showing bookings list");
                                }
                            }
                        });
                    });
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Error loading bookings: " + error.getMessage());
                    runOnUiThread(() -> {
                        Toast.makeText(DriverModeActivity.this,
                            "Error loading bookings: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        View loadingView = findViewById(R.id.loadingView);
                        if (loadingView != null) {
                            loadingView.setVisibility(View.GONE);
                        }
                    });
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error in loadBookingRequests: " + e.getMessage());
            runOnUiThread(() -> {
                Toast.makeText(this, "Error loading bookings: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                View loadingView = findViewById(R.id.loadingView);
                if (loadingView != null) {
                    loadingView.setVisibility(View.GONE);
                }
            });
        }
    }

    // Add helper method for location updates
    private void requestLocationUpdate() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setInterval(5000);
                
            fusedLocationClient.requestLocationUpdates(locationRequest,
                new LocationCallback() {
                    @Override
                    public void onLocationResult(LocationResult locationResult) {
                        if (locationResult != null && locationResult.getLastLocation() != null) {
                            lastLocation = locationResult.getLastLocation();
                            loadBookingRequests();
                            fusedLocationClient.removeLocationUpdates(this);
                        }
                    }
                },
                Looper.getMainLooper());
        } else {
            checkLocationPermission();
        }
    }

    private void autoAcceptBooking(Booking booking) {
        try {
            Log.d(TAG, "Auto-accepting booking: " + booking.getBookingId());
            
            // Create a new trip
            String tripId = dbRef.child("trips").push().getKey();
            Map<String, Object> tripData = new HashMap<>();
            tripData.put("driverId", currentUserId);
            tripData.put("passengerId", booking.getPassengerId());
            tripData.put("pickupAddress", booking.getPickupAddress());
            tripData.put("pickupLatitude", booking.getPickup().getLatitude());
            tripData.put("pickupLongitude", booking.getPickup().getLongitude());
            tripData.put("dropoffAddress", booking.getDropoffAddress());
            tripData.put("dropoffLatitude", booking.getDropoff().getLatitude());
            tripData.put("dropoffLongitude", booking.getDropoff().getLongitude());
            tripData.put("status", "in_progress");
            tripData.put("timestamp", ServerValue.TIMESTAMP);
            
            // Update booking status
            Map<String, Object> bookingUpdate = new HashMap<>();
            bookingUpdate.put("status", "accepted");
            bookingUpdate.put("driverId", currentUserId);
            
            // Perform both updates in a transaction
            dbRef.child("bookings").child(booking.getBookingId()).updateChildren(bookingUpdate)
                .addOnSuccessListener(aVoid -> {
                    dbRef.child("trips").child(tripId).setValue(tripData)
                        .addOnSuccessListener(aVoid1 -> {
                                Toast.makeText(DriverModeActivity.this, 
                                    "Auto-accepted booking!", Toast.LENGTH_SHORT).show();
                                showRoute(booking);
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Error creating trip: " + e.getMessage());
                                Toast.makeText(DriverModeActivity.this, 
                                "Error accepting booking", Toast.LENGTH_SHORT).show();
                        });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating booking status: " + e.getMessage());
                    Toast.makeText(DriverModeActivity.this, 
                        "Error accepting booking", Toast.LENGTH_SHORT).show();
            });
        } catch (Exception e) {
            Log.e(TAG, "Error auto-accepting booking", e);
            Toast.makeText(this, "Error accepting booking", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean isWithinRadius(Location driverLocation, double pickupLat, double pickupLng) {
        if (driverLocation == null) return false;
        
        float[] results = new float[1];
        Location.distanceBetween(
            driverLocation.getLatitude(), driverLocation.getLongitude(),
            pickupLat, pickupLng,
            results
        );
        
        float distanceInKm = results[0] / 1000.0f;
        return distanceInKm <= MAX_BOOKING_DISTANCE_KM;
    }

    private void startBookingUpdates() {
        // Listen for new booking requests in real-time
        dbRef.child("bookings")
            .orderByChild("status")
            .equalTo("pending")
            .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
                @Override
                public void onDataChange(@NonNull com.google.firebase.database.DataSnapshot snapshot) {
                    List<Booking> newBookings = new ArrayList<>();
                    for (com.google.firebase.database.DataSnapshot bookingSnapshot : snapshot.getChildren()) {
                        try {
                            Double pickupLat = bookingSnapshot.child("pickupLocation/latitude").getValue(Double.class);
                            Double pickupLng = bookingSnapshot.child("pickupLocation/longitude").getValue(Double.class);
                            
                            if (pickupLat != null && pickupLng != null && lastLocation != null) {
                                // Check if booking is within 30km radius
                                if (isWithinRadius(lastLocation, pickupLat, pickupLng)) {
                                    Booking booking = new Booking();
                                    booking.setBookingId(bookingSnapshot.getKey());
                                    booking.setPassengerId(bookingSnapshot.child("passengerId").getValue(String.class));
                                    booking.setPickupAddress(bookingSnapshot.child("pickupAddress").getValue(String.class));
                                    booking.setDropoffAddress(bookingSnapshot.child("dropoffAddress").getValue(String.class));
                                    booking.setStatus(bookingSnapshot.child("status").getValue(String.class));
                                    booking.setTimestamp(bookingSnapshot.child("timestamp").getValue(Long.class));
                                    
                                    // Handle pickup location
                                    Location pickupLocation = new Location("network");
                                    pickupLocation.setLatitude(pickupLat);
                                    pickupLocation.setLongitude(pickupLng);
                                    booking.setPickup(pickupLocation);
                                    
                                    newBookings.add(booking);
                                    Log.d(TAG, "Added booking within radius: " + booking.getBookingId());
                                }
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "Error parsing booking: " + e.getMessage());
                        }
                    }
                    
                    // Update UI on main thread
                    runOnUiThread(() -> {
                        bookingAdapter.updateBookings(newBookings);
                    });
                }

                @Override
                public void onCancelled(@NonNull com.google.firebase.database.DatabaseError error) {
                    Log.e(TAG, "Error loading bookings: " + error.getMessage());
                }
            });
    }

    private void setupMap() {
        try {
            Log.d(TAG, "Setting up map fragment");
            // Check Google Play Services
            GoogleApiAvailability googleApiAvailability = GoogleApiAvailability.getInstance();
            int resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this);
            
            if (resultCode != ConnectionResult.SUCCESS) {
                if (googleApiAvailability.isUserResolvableError(resultCode)) {
                    googleApiAvailability.getErrorDialog(this, resultCode, 9000,
                        dialog -> finish()).show();
                }
                Log.e(TAG, "Google Play Services not available: " + resultCode);
                Toast.makeText(this, "Google Play Services required", Toast.LENGTH_LONG).show();
                return;
            }

            SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                    .findFragmentById(R.id.map);
            if (mapFragment == null) {
                Log.e(TAG, "Map fragment is null");
                Toast.makeText(this, "Error loading map", Toast.LENGTH_SHORT).show();
                return;
            }

            mapFragment.getMapAsync(new OnMapReadyCallback() {
    @Override
    public void onMapReady(GoogleMap googleMap) {
                    Log.d(TAG, "Map is ready");
        mMap = googleMap;
                    try {
                        mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
                        mMap.getUiSettings().setZoomControlsEnabled(true);
                        mMap.getUiSettings().setMyLocationButtonEnabled(true);
                        mMap.getUiSettings().setCompassEnabled(true);

        if (checkLocationPermissions()) {
                            mMap.setMyLocationEnabled(true);
                            
                            // Get current location and move camera
                            fusedLocationClient.getLastLocation()
                                .addOnSuccessListener(location -> {
                                    if (location != null) {
                                        lastLocation = location;
                                        LatLng currentLatLng = new LatLng(
                                            location.getLatitude(),
                                            location.getLongitude()
                                        );
                                        mMap.animateCamera(CameraUpdateFactory
                                            .newLatLngZoom(currentLatLng, 15f));
                                            
                                        // Update driver's location in Firebase
                                        updateDriverLocation(location);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error getting location: " + e.getMessage());
                                    Toast.makeText(DriverModeActivity.this,
                                        "Error getting location", Toast.LENGTH_SHORT).show();
                                });

                            // Start location updates if driver is online
                            if (isOnline) {
                                startLocationUpdates();
                            }
                        }
                    } catch (SecurityException e) {
                        Log.e(TAG, "Error setting up map: " + e.getMessage());
                        Toast.makeText(DriverModeActivity.this,
                            "Error setting up map", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error setting up map: " + e.getMessage());
            Toast.makeText(this, "Error initializing map", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean checkLocationPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
            return false;
        }
        return true;
    }

    private void enableMyLocation() {
        if (mMap != null) {
            try {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            mMap.setMyLocationEnabled(true);
            getLastLocation();
                }
            } catch (SecurityException e) {
                Log.e(TAG, "Error enabling location: " + e.getMessage());
            }
        }
    }

    private void getLastLocation() {
        try {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            // Only update if significant movement or first location
                            if (lastLocation == null || 
                                location.distanceTo(lastLocation) > LOCATION_UPDATE_DISTANCE) {
                                lastLocation = location;
                                LatLng currentLocation = new LatLng(
                                    location.getLatitude(), 
                                    location.getLongitude()
                                );
                                if (mMap != null) {
                            mMap.animateCamera(CameraUpdateFactory
                                    .newLatLngZoom(currentLocation, 15));
                        }
                                updateDriverLocation(location);
                            }
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error getting location: " + e.getMessage());
                    });
            }
        } catch (SecurityException e) {
            Log.e(TAG, "Error getting location: " + e.getMessage());
        }
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(this,
                    Manifest.permission.ACCESS_FINE_LOCATION)) {
                // Show explanation dialog
                new AlertDialog.Builder(this)
                    .setTitle("Location Permission Needed")
                    .setMessage("This app needs the Location permission to track your location and show it to passengers.")
                    .setPositiveButton("OK", (dialog, which) -> {
                        ActivityCompat.requestPermissions(this,
                            new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                            LOCATION_PERMISSION_REQUEST_CODE);
                    })
                    .setNegativeButton("Cancel", (dialog, which) -> {
                        Toast.makeText(this, "Location permission is required for this app to work properly", 
                            Toast.LENGTH_LONG).show();
                    })
                    .create()
                    .show();
            } else {
                // No explanation needed, request the permission
                ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
            }
        } else {
            // Permission already granted
            setupMap();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                         @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, enable location features
                setupMap();
                enableMyLocation();
            } else {
                // Permission denied, show explanation and request again
                Toast.makeText(this, 
                    "Location permission is required for better experience", 
                    Toast.LENGTH_LONG).show();
                checkLocationPermission();
            }
        }
    }

    @Override
    public void onAcceptBooking(Booking booking) {
        try {
            Log.d(TAG, "Accepting booking: " + booking.getBookingId());
            
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if (currentUser == null) {
                Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
                return;
            }
            
            String driverId = currentUser.getUid();
            
            // First check if driver is online
            dbRef.child("drivers").child(driverId).child("status").get()
                .addOnSuccessListener(statusSnapshot -> {
                    String driverStatus = statusSnapshot.getValue(String.class);
                    if (!"online".equals(driverStatus)) {
                        Toast.makeText(this, "Please go online first to accept bookings", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    
                    // Check if booking is still available
                    dbRef.child("bookings").child(booking.getBookingId()).get()
                        .addOnSuccessListener(bookingSnapshot -> {
                            if (!bookingSnapshot.exists()) {
                                Toast.makeText(this, "Booking no longer available", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            
                            String currentStatus = bookingSnapshot.child("status").getValue(String.class);
                            if (!"pending".equals(currentStatus)) {
                                Toast.makeText(this, "Booking has already been accepted", Toast.LENGTH_SHORT).show();
                                return;
                            }
                            
                            // Create a new trip
                            String tripId = dbRef.child("trips").push().getKey();
                            Map<String, Object> tripData = new HashMap<>();
                            tripData.put("driverId", driverId);
                            tripData.put("passengerId", booking.getPassengerId());
                            tripData.put("pickupAddress", booking.getPickupAddress());
                            tripData.put("pickupLatitude", booking.getPickup().getLatitude());
                            tripData.put("pickupLongitude", booking.getPickup().getLongitude());
                            tripData.put("dropoffAddress", booking.getDropoffAddress());
                            tripData.put("dropoffLatitude", booking.getDropoff().getLatitude());
                            tripData.put("dropoffLongitude", booking.getDropoff().getLongitude());
                            tripData.put("status", "in_progress");
                            tripData.put("timestamp", ServerValue.TIMESTAMP);
                            
                            // Update booking status with all required fields
                            Map<String, Object> bookingUpdate = new HashMap<>();
                            bookingUpdate.put("status", "accepted");
                            bookingUpdate.put("driverId", driverId);
                            bookingUpdate.put("acceptedAt", ServerValue.TIMESTAMP);
                            bookingUpdate.put("updatedAt", ServerValue.TIMESTAMP);
                            
                            // Perform both updates in a transaction
                            dbRef.child("bookings").child(booking.getBookingId()).updateChildren(bookingUpdate)
                                .addOnSuccessListener(aVoid -> {
                                    dbRef.child("trips").child(tripId).setValue(tripData)
                                        .addOnSuccessListener(aVoid1 -> {
                                            // Update driver status to busy
                                            dbRef.child("drivers").child(driverId).child("status").setValue("busy")
                                                .addOnSuccessListener(aVoid2 -> {
                                                    Log.d(TAG, "Driver status updated to busy");
                                                    Toast.makeText(DriverModeActivity.this, 
                                                        "Booking accepted!", Toast.LENGTH_SHORT).show();
                                                    showRoute(booking);
                                                    // Launch DriverNavigationActivity
                                                    Intent intent = new Intent(DriverModeActivity.this, DriverNavigationActivity.class);
                                                    intent.putExtra("bookingId", booking.getBookingId());
                                                    startActivity(intent);
                                                })
                                                .addOnFailureListener(e -> {
                                                    Log.e(TAG, "Error updating driver status: " + e.getMessage());
                                                    Toast.makeText(DriverModeActivity.this, 
                                                        "Error updating driver status", Toast.LENGTH_SHORT).show();
                                                });
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "Error creating trip: " + e.getMessage());
                                            // Rollback booking update if trip creation fails
                                            Map<String, Object> rollbackUpdate = new HashMap<>();
                                            rollbackUpdate.put("status", "pending");
                                            rollbackUpdate.put("driverId", null);
                                            rollbackUpdate.put("updatedAt", ServerValue.TIMESTAMP);
                                            dbRef.child("bookings").child(booking.getBookingId())
                                                .updateChildren(rollbackUpdate);
                                            Toast.makeText(DriverModeActivity.this, 
                                                "Error accepting booking", Toast.LENGTH_SHORT).show();
                                        });
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error updating booking status: " + e.getMessage());
                                    String errorMessage = "Error accepting booking";
                                    if (e.getMessage().contains("Permission denied")) {
                                        errorMessage = "Permission denied. Please check your driver status and try again.";
                                    }
                                    Toast.makeText(DriverModeActivity.this, 
                                        errorMessage, Toast.LENGTH_SHORT).show();
                                });
                        })
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Error checking booking status: " + e.getMessage());
                            Toast.makeText(this, "Error checking booking status", Toast.LENGTH_SHORT).show();
                        });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error checking driver status: " + e.getMessage());
                    Toast.makeText(this, "Error checking driver status", Toast.LENGTH_SHORT).show();
                });
        } catch (Exception e) {
            Log.e(TAG, "Error accepting booking", e);
            Toast.makeText(this, "Error accepting booking", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDeclineBooking(Booking booking) {
        try {
            if (booking == null || booking.getBookingId() == null) {
                Log.e(TAG, "Invalid booking data");
                Toast.makeText(this, "Error: Invalid booking data", Toast.LENGTH_SHORT).show();
                return;
            }

            // Update booking status to declined
            Map<String, Object> bookingUpdate = new HashMap<>();
            bookingUpdate.put("status", "declined");
            bookingUpdate.put("driverId", currentUserId);
            bookingUpdate.put("updatedAt", ServerValue.TIMESTAMP);
            
            dbRef.child("bookings").child(booking.getBookingId()).updateChildren(bookingUpdate)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Booking " + booking.getBookingId() + " declined successfully");
                    Toast.makeText(this, "Booking declined", Toast.LENGTH_SHORT).show();
                    
                    // Remove the declined booking from the list
                    bookings.remove(booking);
                    if (bookingAdapter != null) {
                        bookingAdapter.updateBookings(bookings);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error declining booking: " + e.getMessage());
                    Toast.makeText(this, "Error declining booking", Toast.LENGTH_SHORT).show();
                });
        } catch (Exception e) {
            Log.e(TAG, "Error declining booking", e);
            Toast.makeText(this, "Error declining booking", Toast.LENGTH_SHORT).show();
        }
    }

    private void showRoute(Booking booking) {
        LatLng pickup = new LatLng(booking.getPickup().getLatitude(), booking.getPickup().getLongitude());
        LatLng dropoff = new LatLng(booking.getDropoff().getLatitude(), booking.getDropoff().getLongitude());

        if (pickupMarker != null) pickupMarker.remove();
        if (dropoffMarker != null) dropoffMarker.remove();
        if (routePolyline != null) routePolyline.remove();

        pickupMarker = mMap.addMarker(new MarkerOptions()
            .position(pickup)
            .title("Pickup: " + booking.getPickupAddress()));
        
        dropoffMarker = mMap.addMarker(new MarkerOptions()
            .position(dropoff)
            .title("Dropoff: " + booking.getDropoffAddress()));

        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(pickup, 15));

        // Fetch and display the route
        String url = getDirectionsUrl(pickup, dropoff);
        new FetchDirectionsTask().execute(url);
    }

    private void notifyPassenger(Booking booking) {
        // Implement local notification or status update
        Toast.makeText(this, "Booking accepted", Toast.LENGTH_SHORT).show();
    }

    private String getDirectionsUrl(LatLng origin, LatLng dest) {
        // Origin and destination points
        String str_origin = "origin=" + origin.latitude + "," + origin.longitude;
        String str_dest = "destination=" + dest.latitude + "," + dest.longitude;

        // API parameters
        String parameters = str_origin + "&" + str_dest + "&sensor=false&mode=driving";

        // Building the url to the web service
        return "https://maps.googleapis.com/maps/api/directions/json?" + parameters + "&key=" + getString(R.string.google_maps_key);
    }

    // AsyncTask to fetch directions
    private class FetchDirectionsTask extends AsyncTask<String, Void, List<LatLng>> {
        @Override
        protected List<LatLng> doInBackground(String... url) {
            String data = "";
            try {
                // Fetching the data from web service
                data = downloadUrl(url[0]);
            } catch (Exception e) {
                Log.d("Background Task", e.toString());
            }
            List<LatLng> points = parseDirections(data);
            return points;
        }

        @Override
        protected void onPostExecute(List<LatLng> result) {
            if (result != null && !result.isEmpty()) {
                PolylineOptions lineOptions = new PolylineOptions();
                lineOptions.addAll(result);
                lineOptions.width(12);
                lineOptions.color(Color.BLUE);
                lineOptions.geodesic(true);

                // Drawing polyline on the map
                if (routePolyline != null) {
                    routePolyline.remove();
                }
                routePolyline = mMap.addPolyline(lineOptions);
            }
        }
    }

    private String downloadUrl(String strUrl) throws IOException {
        String data = "";
        HttpURLConnection urlConnection = null;
        BufferedReader reader = null;

        try {
            URL url = new URL(strUrl);
            urlConnection = (HttpURLConnection) url.openConnection();
            urlConnection.connect();

            reader = new BufferedReader(new InputStreamReader(urlConnection.getInputStream()));
            StringBuffer sb = new StringBuffer();
            String line;

            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }

            data = sb.toString();
        } finally {
            if (reader != null) {
                reader.close();
            }
            if (urlConnection != null) {
                urlConnection.disconnect();
            }
        }
        return data;
    }

    private List<LatLng> parseDirections(String jsonData) {
        JSONObject jObject;
        List<LatLng> points = new ArrayList<>();

        try {
            jObject = new JSONObject(jsonData);
            JSONArray routes = jObject.getJSONArray("routes");

            for (int i = 0; i < routes.length(); i++) {
                JSONArray legs = routes.getJSONObject(i).getJSONArray("legs");

                for (int j = 0; j < legs.length(); j++) {
                    JSONArray steps = legs.getJSONObject(j).getJSONArray("steps");

                    for (int k = 0; k < steps.length(); k++) {
                        String polyline = steps.getJSONObject(k).getJSONObject("polyline").getString("points");
                        List<LatLng> list = decodePoly(polyline);
                        points.addAll(list);
                    }
                }
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return points;
    }

    private List<LatLng> decodePoly(String encoded) {
        List<LatLng> poly = new ArrayList<>();
        int index = 0, len = encoded.length();
        int lat = 0, lng = 0;

        while (index < len) {
            int b, shift = 0, result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lat += dlat;

            shift = 0;
            result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20);
            int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lng += dlng;

            LatLng p = new LatLng((((double) lat / 1E5)),
                                 (((double) lng / 1E5)));
            poly.add(p);
        }
        return poly;
    }

    private void showMenu(View view) {
        try {
            PopupMenu popup = new PopupMenu(this, view);
            popup.getMenuInflater().inflate(R.menu.driver_menu, popup.getMenu());
            
            popup.setOnMenuItemClickListener(item -> {
                int id = item.getItemId();
                if (id == R.id.menu_profile) {
                    startActivity(new Intent(this, ProfileActivity.class));
                    return true;
                } else if (id == R.id.menu_history) {
                    Toast.makeText(this, "Trip History - Coming Soon", Toast.LENGTH_SHORT).show();
                    return true;
                } else if (id == R.id.menu_logout) {
                    mAuth.signOut();
                    startActivity(new Intent(this, LoginActivity.class)
                            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    finish();
                    return true;
                }
                return false;
            });
            
            popup.show();
        } catch (Exception e) {
            Log.e(TAG, "Error showing menu", e);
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
        try {
            // Shutdown ExecutorService
            if (executorService != null && !executorService.isShutdown()) {
                executorService.shutdown();
                try {
                    if (!executorService.awaitTermination(800, TimeUnit.MILLISECONDS)) {
                        executorService.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    executorService.shutdownNow();
                }
            }
            
            stopLocationUpdates();
            if (locationHandler != null) {
                locationHandler.removeCallbacksAndMessages(null);
                locationHandler = null;
            }
            if (fusedLocationClient != null) {
                fusedLocationClient.removeLocationUpdates(new LocationCallback() {});
                fusedLocationClient = null;
            }
            if (tripManager != null) {
                tripManager.cleanup();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onDestroy: " + e.getMessage());
        } finally {
            super.onDestroy();
        }
    }

    private void setDriverAvailability(boolean isOnline) {
        // Prevent multiple rapid toggles
        if (isProcessingLocation) {
            availabilityToggle.setChecked(!isOnline); // Revert the toggle
            return;
        }
        
        isProcessingLocation = true;
        this.isOnline = isOnline;
        
        if (currentUserId != null) {
            // First check if driver has any active trips
            dbRef.child("trips")
                .orderByChild("driverId")
                .equalTo(currentUserId)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            // Driver has active trips, can't change status
                            Toast.makeText(DriverModeActivity.this, 
                                "Cannot change status while in an active trip", 
                                Toast.LENGTH_SHORT).show();
                            availabilityToggle.setChecked(!isOnline);
                            isProcessingLocation = false;
                            return;
                        }

                        // No active trips, proceed with status update
                        Map<String, Object> driverStatus = new HashMap<>();
                        driverStatus.put("status", isOnline ? "online" : "offline");
                        driverStatus.put("lastUpdate", ServerValue.TIMESTAMP);

                        // Check if driver exists in database
                        dbRef.child("drivers").child(currentUserId)
                            .addListenerForSingleValueEvent(new ValueEventListener() {
                                @Override
                                public void onDataChange(@NonNull DataSnapshot snapshot) {
                                    if (!snapshot.exists()) {
                                        // Create new driver entry
                                        Map<String, Object> driverData = new HashMap<>();
                                        driverData.put("userId", currentUserId);
                                        driverData.put("status", isOnline ? "online" : "offline");
                                        driverData.put("lastUpdate", ServerValue.TIMESTAMP);
                                        
                                        dbRef.child("drivers").child(currentUserId)
                                            .setValue(driverData)
                                            .addOnSuccessListener(aVoid -> {
                                                Log.d(TAG, "Driver entry created and status updated");
                                                handleStatusUpdateSuccess(isOnline);
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e(TAG, "Error creating driver entry: " + e.getMessage());
                                                handleStatusUpdateFailure(isOnline);
                                            });
                                    } else {
                                        // Update existing driver status
                                        dbRef.child("drivers").child(currentUserId)
                                            .updateChildren(driverStatus)
                                            .addOnSuccessListener(aVoid -> {
                                                Log.d(TAG, "Driver status updated successfully");
                                                handleStatusUpdateSuccess(isOnline);
                                            })
                                            .addOnFailureListener(e -> {
                                                Log.e(TAG, "Error updating driver status: " + e.getMessage());
                                                handleStatusUpdateFailure(isOnline);
                                            });
                                    }
                                }

                                @Override
                                public void onCancelled(@NonNull DatabaseError error) {
                                    Log.e(TAG, "Error checking driver existence: " + error.getMessage());
                                    handleStatusUpdateFailure(isOnline);
                                }
                            });
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Log.e(TAG, "Error checking active trips: " + error.getMessage());
                        handleStatusUpdateFailure(isOnline);
                    }
                });
        } else {
            isProcessingLocation = false;
            availabilityToggle.setChecked(!isOnline);
        }
    }

    private void handleStatusUpdateSuccess(boolean isOnline) {
        isProcessingLocation = false;
        if (isOnline) {
            startLocationUpdates();
            Toast.makeText(this, "You are now online", Toast.LENGTH_SHORT).show();
        } else {
            stopLocationUpdates();
            Toast.makeText(this, "You are now offline", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleStatusUpdateFailure(boolean isOnline) {
        isProcessingLocation = false;
        availabilityToggle.setChecked(!isOnline);
        Toast.makeText(this, 
            "Error updating status. Please try again.", 
            Toast.LENGTH_SHORT).show();
    }

    private void startLocationUpdates() {
        if (locationHandler != null && !isLocationUpdatesActive) {
            isLocationUpdatesActive = true;
            locationHandler.post(locationRunnable);
        }
    }

    private void stopLocationUpdates() {
        isLocationUpdatesActive = false;
        if (locationHandler != null && locationRunnable != null) {
            locationHandler.removeCallbacks(locationRunnable);
        }
    }

    private void updateDriverLocation(Location location) {
        if (currentUserId != null && isOnline) {
            LatLng latLng = new LatLng(location.getLatitude(), location.getLongitude());
            Map<String, Object> locationData = new HashMap<>();
            locationData.put("latitude", latLng.latitude);
            locationData.put("longitude", latLng.longitude);
            locationData.put("timestamp", ServerValue.TIMESTAMP);
            
            dbRef.child("drivers").child(currentUserId).child("location")
                .setValue(locationData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Driver location updated successfully");
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error updating driver location: " + e.getMessage());
                });
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;
        setupMapSettings();
        checkLocationPermission();
    }

    private void setupMapSettings() {
        if (mMap == null) return;
        
        try {
            mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
            mMap.getUiSettings().setZoomControlsEnabled(true);
            mMap.getUiSettings().setMyLocationButtonEnabled(true);
            mMap.getUiSettings().setCompassEnabled(true);

            // Add map click listener
            mMap.setOnMapClickListener(latLng -> {
                if (!isProcessingLocation) {
                    handleMapClick(latLng);
                }
            });

            // Move camera to Philippines
            LatLngBounds PHILIPPINES_BOUNDS = new LatLngBounds(
                new LatLng(4.5, 114.5), // Southwest coordinates
                new LatLng(21.5, 127.5)  // Northeast coordinates
            );
            mMap.moveCamera(CameraUpdateFactory.newLatLngBounds(PHILIPPINES_BOUNDS, 100));

            // Enable location if permission is granted
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                mMap.setMyLocationEnabled(true);
                getLastLocation();
            }
        } catch (SecurityException e) {
            Log.e(TAG, "Error setting up map: " + e.getMessage());
            Toast.makeText(this, "Error setting up map", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error in setupMapSettings: " + e.getMessage());
            Toast.makeText(this, "Error configuring map", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleMapClick(LatLng latLng) {
        // Handle map click events if needed
        Log.d(TAG, "Map clicked at: " + latLng.latitude + ", " + latLng.longitude);
    }

    private void updateLocation() {
        if (fusedLocationClient == null || !isLocationUpdatesActive) {
            return;
        }

        try {
            if (ActivityCompat.checkSelfPermission(this, 
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                
                fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(this, location -> {
                        if (location != null) {
                            updateDriverLocation(location);
                        }
                    })
                    .addOnFailureListener(e -> 
                        Log.e(TAG, "Error getting location: " + e.getMessage()));
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in updateLocation: " + e.getMessage());
        }
    }

    @Override
    public void finish() {
        super.finish();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    @Override
    public void onBackPressed() {
        super.onBackPressed();
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    @Override
    protected void onStart() {
        super.onStart();
        validateDriverAndSetupUI();
    }

    private void validateDriverAndSetupUI() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) {
            Log.d(TAG, "No user logged in");
            navigateToLogin();
            return;
        }

        String userId = currentUser.getUid();
        DatabaseReference dbRef = FirebaseDatabase.getInstance().getReference();
        
        // First check user role
        dbRef.child("users").child(userId).get()
            .addOnSuccessListener(userSnapshot -> {
                if (!userSnapshot.exists()) {
                    Log.d(TAG, "User profile not found");
                    Toast.makeText(this, "User profile not found", Toast.LENGTH_LONG).show();
                    navigateToLogin();
                    return;
                }

                String userRole = userSnapshot.child("role").getValue(String.class);
                if (userRole == null) {
                    Log.d(TAG, "User role not found");
                    Toast.makeText(this, "User role not found", Toast.LENGTH_LONG).show();
                    navigateToLogin();
                    return;
                }

                if (!"driver".equals(userRole)) {
                    Log.d(TAG, "User is not a driver. Role: " + userRole);
                    Toast.makeText(this, "Access denied. Driver account required.", Toast.LENGTH_LONG).show();
                    navigateToLogin();
                    return;
                }

                // Then validate driver profile
                dbRef.child("drivers").child(userId).get()
                    .addOnSuccessListener(driverSnapshot -> {
                        if (!driverSnapshot.exists()) {
                            Log.d(TAG, "Driver profile not found");
                            Toast.makeText(this, "Driver profile not found. Please contact admin.", Toast.LENGTH_LONG).show();
                            navigateToLogin();
                            return;
                        }

                        if (!driverSnapshot.hasChild("plateNumber")) {
                            Log.d(TAG, "Driver plate number not found");
                            Toast.makeText(this, "Driver profile incomplete: Missing plate number", Toast.LENGTH_LONG).show();
                            navigateToLogin();
                            return;
                        }

                        if (!driverSnapshot.hasChild("phone")) {
                            Log.d(TAG, "Driver phone number not found");
                            Toast.makeText(this, "Driver profile incomplete: Missing phone number", Toast.LENGTH_LONG).show();
                            navigateToLogin();
                            return;
                        }

                        // Driver is valid, setup UI and start location updates
                        Log.d(TAG, "Driver validation successful");
                        setupUI();
                        startLocationUpdates();
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error validating driver profile: " + e.getMessage());
                        Toast.makeText(this, 
                            "Error validating driver profile. Please try again.", 
                            Toast.LENGTH_SHORT).show();
                        navigateToLogin();
                    });
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error checking user role: " + e.getMessage());
                Toast.makeText(this, 
                    "Error checking user role. Please try again.", 
                    Toast.LENGTH_SHORT).show();
                navigateToLogin();
            });
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setupUI() {
        try {
            // Initialize RecyclerView and adapter
            bookingsRecyclerView = findViewById(R.id.bookingsRecyclerView);
            if (bookingsRecyclerView != null) {
                bookingsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
                bookingAdapter = new BookingAdapter(this);
                bookingAdapter.updateBookings(bookings);
                bookingsRecyclerView.setAdapter(bookingAdapter);
            }

            // Initialize map
            SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                    .findFragmentById(R.id.map);
            if (mapFragment != null) {
                mapFragment.getMapAsync(this);
            }

            // Setup location button
            View locationButton = findViewById(R.id.locationButton);
            if (locationButton != null) {
                locationButton.setOnClickListener(v -> getLastLocation());
            }

            // Setup menu button
            View menuButton = findViewById(R.id.menuButton);
            if (menuButton != null) {
                menuButton.setOnClickListener(v -> showMenu(v));
            }

            // Setup toolbar
            Toolbar toolbar = findViewById(R.id.toolbar);
            if (toolbar != null) {
                setSupportActionBar(toolbar);
                if (getSupportActionBar() != null) {
                    getSupportActionBar().setTitle("Driver Mode");
                    getSupportActionBar().setDisplayHomeAsUpEnabled(true);
                }
            }

            // Initialize location services
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
            
            // Load initial booking requests
            loadBookingRequests();
            
            // Start booking updates if driver is online
            if (isOnline) {
                startBookingUpdates();
            }

        } catch (Exception e) {
            Log.e(TAG, "Error setting up UI: " + e.getMessage());
            Toast.makeText(this, "Error initializing interface", Toast.LENGTH_SHORT).show();
        }
    }
} 