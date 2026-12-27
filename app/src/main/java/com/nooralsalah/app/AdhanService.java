package com.nooralsalah.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

public class AdhanService extends Service {
    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private static final String CHANNEL_ID = "noor_adhan";

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String type = intent != null ? intent.getStringExtra("type") : "normal";
        if (type == null) type = "normal";

        Notification notification;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notification = new Notification.Builder(this, CHANNEL_ID)
                    .setContentTitle(AppLanguage.text(this, "نور الصلاة", "Noor Prayer"))
                    .setContentText(AppLanguage.text(this, "حان وقت الصلاة", "It is time to pray"))
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setOngoing(true).build();
        } else {
            notification = new Notification.Builder(this)
                    .setContentTitle(AppLanguage.text(this, "نور الصلاة", "Noor Prayer"))
                    .setContentText(AppLanguage.text(this, "حان وقت الصلاة", "It is time to pray"))
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setOngoing(true).build();
        }
        startForeground(1, notification);
        stopPlayer();

        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NoorAlSalah:AdhanWakeLock");
        wakeLock.acquire(10 * 60 * 1000L);

        int sound = type.equals("fajr")
                ? getResources().getIdentifier("fajr", "raw", getPackageName())
                : getResources().getIdentifier("azan", "raw", getPackageName());
        if (sound == 0) { stopSelf(); return START_NOT_STICKY; }

        player = MediaPlayer.create(this, sound);
        if (player == null) { stopSelf(); return START_NOT_STICKY; }

        int volume = getSharedPreferences("NoorSettings", MODE_PRIVATE)
                .getInt("adhan_volume", 80);
        float level = Math.max(0, Math.min(100, volume)) / 100f;
        player.setVolume(level, level);
        player.setOnCompletionListener(mp -> stopSelf());
        player.start();
        return START_NOT_STICKY;
    }

    private void stopPlayer() {
        if (player != null) {
            if (player.isPlaying()) player.stop();
            player.release();
            player = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            wakeLock = null;
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, AppLanguage.text(this, "تنبيهات الأذان", "Adhan alerts"), NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}