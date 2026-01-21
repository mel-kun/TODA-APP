package com.example.tvrbooking.services;

import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.os.IBinder;
import android.os.Looper;
import androidx.annotation.Nullable;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.example.tvrbooking.helpers.FirebaseHelper;

public class LocationService extends Service {
    private static final long UPDATE_INTERVAL = 5000;  // 5 seconds
    private static final long FASTEST_INTERVAL = 3000; // 3 seconds
    
    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private FirebaseHelper firebaseHelper;
    private String currentUserId;
    private String currentBookingId;
    private boolean isDriver;

    @Override
    public void onCreate() {
        super.onCreate();
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        firebaseHelper = FirebaseHelper.getInstance();
        
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult locationResult) {
                if (locationResult == null) return;
                
                Location location = locationResult.getLastLocation();
                updateLocation(location);
            }
        };
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            currentUserId = intent.getStringExtra("userId");
            currentBookingId = intent.getStringExtra("bookingId");
            isDriver = intent.getBooleanExtra("isDriver", false);
            startLocationUpdates();
        }
        return START_STICKY;
    }

    private void startLocationUpdates() {
        LocationRequest locationRequest = LocationRequest.create()
                .setPriority(LocationRequest.PRIORITY_HIGH_ACCURACY)
                .setInterval(UPDATE_INTERVAL)
                .setFastestInterval(FASTEST_INTERVAL);

        try {
            fusedLocationClient.requestLocationUpdates(locationRequest,
                    locationCallback, Looper.getMainLooper());
        } catch (SecurityException e) {
            e.printStackTrace();
        }
    }

    private void updateLocation(Location location) {
        if (currentBookingId != null) {
            // Update location in database
            firebaseHelper.updateUserLocation(currentBookingId, currentUserId, 
                    location.getLatitude(), location.getLongitude(), isDriver);
            
            // Broadcast location update
            Intent intent = new Intent("location_update");
            intent.putExtra("latitude", location.getLatitude());
            intent.putExtra("longitude", location.getLongitude());
            intent.putExtra("bookingId", currentBookingId);
            intent.putExtra("userId", currentUserId);
            sendBroadcast(intent);
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
} 