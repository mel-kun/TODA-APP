package com.example.tvrbooking.utils;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.example.tvrbooking.LoginActivity;
import com.google.firebase.auth.FirebaseAuth;

public class SessionManager {
    private static final String PREF_NAME = "TVRBookingSession";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_USER_ID = "userId";
    private static final String KEY_USER_TYPE = "userType";
    private static final String KEY_USER_EMAIL = "userEmail";
    
    private SharedPreferences pref;
    private SharedPreferences.Editor editor;
    private Context context;
    
    public SessionManager(Context context) {
        this.context = context;
        pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = pref.edit();
    }
    
    public void saveUserType(String userType) {
        editor.putString(KEY_USER_TYPE, userType);
        editor.apply();
    }
    
    public String getUserType() {
        return pref.getString(KEY_USER_TYPE, null);
    }
    
    public void setLogin(boolean isLoggedIn) {
        editor.putBoolean(KEY_IS_LOGGED_IN, isLoggedIn);
        editor.apply();
    }
    
    public boolean isLoggedIn() {
        return pref.getBoolean(KEY_IS_LOGGED_IN, false);
    }
    
    public void saveUserDetails(String userId, String email) {
        editor.putString(KEY_USER_ID, userId);
        editor.putString(KEY_USER_EMAIL, email);
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.apply();
    }
    
    public void clearSession() {
        editor.clear();
        editor.apply();
    }
    
    public String getUserId() {
        return pref.getString(KEY_USER_ID, null);
    }
    
    public String getUserEmail() {
        return pref.getString(KEY_USER_EMAIL, null);
    }
    
    public void logoutUser() {
        // Clear all data from SharedPreferences
        editor.clear();
        editor.commit();

        // Sign out from Firebase if not admin
        if (!"admin".equals(getUserType())) {
            FirebaseAuth.getInstance().signOut();
        }

        // Start login activity
        Intent intent = new Intent(context, LoginActivity.class);
        // Clear all activities in stack
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        context.startActivity(intent);
    }
} 