package com.example.tvrbooking.utils;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RatingBar;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.tvrbooking.R;
import com.example.tvrbooking.helpers.FirebaseHelper;
import com.example.tvrbooking.models.Booking;
import com.example.tvrbooking.models.Rating;

import java.util.List;

public class RatingManager {
    private Context context;
    private FirebaseHelper firebaseHelper;
    private OnRatingSubmittedListener listener;

    public interface OnRatingSubmittedListener {
        void onRatingSubmitted(float rating, String comment);
    }

    public interface RatingCallback {
        void onRatingSuccess(Rating rating);
        void onRatingFailed(String error);
    }

    public RatingManager(Context context, OnRatingSubmittedListener listener) {
        this.context = context;
        this.firebaseHelper = FirebaseHelper.getInstance();
        this.listener = listener;
    }

    public void showRatingDialog(final Booking booking) {
        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_trip_rating, null);
        
        final RatingBar ratingBar = dialogView.findViewById(R.id.ratingBar);
        final EditText commentInput = dialogView.findViewById(R.id.commentInput);
        Button submitButton = dialogView.findViewById(R.id.submitButton);

        AlertDialog.Builder builder = new AlertDialog.Builder(context, R.style.DialogTheme);
        builder.setView(dialogView);
        builder.setCancelable(false);

        final Dialog dialog = builder.create();
        dialog.show();

        submitButton.setOnClickListener(v -> {
            float rating = ratingBar.getRating();
            String comment = commentInput.getText().toString().trim();

            if (rating == 0) {
                Toast.makeText(context, "Please select a rating", Toast.LENGTH_SHORT).show();
                return;
            }

            submitRating(booking.getUserId(), booking.getBookingId(), booking.getDriverId(), 
                        rating, comment, new RatingCallback() {
                @Override
                public void onRatingSuccess(Rating rating) {
                    listener.onRatingSubmitted(rating.getRating(), rating.getComment());
                    dialog.dismiss();
                }

                @Override
                public void onRatingFailed(String error) {
                    Toast.makeText(context, "Rating submission failed: " + error, Toast.LENGTH_SHORT).show();
                    dialog.dismiss();
                }
            });
        });
    }

    public void submitRating(String userId, String bookingId, String driverId, 
                            float rating, String comment, RatingCallback callback) {
        // Create a new rating record
        Rating ratingObj = new Rating();
        ratingObj.setUserId(userId);
        ratingObj.setBookingId(bookingId);
        ratingObj.setDriverId(driverId);
        ratingObj.setRating(rating);
        ratingObj.setComment(comment);
        ratingObj.setTimestamp(System.currentTimeMillis());

        // Save rating to Firebase
        String ratingId = firebaseHelper.getRatingsReference().push().getKey();
        if (ratingId != null) {
            ratingObj.setRatingId(ratingId);
            firebaseHelper.getRatingsReference().child(ratingId).setValue(ratingObj)
                    .addOnSuccessListener(aVoid -> callback.onRatingSuccess(ratingObj))
                    .addOnFailureListener(e -> callback.onRatingFailed(e.getMessage()));
        } else {
            callback.onRatingFailed("Failed to generate rating ID");
        }
    }

    public float getAverageRating(String driverId) {
        // This would need to be implemented in FirebaseHelper
        // For now, we'll return a default value
        return 4.5f;
    }

    public List<Rating> getRatingHistory(String userId) {
        // This would need to be implemented in FirebaseHelper
        // For now, we'll return an empty list
        return new java.util.ArrayList<>();
    }
} 
