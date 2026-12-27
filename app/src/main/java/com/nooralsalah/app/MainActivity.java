package com.nooralsalah.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.hardware.GeomagneticField;
import android.webkit.GeolocationPermissions;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;

public class MainActivity extends Activity {
    private WebView webView;
    private boolean pageLoaded = false;

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void loadAppPage() {
        if (webView != null && !pageLoaded) {
            pageLoaded = true;
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.addJavascriptInterface(new AndroidBridge(), "Android");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(
                    String origin, GeolocationPermissions.Callback callback) {
                boolean allowed = hasLocationPermission();
                callback.invoke(origin, allowed, false);
            }
        });

        // لا نحمّل صفحة WebView قبل حسم إذن الموقع، حتى لا تحفظ WebView رفضًا مبكرًا.
        if (Build.VERSION.SDK_INT >= 23 && !hasLocationPermission()) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            }, 100);
        } else {
            requestNotificationPermissionIfNeeded();
            loadAppPage();
        }
    }

    public class AndroidBridge {
        @JavascriptInterface
        public float getMagneticDeclination(double latitude, double longitude) {
            GeomagneticField field = new GeomagneticField(
                    (float) latitude,
                    (float) longitude,
                    0f,
                    System.currentTimeMillis());
            return field.getDeclination();
        }

        @JavascriptInterface
        public boolean schedulePrayer(String key, String type, long timeMillis) {
            return PrayerScheduler.schedule(MainActivity.this, key, type, timeMillis);
        }

        @JavascriptInterface
        public void saveAdhanSettings(boolean enabled, boolean fajr, int volume) {
            getSharedPreferences("NoorSettings", MODE_PRIVATE).edit()
                    .putBoolean("adhan_enabled", enabled)
                    .putBoolean("fajr_enabled", fajr)
                    .putInt("adhan_volume", Math.max(0, Math.min(100, volume)))
                    .apply();
        }

        @JavascriptInterface
        public void clearPrayerAlarms() {
            PrayerScheduler.cancelAll(MainActivity.this);
        }

        @JavascriptInterface
        public boolean hasExactAlarmPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.app.AlarmManager am =
                        (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                return am != null && am.canScheduleExactAlarms();
            }
            return true;
        }

        @JavascriptInterface
        public void requestExactAlarmPermission() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        !hasExactAlarmPermission()) {
                    Intent intent = new Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                }
            });
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 100) {
            // سواء اختار المستخدم الموقع الدقيق أو التقريبي، نتابع تشغيل التطبيق.
            requestNotificationPermissionIfNeeded();
            loadAppPage();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.postDelayed(() ->
                    webView.evaluateJavascript("if(window.refreshAlarmPermission){refreshAlarmPermission();}", null),
                    500);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}