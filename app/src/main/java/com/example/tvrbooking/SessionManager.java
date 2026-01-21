package com.example.tvrbooking;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.util.Log;

public class SessionManager {
    private SharedPreferences prefs;
    private SharedPreferences.Editor editor;
    private Context context;

    // Shared Preferences file name
    private static final String PREF_NAME = "TvrBookingPref";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_USER_TYPE = "userType";
    private static final String KEY_USER_NAME = "userName";
    private static final String KEY_USER_EMAIL = "userEmail";
    private static final String KEY_USER_ADDRESS = "userAddress";
    private static final String KEY_LAST_ACTIVITY = "lastActivity";
    private static final String TAG = "SessionManager";

    public SessionManager(Context context) {
        this.context = context;
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();
    }

    public void createLoginSession(String userId, String userType, String userName, String userEmail) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_USER_TYPE, userType);
        editor.putString(KEY_USER_NAME, userName);
        editor.putString(KEY_USER_EMAIL, userEmail);
        editor.commit();
    }

    public void createAdminSession() {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_USER_TYPE, "admin");
        editor.commit();
    }

    public void createUserSession(String userId, String name, String email, String userType, String address) {
        try {
            // Validate input data
            if (userId == null || userId.isEmpty() ||
                name == null || name.isEmpty() ||
                email == null || email.isEmpty() ||
                userType == null || userType.isEmpty() ||
                address == null || address.isEmpty()) {
                Log.e(TAG, "Invalid user data provided for session creation");
                return;
            }

            // Store user data in SharedPreferences
            editor.putString(KEY_USER_ID, userId);
            editor.putString(KEY_USER_NAME, name);
            editor.putString(KEY_USER_EMAIL, email);
            editor.putString(KEY_USER_TYPE, userType);
            editor.putString(KEY_USER_ADDRESS, address);
            editor.putBoolean(KEY_IS_LOGGED_IN, true);
            editor.putLong(KEY_LAST_ACTIVITY, System.currentTimeMillis());
            
            // Commit changes
            if (!editor.commit()) {
                Log.e(TAG, "Failed to save user session data");
                return;
            }

            // Log successful session creation
            Log.d(TAG, "User session created successfully for: " + email);
        } catch (Exception e) {
            Log.e(TAG, "Error creating user session: " + e.getMessage());
        }
    }

    public boolean isLoggedIn() {
        try {
            boolean isLoggedIn = prefs.getBoolean(KEY_IS_LOGGED_IN, false);
            long lastActivity = prefs.getLong(KEY_LAST_ACTIVITY, 0);
            
            // Check if session is still valid (24 hours)
            if (isLoggedIn && (System.currentTimeMillis() - lastActivity) > 24 * 60 * 60 * 1000) {
                // Session expired
                logoutUser();
                return false;
            }
            
            return isLoggedIn;
        } catch (Exception e) {
            Log.e(TAG, "Error checking login status: " + e.getMessage());
            return false;
        }
    }

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getUserType() {
        return prefs.getString(KEY_USER_TYPE, null);
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, null);
    }

    public String getUserEmail() {
        return prefs.getString(KEY_USER_EMAIL, null);
    }

    public String getUserAddress() {
        return prefs.getString(KEY_USER_ADDRESS, null);
    }

    public void logoutUser() {
        try {
            // Clear all session data
            editor.clear();
            
            if (!editor.commit()) {
                Log.e(TAG, "Failed to clear user session data");
                return;
            }

            // Log successful logout
            Log.d(TAG, "User logged out successfully");
        } catch (Exception e) {
            Log.e(TAG, "Error during logout: " + e.getMessage());
        }
    }

    public void updateLastActivity() {
        try {
            editor.putLong(KEY_LAST_ACTIVITY, System.currentTimeMillis());
            
            if (!editor.commit()) {
                Log.e(TAG, "Failed to update last activity timestamp");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating last activity: " + e.getMessage());
        }
    }
} 