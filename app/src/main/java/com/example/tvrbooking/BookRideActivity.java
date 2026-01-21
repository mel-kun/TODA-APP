package com.example.tvrbooking;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import com.example.tvrbooking.helpers.FirebaseHelper;
import com.example.tvrbooking.models.Booking;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.api.Status;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdate;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.android.libraries.places.api.Places;
import com.google.android.libraries.places.api.model.Place;
import com.google.android.libraries.places.api.model.RectangularBounds;
import com.google.android.libraries.places.api.net.PlacesClient;
import com.google.android.libraries.places.widget.AutocompleteSupportFragment;
import com.google.android.libraries.places.widget.listener.PlaceSelectionListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.maps.DirectionsApi;
import com.google.maps.GeoApiContext;
import com.google.maps.model.DirectionsResult;
import com.google.maps.model.TravelMode;
import com.google.maps.model.DirectionsRoute;
import com.google.maps.model.DirectionsLeg;
import com.google.maps.model.DirectionsStep;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import com.google.android.gms.maps.model.Marker;

public class BookRideActivity extends AppCompatActivity implements OnMapReadyCallback {
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private static final String TAG = "BookRideActivity";
    private static final LatLngBounds PHILIPPINES_BOUNDS = new LatLngBounds(
        new LatLng(4.5, 114.5), // Southwest coordinates
        new LatLng(21.5, 127.5)  // Northeast coordinates
    );
    
    private EditText pickupInput;
    private EditText dropoffInput;
    private Button bookNowButton;
    private View bookingStatusContainer;
    private GoogleMap mMap;
    private FusedLocationProviderClient fusedLocationClient;
    private FirebaseAuth mAuth;
    private DatabaseReference dbRef;
    private String currentUserId;
    private ValueEventListener bookingListener;
    private PlacesClient placesClient;
    private LatLng pickupLocation;
    private LatLng dropoffLocation;
    private FirebaseHelper firebaseHelper;
    private ExecutorService executorService;
    private Handler mainHandler;
    private volatile boolean isProcessingLocation = false;
    private GeoApiContext geoApiContext;
    private View loadingView;
    private TextView loadingText;
    private FirebaseUser currentUser;
    private double pickupLat;
    private double pickupLng;
    private double dropoffLat;
    private double dropoffLng;
    private String pickupAddress;
    private String dropoffAddress;
    private Marker driverMarker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Initialize executors and handlers first
        executorService = Executors.newFixedThreadPool(2);
        mainHandler = new Handler(Looper.getMainLooper());
        
        setContentView(R.layout.activity_book_ride);
        
        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();
        
        if (currentUser == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        
        // Initialize other variables
        pickupLat = 0.0;
        pickupLng = 0.0;
        dropoffLat = 0.0;
        dropoffLng = 0.0;
        pickupAddress = "";
        dropoffAddress = "";
        
        // Initialize Firebase components
        initializeFirebase();
        
        // Initialize views and setup UI
        initializeViews();
        
        // Setup location services and map
        setupLocationServices();
    }

    private void initializeFirebase() {
        try {
            firebaseHelper = FirebaseHelper.getInstance();
            mAuth = FirebaseAuth.getInstance();
            
            // Configure database with better timeout and retry settings
            DatabaseReference.goOnline();
            dbRef = FirebaseDatabase.getInstance().getReference();
            dbRef.keepSynced(true);
            
            FirebaseUser currentUser = mAuth.getCurrentUser();
            if (currentUser == null) {
                Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
                return;
            }
            currentUserId = currentUser.getUid();
            
            // Add connection state listener
            DatabaseReference connectedRef = FirebaseDatabase.getInstance().getReference(".info/connected");
            connectedRef.addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    boolean connected = snapshot.getValue(Boolean.class);
                    if (!connected) {
                        Toast.makeText(BookRideActivity.this, 
                            "No internet connection. Some features may be limited.", 
                            Toast.LENGTH_LONG).show();
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.w(TAG, "Connection listener was cancelled: " + error.getMessage());
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase: " + e.getMessage());
            Toast.makeText(this, "Error initializing app. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void initializeViews() {
        pickupInput = findViewById(R.id.pickupInput);
        dropoffInput = findViewById(R.id.dropoffInput);
        bookNowButton = findViewById(R.id.bookNowButton);
        bookingStatusContainer = findViewById(R.id.bookingStatusContainer);
        loadingView = findViewById(R.id.loadingView);
        loadingText = findViewById(R.id.loadingText);
        
        if (bookingStatusContainer != null) {
            bookingStatusContainer.setVisibility(View.GONE);
        }
        if (loadingView != null) {
            loadingView.setVisibility(View.GONE);
        }

        setupInputListeners();
        setupBottomNavigation();
    }

    private void setupLocationServices() {
        // Initialize Places API
        if (!Places.isInitialized()) {
            Places.initialize(getApplicationContext(), getString(R.string.google_maps_key));
        }
        placesClient = Places.createClient(this);
        
        // Initialize location services
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        
        // Initialize GeoApiContext
        geoApiContext = new GeoApiContext.Builder()
                .apiKey(getString(R.string.google_maps_key))
                .build();
        
        // Setup map asynchronously
        executorService.execute(() -> {
            // Check Google Play Services on background thread
            GoogleApiAvailability googleApiAvailability = GoogleApiAvailability.getInstance();
            int resultCode = googleApiAvailability.isGooglePlayServicesAvailable(this);
            
            mainHandler.post(() -> {
                if (resultCode == ConnectionResult.SUCCESS) {
                    initializeMap();
                } else if (googleApiAvailability.isUserResolvableError(resultCode)) {
                    googleApiAvailability.getErrorDialog(this, resultCode, 9000,
                            dialog -> finish()).show();
                } else {
                    Toast.makeText(this, "Google Play Services required", Toast.LENGTH_LONG).show();
                    finish();
                }
            });
        });
    }

    private void initializeMap() {
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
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
            mMap.moveCamera(CameraUpdateFactory.newLatLngBounds(PHILIPPINES_BOUNDS, 0));
        } catch (Exception e) {
            Log.e(TAG, "Error setting up map: " + e.getMessage());
        }
    }

    private void handleMapClick(LatLng latLng) {
        isProcessingLocation = true;
        
        executorService.execute(() -> {
            try {
                if (pickupLocation == null) {
                    pickupLocation = latLng;
                    pickupLat = latLng.latitude;
                    pickupLng = latLng.longitude;
                    updateLocationUI(latLng, true);
                } else if (dropoffLocation == null) {
                    dropoffLocation = latLng;
                    dropoffLat = latLng.latitude;
                    dropoffLng = latLng.longitude;
                    updateLocationUI(latLng, false);
                }
            } finally {
                isProcessingLocation = false;
            }
        });
    }

    private void updateLocationUI(LatLng location, boolean isPickup) {
        mainHandler.post(() -> {
            if (mMap != null) {
                if (isPickup) {
                    mMap.clear();
                    mMap.addMarker(new MarkerOptions()
                            .position(location)
                            .title("Pickup Location"));
                    getAddressFromLatLng(location, true);
                } else {
                    mMap.addMarker(new MarkerOptions()
                            .position(location)
                            .title("Dropoff Location"));
                    getAddressFromLatLng(location, false);
                    drawRoute();
                }
            }
        });
    }

    private void drawRoute() {
        if (pickupLocation == null || dropoffLocation == null || mMap == null) {
            mainHandler.post(() -> 
                Toast.makeText(this, "Please select both pickup and dropoff locations", Toast.LENGTH_SHORT).show());
            return;
        }

        // Show loading indicator
        mainHandler.post(() -> {
            if (loadingView != null) loadingView.setVisibility(View.VISIBLE);
            if (loadingText != null) loadingText.setText(R.string.calculating_route);
        });

        executorService.execute(() -> {
            try {
                // Check if locations are within reasonable bounds (e.g., within Philippines)
                if (!isWithinPhilippines(pickupLocation) || !isWithinPhilippines(dropoffLocation)) {
                    throw new IllegalArgumentException("Location is outside service area");
                }

                DirectionsResult result = DirectionsApi.newRequest(geoApiContext)
                        .mode(TravelMode.DRIVING)
                        .alternatives(true) // Request alternative routes
                        .origin(new com.google.maps.model.LatLng(pickupLocation.latitude, pickupLocation.longitude))
                        .destination(new com.google.maps.model.LatLng(dropoffLocation.latitude, dropoffLocation.longitude))
                        .await();

                mainHandler.post(() -> {
                    try {
                        if (result.routes.length > 0) {
                            // Clear previous route
                            mMap.clear();
                            
                            // Re-add markers
                            mMap.addMarker(new MarkerOptions()
                                    .position(pickupLocation)
                                    .title("Pickup Location")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
                            
                            mMap.addMarker(new MarkerOptions()
                                    .position(dropoffLocation)
                                    .title("Dropoff Location")
                                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));

                            // Draw the optimal route (first route is typically the best)
                            DirectionsRoute optimalRoute = result.routes[0];
                            List<LatLng> path = new ArrayList<>();
                            
                            // Extract route points
                            for (DirectionsLeg leg : optimalRoute.legs) {
                                for (DirectionsStep step : leg.steps) {
                                    List<LatLng> stepPoints = decodePolyline(step.polyline.getEncodedPath());
                                    path.addAll(stepPoints);
                                }
                            }

                            // Draw route with custom style
                            PolylineOptions polylineOptions = new PolylineOptions()
                                .addAll(path)
                                .width(12)
                                .color(ContextCompat.getColor(this, R.color.route_color))
                                .geodesic(true);
                            mMap.addPolyline(polylineOptions);

                            // Update camera to show entire route
                            LatLngBounds.Builder bounds = new LatLngBounds.Builder();
                            for (LatLng point : path) {
                                bounds.include(point);
                            }
                            mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(
                                bounds.build(), 100));

                            // Update distance and duration info if available
                            if (optimalRoute.legs.length > 0) {
                                DirectionsLeg leg = optimalRoute.legs[0];
                                TextView distanceView = findViewById(R.id.distanceText);
                                TextView durationView = findViewById(R.id.durationText);
                                
                                if (distanceView != null) {
                                    distanceView.setText(leg.distance.humanReadable);
                                }
                                if (durationView != null) {
                                    durationView.setText(leg.duration.humanReadable);
                                }
                            }
                        } else {
                            throw new Exception("No routes found");
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Error drawing route: " + e.getMessage());
                        fallbackToSimpleRoute();
                    } finally {
                        if (loadingView != null) loadingView.setVisibility(View.GONE);
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "Error calculating route: " + e.getMessage());
                mainHandler.post(() -> {
                    if (loadingView != null) loadingView.setVisibility(View.GONE);
                    if (e instanceof IllegalArgumentException) {
                        Toast.makeText(BookRideActivity.this, 
                            e.getMessage(), Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(BookRideActivity.this, 
                            "Could not calculate route. Using simple route instead.", 
                            Toast.LENGTH_SHORT).show();
                        fallbackToSimpleRoute();
                    }
                });
            }
        });
    }

    private boolean isWithinPhilippines(LatLng location) {
        return PHILIPPINES_BOUNDS.contains(location);
    }

    private List<LatLng> decodePolyline(String encoded) {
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

            LatLng p = new LatLng((double) lat / 1E5, (double) lng / 1E5);
            poly.add(p);
        }
        return poly;
    }

    private void fallbackToSimpleRoute() {
        // Calculate straight-line distance
        float[] results = new float[1];
        Location.distanceBetween(
            pickupLocation.latitude, pickupLocation.longitude,
            dropoffLocation.latitude, dropoffLocation.longitude,
            results
        );

        // Add 30% to account for actual road distance
        float distanceInKm = (results[0] * 1.3f) / 1000f;
        float estimatedDuration = (distanceInKm / 30f) * 60; // Assuming 30 km/h average speed

        // Draw simple route
        mMap.clear();
        
        // Add markers
        mMap.addMarker(new MarkerOptions()
            .position(pickupLocation)
            .title("Pickup Location")
            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        
        mMap.addMarker(new MarkerOptions()
            .position(dropoffLocation)
            .title("Dropoff Location")
            .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));

        // Draw simple line
        PolylineOptions polylineOptions = new PolylineOptions()
            .add(pickupLocation, dropoffLocation)
            .width(8)
            .color(ContextCompat.getColor(this, R.color.route_color_fallback))
            .geodesic(true);
        mMap.addPolyline(polylineOptions);

        // Update UI with estimates
        TextView distanceView = findViewById(R.id.distanceText);
        TextView durationView = findViewById(R.id.durationText);
        
        if (distanceView != null) {
            distanceView.setText(String.format("~%.1f km", distanceInKm));
        }
        if (durationView != null) {
            durationView.setText(String.format("~%.0f min", estimatedDuration));
        }

        // Adjust map to show both markers
        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        builder.include(pickupLocation);
        builder.include(dropoffLocation);
        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(
            builder.build(), 100));
    }

    private void setupInputListeners() {
        TextWatcher locationWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                validateLocations();
            }
        };

        pickupInput.addTextChangedListener(locationWatcher);
        dropoffInput.addTextChangedListener(locationWatcher);
        
        // Add focus change listeners for location search
        pickupInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && !pickupInput.getText().toString().isEmpty()) {
                searchLocation(pickupInput.getText().toString(), true);
            }
        });

        dropoffInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && !dropoffInput.getText().toString().isEmpty()) {
                searchLocation(dropoffInput.getText().toString(), false);
            }
        });

        // Add action listeners for when user presses enter/done on keyboard
        pickupInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                if (!pickupInput.getText().toString().isEmpty()) {
                    searchLocation(pickupInput.getText().toString(), true);
                }
                return true;
            }
            return false;
        });

        dropoffInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                if (!dropoffInput.getText().toString().isEmpty()) {
                    searchLocation(dropoffInput.getText().toString(), false);
                }
                return true;
            }
            return false;
        });
        
        bookNowButton.setOnClickListener(v -> createBooking());
    }

    private void validateLocations() {
        boolean isValid = !pickupInput.getText().toString().trim().isEmpty() 
                && !dropoffInput.getText().toString().trim().isEmpty();
        bookNowButton.setEnabled(isValid);
    }

    private void createBooking() {
        // Check user authentication
        if (currentUser == null) {
            Toast.makeText(this, "Please log in first", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Validate locations
        if (pickupLat == 0.0 || pickupLng == 0.0 || dropoffLat == 0.0 || dropoffLng == 0.0) {
            Toast.makeText(this, "Please select valid pickup and dropoff locations", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate addresses
        if (pickupAddress == null || pickupAddress.isEmpty() || 
            dropoffAddress == null || dropoffAddress.isEmpty()) {
            Toast.makeText(this, "Please enter valid pickup and dropoff addresses", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if locations are within Philippines
        LatLng pickup = new LatLng(pickupLat, pickupLng);
        LatLng dropoff = new LatLng(dropoffLat, dropoffLng);
        if (!isWithinPhilippines(pickup) || !isWithinPhilippines(dropoff)) {
            Toast.makeText(this, "Locations must be within the Philippines", Toast.LENGTH_SHORT).show();
            return;
        }

        // Calculate distance and validate
        float distance = calculateDistance(pickup, dropoff);
        if (distance <= 0) {
            Toast.makeText(this, "Invalid distance between locations", Toast.LENGTH_SHORT).show();
            return;
        }

        // Calculate fare
        double fare = calculateFare(distance);

        // Show loading state
        showLoading("Creating your booking...");

        // First, check if user exists and has passenger role
        dbRef.child("users").child(currentUser.getUid()).get()
            .addOnSuccessListener(dataSnapshot -> {
                if (!dataSnapshot.exists()) {
                    hideLoading();
                    Toast.makeText(BookRideActivity.this, "User profile not found", Toast.LENGTH_SHORT).show();
                    return;
                }

                String role = dataSnapshot.child("role").getValue(String.class);
                if (!"passenger".equals(role)) {
                    hideLoading();
                    Toast.makeText(BookRideActivity.this, "Only passengers can create bookings", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Create booking object with all required fields
                Map<String, Object> booking = new HashMap<>();
                booking.put("userId", currentUser.getUid());
                booking.put("pickupAddress", pickupAddress);
                booking.put("dropoffAddress", dropoffAddress);
                booking.put("pickupLat", pickupLat);
                booking.put("pickupLng", pickupLng);
                booking.put("dropoffLat", dropoffLat);
                booking.put("dropoffLng", dropoffLng);
                booking.put("fare", fare);
                booking.put("distance", distance);
                booking.put("status", "pending");
                booking.put("timestamp", ServerValue.TIMESTAMP);
                booking.put("paymentStatus", "pending");
                booking.put("createdAt", ServerValue.TIMESTAMP);
                booking.put("updatedAt", ServerValue.TIMESTAMP);
                booking.put("type", "standard");
                booking.put("passengerName", dataSnapshot.child("name").getValue(String.class));
                booking.put("passengerPhone", dataSnapshot.child("phone").getValue(String.class));
                booking.put("notes", "");

                // Generate booking ID
                String bookingId = dbRef.child("bookings").push().getKey();
                if (bookingId == null) {
                    hideLoading();
                    Toast.makeText(BookRideActivity.this, "Failed to generate booking ID", Toast.LENGTH_SHORT).show();
                    return;
                }

                // Add the bookingId to the booking object
                booking.put("bookingId", bookingId);

                // Create the booking first
                dbRef.child("bookings").child(bookingId).setValue(booking)
                    .addOnSuccessListener(aVoid -> {
                        // After successful booking creation, create the user-booking reference
                        dbRef.child("user-bookings")
                            .child(currentUser.getUid())
                            .child(bookingId)
                            .setValue(true)
                            .addOnSuccessListener(aVoid2 -> {
                                hideLoading();
                                // Navigate to booking status
                                Intent intent = new Intent(BookRideActivity.this, BookingStatusActivity.class);
                                intent.putExtra("bookingId", bookingId);
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                hideLoading();
                                Log.e(TAG, "Failed to create user-booking reference: " + e.getMessage());
                                // Even if user-booking reference fails, the booking was created
                                Intent intent = new Intent(BookRideActivity.this, BookingStatusActivity.class);
                                intent.putExtra("bookingId", bookingId);
                                startActivity(intent);
                                finish();
                            });
                    })
                    .addOnFailureListener(e -> {
                        hideLoading();
                        Toast.makeText(BookRideActivity.this,
                            "Failed to create booking: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                    });
            })
            .addOnFailureListener(e -> {
                hideLoading();
                Toast.makeText(BookRideActivity.this,
                    "Failed to verify user role: " + e.getMessage(),
                    Toast.LENGTH_SHORT).show();
            });
    }

    private double calculateFare(float distance) {
        // Simple fare calculation for cash payments
        double baseFare = 50.0; // Base fare
        double perKmRate = 15.0; // Rate per kilometer
        return baseFare + (distance * perKmRate);
    }

    private float calculateDistance(LatLng pickup, LatLng dropoff) {
        Location startLoc = new Location("");
        startLoc.setLatitude(pickup.latitude);
        startLoc.setLongitude(pickup.longitude);

        Location endLoc = new Location("");
        endLoc.setLatitude(dropoff.latitude);
        endLoc.setLongitude(dropoff.longitude);

        float distanceInMeters = startLoc.distanceTo(endLoc);
        return distanceInMeters / 1000; // Convert to kilometers
    }

    private void showLoading(String message) {
        if (loadingView != null && loadingText != null) {
            loadingText.setText(message);
            loadingView.setVisibility(View.VISIBLE);
        }
    }

    private void hideLoading() {
        if (loadingView != null) {
            loadingView.setVisibility(View.GONE);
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
                    .setMessage("This app needs the Location permission to show your current location and find nearby drivers.")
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

    private void setupBottomNavigation() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNavigation);
        bottomNav.setOnNavigationItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return true;
            } else if (itemId == R.id.nav_book_ride) {
                // Already on book ride screen
                return true;
            } else if (itemId == R.id.nav_history) {
                Toast.makeText(this, "Booking History - Coming Soon", Toast.LENGTH_SHORT).show();
                return true;
            } else if (itemId == R.id.nav_logout) {
                mAuth.signOut();
                Intent loginIntent = new Intent(this, LoginActivity.class);
                loginIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(loginIntent);
                finish();
                return true;
            }
            return false;
        });

        // Set initial selection
        bottomNav.setSelectedItemId(R.id.nav_book_ride);
    }

    private void getAddressFromLatLng(LatLng latLng, boolean isPickup) {
        Geocoder geocoder = new Geocoder(this, Locale.getDefault());
        try {
            List<Address> addresses = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1);
            if (!addresses.isEmpty()) {
                Address address = addresses.get(0);
                String fullAddress = address.getAddressLine(0);
                if (isPickup) {
                    pickupInput.setText(fullAddress);
                    pickupLocation = latLng;
                    pickupLat = latLng.latitude;
                    pickupLng = latLng.longitude;
                    pickupAddress = fullAddress;
                } else {
                    dropoffInput.setText(fullAddress);
                    dropoffLocation = latLng;
                    dropoffLat = latLng.latitude;
                    dropoffLng = latLng.longitude;
                    dropoffAddress = fullAddress;
                }
                updateMapWithLocations();
            }
        } catch (IOException e) {
            Log.e(TAG, "Error getting address: " + e.getMessage());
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
            } else {
                // Permission denied, show explanation and request again
                Toast.makeText(this, 
                    "Location permission is required for better experience", 
                    Toast.LENGTH_LONG).show();
                checkLocationPermission();
            }
        }
    }

    private void showBookingStatus(String tripId) {
        try {
            View statusContainer = findViewById(R.id.bookingStatusContainer);
            View bookingForm = findViewById(R.id.bookingForm);
            
            if (statusContainer != null) {
                statusContainer.setVisibility(View.VISIBLE);
            }
            if (bookingForm != null) {
                bookingForm.setVisibility(View.GONE);
            }
            
            // Start monitoring booking status
            startBookingStatusUpdates(tripId);
        } catch (Exception e) {
            Log.e(TAG, "Error showing booking status: " + e.getMessage());
            Toast.makeText(this, "Error updating booking status", Toast.LENGTH_SHORT).show();
        }
    }

    private void startBookingStatusUpdates(String tripId) {
        // Use direct Firebase query instead of FirebaseHelper
        dbRef.child("bookings").orderByChild("userId").equalTo(currentUserId)
            .addValueEventListener(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    for (DataSnapshot bookingSnapshot : snapshot.getChildren()) {
                        Booking booking = bookingSnapshot.getValue(Booking.class);
                        if (booking != null && booking.getBookingId().equals(tripId)) {
                            updateBookingStatusUI(booking.getStatus(), booking.getDriverId());
                            break;
                        }
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Error loading trip status: " + error.getMessage());
                    Toast.makeText(BookRideActivity.this, 
                        "Error updating booking status", Toast.LENGTH_SHORT).show();
                }
            });
    }

    private void updateBookingStatusUI(String status, String driverId) {
        View statusContainer = findViewById(R.id.bookingStatusContainer);
        if (statusContainer == null) return;

        TextView statusText = statusContainer.findViewById(R.id.statusText);
        View driverInfoContainer = statusContainer.findViewById(R.id.driverInfoContainer);
        TextView driverName = statusContainer.findViewById(R.id.driverName);
        TextView plateNumber = statusContainer.findViewById(R.id.plateNumber);
        Button cancelButton = statusContainer.findViewById(R.id.cancelButton);

        switch (status) {
            case "PENDING":
                statusText.setText("Finding Driver...");
                driverInfoContainer.setVisibility(View.GONE);
                break;
                
            case "ACCEPTED":
                if (driverId != null) {
                    // Use direct Firebase query instead of FirebaseHelper
                    dbRef.child("users").child(driverId).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            if (snapshot.exists()) {
                                String name = snapshot.child("name").getValue(String.class);
                                String plate = snapshot.child("plateNumber").getValue(String.class);
                                
                                statusText.setText("Driver Found!");
                                driverInfoContainer.setVisibility(View.VISIBLE);
                                driverName.setText("Driver: " + name);
                                plateNumber.setText("Plate Number: " + plate);
                            }
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            Log.e(TAG, "Error getting driver details: " + error.getMessage());
                        }
                    });
                }
                break;
                
            case "COMPLETED":
            case "CANCELLED":
                statusContainer.setVisibility(View.GONE);
                View bookingForm = findViewById(R.id.bookingForm);
                if (bookingForm != null) {
                    bookingForm.setVisibility(View.VISIBLE);
                }
                break;
        }

        if (cancelButton != null) {
            cancelButton.setOnClickListener(v -> cancelBooking(status));
        }
    }

    private void cancelBooking(String currentStatus) {
        if (currentStatus.equals("ACCEPTED")) {
            Toast.makeText(this, "Cannot cancel an accepted booking", Toast.LENGTH_SHORT).show();
            return;
        }

        // Use direct Firebase query instead of FirebaseHelper
        dbRef.child("bookings").orderByChild("userId").equalTo(currentUserId)
            .addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    for (DataSnapshot bookingSnapshot : snapshot.getChildren()) {
                        Booking booking = bookingSnapshot.getValue(Booking.class);
                        if (booking != null && "PENDING".equals(booking.getStatus())) {
                            // Update booking status
                            Map<String, Object> updates = new HashMap<>();
                            updates.put("status", "CANCELLED");
                            
                            dbRef.child("bookings").child(booking.getBookingId())
                                .updateChildren(updates)
                                .addOnSuccessListener(aVoid -> {
                                    Log.d(TAG, "Booking cancelled successfully");
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error cancelling booking: " + e.getMessage());
                                });
                            break;
                        }
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Error loading trips: " + error.getMessage());
                }
            });
    }

    private void setupMap() {
        if (mMap == null) return;

        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                mMap.setMyLocationEnabled(true);
                
                // Get current location and move camera
                fusedLocationClient.getLastLocation()
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            LatLng currentLatLng = new LatLng(
                                location.getLatitude(),
                                location.getLongitude()
                            );
                            mMap.animateCamera(CameraUpdateFactory
                                .newLatLngZoom(currentLatLng, 15f));
                                
                            // Get address for current location
                            getAddressFromLatLng(currentLatLng, true);
                        } else {
                            // If location is null, center on default location
                            LatLng defaultLocation = new LatLng(14.5995, 120.9842); // Manila coordinates
                            mMap.moveCamera(CameraUpdateFactory
                                .newLatLngZoom(defaultLocation, 15f));
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "Error getting location: " + e.getMessage());
                        // Center on default location
                        LatLng defaultLocation = new LatLng(14.5995, 120.9842); // Manila coordinates
                        mMap.moveCamera(CameraUpdateFactory
                            .newLatLngZoom(defaultLocation, 15f));
                    });
            }
        } catch (SecurityException e) {
            Log.e(TAG, "Error setting up map: " + e.getMessage());
        }
    }

    private void updateMapWithLocations() {
        if (mMap == null) return;

        mMap.clear();

        if (pickupLocation != null) {
            mMap.addMarker(new MarkerOptions()
                .position(pickupLocation)
                .title("Pickup Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)));
        }

        if (dropoffLocation != null) {
            mMap.addMarker(new MarkerOptions()
                .position(dropoffLocation)
                .title("Drop-off Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)));
        }

        // Draw route if both locations are set
        if (pickupLocation != null && dropoffLocation != null) {
            drawRoute();
            
            // Zoom to show both markers
            LatLngBounds.Builder builder = new LatLngBounds.Builder();
            builder.include(pickupLocation);
            builder.include(dropoffLocation);
            
            try {
                LatLngBounds bounds = builder.build();
                int padding = 100; // offset from edges of the map in pixels
                CameraUpdate cu = CameraUpdateFactory.newLatLngBounds(bounds, padding);
                mMap.animateCamera(cu);
            } catch (Exception e) {
                Log.e(TAG, "Error animating camera: " + e.getMessage());
            }
        }
    }

    private void searchLocation(String query, boolean isPickup) {
        if (query.isEmpty()) return;

        // Show loading indicator
        mainHandler.post(() -> {
            if (loadingView != null) {
                loadingView.setVisibility(View.VISIBLE);
                if (loadingText != null) {
                    loadingText.setText("Searching location...");
                }
            }
        });

        executorService.execute(() -> {
            try {
                // Add network check
                if (!isNetworkAvailable()) {
                    mainHandler.post(() -> {
                        if (loadingView != null) loadingView.setVisibility(View.GONE);
                        Toast.makeText(this, "No internet connection available", Toast.LENGTH_SHORT).show();
                    });
                    return;
                }

                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocationName(query, 1);

                mainHandler.post(() -> {
                    if (loadingView != null) loadingView.setVisibility(View.GONE);

                    if (!addresses.isEmpty()) {
                        Address address = addresses.get(0);
                        LatLng location = new LatLng(address.getLatitude(), address.getLongitude());

                        if (isPickup) {
                            pickupLocation = location;
                            pickupLat = location.latitude;
                            pickupLng = location.longitude;
                            pickupAddress = address.getAddressLine(0);
                            pickupInput.setText(pickupAddress);
                        } else {
                            dropoffLocation = location;
                            dropoffLat = location.latitude;
                            dropoffLng = location.longitude;
                            dropoffAddress = address.getAddressLine(0);
                            dropoffInput.setText(dropoffAddress);
                        }

                        updateMapWithLocations();
                    } else {
                        Toast.makeText(this, "Location not found", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (IOException e) {
                mainHandler.post(() -> {
                    if (loadingView != null) loadingView.setVisibility(View.GONE);
                    Toast.makeText(this, "Error searching location: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    Log.e(TAG, "Error searching location: " + e.getMessage());
                });
            }
        });
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkCapabilities capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.getActiveNetwork());
            return capabilities != null && (
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
        }
        return false;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // Remove booking listener if active
        if (bookingListener != null && dbRef != null) {
            dbRef.removeEventListener(bookingListener);
        }

        // Shutdown GeoApiContext in background thread
        if (geoApiContext != null) {
            ExecutorService cleanupExecutor = Executors.newSingleThreadExecutor();
            cleanupExecutor.execute(() -> {
                try {
                    geoApiContext.shutdown();
                } catch (Exception e) {
                    Log.e(TAG, "Error shutting down GeoApiContext: " + e.getMessage());
                }
            });
            cleanupExecutor.shutdown();
        }

        // Clean up executor service
        if (executorService != null) {
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(800, TimeUnit.MILLISECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
            }
        }

        // Clean up handler
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
    }

    private void saveBooking(Booking booking) {
        if (booking == null) {
            Toast.makeText(this, "Invalid booking data", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            firebaseHelper.saveBooking(booking, new FirebaseHelper.OnBookingSavedListener() {
                @Override
                public void onBookingSaved() {
                    runOnUiThread(() -> {
                        Toast.makeText(BookRideActivity.this, 
                            "Booking created successfully", Toast.LENGTH_SHORT).show();
                        
                        // Start booking status activity
                        Intent intent = new Intent(BookRideActivity.this, BookingStatusActivity.class);
                        intent.putExtra("BOOKING_ID", booking.getBookingId());
                        startActivity(intent);
                        finish();
                    });
                }

                @Override
                public void onError(String error) {
                    runOnUiThread(() -> {
                        Log.e(TAG, "Error saving booking: " + error);
                        Toast.makeText(BookRideActivity.this, 
                            "Error creating booking: " + error, Toast.LENGTH_SHORT).show();
                    });
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error in saveBooking: " + e.getMessage());
            Toast.makeText(this, "Error creating booking. Please try again.", Toast.LENGTH_SHORT).show();
        }
    }

    private void startDriverLocationUpdates(String driverId) {
        DatabaseReference driverLocationRef = FirebaseDatabase.getInstance()
            .getReference("drivers").child(driverId).child("location");
        driverLocationRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Double lat = snapshot.child("latitude").getValue(Double.class);
                Double lng = snapshot.child("longitude").getValue(Double.class);
                if (lat != null && lng != null) {
                    LatLng driverLatLng = new LatLng(lat, lng);
                    updateDriverMarker(driverLatLng);
                }
            }
            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateDriverMarker(LatLng driverLatLng) {
        if (driverMarker == null) {
            driverMarker = mMap.addMarker(new MarkerOptions()
                .position(driverLatLng)
                .title("Driver Location")
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)));
        } else {
            driverMarker.setPosition(driverLatLng);
        }
    }
} 