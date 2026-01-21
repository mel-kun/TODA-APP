package com.example.tvrbooking;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.widget.Toolbar;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {
    private static final String TAG = "ProfileActivity";
    private EditText fullNameInput, emailInput;
    private EditText addressInput;
    private EditText plateNumberInput;
    private EditText newPasswordInput, confirmPasswordInput;
    private EditText currentPasswordInput;
    private TextView ratingText, tripsCompletedText, accountTypeText;
    private View driverSection;
    private FirebaseHelper firebaseHelper;
    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        firebaseHelper = new FirebaseHelper(this);
        mAuth = FirebaseAuth.getInstance();
        
        setupToolbar();
        initializeViews();
        loadUserData();
        setupSaveButton();
    }

    private void setupToolbar() {
        Toolbar toolbar = findViewById(R.id.profileToolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setDisplayShowHomeEnabled(true);
        }
    }

    private void initializeViews() {
        fullNameInput = findViewById(R.id.fullNameInput);
        emailInput = findViewById(R.id.emailInput);
        addressInput = findViewById(R.id.addressInput);
        plateNumberInput = findViewById(R.id.plateNumberInput);
        newPasswordInput = findViewById(R.id.newPasswordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        currentPasswordInput = findViewById(R.id.currentPasswordInput);
        ratingText = findViewById(R.id.ratingText);
        tripsCompletedText = findViewById(R.id.tripsCompletedText);
        driverSection = findViewById(R.id.driverSection);
        accountTypeText = findViewById(R.id.accountTypeText);
    }

    private void loadUserData() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Log.e(TAG, "No user is currently logged in");
            Toast.makeText(this, "Please log in again", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String uid = currentUser.getUid();
        firebaseHelper.getUserProfile(uid, new FirebaseHelper.OnProfileLoadListener() {
            @Override
            public void onProfileLoaded(Map<String, Object> userData) {
                if (userData != null) {
                    String userType = (String) userData.get("userType");
                    boolean isDriver = "driver".equalsIgnoreCase(userType);
                    
                    // Update account type display
                    accountTypeText.setText("Account Type: " + (isDriver ? "Driver" : "Passenger"));
                    
                    // Set email
                    emailInput.setText(currentUser.getEmail());
                    
                    // Set common fields
                    fullNameInput.setText((String) userData.get("fullName"));
                    addressInput.setText((String) userData.get("address"));

                    // Handle driver-specific data
                    if (isDriver) {
                        driverSection.setVisibility(View.VISIBLE);
                        String plateNumber = (String) userData.get("plateNumber");
                        if (plateNumber != null) {
                            plateNumberInput.setText(plateNumber);
                        }
                        
                        // Set driver statistics if available
                        Object rating = userData.get("rating");
                        if (rating != null) {
                            ratingText.setText(String.format("Rating: %.1f", (Double) rating));
                        }
                        
                        Object tripsCompleted = userData.get("tripsCompleted");
                        if (tripsCompleted != null) {
                            tripsCompletedText.setText("Trips Completed: " + tripsCompleted);
                        }
                    } else {
                        driverSection.setVisibility(View.GONE);
                    }
                }
            }

            @Override
            public void onError(String error) {
                Log.e(TAG, "Error loading profile: " + error);
                Toast.makeText(ProfileActivity.this, 
                    "Error loading profile: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupSaveButton() {
        Button saveButton = findViewById(R.id.saveButton);
        saveButton.setOnClickListener(v -> saveProfile());
    }

    private void saveProfile() {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please log in again", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        String currentPassword = currentPasswordInput.getText().toString().trim();
        String newPassword = newPasswordInput.getText().toString().trim();
        String confirmPassword = confirmPasswordInput.getText().toString().trim();

        // Validate passwords if changing
        if (!newPassword.isEmpty()) {
            if (currentPassword.isEmpty()) {
                Toast.makeText(this, "Please enter your current password", Toast.LENGTH_SHORT).show();
                return;
            }
            if (!newPassword.equals(confirmPassword)) {
                Toast.makeText(this, "New passwords do not match", Toast.LENGTH_SHORT).show();
                return;
            }
            if (newPassword.length() < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        // Create updates map
        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", fullNameInput.getText().toString().trim());
        updates.put("address", addressInput.getText().toString().trim());

        // Add plate number for drivers
        if (driverSection.getVisibility() == View.VISIBLE) {
            String plateNumber = plateNumberInput.getText().toString().trim();
            if (plateNumber.isEmpty()) {
                Toast.makeText(this, "Please enter your vehicle plate number", Toast.LENGTH_SHORT).show();
                return;
            }
            updates.put("plateNumber", plateNumber);
        }

        // Update password if needed
        if (!newPassword.isEmpty()) {
            // Re-authenticate user before password change
            firebaseHelper.reauthenticateUser(currentUser.getEmail(), currentPassword, new FirebaseHelper.OnAuthListener() {
                @Override
                public void onSuccess() {
                    // Update password
                    currentUser.updatePassword(newPassword)
                        .addOnSuccessListener(aVoid -> updateProfile(currentUser.getUid(), updates))
                        .addOnFailureListener(e -> {
                            Log.e(TAG, "Error updating password: " + e.getMessage());
                            Toast.makeText(ProfileActivity.this, 
                                "Failed to update password: " + e.getMessage(), 
                                Toast.LENGTH_SHORT).show();
                        });
                }

                @Override
                public void onError(String error) {
                    Toast.makeText(ProfileActivity.this, 
                        "Current password is incorrect", Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            // Just update profile without password change
            updateProfile(currentUser.getUid(), updates);
        }
    }

    private void updateProfile(String uid, Map<String, Object> updates) {
        firebaseHelper.updateUserProfile(uid, updates, new FirebaseHelper.OnProfileUpdateListener() {
            @Override
            public void onSuccess() {
                Toast.makeText(ProfileActivity.this, 
                    "Profile updated successfully", Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String error) {
                Toast.makeText(ProfileActivity.this, 
                    "Failed to update profile: " + error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            onBackPressed();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
} 