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

public class RegisteredDriversAdapter extends RecyclerView.Adapter<RegisteredDriversAdapter.ViewHolder> {
    
    private List<Driver> drivers;
    private OnDriverActionListener listener;

    public interface OnDriverActionListener {
        void onDriverStatusChanged(Driver driver, String newStatus);
    }

    public RegisteredDriversAdapter(List<Driver> drivers, OnDriverActionListener listener) {
        this.drivers = drivers;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_registered_driver, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Driver driver = drivers.get(position);
        
        holder.driverName.setText(driver.getName());
        holder.driverEmail.setText(driver.getEmail());
        holder.driverPhone.setText(driver.getPhone());
        holder.plateNumber.setText("Plate: " + driver.getPlateNumber());
        
        // Set status text and background
        holder.driverStatus.setText(driver.getStatus());
        switch (driver.getStatus()) {
            case Driver.STATUS_ACTIVE:
                holder.driverStatus.setBackgroundResource(R.drawable.status_background_active);
                break;
            case Driver.STATUS_OFFLINE:
                holder.driverStatus.setBackgroundResource(R.drawable.status_background_offline);
                break;
            case Driver.STATUS_BUSY:
                holder.driverStatus.setBackgroundResource(R.drawable.status_background_busy);
                break;
        }

        // Set button click listeners
        holder.setActiveButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDriverStatusChanged(driver, Driver.STATUS_ACTIVE);
            }
        });

        holder.setOfflineButton.setOnClickListener(v -> {
            if (listener != null) {
                listener.onDriverStatusChanged(driver, Driver.STATUS_OFFLINE);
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
        TextView plateNumber;
        TextView driverStatus;
        Button setActiveButton;
        Button setOfflineButton;

        ViewHolder(View itemView) {
            super(itemView);
            driverName = itemView.findViewById(R.id.driverName);
            driverEmail = itemView.findViewById(R.id.driverEmail);
            driverPhone = itemView.findViewById(R.id.driverPhone);
            plateNumber = itemView.findViewById(R.id.plateNumber);
            driverStatus = itemView.findViewById(R.id.driverStatus);
            setActiveButton = itemView.findViewById(R.id.setActiveButton);
            setOfflineButton = itemView.findViewById(R.id.setOfflineButton);
        }
    }
} 