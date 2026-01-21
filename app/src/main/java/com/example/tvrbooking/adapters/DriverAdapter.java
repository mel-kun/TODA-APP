package com.example.tvrbooking.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Driver;
import com.google.android.material.button.MaterialButton;
import java.util.List;

public class DriverAdapter extends RecyclerView.Adapter<DriverAdapter.ViewHolder> {

    private final List<Driver> drivers;
    private final OnDriverActionListener listener;

    public interface OnDriverActionListener {
        void onDriverStatusChanged(Driver driver, String newStatus);
    }

    public DriverAdapter(List<Driver> drivers, OnDriverActionListener listener) {
        this.drivers = drivers;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_driver, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Driver driver = drivers.get(position);
        
        holder.nameText.setText(driver.getName());
        holder.plateNumberText.setText("Plate: " + driver.getPlateNumber());
        
        // Set status with appropriate background
        holder.statusButton.setText(driver.getStatus());
        int statusColor;
        switch (driver.getStatus()) {
            case Driver.STATUS_ACTIVE:
                statusColor = R.color.status_active;
                break;
            case Driver.STATUS_INACTIVE:
                statusColor = R.color.status_inactive;
                break;
            default:
                statusColor = R.color.status_pending;
                break;
        }
        holder.statusButton.setBackgroundTintList(
            holder.itemView.getContext().getColorStateList(statusColor));

        // Setup status change menu
        holder.statusButton.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(v.getContext(), v);
            popup.getMenu().add("ACTIVE");
            popup.getMenu().add("INACTIVE");
            
            popup.setOnMenuItemClickListener(item -> {
                String newStatus = item.getTitle().toString();
                listener.onDriverStatusChanged(driver, newStatus);
                return true;
            });
            
            popup.show();
        });
    }

    @Override
    public int getItemCount() {
        return drivers.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView nameText;
        final TextView plateNumberText;
        final MaterialButton statusButton;

        ViewHolder(View view) {
            super(view);
            nameText = view.findViewById(R.id.nameText);
            plateNumberText = view.findViewById(R.id.plateNumberText);
            statusButton = view.findViewById(R.id.statusButton);
        }
    }
} 