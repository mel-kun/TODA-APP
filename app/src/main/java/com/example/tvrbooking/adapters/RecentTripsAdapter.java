package com.example.tvrbooking.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Booking;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class RecentTripsAdapter extends RecyclerView.Adapter<RecentTripsAdapter.ViewHolder> {
    private List<Booking> bookings;
    private SimpleDateFormat dateFormat;

    public RecentTripsAdapter(List<Booking> bookings) {
        this.bookings = bookings;
        this.dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent_trip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        
        holder.dateTime.setText(dateFormat.format(new Date(booking.getTimestamp())));
        holder.pickupLocation.setText(booking.getPickupAddress());
        holder.dropoffLocation.setText(booking.getDropoffAddress());
        holder.driverInfo.setText(String.format("Driver: %s (%s)",
                booking.getDriverName(),
                booking.getPlateNumber()));
        holder.status.setText(booking.getStatus());
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView dateTime, pickupLocation, dropoffLocation, driverInfo, status;

        ViewHolder(View view) {
            super(view);
            dateTime = view.findViewById(R.id.dateTime);
            pickupLocation = view.findViewById(R.id.pickupLocation);
            dropoffLocation = view.findViewById(R.id.dropoffLocation);
            driverInfo = view.findViewById(R.id.driverInfo);
            status = view.findViewById(R.id.status);
        }
    }
} 