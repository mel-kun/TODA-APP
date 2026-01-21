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
import com.example.tvrbooking.helpers.FirebaseHelper;
import com.example.tvrbooking.models.Payment;

import java.util.List;

public class PaymentManager {
    private Context context;
    private FirebaseHelper firebaseHelper;
    private OnPaymentCompletedListener listener;

    public interface OnPaymentCompletedListener {
        void onPaymentCompleted(Booking booking);
    }

    public interface PaymentCallback {
        void onPaymentSuccess(Payment payment);
        void onPaymentFailed(String error);
    }

    public PaymentManager(Context context, OnPaymentCompletedListener listener) {
        this.context = context;
        this.firebaseHelper = FirebaseHelper.getInstance();
        this.listener = listener;
    }

    public void showPaymentDialog(final Booking booking) {
        View dialogView = LayoutInflater.from(context)
                .inflate(R.layout.dialog_payment_confirmation, null);
        
        TextView fareAmount = dialogView.findViewById(R.id.fareAmount);
        Button confirmButton = dialogView.findViewById(R.id.confirmButton);

        // Calculate fare based on distance
        double fare = calculateFare(booking);
        fareAmount.setText(String.format("₱%.2f", fare));

        AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.DialogTheme);
        builder.setView(dialogView);
        builder.setCancelable(false);

        final Dialog dialog = builder.create();
        dialog.show();

        confirmButton.setOnClickListener(v -> {
            processPayment(booking.getUserId(), booking.getBookingId(), fare, new PaymentCallback() {
                @Override
                public void onPaymentSuccess(Payment payment) {
                    listener.onPaymentCompleted(booking);
                    dialog.dismiss();
                }

                @Override
                public void onPaymentFailed(String error) {
                    // Handle payment failure
                    dialog.dismiss();
                }
            });
        });
    }

    private double calculateFare(Booking booking) {
        // Get distance between pickup and dropoff
        float[] results = new float[1];
        android.location.Location.distanceBetween(
                booking.getPickup().getLatitude(), booking.getPickup().getLongitude(),
                booking.getDropoff().getLatitude(), booking.getDropoff().getLongitude(),
                results
        );

        double distanceKm = results[0] / 1000.0; // Convert meters to kilometers

        // Base fare + per kilometer rate
        double baseFare = 50.0; // ₱50 base fare
        double perKmRate = 15.0; // ₱15 per kilometer

        return baseFare + (distanceKm * perKmRate);
    }

    public void processPayment(String userId, String bookingId, double amount, PaymentCallback callback) {
        // Create a new payment record
        Payment payment = new Payment();
        payment.setUserId(userId);
        payment.setBookingId(bookingId);
        payment.setAmount(amount);
        payment.setTimestamp(System.currentTimeMillis());
        payment.setStatus("PENDING");

        // Save payment to Firebase
        String paymentId = firebaseHelper.getPaymentsReference().push().getKey();
        if (paymentId != null) {
            firebaseHelper.getPaymentsReference().child(paymentId).setValue(payment)
                    .addOnSuccessListener(aVoid -> {
                        payment.setPaymentId(paymentId);
                        payment.setStatus("COMPLETED");
                        firebaseHelper.getPaymentsReference().child(paymentId).setValue(payment);
                        callback.onPaymentSuccess(payment);
                    })
                    .addOnFailureListener(e -> callback.onPaymentFailed(e.getMessage()));
        } else {
            callback.onPaymentFailed("Failed to generate payment ID");
        }
    }

    public double getTotalSpent(String userId) {
        return firebaseHelper.getTotalPayments(userId);
    }

    public List<Payment> getPaymentHistory(String userId) {
        // This would need to be implemented in FirebaseHelper
        // For now, we'll return an empty list
        return new java.util.ArrayList<>();
    }
} 