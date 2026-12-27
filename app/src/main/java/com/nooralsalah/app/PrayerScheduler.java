package com.nooralsalah.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class PrayerScheduler {
    public static boolean schedule(Context context, String key, String type, long timeMillis) {
        if (timeMillis <= System.currentTimeMillis()) return false;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms())) return false;
        Intent intent = new Intent(context, PrayerAlarmReceiver.class);
        intent.putExtra("type", "fajr".equals(type) ? "fajr" : "normal");
        PendingIntent pi = PendingIntent.getBroadcast(context, key.hashCode(), intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeMillis, pi);
        else am.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pi);
        context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE).edit()
                .putString("alarm_" + key, ("fajr".equals(type) ? "fajr" : "normal") + "|" + timeMillis).apply();
        return true;
    }

    public static void saveLocation(Context context, double lat, double lon, String zone) {
        context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE).edit()
                .putFloat("schedule_lat", (float) lat).putFloat("schedule_lon", (float) lon)
                .putString("schedule_zone", zone).putBoolean("auto_refresh_enabled", true).apply();
        scheduleDailyRefresh(context);
    }

    public static void scheduleDailyRefresh(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("auto_refresh_enabled", false)) return;
        String zone = prefs.getString("schedule_zone", TimeZone.getDefault().getID());
        TimeZone tz = TimeZone.getTimeZone(zone);
        Calendar next = Calendar.getInstance(tz);
        next.set(Calendar.HOUR_OF_DAY, 2);
        next.set(Calendar.MINUTE, 15);
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DAY_OF_YEAR, 1);
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent intent = new Intent(context, PrayerRefreshReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, 74021, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
        else am.set(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
    }

    public static void refreshFromStoredLocation(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        if (!prefs.getBoolean("auto_refresh_enabled", false)) return;
        double lat = prefs.getFloat("schedule_lat", 0f);
        double lon = prefs.getFloat("schedule_lon", 0f);
        String zone = prefs.getString("schedule_zone", TimeZone.getDefault().getID());
        if (Math.abs(lat) < 0.0001 && Math.abs(lon) < 0.0001) return;
        cancelAll(context);
        String[] keys = {"fajr", "dhuhr", "asr", "maghrib", "isha"};
        for (int offset = 0; offset < 7; offset++) {
            Calendar date = Calendar.getInstance(TimeZone.getTimeZone(zone), Locale.US);
            date.add(Calendar.DAY_OF_YEAR, offset);
            int y = date.get(Calendar.YEAR), m = date.get(Calendar.MONTH) + 1, d = date.get(Calendar.DAY_OF_MONTH);
            double[] times = PrayerTimesCalculator.calculate(y, m, d, lat, lon, zone);
            String dateKey = String.format(Locale.US, "%04d_%02d_%02d", y, m, d);
            for (int i = 0; i < keys.length; i++) {
                long when = PrayerTimesCalculator.toEpoch(y, m, d, times[i], zone);
                schedule(context, keys[i] + "_" + dateKey, "fajr".equals(keys[i]) ? "fajr" : "normal", when);
            }
        }
        scheduleDailyRefresh(context);
    }

    public static void cancelAll(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        Map<String, ?> all = prefs.getAll();
        for (String prefKey : all.keySet()) {
            if (!prefKey.startsWith("alarm_")) continue;
            String key = prefKey.substring(6);
            PendingIntent pi = PendingIntent.getBroadcast(context, key.hashCode(),
                    new Intent(context, PrayerAlarmReceiver.class),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) { am.cancel(pi); pi.cancel(); }
        }
        SharedPreferences.Editor edit = prefs.edit();
        for (String key : all.keySet()) if (key.startsWith("alarm_")) edit.remove(key);
        edit.apply();
    }

    public static void restoreAfterBoot(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        if (prefs.getBoolean("auto_refresh_enabled", false)) refreshFromStoredLocation(context);
        else {
            Map<String, ?> all = prefs.getAll();
            for (Map.Entry<String, ?> e : all.entrySet()) {
                if (!e.getKey().startsWith("alarm_") || !(e.getValue() instanceof String)) continue;
                String[] parts = ((String)e.getValue()).split("\\|");
                if (parts.length == 2) try { schedule(context, e.getKey().substring(6), parts[0], Long.parseLong(parts[1])); } catch (Exception ignored) {}
            }
        }
    }
}