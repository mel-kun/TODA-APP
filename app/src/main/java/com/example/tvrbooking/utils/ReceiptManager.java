package com.example.tvrbooking.utils;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;

import com.example.tvrbooking.R;
import com.example.tvrbooking.models.Booking;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ReceiptManager {
    private Context context;
    private SimpleDateFormat dateFormat;
    private static final double BASE_FARE = 50.0;
    private static final double PER_KM_RATE = 15.0;

    public ReceiptManager(Context context) {
        this.context = context;
        this.dateFormat = new SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault());
    }

    public void showReceipt(Booking booking) {
        View dialogView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_trip_receipt, null);

        setupReceiptDetails(dialogView, booking);

        AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.DialogTheme);
        builder.setView(dialogView);
        builder.setCancelable(false);

        final Dialog dialog = builder.create();
        
        Button closeButton = dialogView.findViewById(R.id.closeButton);
        closeButton.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void setupReceiptDetails(View view, Booking booking) {
        // Set trip date and time
        TextView tripDateTime = view.findViewById(R.id.tripDateTime);
        tripDateTime.setText(dateFormat.format(new Date(booking.getTimestamp())));

        // Set driver and vehicle details
        TextView driverDetails = view.findViewById(R.id.driverDetails);
        TextView vehicleDetails = view.findViewById(R.id.vehicleDetails);
        driverDetails.setText("Driver: " + booking.getDriverName());
        vehicleDetails.setText("Vehicle: " + booking.getPlateNumber());

        // Set pickup and dropoff locations
        TextView pickupLocation = view.findViewById(R.id.pickupLocation);
        TextView dropoffLocation = view.findViewById(R.id.dropoffLocation);
        pickupLocation.setText("From: " + booking.getPickupAddress());
        dropoffLocation.setText("To: " + booking.getDropoffAddress());

        // Calculate and set fare details
        double[] fares = calculateFares(booking);
        TextView baseFare = view.findViewById(R.id.baseFare);
        TextView distanceFare = view.findViewById(R.id.distanceFare);
        TextView totalAmount = view.findViewById(R.id.totalAmount);

        baseFare.setText(String.format("₱%.2f", fares[0]));
        distanceFare.setText(String.format("₱%.2f", fares[1]));
        totalAmount.setText(String.format("₱%.2f", fares[0] + fares[1]));
    }

    private double[] calculateFares(Booking booking) {
        float[] results = new float[1];
        android.location.Location.distanceBetween(
                booking.getPickup().getLatitude(), booking.getPickup().getLongitude(),
                booking.getDropoff().getLatitude(), booking.getDropoff().getLongitude(),
                results
        );

        double distanceKm = results[0] / 1000.0;
        double distanceFare = distanceKm * PER_KM_RATE;

        return new double[]{BASE_FARE, distanceFare};
    }
} 