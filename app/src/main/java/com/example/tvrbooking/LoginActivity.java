package com.example.tvrbooking;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ImageView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.example.tvrbooking.SessionManager;
import com.example.tvrbooking.GlideApp;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import android.content.Context;
import android.os.SystemClock;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.FirebaseNetworkException;
import com.google.android.gms.safetynet.SafetyNet;
import java.util.HashMap;
import java.util.Map;

public class LoginActivity extends AppCompatActivity {
    private static final String TAG = "LoginActivity";
    private static final String RECAPTCHA_SITE_KEY = "6LdY5X0pAAAAANQYwQYwQYwQYwQYwQYwQYwQYwQ"; // Replace with your actual reCAPTCHA site key
    private TextInputLayout emailInputLayout, passwordInputLayout;
    private TextInputEditText emailInput, passwordInput;
    private MaterialButton loginButton, registerButton;
    private CircularProgressIndicator progressBar;
    private View contentLayout;
    private ImageView logoImage;
    private FirebaseAuth mAuth;
    private DatabaseReference dbRef;
    private SessionManager sessionManager;
    private ExecutorService executorService;
    private Handler mainHandler;
    private volatile boolean isLoggingIn = false;
    private InputMethodManager inputMethodManager;
    private long lastClickTime = 0;
    private static final long CLICK_TIME_INTERVAL = 300;
    private MutableLiveData<Boolean> isLoadingLiveData = new MutableLiveData<>();

    // Admin credentials
    private static final String ADMIN_EMAIL = "admin@tvrbooking.com";
    private static final String ADMIN_PASSWORD = "admin123";

    private int loginRetryCount = 0;
    private static final int MAX_LOGIN_RETRIES = 3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Initialize executors and handlers first
        executorService = Executors.newFixedThreadPool(2);
        mainHandler = new Handler(Looper.getMainLooper());
        
        // Set content view and initialize views
        setContentView(R.layout.activity_login);
        initializeViews();
        
        // Initialize system services
        inputMethodManager = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        
        // Setup observers
        setupObservers();
        
        // Setup UI components
        setupClickListeners();
        loadLogoImage();
        
        // Initialize Firebase components in background
        executorService.execute(() -> {
            try {
                mAuth = FirebaseAuth.getInstance();
                dbRef = FirebaseDatabase.getInstance().getReference();
                sessionManager = new SessionManager(LoginActivity.this);
                
                // Check if user is already logged in
                FirebaseUser currentUser = mAuth.getCurrentUser();
                if (currentUser != null) {
                    mainHandler.post(() -> checkUserTypeAndNavigate(currentUser.getUid()));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error initializing Firebase: " + e.getMessage());
                mainHandler.post(() -> {
                    Toast.makeText(LoginActivity.this, 
                        "Error initializing app. Please try again.", 
                        Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        });
    }

    private void setupObservers() {
        isLoadingLiveData.observe(this, isLoading -> {
            if (progressBar != null) {
                progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            }
            if (contentLayout != null) {
                contentLayout.setAlpha(isLoading ? 0.5f : 1.0f);
                contentLayout.setEnabled(!isLoading);
            }
            if (loginButton != null) {
                loginButton.setEnabled(!isLoading);
            }
            if (registerButton != null) {
                registerButton.setEnabled(!isLoading);
            }
        });
    }

    private void initializeViews() {
        try {
            emailInputLayout = findViewById(R.id.emailInputLayout);
            passwordInputLayout = findViewById(R.id.passwordInputLayout);
            emailInput = findViewById(R.id.emailInput);
            passwordInput = findViewById(R.id.passwordInput);
            loginButton = findViewById(R.id.loginButton);
            registerButton = findViewById(R.id.registerButton);
            progressBar = findViewById(R.id.progressIndicator);
            contentLayout = findViewById(R.id.contentLayout);
            logoImage = findViewById(R.id.logoImage);

            // Setup toolbar
            Toolbar toolbar = findViewById(R.id.toolbar);
            setSupportActionBar(toolbar);
            if (getSupportActionBar() != null) {
                getSupportActionBar().setTitle("Login");
                getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            }

            // Enable hardware acceleration for better performance
            getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
        } catch (Exception e) {
            Log.e(TAG, "Error initializing views: " + e.getMessage());
            Toast.makeText(this, "Error initializing app. Please try again.", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void setupClickListeners() {
        View.OnClickListener loginClickListener = v -> {
            // Prevent double clicks
            if (SystemClock.elapsedRealtime() - lastClickTime < CLICK_TIME_INTERVAL) {
                return;
            }
            lastClickTime = SystemClock.elapsedRealtime();
            
            if (!isLoggingIn) {
                hideSoftKeyboard();
                handleLogin();
            }
        };

        View.OnClickListener registerClickListener = v -> {
            // Prevent double clicks
            if (SystemClock.elapsedRealtime() - lastClickTime < CLICK_TIME_INTERVAL) {
                return;
            }
            lastClickTime = SystemClock.elapsedRealtime();
            
            hideSoftKeyboard();
            navigateToRegistration();
        };

        if (loginButton != null) loginButton.setOnClickListener(loginClickListener);
        if (registerButton != null) registerButton.setOnClickListener(registerClickListener);

        // Optimize text change listener with debouncing
        TextWatcher textWatcher = new TextWatcher() {
            private Runnable errorClearRunnable;
            private static final long DEBOUNCE_DELAY = 300;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (errorClearRunnable != null) {
                    mainHandler.removeCallbacks(errorClearRunnable);
                }
                errorClearRunnable = () -> {
                    if (emailInputLayout != null) emailInputLayout.setError(null);
                    if (passwordInputLayout != null) passwordInputLayout.setError(null);
                };
                mainHandler.postDelayed(errorClearRunnable, DEBOUNCE_DELAY);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        };

        if (emailInput != null) emailInput.addTextChangedListener(textWatcher);
        if (passwordInput != null) passwordInput.addTextChangedListener(textWatcher);

        // Handle enter key on password field
        if (passwordInput != null) {
            passwordInput.setOnEditorActionListener((v, actionId, event) -> {
                handleLogin();
                return true;
            });
        }
    }

    private void handleLogin() {
        if (isLoggingIn) return;
        
        String email = emailInput != null ? emailInput.getText().toString().trim() : "";
        String password = passwordInput != null ? passwordInput.getText().toString().trim() : "";

        // Validate input
        if (email.isEmpty() || password.isEmpty()) {
            if (emailInputLayout != null && email.isEmpty()) {
                emailInputLayout.setError("Email is required");
            }
            if (passwordInputLayout != null && password.isEmpty()) {
                passwordInputLayout.setError("Password is required");
            }
            return;
        }

        // Show loading state
        isLoadingLiveData.setValue(true);
        isLoggingIn = true;

        // Check for admin login first
        if (email.equals(ADMIN_EMAIL) && password.equals(ADMIN_PASSWORD)) {
            handleAdminLogin();
            return;
        }

        // Reset retry count for new login attempt
        loginRetryCount = 0;

        // Perform login in background
        executorService.execute(() -> {
            try {
                loginUser(email, password);
            } catch (Exception e) {
                Log.e(TAG, "Error during login: " + e.getMessage());
                mainHandler.post(() -> {
                    isLoggingIn = false;
                    isLoadingLiveData.setValue(false);
                    Toast.makeText(LoginActivity.this,
                        "Login failed: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void handleAdminLogin() {
        // Create admin session
        sessionManager.createAdminSession();
        
        // Navigate to admin dashboard
        Intent intent = new Intent(LoginActivity.this, AdminActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }

    private void loginUser(String email, String password) {
        try {
            mainHandler.post(() -> setLoading(true));
            
            mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            String uid = user.getUid();
                            Log.d(TAG, "Login successful for user: " + uid);
                            
                            // Get user data with retry mechanism
                            getUserDataWithRetry(uid, email, 0);
                        } else {
                            handleLoginFailure("User not found after successful login");
                        }
                    } else {
                        handleLoginFailure(task.getException());
                    }
                });
        } catch (Exception e) {
            handleLoginFailure(e);
        }
    }

    private void getUserDataWithRetry(String uid, String email, int retryCount) {
        if (retryCount >= 3) {
            handleLoginFailure("Failed to get user data after multiple attempts");
            return;
        }

        dbRef.child("users").child(uid).get()
            .addOnSuccessListener(dataSnapshot -> {
                if (!dataSnapshot.exists()) {
                    handleLoginFailure("User profile not found");
                    return;
                }

                String userType = dataSnapshot.child("role").getValue(String.class);
                String userName = dataSnapshot.child("name").getValue(String.class);
                String userAddress = dataSnapshot.child("address").getValue(String.class);
                
                if (userType == null) {
                    handleLoginFailure("Invalid account type");
                    return;
                }

                // Create session
                sessionManager.createUserSession(
                    uid,
                    userName != null ? userName : "",
                    email,
                    userType,
                    userAddress != null ? userAddress : ""
                );

                // For drivers, verify their profile exists and is complete
                if ("driver".equals(userType)) {
                    verifyDriverProfile(uid);
                } else {
                    navigateToDashboard(userType);
                }
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error accessing user data (attempt " + (retryCount + 1) + "): " + e.getMessage());
                // Retry after a short delay
                mainHandler.postDelayed(() -> getUserDataWithRetry(uid, email, retryCount + 1), 1000);
            });
    }

    private void handleLoginFailure(Object error) {
        mainHandler.post(() -> {
            setLoading(false);
            isLoggingIn = false;
            
            if (error instanceof Exception) {
                handleLoginError((Exception) error);
            } else if (error instanceof String) {
                showError((String) error);
            }
            
            // Sign out to ensure clean state
            if (mAuth != null) {
                mAuth.signOut();
            }
        });
    }

    private void verifyDriverProfile(String uid) {
        Log.d(TAG, "Verifying driver profile for UID: " + uid);
        dbRef.child("drivers").child(uid).get()
            .addOnSuccessListener(driverSnapshot -> {
                if (!driverSnapshot.exists()) {
                    handleLoginFailure("Driver profile not found");
                    return;
                }

                // Check required fields
                if (!driverSnapshot.hasChild("plateNumber") || 
                    !driverSnapshot.hasChild("phone") ||
                    !driverSnapshot.hasChild("name") ||
                    !driverSnapshot.hasChild("email")) {
                    handleLoginFailure("Driver profile incomplete");
                    return;
                }

                // Check if plateNumber is pending
                String plateNumber = driverSnapshot.child("plateNumber").getValue(String.class);
                if ("PENDING".equals(plateNumber)) {
                    handleLoginFailure("Your driver account is pending approval");
                    return;
                }

                // Profile is complete, proceed to driver mode
                Log.d(TAG, "Driver profile validation successful");
                navigateToDashboard("driver");
            })
            .addOnFailureListener(e -> {
                Log.e(TAG, "Error validating driver profile: " + e.getMessage());
                handleLoginFailure("Error validating driver profile");
            });
    }

    private void handleLoginError(Exception exception) {
        String message;
        if (exception instanceof FirebaseAuthInvalidUserException) {
            message = "No account found with this email. Please contact administrator to create an account.";
        } else if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            message = "Invalid password. Please try again.";
        } else if (exception instanceof FirebaseNetworkException) {
            message = "Network error. Please check your connection.";
        } else {
            message = "Login failed: " + exception.getMessage();
        }
        showError(message);
    }

    private void setLoading(boolean isLoading) {
        try {
            if (progressBar != null) {
                progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
            }
            if (loginButton != null) {
                loginButton.setEnabled(!isLoading);
            }
            if (emailInput != null) {
                emailInput.setEnabled(!isLoading);
            }
            if (passwordInput != null) {
                passwordInput.setEnabled(!isLoading);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating UI state: " + e.getMessage());
        }
    }

    private void showError(String message) {
        try {
            runOnUiThread(() -> {
                Toast.makeText(LoginActivity.this, message, Toast.LENGTH_LONG).show();
            });
        } catch (Exception e) {
            Log.e(TAG, "Error showing error message: " + e.getMessage());
        }
    }

    private void navigateToDashboard(String userType) {
        try {
        Intent intent;
        switch (userType.toLowerCase()) {
            case "admin":
                intent = new Intent(LoginActivity.this, AdminActivity.class);
                break;
            case "driver":
                    // For drivers, first check if their profile is complete
                    String userId = mAuth.getCurrentUser().getUid();
                    dbRef.child("drivers").child(userId).get()
                        .addOnSuccessListener(driverSnapshot -> {
                            if (!driverSnapshot.exists() || 
                                !driverSnapshot.hasChild("plateNumber") || 
                                !driverSnapshot.hasChild("phone")) {
                                showError("Driver profile incomplete. Please contact admin.");
                                setLoading(false);
                                return;
                            }
                            // Profile is complete, proceed to driver mode
                            Intent driverIntent = new Intent(LoginActivity.this, DriverModeActivity.class);
                            driverIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(driverIntent);
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            showError("Error validating driver profile: " + e.getMessage());
                            setLoading(false);
                        });
                    return; // Return early as we handle navigation in the async callback
            case "passenger":
                intent = new Intent(LoginActivity.this, BookRideActivity.class);
                break;
                default:
                    showError("Invalid user type: " + userType);
                    setLoading(false);
                    return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
        } catch (Exception e) {
            Log.e(TAG, "Error navigating to dashboard: " + e.getMessage());
            showError("Failed to navigate to dashboard");
            setLoading(false);
        }
    }

    private void navigateToRegistration() {
        Intent intent = new Intent(this, RegisterActivity.class);
        startActivity(intent);
    }

    private void hideSoftKeyboard() {
        if (inputMethodManager != null && getCurrentFocus() != null) {
            inputMethodManager.hideSoftInputFromWindow(
                getCurrentFocus().getWindowToken(),
                InputMethodManager.HIDE_NOT_ALWAYS
            );
        }
    }

    private void loadLogoImage() {
        if (logoImage != null) {
            try {
                // Set placeholder first
                logoImage.setImageResource(R.drawable.ic_launcher);
                
                // Try to load the app logo
                int logoResource = getResources().getIdentifier("ic_launcher", "drawable", getPackageName());
                if (logoResource != 0) {
                    RequestOptions options = new RequestOptions()
                        .diskCacheStrategy(DiskCacheStrategy.NONE)
                        .centerInside()
                        .placeholder(R.drawable.ic_launcher)
                        .error(R.drawable.ic_launcher);

                    GlideApp.with(this)
                        .load(logoResource)
                        .apply(options)
                        .into(logoImage);
                } else {
                    // If logo doesn't exist, use the app icon
                    logoImage.setImageResource(R.drawable.ic_launcher);
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading logo: " + e.getMessage());
                // Fallback to app icon if there's any error
                logoImage.setImageResource(R.drawable.ic_launcher);
            }
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        hideSoftKeyboard();
    }

    @Override
    protected void onDestroy() {
        try {
            // Clean up resources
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
            
            // Remove callbacks
            if (mainHandler != null) {
                mainHandler.removeCallbacksAndMessages(null);
            }
            
            // Clear references
            mAuth = null;
            dbRef = null;
            sessionManager = null;
            mainHandler = null;
            inputMethodManager = null;
            
            // Clear views
            emailInput = null;
            passwordInput = null;
            loginButton = null;
            progressBar = null;
            contentLayout = null;
            logoImage = null;
            
        } catch (Exception e) {
            Log.e(TAG, "Error in onDestroy: " + e.getMessage());
        } finally {
            super.onDestroy();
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

    private void checkUserTypeAndNavigate(String userId) {
        try {
            dbRef.child("users").child(userId).get()
                .addOnSuccessListener(dataSnapshot -> {
                    if (dataSnapshot.exists()) {
                        String userType = dataSnapshot.child("role").getValue(String.class);
                        String userName = dataSnapshot.child("name").getValue(String.class);
                        String userEmail = dataSnapshot.child("email").getValue(String.class);
                        String userAddress = dataSnapshot.child("address").getValue(String.class);
                        
                        // Additional validation for drivers
                        if ("driver".equals(userType)) {
                            // Check if driver record exists and has required fields
                            dbRef.child("drivers").child(userId).get()
                                .addOnSuccessListener(driverSnapshot -> {
                                    if (!driverSnapshot.exists() || 
                                        !driverSnapshot.hasChild("plateNumber") || 
                                        !driverSnapshot.hasChild("phone")) {
                                        mainHandler.post(() -> {
                                            isLoadingLiveData.setValue(false);
                                            isLoggingIn = false;
                                            Toast.makeText(LoginActivity.this, 
                                                "Driver profile incomplete. Please contact admin.", 
                                                Toast.LENGTH_LONG).show();
                                        });
                                        return;
                                    }
                                    
                                    // Driver record is valid, proceed with session creation
                                    completeLoginAndNavigate(userId, userName, userEmail, userType, userAddress);
                                })
                                .addOnFailureListener(e -> {
                                    mainHandler.post(() -> {
                                        isLoadingLiveData.setValue(false);
                                        isLoggingIn = false;
                                        Toast.makeText(LoginActivity.this, 
                                            "Error validating driver profile: " + e.getMessage(), 
                                            Toast.LENGTH_SHORT).show();
                                    });
                                });
                        } else {
                            // For non-driver users, proceed normally
                            completeLoginAndNavigate(userId, userName, userEmail, userType, userAddress);
                        }
                    } else {
                        mainHandler.post(() -> {
                            isLoadingLiveData.setValue(false);
                            isLoggingIn = false;
                            Toast.makeText(LoginActivity.this, 
                                "User profile not found", Toast.LENGTH_SHORT).show();
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    mainHandler.post(() -> {
                        isLoadingLiveData.setValue(false);
                        isLoggingIn = false;
                        Toast.makeText(LoginActivity.this, 
                            "Error checking user profile: " + e.getMessage(), 
                            Toast.LENGTH_SHORT).show();
                    });
                });
        } catch (Exception e) {
            Log.e(TAG, "Error in checkUserTypeAndNavigate: " + e.getMessage());
            mainHandler.post(() -> {
                isLoadingLiveData.setValue(false);
                isLoggingIn = false;
                Toast.makeText(LoginActivity.this, 
                    "Error during login: " + e.getMessage(), 
                    Toast.LENGTH_SHORT).show();
            });
        }
    }

    private void completeLoginAndNavigate(String userId, String userName, String userEmail, 
                                        String userType, String userAddress) {
        // Create session
        sessionManager.createUserSession(
            userId,
            userName,
            userEmail,
            userType,
            userAddress
        );
        
        // Navigate based on user type
        navigateToDashboard(userType);
    }
} 