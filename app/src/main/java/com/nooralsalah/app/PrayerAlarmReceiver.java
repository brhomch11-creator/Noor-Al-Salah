
package com.nooralsalah.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class PrayerAlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {

        String type = intent != null
                ? intent.getStringExtra("type")
                : "normal";

        Intent serviceIntent =
                new Intent(context, AdhanService.class);

        serviceIntent.putExtra("type", type);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent);
        } else {
            context.startService(serviceIntent);
        }
    }
}

