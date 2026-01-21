package com.example.tvrbooking;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.database.FirebaseDatabase;

/**
 * Helper class to configure Firebase with explicit settings
 */
public class FirebaseConfig {
    private static final String TAG = "FirebaseConfig";
    
    // Firebase configuration values from google-services.json
    private static final String DATABASE_URL = "https://thesisbooking-6af1f-default-rtdb.asia-southeast1.firebasedatabase.app";
    private static final String PROJECT_ID = "thesisbooking-6af1f";
    private static final String STORAGE_BUCKET = "thesisbooking-6af1f.firebasestorage.app";
    private static final String API_KEY = "AIzaSyBSOLPtjGyWWPBLlqGrHLsUEvxubuBX_KE";
    private static final String APP_ID = "1:1042615282039:android:dec7cd36d60bc0c5b7d972";
    
    /**
     * Initialize Firebase with explicit configuration
     */
    public static void initializeFirebase(Context context) {
        try {
            // Check if Firebase is already initialized
            if (FirebaseApp.getApps(context).isEmpty()) {
                Log.d(TAG, "Initializing Firebase with explicit configuration");
                
                // Create Firebase options with database URL
                FirebaseOptions options = new FirebaseOptions.Builder()
                        .setApplicationId(APP_ID)
                        .setApiKey(API_KEY)
                        .setDatabaseUrl(DATABASE_URL)
                        .setProjectId(PROJECT_ID)
                        .setStorageBucket(STORAGE_BUCKET)
                        .build();
                
                // Initialize Firebase with options
                FirebaseApp.initializeApp(context, options);
                
                // Configure database settings
                FirebaseDatabase.getInstance().setPersistenceEnabled(true);
                
                Log.d(TAG, "Firebase initialized with explicit configuration");
            } else {
                Log.d(TAG, "Firebase already initialized");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase: " + e.getMessage(), e);
            Toast.makeText(context, "Error initializing Firebase: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
} 