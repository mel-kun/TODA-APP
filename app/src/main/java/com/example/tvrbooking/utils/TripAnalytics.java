package com.example.tvrbooking.utils;

import android.content.Context;
import android.graphics.Color;

import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.example.tvrbooking.models.Booking;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.example.tvrbooking.helpers.FirebaseHelper;

public class TripAnalytics {
    private Context context;
    private FirebaseHelper firebaseHelper;

    public TripAnalytics(Context context) {
        this.context = context;
        this.firebaseHelper = FirebaseHelper.getInstance();
    }

    public static class AnalyticsSummary {
        public int totalTrips;
        public double totalSpent;
        public Map<String, Integer> monthlyTrips;
        public Map<String, Double> monthlySpending;
        public List<Booking> recentTrips;
    }

    public AnalyticsSummary getAnalytics(String userId) {
        AnalyticsSummary summary = new AnalyticsSummary();
        List<Booking> allTrips = firebaseHelper.getBookingHistory(userId);
        
        summary.totalTrips = allTrips.size();
        summary.totalSpent = calculateTotalSpent(userId);
        summary.monthlyTrips = calculateMonthlyTrips(allTrips);
        summary.monthlySpending = calculateMonthlySpending(userId);
        summary.recentTrips = getRecentTrips(allTrips, 5);
        
        return summary;
    }

    private double calculateTotalSpent(String userId) {
        return firebaseHelper.getTotalPayments(userId);
    }

    private Map<String, Integer> calculateMonthlyTrips(List<Booking> trips) {
        Map<String, Integer> monthlyTrips = new HashMap<>();
        Calendar cal = Calendar.getInstance();

        for (Booking trip : trips) {
            cal.setTimeInMillis(trip.getTimestamp());
            String monthYear = String.format("%02d/%d", 
                    cal.get(Calendar.MONTH) + 1, 
                    cal.get(Calendar.YEAR));
            
            monthlyTrips.put(monthYear, 
                    monthlyTrips.getOrDefault(monthYear, 0) + 1);
        }

        return monthlyTrips;
    }

    private Map<String, Double> calculateMonthlySpending(String userId) {
        return firebaseHelper.getMonthlyPayments(userId);
    }

    private List<Booking> getRecentTrips(List<Booking> allTrips, int limit) {
        return allTrips.subList(0, Math.min(limit, allTrips.size()));
    }

    public BarData getMonthlyChartData(Map<String, Double> monthlySpending) {
        List<BarEntry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int index = 0;

        for (Map.Entry<String, Double> entry : monthlySpending.entrySet()) {
            entries.add(new BarEntry(index, entry.getValue().floatValue()));
            labels.add(entry.getKey());
            index++;
        }

        BarDataSet dataSet = new BarDataSet(entries, "Monthly Spending");
        dataSet.setColor(Color.parseColor("#87CEEB"));
        dataSet.setValueTextColor(Color.WHITE);

        BarData barData = new BarData(dataSet);
        barData.setValueTextSize(12f);
        
        return barData;
    }
} 