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
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.Surface;
import android.webkit.GeolocationPermissions;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Looper;

public class MainActivity extends Activity implements SensorEventListener {
    private static volatile MainActivity activeInstance;
    public static void deliverLocationFromService(Location location) {
        MainActivity activity = activeInstance;
        if (activity != null) activity.runOnUiThread(() -> activity.sendNativeLocation(location));
    }
    public static void deliverLocationErrorFromService(String message) {
        MainActivity activity = activeInstance;
        if (activity != null) activity.runOnUiThread(() -> activity.sendNativeLocationError(message));
    }
    private SensorManager sensorManager;
    private Sensor rotationSensor;
    private boolean compassActive = false;
    private boolean compassRequested = false;
    private final float[] rotationMatrix = new float[9];
    private final float[] adjustedRotationMatrix = new float[9];
    private final float[] orientationAngles = new float[3];
    private WebView webView;
    private boolean pageLoaded = false;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private LocationManager locationManager;
    private LocationListener nativeLocationListener;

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
        activeInstance = this;
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (sensorManager != null) rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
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
                if (hasLocationPermission()) {
                    callback.invoke(origin, true, false);
                } else {
                    pendingGeoOrigin = origin;
                    pendingGeoCallback = callback;
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, 102);
                }
            }
        });

        // لا نحمّل صفحة WebView قبل حسم إذن الموقع.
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
        public void saveAppLanguage(String language) {
            if (!"ar".equals(language) && !"en".equals(language) && !"auto".equals(language)) return;
            getSharedPreferences("NoorSettings", MODE_PRIVATE).edit()
                    .putString("app_language", language).apply();
        }

        @JavascriptInterface
        public void startNativeLocation() {
            runOnUiThread(() -> {
                if (!hasLocationPermission()) {
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, 103);
                    return;
                }
                LocationRefreshScheduler.schedule(MainActivity.this);
                LocationTrackingService.start(MainActivity.this);
            });
        }

        @JavascriptInterface
        public String getSavedLocation() {
            android.content.SharedPreferences p =
                    getSharedPreferences("NoorSettings", MODE_PRIVATE);
            if (!p.contains("schedule_lat") || !p.contains("schedule_lon")) return "";
            return "{\"lat\":" + p.getFloat("schedule_lat", 0f)
                    + ",\"lon\":" + p.getFloat("schedule_lon", 0f)
                    + ",\"accuracy\":" + p.getFloat("last_location_accuracy", 0f) + "}";
        }

        @JavascriptInterface
        public boolean startNativeCompass() {
            if (sensorManager == null || rotationSensor == null) return false;
            compassRequested = true;
            runOnUiThread(() -> {
                if (!compassActive) {
                    compassActive = sensorManager.registerListener(
                            MainActivity.this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
                }
            });
            return true;
        }

        @JavascriptInterface
        public float getMagneticDeclination(double latitude, double longitude) {
            GeomagneticField field = new GeomagneticField(
                    (float) latitude, (float) longitude, 0f, System.currentTimeMillis());
            return field.getDeclination();
        }

        @JavascriptInterface
        public void savePrayerLocation(double latitude, double longitude, String timezone) {
            PrayerScheduler.saveLocation(MainActivity.this, latitude, longitude, timezone);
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
        if (requestCode == 100 || requestCode == 102 || requestCode == 103) {
            boolean granted = hasLocationPermission();
            if (pendingGeoCallback != null) {
                pendingGeoCallback.invoke(
                        pendingGeoOrigin, granted, false);
                pendingGeoCallback = null;
                pendingGeoOrigin = null;
            }
            if (requestCode == 103 && granted) {
                LocationRefreshScheduler.schedule(this);
                LocationTrackingService.start(this);
            }
            if (requestCode == 100) {
                requestNotificationPermissionIfNeeded();
                loadAppPage();
            }
        }
    }

    private void startNativeLocationUpdates() {
        if (locationManager == null) {
            sendNativeLocationError("خدمة الموقع غير متاحة على الهاتف.");
            return;
        }
        try {
            Location last = null;
            try { last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER); }
            catch (SecurityException ignored) { }
            if (last != null) sendNativeLocation(last);

            if (nativeLocationListener == null) {
                nativeLocationListener = new LocationListener() {
                    @Override public void onLocationChanged(Location location) {
                        sendNativeLocation(location);
                    }
                    @Override public void onProviderEnabled(String provider) { }
                    @Override public void onProviderDisabled(String provider) {
                        sendNativeLocationError("فعّل GPS من إعدادات الهاتف.");
                    }
                };
            }
            locationManager.removeUpdates(nativeLocationListener);
            locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER, 5000L, 5f,
                    nativeLocationListener, Looper.getMainLooper());
            if (last == null) sendNativeLocationError("جارٍ انتظار إشارة GPS...");
        } catch (SecurityException e) {
            sendNativeLocationError("إذن الموقع غير ممنوح لأندرويد.");
        } catch (IllegalArgumentException e) {
            sendNativeLocationError("خدمة GPS غير متاحة. تحقق من تشغيل الموقع.");
        }
    }

    private void sendNativeLocation(Location location) {
        if (webView == null || location == null) return;
        String js = "if(window.onNativeLocation)window.onNativeLocation("
                + location.getLatitude() + "," + location.getLongitude() + ","
                + location.getAccuracy() + ");";
        webView.evaluateJavascript(js, null);
    }

    private void sendNativeLocationError(String message) {
        if (webView == null) return;
        String safe = message.replace("\\", "\\\\").replace("'", "\\'");
        webView.evaluateJavascript(
                "if(window.onNativeLocationError)window.onNativeLocationError('" + safe + "');", null);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() != Sensor.TYPE_ROTATION_VECTOR || webView == null) return;
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int axisX = SensorManager.AXIS_X;
        int axisY = SensorManager.AXIS_Y;
        if (rotation == Surface.ROTATION_90) {
            axisX = SensorManager.AXIS_Y;
            axisY = SensorManager.AXIS_MINUS_X;
        } else if (rotation == Surface.ROTATION_180) {
            axisX = SensorManager.AXIS_MINUS_X;
            axisY = SensorManager.AXIS_MINUS_Y;
        } else if (rotation == Surface.ROTATION_270) {
            axisX = SensorManager.AXIS_MINUS_Y;
            axisY = SensorManager.AXIS_X;
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, adjustedRotationMatrix);
        SensorManager.getOrientation(adjustedRotationMatrix, orientationAngles);
        double heading = (Math.toDegrees(orientationAngles[0]) + 360.0) % 360.0;
        String script = "if(window.onNativeCompassHeading)window.onNativeCompassHeading(" + heading + ");";
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(script, null);
        });
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // دالة واحدة تجمع تحديث الصلاحيات وإعادة تشغيل البوصلة عند العودة للتطبيق.
    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.postDelayed(() ->
                    webView.evaluateJavascript("if(window.refreshAlarmPermission){refreshAlarmPermission();}", null),
                    500);
        }
        if (compassRequested && sensorManager != null && rotationSensor != null && !compassActive) {
            compassActive = sensorManager.registerListener(
                    this, rotationSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onDestroy() {
        if (activeInstance == this) activeInstance = null;
        super.onDestroy();
    }

    @Override
    protected void onPause() {
        if (sensorManager != null && compassActive) {
            sensorManager.unregisterListener(this);
            compassActive = false;
        }
        super.onPause();
    }
}