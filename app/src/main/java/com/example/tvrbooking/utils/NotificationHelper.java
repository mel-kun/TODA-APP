package com.example.tvrbooking.utils;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;

import com.example.tvrbooking.R;
import com.example.tvrbooking.BookRideActivity;
import com.example.tvrbooking.DriverModeActivity;

public class NotificationHelper {
    private static final String CHANNEL_ID = "TVRBooking_Channel";
    private static final int NOTIFICATION_ID = 1;
    
    private Context context;
    private NotificationManager notificationManager;

    public NotificationHelper(Context context) {
        this.context = context;
        this.notificationManager = (NotificationManager) 
                context.getSystemService(Context.NOTIFICATION_SERVICE);
        createNotificationChannel();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "TVR Booking Notifications",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Notifications for booking updates");
            notificationManager.createNotificationChannel(channel);
        }
    }

    public void showTripNotification(String title, String message, boolean isDriver, String username) {
        Intent intent = new Intent(context, isDriver ? DriverModeActivity.class : BookRideActivity.class);
        intent.putExtra("username", username);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent pendingIntent = PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        notificationManager.notify(NOTIFICATION_ID, builder.build());
    }

    public void showDriverArrivingNotification(String driverName, int estimatedMinutes) {
        String message = String.format("%s is arriving in %d minutes", driverName, estimatedMinutes);
        showTripNotification("Driver Arriving", message, false, null);
    }

    public void showDriverArrivedNotification(String driverName) {
        String message = String.format("%s has arrived at your location", driverName);
        showTripNotification("Driver Arrived", message, false, null);
    }

    public void showTripStartedNotification() {
        showTripNotification("Trip Started", "Your trip has begun", false, null);
    }

    public void showTripCompletedNotification() {
        showTripNotification("Trip Completed", "Thank you for riding with us", false, null);
    }

    public void showNewBookingNotification(String passengerName) {
        String message = String.format("New booking request from %s", passengerName);
        showTripNotification("New Booking", message, true, null);
    }
} 