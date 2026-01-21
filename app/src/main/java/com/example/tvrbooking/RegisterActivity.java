package com.example.tvrbooking;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class RegisterActivity extends AppCompatActivity {
    private static final String TAG = "RegisterActivity";
    
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextInputEditText confirmPasswordInput;
    private TextInputEditText addressInput;
    private TextInputEditText phoneInput;
    private MaterialButton registerButton;
    private CircularProgressIndicator progressBar;
    
    private FirebaseAuth mAuth;
    private DatabaseReference dbRef;
    private ExecutorService executorService;
    private Handler mainHandler;
    private volatile boolean isRegistering = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Initialize executors and handlers first
        executorService = Executors.newFixedThreadPool(2);
        mainHandler = new Handler(Looper.getMainLooper());
        
        setContentView(R.layout.activity_register);

        // Enable hardware acceleration
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        dbRef = FirebaseDatabase.getInstance().getReference();

        // Setup toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Register");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // Initialize views
        initializeViews();
    }

    private void initializeViews() {
        try {
            nameInput = findViewById(R.id.nameInput);
            emailInput = findViewById(R.id.emailInput);
            passwordInput = findViewById(R.id.passwordInput);
            confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
            addressInput = findViewById(R.id.addressInput);
            phoneInput = findViewById(R.id.phoneInput);
            registerButton = findViewById(R.id.registerButton);
            progressBar = findViewById(R.id.progressIndicator);

            registerButton.setOnClickListener(v -> {
                if (!isRegistering) {
                    handleRegistration();
                }
            });
        } catch (Exception e) {
            Log.e(TAG, "Error initializing views: " + e.getMessage());
            Toast.makeText(this, "Error initializing app. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void handleRegistration() {
        if (isRegistering) return;

        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();
        String confirmPassword = confirmPasswordInput.getText().toString().trim();
        String address = addressInput.getText().toString().trim();
        String phone = phoneInput.getText().toString().trim();

        // Validate input
        if (name.isEmpty() || email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty() || address.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!password.equals(confirmPassword)) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show();
            return;
        }

        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        isRegistering = true;

        // Perform registration in background
        executorService.execute(() -> {
            try {
                registerUser(name, email, password, address, phone);
            } catch (Exception e) {
                Log.e(TAG, "Error during registration: " + e.getMessage());
                mainHandler.post(() -> {
                    isRegistering = false;
                    setLoading(false);
                    Toast.makeText(RegisterActivity.this,
                        "Registration failed: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void registerUser(String name, String email, String password, String address, String phone) {
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    String userId = authResult.getUser().getUid();
                    
                    // Create user profile with all required fields
                    Map<String, Object> userMap = new HashMap<>();
                    userMap.put("name", name);
                    userMap.put("email", email);
                    userMap.put("address", address);
                    userMap.put("phone", phone);
                    userMap.put("role", "passenger");  // Set role as required by rules
                    userMap.put("createdAt", System.currentTimeMillis());

                    // Save user data to database
                    dbRef.child("users").child(userId).setValue(userMap)
                            .addOnSuccessListener(aVoid -> {
                                mainHandler.post(() -> {
                                    Toast.makeText(RegisterActivity.this, 
                                        "Registration successful!", Toast.LENGTH_SHORT).show();
                                    // Navigate to BookRideActivity
                                    Intent intent = new Intent(RegisterActivity.this, BookRideActivity.class);
                                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                    finish();
                                });
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error saving user data: " + e.getMessage());
                                mainHandler.post(() -> {
                                    isRegistering = false;
                                    setLoading(false);
                                    Toast.makeText(RegisterActivity.this,
                                        "Error creating profile: " + e.getMessage(),
                                        Toast.LENGTH_SHORT).show();
                                    // Clean up the created auth user if database save fails
                                    mAuth.getCurrentUser().delete();
                                });
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Registration failed: " + e.getMessage());
                    mainHandler.post(() -> {
                        isRegistering = false;
                        setLoading(false);
                        String errorMessage = "Registration failed: ";
                        if (e.getMessage().contains("email")) {
                            errorMessage += "Email is already in use";
                        } else if (e.getMessage().contains("password")) {
                            errorMessage += "Password is too weak";
                        } else {
                            errorMessage += e.getMessage();
                        }
                        Toast.makeText(RegisterActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                    });
                });
    }

    private void setLoading(boolean isLoading) {
        if (!isFinishing()) {
            progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            nameInput.setEnabled(!isLoading);
            emailInput.setEnabled(!isLoading);
            passwordInput.setEnabled(!isLoading);
            confirmPasswordInput.setEnabled(!isLoading);
            addressInput.setEnabled(!isLoading);
            phoneInput.setEnabled(!isLoading);
            registerButton.setEnabled(!isLoading);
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
    protected void onDestroy() {
        try {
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
        } catch (Exception e) {
            Log.e(TAG, "Error in onDestroy: " + e.getMessage());
        } finally {
            super.onDestroy();
        }
    }
}