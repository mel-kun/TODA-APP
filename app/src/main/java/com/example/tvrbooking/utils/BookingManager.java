import android.content.Context;
import android.os.Looper;
import com.example.tvrbooking.models.Booking;
import com.example.tvrbooking.helpers.FirebaseHelper;

import java.util.List;
import android.os.Handler;

public class BookingManager {
    private Context context;
    private FirebaseHelper firebaseHelper;
    private Handler handler;
    private static final long DRIVER_SEARCH_TIMEOUT = 30000; // 30 seconds

    public interface BookingCallback {
        void onDriverFound(String driverId, String driverName, String plateNumber);
        void onDriverArrived();
        void onTripStarted();
        void onTripCompleted();
        void onBookingCancelled();
        void onDriverNotFound();
    }

    public BookingManager(Context context) {
        this.context = context;
        this.firebaseHelper = FirebaseHelper.getInstance();
        this.handler = new Handler(Looper.getMainLooper());
    }

    public void findDriver(String bookingId, BookingCallback callback) {
        new Thread(() -> {
            long startTime = System.currentTimeMillis();
            boolean driverFound = false;

            while (System.currentTimeMillis() - startTime < DRIVER_SEARCH_TIMEOUT) {
                List<String> availableDrivers = firebaseHelper.getAvailableDrivers();

                for (String driverId : availableDrivers) {
                    // Simulate driver accepting booking
                    if (Math.random() < 0.3) { // 30% chance of accepting
                        String driverName = firebaseHelper.getFullName(driverId);
                        String plateNumber = firebaseHelper.getPlateNumber(driverId);

                        firebaseHelper.updateBookingStatus(bookingId, "ACCEPTED",
                                driverId, driverName, plateNumber);
                        
                        driverFound = true;
                        handler.post(() -> callback.onDriverFound(driverId, driverName, plateNumber));
                        break;
                    }
                }

                if (driverFound) break;

                try {
                    Thread.sleep(5000); // Check every 5 seconds
                } catch (InterruptedException e) {
                    break;
                }
            }

            if (!driverFound) {
                handler.post(callback::onDriverNotFound);
            }
        }).start();
    }

    public void monitorBookingStatus(String bookingId, BookingCallback callback) {
        final Runnable statusChecker = new Runnable() {
            @Override
            public void run() {
                Booking booking = firebaseHelper.getBookingById(bookingId);
                if (booking != null) {
                    switch (booking.getStatus()) {
                        case "ARRIVED":
                            callback.onDriverArrived();
                            break;
                        case "STARTED":
                            callback.onTripStarted();
                            break;
                        case "COMPLETED":
                            callback.onTripCompleted();
                            break;
                        case "CANCELLED":
                            callback.onBookingCancelled();
                            break;
                    }

                    if (!booking.getStatus().equals("COMPLETED") &&
                            !booking.getStatus().equals("CANCELLED")) {
                        handler.postDelayed(this, 5000);  //Use this.
                    }
                }
            }
        };
        handler.postDelayed(statusChecker, 5000);
    }
}