package com.example.tvrbooking;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.appcompat.widget.Toolbar;

import com.example.tvrbooking.adapters.DriverAdapter;
import com.example.tvrbooking.models.Driver;
import com.example.tvrbooking.models.User;
import com.example.tvrbooking.utils.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class AdminActivity extends AppCompatActivity implements DriverAdapter.OnDriverActionListener {

    private static final String TAG = "AdminActivity";
    private RecyclerView driverRecyclerView;
    private DriverAdapter driverAdapter;
    private List<Driver> driverList;
    private DatabaseReference dbRef;
    private FirebaseAuth mAuth;
    private View emptyView;
    private MaterialButton addDriverButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        dbRef = FirebaseDatabase.getInstance().getReference();
        
        // Setup UI first
        setupUI();
        
        // Then verify admin privileges
        verifyAdminPrivileges(() -> {
            loadDrivers();
        });
    }

    private void setupUI() {
        // Setup toolbar
        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Driver Management");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // Setup Add Driver button
        addDriverButton = findViewById(R.id.addDriverButton);
        addDriverButton.setOnClickListener(v -> showCreateDriverDialog());

        // Setup RecyclerView
        driverRecyclerView = findViewById(R.id.driverRecyclerView);
        driverRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        driverList = new ArrayList<>();
        driverAdapter = new DriverAdapter(driverList, this);
        driverRecyclerView.setAdapter(driverAdapter);

        // Setup empty view
        emptyView = findViewById(R.id.emptyView);
        updateEmptyView();
    }

    private void createDriverAccount(String email, String password, String name, String phone, String plateNumber, String address) {
        // First create the Firebase Auth user
        mAuth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    FirebaseUser user = task.getResult().getUser();
                    if (user != null) {
                        String userId = user.getUid();
                        
                        // Create user profile
                        Map<String, Object> userData = new HashMap<>();
                        userData.put("name", name);
                        userData.put("email", email);
                        userData.put("phone", phone);
                        userData.put("role", "driver");
                        userData.put("address", address);
                        userData.put("userId", userId);
                        
                        // Create driver profile
                        Map<String, Object> driverData = new HashMap<>();
                        driverData.put("name", name);
                        driverData.put("email", email);
                        driverData.put("phone", phone);
                        driverData.put("plateNumber", plateNumber);
                        driverData.put("status", "offline");
                        driverData.put("userId", userId);
                        
                        // Perform both writes in a transaction
                        DatabaseReference dbRef = FirebaseDatabase.getInstance().getReference();
                        dbRef.child("users").child(userId).setValue(userData)
                            .addOnSuccessListener(aVoid -> {
                                dbRef.child("drivers").child(userId).setValue(driverData)
                                    .addOnSuccessListener(aVoid1 -> {
                                        // Show success message with password
                                        new AlertDialog.Builder(AdminActivity.this)
                                            .setTitle("Driver Account Created")
                                            .setMessage("Account created successfully!\n\nEmail: " + email + "\nPassword: " + password)
                                            .setPositiveButton("OK", null)
                                            .show();
                                        
                                        // Refresh driver list
                                        loadDrivers();
                                    })
                                    .addOnFailureListener(e -> {
                                        Log.e(TAG, "Error creating driver profile: " + e.getMessage());
                                        Toast.makeText(AdminActivity.this, 
                                            "Error creating driver profile", 
                                            Toast.LENGTH_SHORT).show();
                                        // Clean up user if driver profile creation fails
                                        user.delete();
                                        dbRef.child("users").child(userId).removeValue();
                                    });
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "Error creating user profile: " + e.getMessage());
                                Toast.makeText(AdminActivity.this, 
                                    "Error creating user profile", 
                                    Toast.LENGTH_SHORT).show();
                                // Clean up auth user if profile creation fails
                                user.delete();
                            });
                    }
                } else {
                    Log.e(TAG, "Error creating auth user: " + task.getException().getMessage());
                    Toast.makeText(AdminActivity.this, 
                        "Error creating account: " + task.getException().getMessage(), 
                        Toast.LENGTH_SHORT).show();
                }
            });
    }

    // Method to show driver creation dialog
    private void showCreateDriverDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Create Driver Account");

        // Inflate and set the layout for the dialog
        View view = getLayoutInflater().inflate(R.layout.dialog_create_driver, null);
        builder.setView(view);

        // Get references to the input fields
        TextInputEditText emailInput = view.findViewById(R.id.emailInput);
        TextInputEditText passwordInput = view.findViewById(R.id.passwordInput);
        TextInputEditText nameInput = view.findViewById(R.id.nameInput);
        TextInputEditText phoneInput = view.findViewById(R.id.phoneInput);
        TextInputEditText plateNumberInput = view.findViewById(R.id.plateNumberInput);
        TextInputEditText addressInput = view.findViewById(R.id.addressInput);

        builder.setPositiveButton("Create", (dialog, which) -> {
            String email = emailInput.getText().toString().trim();
            String password = passwordInput.getText().toString().trim();
            String name = nameInput.getText().toString().trim();
            String phone = phoneInput.getText().toString().trim();
            String plateNumber = plateNumberInput.getText().toString().trim();
            String address = addressInput.getText().toString().trim();

            if (validateDriverInputs(email, password, name, phone, plateNumber, address)) {
                createDriverAccount(email, password, name, phone, plateNumber, address);
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss());

        AlertDialog dialog = builder.create();
        dialog.show();
    }

    private boolean validateDriverInputs(String email, String password, String name, String phone, String plateNumber, String address) {
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (password.isEmpty() || password.length() < 8) {
            Toast.makeText(this, "Password must be at least 8 characters long", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (name.isEmpty()) {
            Toast.makeText(this, "Please enter driver's name", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (phone.isEmpty() || phone.length() < 10) {
            Toast.makeText(this, "Please enter a valid phone number", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (plateNumber.isEmpty()) {
            Toast.makeText(this, "Please enter plate number", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (address.isEmpty()) {
            Toast.makeText(this, "Please enter address", Toast.LENGTH_SHORT).show();
            return false;
        }
        return true;
    }

    private void loadDrivers() {
        dbRef.child("drivers").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                driverList.clear();
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    Driver driver = snapshot.getValue(Driver.class);
                    if (driver != null) {
                        driver.setUserId(snapshot.getKey());
                        driverList.add(driver);
                    }
                }
                driverAdapter.notifyDataSetChanged();
                updateEmptyView();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                Log.e(TAG, "Error loading drivers: " + databaseError.getMessage());
                Toast.makeText(AdminActivity.this, 
                    "Error loading drivers", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateEmptyView() {
        if (emptyView != null) {
            emptyView.setVisibility(driverList.isEmpty() ? View.VISIBLE : View.GONE);
            driverRecyclerView.setVisibility(driverList.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void verifyAdminPrivileges(Runnable onVerified) {
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            String userId = currentUser.getUid();
            dbRef.child("users").child(userId).addListenerForSingleValueEvent(new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    if (snapshot.exists()) {
                        String userType = snapshot.child("type").getValue(String.class);
                        if (!"admin".equals(userType)) {
                            // Update user type to admin
                            dbRef.child("users").child(userId).child("type").setValue("admin")
                                .addOnSuccessListener(aVoid -> {
                                    Log.d(TAG, "Admin privileges verified and updated");
                                    if (onVerified != null) {
                                        onVerified.run();
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    Log.e(TAG, "Error updating admin privileges: " + e.getMessage());
                                    Toast.makeText(AdminActivity.this,
                                        "Error updating admin privileges", 
                                        Toast.LENGTH_SHORT).show();
                                });
                        } else {
                            // Already an admin, proceed
                            if (onVerified != null) {
                                onVerified.run();
                            }
                        }
                    }
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    Log.e(TAG, "Error verifying admin privileges: " + error.getMessage());
                }
            });
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_admin, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_logout) {
            // Show confirmation dialog
            new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    // Handle logout
                    SessionManager sessionManager = new SessionManager(this);
                    sessionManager.logoutUser();
                })
                .setNegativeButton("No", null)
                .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onDriverStatusChanged(Driver driver, String newStatus) {
        updateDriverStatus(driver, newStatus);
    }

    private void updateDriverStatus(Driver driver, String newStatus) {
        dbRef.child("drivers").child(driver.getUserId())
            .child("status").setValue(newStatus)
            .addOnSuccessListener(aVoid -> {
                Toast.makeText(this, "Driver status updated", Toast.LENGTH_SHORT).show();
            })
            .addOnFailureListener(e -> {
                Toast.makeText(this, "Error updating driver status", Toast.LENGTH_SHORT).show();
            });
    }
} 