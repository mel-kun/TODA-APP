package com.example.tvrbooking;

import android.app.Application;
import android.content.Context;
import android.util.Log;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Logger;
import com.google.android.libraries.places.api.Places;
import com.android.volley.RequestQueue;
import com.android.volley.toolbox.Volley;

public class TvrBookingApplication extends Application {
    private static final String TAG = "TvrBookingApplication";
    private static TvrBookingApplication instance;
    private RequestQueue requestQueue;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        
        try {
            // Initialize Firebase with explicit configuration
            FirebaseConfig.initializeFirebase(this);
            
            // Enable Firebase persistence before any other database operations
            FirebaseDatabase.getInstance().setPersistenceEnabled(true);
            
            // Set database logging level for debugging
            FirebaseDatabase.getInstance().setLogLevel(Logger.Level.DEBUG);
            
            // Configure database settings for better reliability
            FirebaseDatabase.getInstance().getReference().keepSynced(true);
            
            // Log Firebase configuration
            FirebaseOptions options = FirebaseApp.getInstance().getOptions();
            Log.d(TAG, "Firebase project ID: " + options.getProjectId());
            Log.d(TAG, "Firebase database URL: " + options.getDatabaseUrl());
            Log.d(TAG, "Firebase storage bucket: " + options.getStorageBucket());
            
            Log.d(TAG, "Firebase initialized successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase: " + e.getMessage(), e);
        }
        
        // Initialize Places SDK
        if (!Places.isInitialized()) {
            Places.initialize(getApplicationContext(), getString(R.string.google_maps_key));
        }
        
        // Initialize Volley RequestQueue
        requestQueue = Volley.newRequestQueue(this);
    }

    public static TvrBookingApplication getInstance() {
        return instance;
    }

    public RequestQueue getRequestQueue() {
        if (requestQueue == null) {
            requestQueue = Volley.newRequestQueue(getApplicationContext());
        }
        return requestQueue;
    }

    public static Context getContext() {
        return instance.getApplicationContext();
    }
} 