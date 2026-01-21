package com.example.tvrbooking.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Driver;
import java.util.List;

public class DriverRequestAdapter extends RecyclerView.Adapter<DriverRequestAdapter.ViewHolder> {
    private List<Driver> drivers;
    private OnDriverRequestActionListener listener;

    public interface OnDriverRequestActionListener {
        void onAcceptDriver(Driver driver);
        void onRejectDriver(Driver driver);
    }

    public DriverRequestAdapter(List<Driver> drivers, OnDriverRequestActionListener listener) {
        this.drivers = drivers;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_driver_request, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Driver driver = drivers.get(position);
        
        holder.driverName.setText(driver.getName());
        holder.driverEmail.setText(driver.getEmail());
        holder.driverPhone.setText(driver.getPhone());
        
        if (driver.getPlateNumber() != null) {
            holder.vehicleText.setText("Tricycle Plate Number: " + driver.getPlateNumber());
        } else {
            holder.vehicleText.setText("Plate Number: Not provided");
        }
        
        holder.acceptButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onAcceptDriver(driver);
            }
        });
        
        holder.rejectButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onRejectDriver(driver);
            }
        });
    }

    @Override
    public int getItemCount() {
        return drivers.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView driverName;
        TextView driverEmail;
        TextView driverPhone;
        TextView vehicleText;
        Button acceptButton;
        Button rejectButton;

        ViewHolder(View view) {
            super(view);
            driverName = view.findViewById(R.id.driverName);
            driverEmail = view.findViewById(R.id.driverEmail);
            driverPhone = view.findViewById(R.id.driverPhone);
            vehicleText = view.findViewById(R.id.vehicleText);
            acceptButton = view.findViewById(R.id.acceptButton);
            rejectButton = view.findViewById(R.id.rejectButton);
        }
    }
} 