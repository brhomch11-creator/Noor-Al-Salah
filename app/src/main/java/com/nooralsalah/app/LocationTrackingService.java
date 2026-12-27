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
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
public class LocationTrackingService extends Service {
 private static final String CHANNEL_ID="noor_location_refresh";
 private static final int NOTIFICATION_ID=2;
 private LocationManager locationManager;
 private LocationListener listener;
 private boolean finished=false;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable timeout=this::finishService;
 public static void start(Context c){
  Intent i=new Intent(c,LocationTrackingService.class);
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)c.startForegroundService(i);else c.startService(i);
 }
 @Override public void onCreate(){super.onCreate();locationManager=(LocationManager)getSystemService(LOCATION_SERVICE);createChannel();}
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  Notification n;
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)n=new Notification.Builder(this,CHANNEL_ID).setContentTitle(AppLanguage.text(this, "نور الصلاة", "Noor Prayer")).setContentText(AppLanguage.text(this, "تحديث قصير للموقع", "Brief location update")).setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(false).build();
  else n=new Notification.Builder(this).setContentTitle(AppLanguage.text(this, "نور الصلاة", "Noor Prayer")).setContentText(AppLanguage.text(this, "تحديث قصير للموقع", "Brief location update")).setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(false).build();
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)startForeground(NOTIFICATION_ID,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);else startForeground(NOTIFICATION_ID,n);
  beginLocationFix();return START_NOT_STICKY;
 }
 private void beginLocationFix(){
  if(locationManager==null){fail("خدمة الموقع غير متاحة.");return;}
  boolean fine=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  boolean coarse=checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  if(!fine&&!coarse){fail("إذن الموقع غير ممنوح.");return;}
  listener=new LocationListener(){
   @Override public void onLocationChanged(Location l){
    if(l==null)return;
    saveLocation(l);
    MainActivity.deliverLocationFromService(l);
    finishService();
   }
   @Override public void onProviderEnabled(String p){}
   @Override public void onProviderDisabled(String p){}
  };
  try{
   Location cached=null;
   if(fine)try{cached=locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);}catch(SecurityException ignored){}
   try{
    Location net=locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
    if(net!=null&&(cached==null||net.getTime()>cached.getTime()))cached=net;
   }catch(SecurityException ignored){}
   if(cached!=null&&System.currentTimeMillis()-cached.getTime()<30*60*1000L){
    saveLocation(cached);MainActivity.deliverLocationFromService(cached);
   }
   boolean requested=false;
   if(fine&&locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)){
    locationManager.requestSingleUpdate(LocationManager.GPS_PROVIDER,listener,Looper.getMainLooper());requested=true;
   }
   if(locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)){
    locationManager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER,listener,Looper.getMainLooper());requested=true;
   }
   if(!requested){fail("تعذر تحديد الموقع. فعّل GPS وخدمات الموقع.");return;}
   handler.postDelayed(timeout,45000L);
  }catch(SecurityException|IllegalArgumentException e){fail("تعذر الوصول إلى الموقع. تحقق من أذونات GPS.");}
 }
 private void saveLocation(Location l){
  getSharedPreferences("NoorSettings",MODE_PRIVATE).edit()
   .putFloat("schedule_lat",(float)l.getLatitude()).putFloat("schedule_lon",(float)l.getLongitude())
   .putFloat("last_location_accuracy",l.getAccuracy()).putLong("last_location_time",l.getTime()).apply();
 }
 private void fail(String message){MainActivity.deliverLocationErrorFromService(message);finishService();}
 private void finishService(){
  if(finished)return;finished=true;handler.removeCallbacks(timeout);
  if(locationManager!=null&&listener!=null)try{locationManager.removeUpdates(listener);}catch(SecurityException ignored){}
  stopForeground(true);stopSelf();
 }
 private void createChannel(){
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
   NotificationChannel c=new NotificationChannel(CHANNEL_ID,AppLanguage.text(this,"تحديث الموقع الدوري","Periodic location update"),NotificationManager.IMPORTANCE_LOW);
   NotificationManager m=getSystemService(NotificationManager.class);if(m!=null)m.createNotificationChannel(c);
  }
 }
 @Override public void onDestroy(){handler.removeCallbacks(timeout);if(locationManager!=null&&listener!=null)try{locationManager.removeUpdates(listener);}catch(SecurityException ignored){}super.onDestroy();}
 @Override public IBinder onBind(Intent intent){return null;}
}