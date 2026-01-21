package com.example.tvrbooking;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.maps.CameraUpdate;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapsInitializer;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PolylineOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.maps.android.PolyUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ConfirmBookingActivity extends AppCompatActivity implements OnMapReadyCallback {
    private static final String TAG = "ConfirmBookingActivity";
    
    private GoogleMap mMap;
    private TextView pickupText;
    private TextView dropoffText;
    private TextView distanceText;
    private TextView durationText;
    private TextView fareText;
    private Button editButton;
    private Button confirmButton;
    
    private LatLng pickupLocation;
    private LatLng dropoffLocation;
    private String pickupAddress;
    private String dropoffAddress;
    private FirebaseHelper firebaseHelper;
    private FirebaseAuth mAuth;
    private String currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_confirm_booking);
        
        // Initialize Firebase
        firebaseHelper = new FirebaseHelper(this);
        mAuth = FirebaseAuth.getInstance();
        if (mAuth.getCurrentUser() != null) {
            currentUserId = mAuth.getCurrentUser().getUid();
        }
        
        // Get intent data
        pickupLocation = new LatLng(
            getIntent().getDoubleExtra("pickup_lat", 0),
            getIntent().getDoubleExtra("pickup_lng", 0)
        );
        dropoffLocation = new LatLng(
            getIntent().getDoubleExtra("dropoff_lat", 0),
            getIntent().getDoubleExtra("dropoff_lng", 0)
        );
        pickupAddress = getIntent().getStringExtra("pickup_address");
        dropoffAddress = getIntent().getStringExtra("dropoff_address");
        
        // Initialize map configuration
        MapsInitializer.initialize(this, MapsInitializer.Renderer.LATEST, renderer -> {
            Log.d(TAG, "Maps Renderer: " + renderer.name());
        });
        
        setupViews();
        setupMap();
    }

    private void setupViews() {
        // Setup toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        
        // Initialize views
        pickupText = findViewById(R.id.pickupText);
        dropoffText = findViewById(R.id.dropoffText);
        distanceText = findViewById(R.id.distanceText);
        durationText = findViewById(R.id.durationText);
        fareText = findViewById(R.id.fareText);
        editButton = findViewById(R.id.editButton);
        confirmButton = findViewById(R.id.confirmButton);
        
        // Set addresses
        pickupText.setText(pickupAddress);
        dropoffText.setText(dropoffAddress);
        
        // Setup button listeners
        editButton.setOnClickListener(v -> finish());
        confirmButton.setOnClickListener(v -> proceedWithBooking());
    }

    private void setupMap() {
        try {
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

            // Initialize map fragment
            SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                    .findFragmentById(R.id.confirmMap);
            
            if (mapFragment == null) {
                Log.e(TAG, "Error: Map Fragment is null");
                Toast.makeText(this, "Error loading map", Toast.LENGTH_SHORT).show();
                return;
            }

            mapFragment.getMapAsync(new OnMapReadyCallback() {
                @Override
                public void onMapReady(GoogleMap googleMap) {
                    Log.d(TAG, "Map is ready");
                    mMap = googleMap;
                    try {
                        configureMap();
                    } catch (Exception e) {
                        Log.e(TAG, "Error configuring map: " + e.getMessage());
                        Toast.makeText(ConfirmBookingActivity.this, 
                            "Error setting up map", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error setting up map: " + e.getMessage());
            Toast.makeText(this, "Error initializing map", Toast.LENGTH_SHORT).show();
        }
    }

    private void configureMap() {
        if (mMap == null) return;

        try {
            // Configure map settings
            mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
            mMap.getUiSettings().setZoomControlsEnabled(true);
            mMap.getUiSettings().setZoomGesturesEnabled(true);
            mMap.getUiSettings().setCompassEnabled(true);
            mMap.getUiSettings().setMapToolbarEnabled(true);
            
            // Clear existing markers
            mMap.clear();
            
            // Add markers
            if (pickupLocation != null) {
                mMap.addMarker(new MarkerOptions()
                    .position(pickupLocation)
                    .title("Pickup Location"));
            }
            
            if (dropoffLocation != null) {
                mMap.addMarker(new MarkerOptions()
                    .position(dropoffLocation)
                    .title("Dropoff Location"));
            }
            
            // Calculate and display route if both locations are set
            if (pickupLocation != null && dropoffLocation != null) {
                calculateRoute();
                
                // Zoom to show both markers with padding
                LatLngBounds.Builder builder = new LatLngBounds.Builder();
                builder.include(pickupLocation);
                builder.include(dropoffLocation);
                LatLngBounds bounds = builder.build();
                
                int padding = 150;
                CameraUpdate cu = CameraUpdateFactory.newLatLngBounds(bounds, padding);
                
                mMap.setOnMapLoadedCallback(() -> {
                    try {
                        mMap.animateCamera(cu);
                    } catch (Exception e) {
                        Log.e(TAG, "Error animating camera: " + e.getMessage());
                    }
                });
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in configureMap: " + e.getMessage());
            Toast.makeText(this, "Error configuring map", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;
        configureMap();
    }

    private void calculateRoute() {
        if (!isNetworkAvailable()) {
            Toast.makeText(this, "No internet connection available", Toast.LENGTH_SHORT).show();
            fallbackToSimpleRoute();
            return;
        }

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler handler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            try {
                String url = getDirectionsUrl(pickupLocation, dropoffLocation);
                String jsonResponse = makeHttpRequest(url);
                
                if (jsonResponse != null) {
                    JSONObject jsonObject = new JSONObject(jsonResponse);
                    
                    // Check if the API returned successfully
                    if (!jsonObject.getString("status").equals("OK")) {
                        throw new Exception("Directions API failed: " + jsonObject.getString("status"));
                    }
                    
                    // Get the first route
                    JSONArray routes = jsonObject.getJSONArray("routes");
                    if (routes.length() == 0) {
                        throw new Exception("No routes found");
                    }
                    
                    JSONObject route = routes.getJSONObject(0);
                    
                    // Get the overview polyline
                    String encodedPolyline = route.getJSONObject("overview_polyline").getString("points");
                    List<LatLng> decodedPath = PolyUtil.decode(encodedPolyline);
                    
                    // Get the legs for distance and duration
                    JSONObject legs = route.getJSONArray("legs").getJSONObject(0);
                    String distance = legs.getJSONObject("distance").getString("text");
                    String duration = legs.getJSONObject("duration").getString("text");
                    double distanceValue = legs.getJSONObject("distance").getDouble("value");
                    
                    // Update UI on main thread
                    handler.post(() -> {
                        try {
                            // Draw the route
                            PolylineOptions polylineOptions = new PolylineOptions()
                                .addAll(decodedPath)
                                .width(12)
                                .color(Color.BLUE)
                                .geodesic(true);
                            mMap.addPolyline(polylineOptions);
                            
                            // Update distance and duration text
                            distanceText.setText(distance);
                            durationText.setText(duration);
                            
                            // Calculate and update fare
                            double fareAmount = calculateFare(distanceValue);
                            fareText.setText(String.format("₱%.2f", fareAmount));
                        } catch (Exception e) {
                            Log.e(TAG, "Error updating UI: " + e.getMessage());
                            fallbackToSimpleRoute();
                        }
                    });
                } else {
                    throw new Exception("Failed to get directions response");
                }
            } catch (Exception e) {
                Log.e(TAG, "Error calculating route: " + e.getMessage());
                handler.post(() -> {
                    Toast.makeText(ConfirmBookingActivity.this, 
                        "Error calculating route", Toast.LENGTH_SHORT).show();
                    fallbackToSimpleRoute();
                });
            }
        });
    }

    private String getDirectionsUrl(LatLng origin, LatLng dest) {
        String str_origin = "origin=" + origin.latitude + "," + origin.longitude;
        String str_dest = "destination=" + dest.latitude + "," + dest.longitude;
        String mode = "mode=driving";
        String key = "key=" + getString(R.string.google_maps_key);
        String parameters = str_origin + "&" + str_dest + "&" + mode + "&" + key;
        return "https://maps.googleapis.com/maps/api/directions/json?" + parameters;
    }

    private String makeHttpRequest(String urlStr) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("GET");
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream()))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            return response.toString();
        }
    }

    private void fallbackToSimpleRoute() {
        // Calculate straight-line distance as fallback
        float[] results = new float[1];
        android.location.Location.distanceBetween(
            pickupLocation.latitude, pickupLocation.longitude,
            dropoffLocation.latitude, dropoffLocation.longitude,
            results
        );

        // Convert meters to kilometers and add 30% for road distance
        float distanceInKm = (results[0] * 1.3f) / 1000f;
        float durationInHours = distanceInKm / 30f;
        int durationInMinutes = Math.round(durationInHours * 60);

        // Draw simple route
        mMap.addPolyline(new PolylineOptions()
            .add(pickupLocation, dropoffLocation)
            .color(Color.RED)
            .width(8));

        // Update UI with fallback calculations
        Handler mainHandler = new Handler(Looper.getMainLooper());
        mainHandler.post(() -> {
            distanceText.setText(String.format("~%.1f km", distanceInKm));
            durationText.setText(String.format("~%d mins", durationInMinutes));
            fareText.setText(String.format("₱%.2f", calculateFare(results[0] * 1.3)));

            // Adjust map to show both markers
            LatLngBounds.Builder builder = new LatLngBounds.Builder();
            builder.include(pickupLocation);
            builder.include(dropoffLocation);
            LatLngBounds bounds = builder.build();
            mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100));

            Toast.makeText(this, 
                "Using approximate route calculation", 
                Toast.LENGTH_SHORT).show();
        });
    }

    private double calculateFare(double distanceInMeters) {
        // Base fare
        double baseFare = 50.0;
        
        // Per kilometer rate (after first 2 km)
        double ratePerKm = 13.50;
        double distanceInKm = distanceInMeters / 1000.0;
        
        // Calculate total fare
        double fare = baseFare;
        if (distanceInKm > 2.0) {
            fare += (distanceInKm - 2.0) * ratePerKm;
        }
        
        // Round to 2 decimal places
        return Math.round(fare * 100.0) / 100.0;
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

    private void proceedWithBooking() {
        if (currentUserId == null) {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show();
            return;
        }

        // Create trip data
        firebaseHelper.createTrip(
            currentUserId,
            pickupAddress,
            dropoffAddress,
            pickupLocation.latitude,
            pickupLocation.longitude,
            dropoffLocation.latitude,
            dropoffLocation.longitude,
            new FirebaseHelper.OnTripCreatedListener() {
                @Override
                public void onTripCreated(String tripId) {
                    // Return to previous activity with success
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra("confirmed", true);
                    resultIntent.putExtra("trip_id", tripId);
                    setResult(RESULT_OK, resultIntent);
                    finish();
                }

                @Override
                public void onTripCreationFailed(String error) {
                    Toast.makeText(ConfirmBookingActivity.this, 
                        "Failed to create booking: " + error, Toast.LENGTH_SHORT).show();
                }
            }
        );
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
} 