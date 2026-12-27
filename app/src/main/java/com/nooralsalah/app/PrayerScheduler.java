package com.nooralsalah.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

public class PrayerScheduler {

    public static boolean schedule(Context context, String key, String type, long timeMillis) {
        if (timeMillis <= System.currentTimeMillis()) return false;

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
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
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pendingIntent);
        }
        return true;
    }

    public static void cancelAll(Context context) {
        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) return;

        Calendar day = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        day.add(Calendar.DAY_OF_YEAR, -2);
        SimpleDateFormat format = new SimpleDateFormat("yyyy_MM_dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));

        String[] prayers = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        for (int d = 0; d < 12; d++) {
            String date = format.format(day.getTime());
            for (String prayer : prayers) {
                Intent intent = new Intent(context, PrayerAlarmReceiver.class);
                int requestCode = (prayer + "_" + date).hashCode();
                PendingIntent pending = PendingIntent.getBroadcast(
                        context, requestCode, intent,
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pending != null) {
                    alarmManager.cancel(pending);
                    pending.cancel();
                }
            }
            day.add(Calendar.DAY_OF_YEAR, 1);
        }
    }
}