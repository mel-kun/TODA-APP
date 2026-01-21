package com.example.tvrbooking.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Booking;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BookingHistoryAdapter extends RecyclerView.Adapter<BookingHistoryAdapter.BookingViewHolder> {
    private List<Booking> bookings;
    private SimpleDateFormat dateFormat;

    public BookingHistoryAdapter(List<Booking> bookings) {
        this.bookings = bookings;
        this.dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
    }

    @NonNull
    @Override
    public BookingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_booking_history, parent, false);
        return new BookingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BookingViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        holder.pickupAddress.setText(booking.getPickupAddress());
        holder.dropoffAddress.setText(booking.getDropoffAddress());
        holder.status.setText(booking.getStatus());
        holder.fare.setText(String.format(Locale.getDefault(), "₱%.2f", booking.getFare()));
        holder.timestamp.setText(dateFormat.format(new Date(booking.getTimestamp())));
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    public void updateBookings(List<Booking> newBookings) {
        this.bookings = newBookings;
        notifyDataSetChanged();
    }

    static class BookingViewHolder extends RecyclerView.ViewHolder {
        TextView pickupAddress;
        TextView dropoffAddress;
        TextView status;
        TextView fare;
        TextView timestamp;

        BookingViewHolder(View itemView) {
            super(itemView);
            pickupAddress = itemView.findViewById(R.id.pickupAddress);
            dropoffAddress = itemView.findViewById(R.id.dropoffAddress);
            status = itemView.findViewById(R.id.status);
            fare = itemView.findViewById(R.id.fare);
            timestamp = itemView.findViewById(R.id.timestamp);
        }
    }
} 