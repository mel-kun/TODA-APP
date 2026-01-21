package com.example.tvrbooking.utils;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.example.tvrbooking.R;
import com.example.tvrbooking.helpers.FirebaseHelper;
import com.example.tvrbooking.models.Booking;
import com.example.tvrbooking.services.LocationService;
import com.google.android.gms.maps.model.LatLng;

public class TripManager {
    private Context context;
    private View tripStatusView;
    private TextView statusTextView;
    private TextView etaText;
    private Button actionButton;
    private Button navigationButton;
    private boolean isDriver;
    private TripStatusListener listener;
    private FirebaseHelper firebaseHelper;
    private String currentBookingId;
    private Booking currentBooking;
    private NotificationHelper notificationHelper;
    private LatLng currentLocation;

    public interface TripStatusListener {
        void onTripStatusChanged(String status);
        void onTripCompleted();
    }

    public TripManager(Context context, View tripStatusView, boolean isDriver, TripStatusListener listener) {
        this.context = context;
        this.tripStatusView = tripStatusView;
        this.isDriver = isDriver;
        this.listener = listener;
        this.firebaseHelper = FirebaseHelper.getInstance();
        this.notificationHelper = new NotificationHelper(context);

        // Initialize views
        if (tripStatusView != null) {
            statusTextView = tripStatusView.findViewById(R.id.status_text_view);
            etaText = tripStatusView.findViewById(R.id.eta_text);
            actionButton = tripStatusView.findViewById(R.id.action_button);
            navigationButton = tripStatusView.findViewById(R.id.navigation_button);
            setupNavigationButton();
        }
    }

    private void setupNavigationButton() {
        if (navigationButton != null) {
            navigationButton.setOnClickListener(v -> {
                if (currentBooking != null) {
                    double lat = isDriver ? currentBooking.getPickup().getLatitude() : currentBooking.getDropoff().getLatitude();
                    double lng = isDriver ? currentBooking.getPickup().getLongitude() : currentBooking.getDropoff().getLongitude();
                    
                    Uri gmmIntentUri = Uri.parse("google.navigation:q=" + lat + "," + lng);
                    Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                    mapIntent.setPackage("com.google.android.apps.maps");
                    context.startActivity(mapIntent);
                }
            });
        }
    }

    public void startTrip(String bookingId) {
        this.currentBookingId = bookingId;
        this.currentBooking = firebaseHelper.getBookingById(bookingId);
        updateTripStatus("STARTED");
    }

    public void completeTrip() {
        updateTripStatus("COMPLETED");
    }

    public void cancelTrip() {
        updateTripStatus("CANCELLED");
    }

    private void updateTripStatus(String status) {
        if (currentBookingId != null) {
            firebaseHelper.updateBookingStatus(currentBookingId, status, null, null, null);
            
            if (statusTextView != null) {
                statusTextView.setText("Status: " + status);
            }
            
            if (listener != null) {
                listener.onTripStatusChanged(status);
                
                if (status.equals("COMPLETED")) {
                    listener.onTripCompleted();
                }
            }
        }
    }

    public void updateETA(int minutes) {
        if (etaText != null) {
            etaText.setText(String.format("%d minutes", minutes));
        }
    }

    public void cleanup() {
        context.stopService(new Intent(context, LocationService.class));
    }
} 