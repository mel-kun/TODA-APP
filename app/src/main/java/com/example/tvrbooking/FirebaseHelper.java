package com.example.tvrbooking;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.tvrbooking.models.Booking;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.ExecutionException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirebaseHelper {
    private static final String TAG = "FirebaseHelper";
    private DatabaseReference dbRef;
    private FirebaseAuth mAuth;
    private final Context context;

    public FirebaseHelper(Context context) {
        this.dbRef = dbRef;
        this.mAuth = mAuth;
        this.context = context;
        
        // Initialize Firebase components
        initializeFirebase();
    }
    
    private void initializeFirebase() {
        try {
            // Initialize Firebase Auth
            FirebaseAuth auth = FirebaseAuth.getInstance();
            
            // Initialize Firebase Database with explicit URL
            FirebaseDatabase database = FirebaseDatabase.getInstance();
            DatabaseReference ref = database.getReference();
            
            // Log Firebase connection details
            Log.d(TAG, "Firebase Auth initialized: " + (auth != null));
            Log.d(TAG, "Firebase Database initialized: " + (ref != null));
            Log.d(TAG, "Firebase Database URL: " + ref.toString());
            
            // Configure Firebase settings for better reliability
            database.getReference().keepSynced(true);
            
            // Store references
            this.mAuth = auth;
            this.dbRef = ref;
        } catch (Exception e) {
            Log.e(TAG, "Error initializing Firebase: " + e.getMessage(), e);
            // Initialize with null to prevent NPE
            this.mAuth = null;
            this.dbRef = null;
        }
    }


    // User Management Methods

    public void registerUser(String fullName, String email, String password, String address,
                           String userType, String plateNumber, OnRegistrationListener listener) {
        // Check network connectivity first
        if (!isNetworkAvailable()) {
            Log.e(TAG, "No network connection available");
            listener.onRegistrationFailed("No internet connection. Please check your network and try again.");
            return;
        }

        // Add retry logic for network errors
        registerWithRetry(fullName, email, password, address, userType, plateNumber, listener, 3);
    }

    private void registerWithRetry(String fullName, String email, String password, String address,
                                 String userType, String plateNumber, OnRegistrationListener listener, 
                                 int retryCount) {
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        String uid = task.getResult().getUser().getUid();
                        saveUserData(uid, fullName, email, address, plateNumber, userType.equals("driver"), listener);
                    } else {
                        Exception exception = task.getException();
                        Log.e(TAG, "Registration failed", exception);
                        
                        // Check if it's a network error and we have retries left
                        if (isNetworkError(exception) && retryCount > 0) {
                            Log.d(TAG, "Retrying registration, attempts left: " + (retryCount - 1));
                            // Wait a bit before retrying (exponential backoff)
                            new Handler().postDelayed(() -> {
                                registerWithRetry(fullName, email, password, address, userType, 
                                                 plateNumber, listener, retryCount - 1);
                            }, 2000); // 2 second delay
                        } else {
                            // Provide a user-friendly error message
                            String errorMessage = getFriendlyErrorMessage(exception);
                            listener.onRegistrationFailed(errorMessage);
                        }
                    }
                });
    }

    private boolean isNetworkError(Exception exception) {
        if (exception == null) return false;
        
        String errorMessage = exception.getMessage().toLowerCase();
        return errorMessage.contains("network") || 
               errorMessage.contains("timeout") || 
               errorMessage.contains("unreachable") || 
               errorMessage.contains("connection") ||
               errorMessage.contains("recaptcha") ||
               errorMessage.contains("failed to connect") ||
               errorMessage.contains("no route to host") ||
               errorMessage.contains("socket") ||
               errorMessage.contains("dns") ||
               errorMessage.contains("ssl") ||
               errorMessage.contains("firebase") ||
               errorMessage.contains("auth");
    }

    private String getFriendlyErrorMessage(Exception exception) {
        if (isNetworkError(exception)) {
            return "Network error. Please check your internet connection and try again.";
        } else if (exception instanceof FirebaseAuthWeakPasswordException) {
            return "Password is too weak. Please use a stronger password.";
        } else if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            return "Invalid email address. Please check and try again.";
        } else if (exception instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists. Please use a different email or login.";
        } else {
            return "Registration failed: " + (exception != null ? exception.getMessage() : "Unknown error");
        }
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager connectivityManager = (ConnectivityManager) 
            context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkInfo activeNetworkInfo = connectivityManager.getActiveNetworkInfo();
            return activeNetworkInfo != null && activeNetworkInfo.isConnected();
        }
        return false;
    }

    private boolean isFirebaseConnected() {
        try {
            // Check if Firebase is properly initialized
            if (FirebaseApp.getInstance() == null) {
                Log.e(TAG, "Firebase not initialized");
                return false;
            }
            
            // Check if we can access the database
            if (FirebaseDatabase.getInstance() == null) {
                Log.e(TAG, "Firebase Database not initialized");
                return false;
            }
            
            // Check if we can access the auth
            if (FirebaseAuth.getInstance() == null) {
                Log.e(TAG, "Firebase Auth not initialized");
                return false;
            }
            
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error checking Firebase connection: " + e.getMessage(), e);
            return false;
        }
    }

    private void saveUserData(String uid, String name, String email, String address,
                            String plateNumber, boolean isDriver, OnRegistrationListener listener) {
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("email", email);
        userMap.put("name", name);
        userMap.put("address", address);
        userMap.put("role", isDriver ? "driver" : "passenger");
        userMap.put("createdAt", System.currentTimeMillis());

        if (isDriver) {
            userMap.put("plateNumber", plateNumber);
            userMap.put("isAvailable", false);
            
            Map<String, Double> locationMap = new HashMap<>();
            locationMap.put("latitude", 0.0);
            locationMap.put("longitude", 0.0);
            userMap.put("location", locationMap);
        }

        dbRef.child("users").child(uid).setValue(userMap)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "User data saved successfully");
                    listener.onRegistrationSuccess(uid);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to save user data", e);
                    mAuth.getCurrentUser().delete();
                    listener.onRegistrationFailed(e.getMessage());
                });
    }

    public void checkLogin(String email, String password, OnLoginListener listener) {
        if (!isNetworkAvailable()) {
            listener.onLoginFailed("No internet connection. Please check your network and try again.");
            return;
        }
        
        if (!isFirebaseConnected()) {
            listener.onLoginFailed("Unable to connect to Firebase. Please restart the app and try again.");
            return;
        }

        // First try to sign in without reCAPTCHA
        loginWithoutRecaptcha(email, password, listener);
    }

    private void loginWithoutRecaptcha(String email, String password, OnLoginListener listener) {
        Log.d(TAG, "Attempting login without reCAPTCHA");
        
        try {
            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            // Sign in success, get user info
                            FirebaseUser user = mAuth.getCurrentUser();
                            if (user != null) {
                                // Get user type from database
                                getUserProfile(user.getUid(), new OnUserProfileLoadedListener() {
                                    @Override
                                    public void onUserProfileLoaded(UserProfile profile) {
                                        listener.onLoginSuccess(user.getUid(), profile.role);
                                    }

                                    @Override
                                    public void onUserProfileLoadFailed(String error) {
                                        listener.onLoginFailed("Error loading user profile: " + error);
                                    }
                                });
                            } else {
                                listener.onLoginFailed("User is null after successful login");
                            }
                        } else {
                            // Check if it's a reCAPTCHA error
                            Exception exception = task.getException();
                            if (isRecaptchaError(exception)) {
                                Log.d(TAG, "reCAPTCHA verification required, retrying with delay");
                                // Wait a bit longer before retrying to allow reCAPTCHA to initialize
                                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                                    loginWithRetry(email, password, listener, 0);
                                }, 5000); // 5 second delay
                            } else if (isNetworkError(exception)) {
                                // For other network errors, use the retry mechanism
                                loginWithRetry(email, password, listener, 0);
                            } else {
                                String errorMessage = getFriendlyErrorMessage(exception);
                                Log.e(TAG, "Login failed: " + errorMessage);
                                listener.onLoginFailed(errorMessage);
                            }
                        }
                    });
        } catch (Exception e) {
            Log.e(TAG, "Exception during login: " + e.getMessage(), e);
            listener.onLoginFailed("Login error: " + e.getMessage());
        }
    }

    private void loginWithRetry(String email, String password, OnLoginListener listener, int attempt) {
        final int MAX_RETRIES = 5; // Increased from 3 to 5
        // Longer initial delay and more aggressive exponential backoff
        final long RETRY_DELAY_MS = 2000 * (attempt + 1); // Start with 2 seconds, then 4, 6, 8, 10

        Log.d(TAG, "Login retry attempt " + (attempt + 1) + " of " + MAX_RETRIES);
        
        // For reCAPTCHA errors, we need to wait longer
        if (attempt >= MAX_RETRIES) {
            Log.e(TAG, "Maximum retry attempts reached");
            listener.onLoginFailed("Unable to connect to authentication service. Please check your internet connection and try again later.");
            return;
        }
        
        // Use a longer delay for reCAPTCHA issues
        final long delay = Math.max(RETRY_DELAY_MS, attempt > 0 ? 5000 + (attempt * 2000) : 0); // 5s, 7s, 9s, 11s, 13s
        
        Log.d(TAG, "Waiting " + delay + "ms before retry");
        
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            // Sign in success, get user info
                            FirebaseUser user = mAuth.getCurrentUser();
                            if (user != null) {
                                // Get user type from database
                                getUserProfile(user.getUid(), new OnUserProfileLoadedListener() {
                                    @Override
                                    public void onUserProfileLoaded(UserProfile profile) {
                                        listener.onLoginSuccess(user.getUid(), profile.role);
                                    }

                                    @Override
                                    public void onUserProfileLoadFailed(String error) {
                                        listener.onLoginFailed("Error loading user profile: " + error);
                                    }
                                });
                            } else {
                                listener.onLoginFailed("User is null after successful login");
                            }
                        } else {
                            // Check if it's a network error and retry if possible
                            Exception exception = task.getException();
                            if (isNetworkError(exception) && attempt < MAX_RETRIES) {
                                Log.d(TAG, "Login attempt " + (attempt + 1) + " failed due to network error. Retrying in " + delay + "ms");
                                loginWithRetry(email, password, listener, attempt + 1);
                            } else {
                                String errorMessage = getFriendlyErrorMessage(exception);
                                Log.e(TAG, "Login failed: " + errorMessage);
                                listener.onLoginFailed(errorMessage);
                            }
                        }
                    });
        }, delay);
    }

    private boolean isRecaptchaError(Exception exception) {
        if (exception == null) return false;
        
        String errorMessage = exception.getMessage().toLowerCase();
        return errorMessage.contains("recaptcha") || 
               errorMessage.contains("verification") ||
               errorMessage.contains("security check") ||
               errorMessage.contains("empty recaptcha token") ||
               errorMessage.contains("network error") ||
               errorMessage.contains("timeout") ||
               errorMessage.contains("firebase") ||
               errorMessage.contains("auth");
    }

    // Trip Management Methods

    public void createTrip(String passengerId, String pickupAddress, String dropoffAddress,
                          double pickupLat, double pickupLng, double dropoffLat, double dropoffLng,
                          OnTripCreatedListener listener) {
        String tripId = dbRef.child("trips").push().getKey();
        if (tripId == null) {
            listener.onTripCreationFailed("Failed to generate trip ID");
            return;
        }

        Map<String, Object> tripMap = new HashMap<>();
        tripMap.put("passengerId", passengerId);
        tripMap.put("driverId", "");
        tripMap.put("pickup", createLocationMap(pickupAddress, pickupLat, pickupLng));
        tripMap.put("dropoff", createLocationMap(dropoffAddress, dropoffLat, dropoffLng));
        tripMap.put("fare", "");
        tripMap.put("status", "PENDING");
        tripMap.put("timestamp", System.currentTimeMillis());

        dbRef.child("trips").child(tripId).setValue(tripMap)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Trip created successfully");
                    listener.onTripCreated(tripId);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to create trip", e);
                    listener.onTripCreationFailed(e.getMessage());
                });
    }

    private Map<String, Object> createLocationMap(String address, double latitude, double longitude) {
        Map<String, Object> locationMap = new HashMap<>();
        locationMap.put("address", address);
        locationMap.put("latitude", latitude);
        locationMap.put("longitude", longitude);
        return locationMap;
    }

    public void getPendingTrips(OnTripsLoadedListener listener) {
        Query query = dbRef.child("trips").orderByChild("status").equalTo("PENDING");
        query.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Booking> trips = new ArrayList<>();
                for (DataSnapshot tripSnapshot : snapshot.getChildren()) {
                    Booking trip = tripSnapshot.getValue(Booking.class);
                    if (trip != null) {
                        trip.setBookingId(tripSnapshot.getKey());
                        trips.add(trip);
                    }
                }
                listener.onTripsLoaded(trips);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to load pending trips", error.toException());
                listener.onTripsLoadFailed(error.getMessage());
            }
        });
    }

    public void acceptTrip(String tripId, String driverId, OnTripUpdatedListener listener) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("driverId", driverId);
        updates.put("status", "ACCEPTED");

        dbRef.child("trips").child(tripId).updateChildren(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Trip accepted successfully");
                    listener.onTripUpdated();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to accept trip", e);
                    listener.onTripUpdateFailed(e.getMessage());
                });
    }

    public void updateTripStatus(String tripId, String status, OnTripUpdatedListener listener) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);

        dbRef.child("trips").child(tripId).updateChildren(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Trip status updated successfully");
                    listener.onTripUpdated();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update trip status", e);
                    listener.onTripUpdateFailed(e.getMessage());
                });
    }

    public void getUserTrips(String userId, boolean isDriver, OnTripsLoadedListener listener) {
        String queryField = isDriver ? "driverId" : "passengerId";
        Query query = dbRef.child("trips").orderByChild(queryField).equalTo(userId);
        
        query.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Booking> trips = new ArrayList<>();
                for (DataSnapshot tripSnapshot : snapshot.getChildren()) {
                    Booking trip = tripSnapshot.getValue(Booking.class);
                    if (trip != null) {
                        trip.setBookingId(tripSnapshot.getKey());
                        trips.add(trip);
                    }
                }
                listener.onTripsLoaded(trips);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to load user trips", error.toException());
                listener.onTripsLoadFailed(error.getMessage());
            }
        });
    }

    // User Profile Methods

    public void getUserProfile(String uid, OnUserProfileLoadedListener listener) {
        dbRef.child("users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    String name = snapshot.child("name").getValue(String.class);
                    String email = snapshot.child("email").getValue(String.class);
                    String address = snapshot.child("address").getValue(String.class);
                    String role = snapshot.child("role").getValue(String.class);
                    String plateNumber = snapshot.child("plateNumber").getValue(String.class);
                    
                    UserProfile profile = new UserProfile(name, email, address, role, plateNumber);
                    listener.onUserProfileLoaded(profile);
                } else {
                    listener.onUserProfileLoadFailed("User profile not found");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to load user profile", error.toException());
                listener.onUserProfileLoadFailed(error.getMessage());
            }
        });
    }

    public void updateUserProfile(String uid, Map<String, Object> updates, OnProfileUpdatedListener listener) {
        dbRef.child("users").child(uid).updateChildren(updates)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "User profile updated successfully");
                    listener.onProfileUpdated();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to update user profile", e);
                    listener.onProfileUpdateFailed(e.getMessage());
                });
    }

    // Driver Location Methods

    public void updateDriverLocation(String driverId, double latitude, double longitude) {
        Map<String, Double> locationMap = new HashMap<>();
        locationMap.put("latitude", latitude);
        locationMap.put("longitude", longitude);
        
        dbRef.child("users").child(driverId).child("location").setValue(locationMap)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Driver location updated successfully"))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to update driver location", e));
    }

    public void updateDriverAvailability(String driverId, boolean isAvailable) {
        dbRef.child("users").child(driverId).child("isAvailable").setValue(isAvailable)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Driver availability updated successfully"))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to update driver availability", e));
    }

    // Interfaces for callbacks

    public interface OnRegistrationListener {
        void onRegistrationSuccess(String uid);
        void onRegistrationFailed(String error);
    }

    public interface OnLoginListener {
        void onLoginSuccess(String uid, String role);
        void onLoginFailed(String error);
    }

    public interface OnTripCreatedListener {
        void onTripCreated(String tripId);
        void onTripCreationFailed(String error);
    }

    public interface OnTripsLoadedListener {
        void onTripsLoaded(List<Booking> trips);
        void onTripsLoadFailed(String error);
    }

    public interface OnTripUpdatedListener {
        void onTripUpdated();
        void onTripUpdateFailed(String error);
    }

    public interface OnUserProfileLoadedListener {
        void onUserProfileLoaded(UserProfile profile);
        void onUserProfileLoadFailed(String error);
    }

    public interface OnProfileUpdatedListener {
        void onProfileUpdated();
        void onProfileUpdateFailed(String error);
    }

    public interface OnProfileLoadListener {
        void onProfileLoaded(Map<String, Object> userData);
        void onError(String error);
    }

    public void getUserProfile(String uid, OnProfileLoadListener listener) {
        if (!isNetworkAvailable()) {
            listener.onError("No internet connection. Please check your network and try again.");
            return;
        }

        dbRef.child("users").child(uid).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Map<String, Object> userData = new HashMap<>();
                    for (DataSnapshot child : snapshot.getChildren()) {
                        userData.put(child.getKey(), child.getValue());
                    }
                    listener.onProfileLoaded(userData);
                } else {
                    listener.onError("User profile not found");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Error loading user profile: " + error.getMessage());
                listener.onError("Failed to load profile: " + error.getMessage());
            }
        });
    }

    public boolean checkPassword(String email, String password) {
        // Create a task to sign in and wait for the result
        try {
            // Block and wait for the task to complete
            Tasks.await(mAuth.signInWithEmailAndPassword(email, password));
            return true;
        } catch (ExecutionException | InterruptedException e) {
            Log.e(TAG, "Error checking password: " + e.getMessage());
            // Restore the interrupted status
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return false;
        }
    }

    public void updateUserProfile(String uid, Map<String, Object> updates, OnProfileUpdateListener listener) {
        if (!isNetworkAvailable()) {
            listener.onError("No internet connection. Please check your network and try again.");
            return;
        }

        dbRef.child("users").child(uid).updateChildren(updates)
            .addOnSuccessListener(aVoid -> listener.onSuccess())
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error updating profile: " + e.getMessage());
                listener.onError("Failed to update profile: " + e.getMessage());
            });
    }

    public interface OnProfileUpdateListener {
        void onSuccess();
        void onError(String error);
    }

    // Helper class for user profile
    public static class UserProfile {
        public String name;
        public String email;
        public String address;
        public String role;
        public String plateNumber;

        public UserProfile(String name, String email, String address, String role, String plateNumber) {
            this.name = name;
            this.email = email;
            this.address = address;
            this.role = role;
            this.plateNumber = plateNumber;
        }
    }

    public interface OnAuthListener {
        void onSuccess();
        void onError(String error);
    }

    public void reauthenticateUser(String email, String password, OnAuthListener listener) {
        if (!isNetworkAvailable()) {
            listener.onError("No internet connection. Please check your network and try again.");
            return;
        }

        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            listener.onError("No user is currently logged in");
            return;
        }

        // Create credentials
        AuthCredential credential = EmailAuthProvider.getCredential(email, password);

        // Reauthenticate
        user.reauthenticate(credential)
            .addOnSuccessListener(aVoid -> listener.onSuccess())
            .addOnFailureListener(e -> {
                Log.e(TAG, "Reauthentication failed: " + e.getMessage());
                listener.onError(e.getMessage());
            });
    }
} 