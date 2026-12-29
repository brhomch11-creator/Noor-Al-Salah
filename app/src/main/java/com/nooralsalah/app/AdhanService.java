package com.nooralsalah.app;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

public class AdhanService extends Service {
    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private static final String CHANNEL_ID = "noor_adhan";
    private static final int NOTIFICATION_ID = 1;
    private static final String ACTION_STOP = "com.nooralsalah.app.ACTION_STOP_ADHAN";
    private static final String ACTION_MUTE = "com.nooralsalah.app.ACTION_MUTE_ADHAN";
    private boolean muted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        // Notification controls are handled before the normal playback path.
        if (ACTION_STOP.equals(action)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_MUTE.equals(action)) {
            muted = true;
            if (player != null) {
                player.setVolume(0f, 0f);
            }
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.notify(NOTIFICATION_ID, buildNotification(
                        AppLanguage.text(this, "تم كتم صوت الأذان", "Adhan muted")));
            }
            return START_NOT_STICKY;
        }

        String type = intent != null ? intent.getStringExtra("type") : "normal";
        if (type == null) type = "normal";

        stopPlayer();
        muted = false;

        startForeground(NOTIFICATION_ID, buildNotification(
                AppLanguage.text(this, "حان وقت الصلاة", "It is time to pray")));

        PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "NoorAlSalah:AdhanWakeLock");
        wakeLock.acquire(10 * 60 * 1000L);

        int sound = type.equals("fajr")
                ? getResources().getIdentifier("fajr", "raw", getPackageName())
                : getResources().getIdentifier("azan", "raw", getPackageName());
        if (sound == 0) {
            stopSelf();
            return START_NOT_STICKY;
        }

        player = MediaPlayer.create(this, sound);
        if (player == null) {
            stopSelf();
            return START_NOT_STICKY;
        }

        int volume = getSharedPreferences("NoorSettings", MODE_PRIVATE)
                .getInt("adhan_volume", 80);
        float level = Math.max(0, Math.min(100, volume)) / 100f;
        player.setVolume(level, level);
        player.setOnCompletionListener(mp -> stopSelf());
        player.start();
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String message) {
        Intent stopIntent = new Intent(this, AdhanService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPendingIntent = PendingIntent.getService(
                this, 101, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent muteIntent = new Intent(this, AdhanService.class);
        muteIntent.setAction(ACTION_MUTE);
        PendingIntent mutePendingIntent = PendingIntent.getService(
                this, 102, muteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }

        builder.setContentTitle(AppLanguage.text(this, "نور الصلاة", "Noor Prayer"))
                .setContentText(message)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_media_pause,
                        AppLanguage.text(this, "إيقاف الأذان", "Stop adhan"),
                        stopPendingIntent).build())
                .addAction(new Notification.Action.Builder(
                        android.R.drawable.ic_lock_silent_mode,
                        AppLanguage.text(this, "كتم الصوت", "Mute"),
                        mutePendingIntent).build());

        return builder.build();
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
                    CHANNEL_ID,
                    AppLanguage.text(this, "تنبيهات الأذان", "Adhan alerts"),
                    NotificationManager.IMPORTANCE_HIGH);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override
    public void onDestroy() {
        stopPlayer();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
