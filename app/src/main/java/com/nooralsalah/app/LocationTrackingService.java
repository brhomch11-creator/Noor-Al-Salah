package com.nooralsalah.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;

public class LocationTrackingService extends Service {
    private static final String CHANNEL_ID = "noor_location_tracking";
    private static final int NOTIFICATION_ID = 2;
    private LocationManager locationManager;
    private LocationListener listener;

    public static void start(Context context) {
        Intent intent = new Intent(context, LocationTrackingService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent);
        else context.startService(intent);
    }

    @Override public void onCreate() {
        super.onCreate();
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        createChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        Notification notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle("نور الصلاة")
                    .setContentText("تحديث موقعك والقبلة في الخلفية")
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setOngoing(true).build();
        } else {
            notification = new Notification.Builder(this)
                    .setContentTitle("نور الصلاة")
                    .setContentText("تحديث موقعك والقبلة في الخلفية")
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setOngoing(true).build();
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else startForeground(NOTIFICATION_ID, notification);
        beginLocationUpdates();
        return START_STICKY;
    }

    private void beginLocationUpdates() {
        if (locationManager == null) return;
        boolean fine = checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!fine && !coarse) { stopSelf(); return; }
        if (listener == null) listener = new LocationListener() {
            @Override public void onLocationChanged(Location location) { saveLocation(location); }
            @Override public void onProviderEnabled(String provider) { }
            @Override public void onProviderDisabled(String provider) { }
        };
        try {
            String provider = fine ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
            Location last = locationManager.getLastKnownLocation(provider);
            if (last != null) saveLocation(last);
            locationManager.removeUpdates(listener);
            locationManager.requestLocationUpdates(provider, 10000L, 10f, listener, Looper.getMainLooper());
        } catch (SecurityException | IllegalArgumentException e) { stopSelf(); }
    }

    private void saveLocation(Location location) {
        getSharedPreferences("NoorSettings", MODE_PRIVATE).edit()
                .putFloat("schedule_lat", (float) location.getLatitude())
                .putFloat("schedule_lon", (float) location.getLongitude())
                .putFloat("last_location_accuracy", location.getAccuracy())
                .putLong("last_location_time", location.getTime()).apply();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "تحديث الموقع في الخلفية", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("إشعار دائم أثناء تحديث موقعك");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override public void onDestroy() {
        if (locationManager != null && listener != null) {
            try { locationManager.removeUpdates(listener); } catch (SecurityException ignored) { }
        }
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}