package com.nooralsalah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class PrayerAlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String type = intent != null ? intent.getStringExtra("type") : "normal";
        if (type == null) type = "normal";

        android.content.SharedPreferences prefs =
                context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("adhan_enabled", true)) return;
        if ("fajr".equals(type) && !prefs.getBoolean("fajr_enabled", true)) return;

        Intent serviceIntent = new Intent(context, AdhanService.class);
        serviceIntent.putExtra("type", type);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }
}