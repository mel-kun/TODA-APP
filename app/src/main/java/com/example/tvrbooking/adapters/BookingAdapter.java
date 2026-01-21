package com.example.tvrbooking.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Booking;
import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookingAdapter extends RecyclerView.Adapter<BookingAdapter.BookingViewHolder> {
    private List<Booking> bookings;
    private OnBookingActionListener listener;
    private SimpleDateFormat dateFormat;

    public interface OnBookingActionListener {
        void onAcceptBooking(Booking booking);
        void onDeclineBooking(Booking booking);
    }

    public BookingAdapter(OnBookingActionListener listener) {
        this.bookings = new ArrayList<>();
        this.listener = listener;
        this.dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
    }

    @NonNull
    @Override
    public BookingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_booking_request, parent, false);
        return new BookingViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BookingViewHolder holder, int position) {
        Booking booking = bookings.get(position);
        holder.bind(booking);
    }

    @Override
    public int getItemCount() {
        return bookings.size();
    }

    public void updateBookings(List<Booking> newBookings) {
        this.bookings.clear();
        this.bookings.addAll(newBookings);
        notifyDataSetChanged();
    }

    class BookingViewHolder extends RecyclerView.ViewHolder {
        private TextView passengerName;
        private TextView distanceToPassenger;
        private TextView pickupAddress;
        private TextView dropoffAddress;
        private TextView distance;
        private TextView fare;
        private MaterialButton acceptButton;
        private MaterialButton rejectButton;

        BookingViewHolder(@NonNull View itemView) {
            super(itemView);
            passengerName = itemView.findViewById(R.id.passenger_name);
            distanceToPassenger = itemView.findViewById(R.id.distance_to_passenger);
            pickupAddress = itemView.findViewById(R.id.pickup_address);
            dropoffAddress = itemView.findViewById(R.id.dropoff_address);
            distance = itemView.findViewById(R.id.distance);
            fare = itemView.findViewById(R.id.fare);
            acceptButton = itemView.findViewById(R.id.accept_button);
            rejectButton = itemView.findViewById(R.id.reject_button);
        }

        void bind(final Booking booking) {
            passengerName.setText(booking.getPassengerName());
            String distanceText = String.format(Locale.getDefault(), "%.1f km away", booking.getDistanceToPassenger());
            distanceToPassenger.setText(distanceText);
            pickupAddress.setText(booking.getPickupAddress());
            dropoffAddress.setText(booking.getDropoffAddress());
            
            if (booking.getDistance() != null) {
                String tripDistance = String.format(Locale.getDefault(), "%.1f km", booking.getDistance());
                distance.setText(tripDistance);
            }
            
            String fareText = String.format(Locale.getDefault(), "₱%.2f", booking.getFare());
            fare.setText(fareText);

            acceptButton.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAcceptBooking(booking);
                }
            });

            rejectButton.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDeclineBooking(booking);
                }
            });
        }
    }
} 