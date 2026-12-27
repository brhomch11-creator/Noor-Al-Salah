package com.nooralsalah.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class PrayerScheduler {

    public static boolean schedule(Context context, String key, String type, long timeMillis) {
        if (timeMillis <= System.currentTimeMillis()) return false;
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !alarmManager.canScheduleExactAlarms()) return false;

        Intent intent = new Intent(context, PrayerAlarmReceiver.class);
        intent.putExtra("type", "fajr".equals(type) ? "fajr" : "normal");
        int requestCode = key.hashCode();
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
        }

        context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE)
                .edit().putString("alarm_" + key, ("fajr".equals(type) ? "fajr" : "normal")
                        + "|" + timeMillis).apply();
        return true;
    }

    public static void cancelAll(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        for (String prefKey : all.keySet()) {
            if (!prefKey.startsWith("alarm_")) continue;
            String key = prefKey.substring(6);
            Intent intent = new Intent(context, PrayerAlarmReceiver.class);
            PendingIntent pending = PendingIntent.getBroadcast(
                    context, key.hashCode(), intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pending != null) {
                alarmManager.cancel(pending);
                pending.cancel();
            }
        }
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : all.keySet()) {
            if (key.startsWith("alarm_")) editor.remove(key);
        }
        editor.apply();
    }

    public static void restoreAfterBoot(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            if (!entry.getKey().startsWith("alarm_") || !(entry.getValue() instanceof String)) continue;
            String[] parts = ((String) entry.getValue()).split("\\|");
            if (parts.length != 2) continue;
            try {
                schedule(context, entry.getKey().substring(6), parts[0], Long.parseLong(parts[1]));
            } catch (Exception ignored) { }
        }
    }
}