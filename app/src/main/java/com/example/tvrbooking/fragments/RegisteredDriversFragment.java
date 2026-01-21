package com.example.tvrbooking.fragments;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.tvrbooking.R;
import com.example.tvrbooking.adapters.RegisteredDriversAdapter;
import com.example.tvrbooking.models.Driver;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class RegisteredDriversFragment extends Fragment {
    private RecyclerView recyclerView;
    private RegisteredDriversAdapter adapter;
    private List<Driver> drivers;
    private DatabaseReference dbRef;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_registered_drivers, container, false);
        
        recyclerView = view.findViewById(R.id.registeredDriversRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        
        drivers = new ArrayList<>();
        adapter = new RegisteredDriversAdapter(drivers, null);
        recyclerView.setAdapter(adapter);
        
        dbRef = FirebaseDatabase.getInstance().getReference();
        loadDrivers();
        
        return view;
    }

    private void loadDrivers() {
        dbRef.child("drivers").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot dataSnapshot) {
                drivers.clear();
                for (DataSnapshot snapshot : dataSnapshot.getChildren()) {
                    Driver driver = snapshot.getValue(Driver.class);
                    if (driver != null) {
                        drivers.add(driver);
                    }
                }
                adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError databaseError) {
                // Handle error
            }
        });
    }
} 