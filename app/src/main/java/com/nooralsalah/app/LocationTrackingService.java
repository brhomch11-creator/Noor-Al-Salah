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
import android.os.IBinder;
import android.os.Looper;
public class LocationTrackingService extends Service {
 private static final String CHANNEL_ID="noor_location_refresh";
 private static final int NOTIFICATION_ID=2;
 private LocationManager locationManager;
 private LocationListener listener;
 private boolean finished=false;
 public static void start(Context context){
  Intent intent=new Intent(context,LocationTrackingService.class);
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)context.startForegroundService(intent);
  else context.startService(intent);
 }
 @Override public void onCreate(){super.onCreate();locationManager=(LocationManager)getSystemService(LOCATION_SERVICE);createChannel();}
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  Notification n;
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O)n=new Notification.Builder(this,CHANNEL_ID).setContentTitle("نور الصلاة").setContentText("تحديث قصير للموقع كل 3 ساعات").setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(false).build();
  else n=new Notification.Builder(this).setContentTitle("نور الصلاة").setContentText("تحديث قصير للموقع كل 3 ساعات").setSmallIcon(android.R.drawable.ic_menu_mylocation).setOngoing(false).build();
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.Q)startForeground(NOTIFICATION_ID,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);else startForeground(NOTIFICATION_ID,n);
  beginSingleLocationFix();return START_NOT_STICKY;
 }
 private void beginSingleLocationFix(){
  if(locationManager==null){finishService();return;}
  boolean fine=checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  boolean coarse=checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  if(!fine&&!coarse){finishService();return;}
  listener=new LocationListener(){
   @Override public void onLocationChanged(Location l){saveLocation(l);finishService();}
   @Override public void onProviderEnabled(String p){}
   @Override public void onProviderDisabled(String p){}
  };
  try{
   Location last=null;
   if(fine)try{last=locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);}catch(SecurityException ignored){}
   if(last==null)try{last=locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);}catch(SecurityException ignored){}
   if(last!=null&&System.currentTimeMillis()-last.getTime()<30*60*1000L){saveLocation(last);finishService();return;}
   String provider=fine&&locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)?LocationManager.GPS_PROVIDER:LocationManager.NETWORK_PROVIDER;
   locationManager.requestSingleUpdate(provider,listener,Looper.getMainLooper());
   new android.os.Handler(Looper.getMainLooper()).postDelayed(this::finishService,45000L);
  }catch(SecurityException|IllegalArgumentException e){finishService();}
 }
 private void saveLocation(Location l){
  getSharedPreferences("NoorSettings",MODE_PRIVATE).edit().putFloat("schedule_lat",(float)l.getLatitude()).putFloat("schedule_lon",(float)l.getLongitude()).putFloat("last_location_accuracy",l.getAccuracy()).putLong("last_location_time",l.getTime()).apply();
 }
 private void finishService(){
  if(finished)return;finished=true;
  if(locationManager!=null&&listener!=null)try{locationManager.removeUpdates(listener);}catch(SecurityException ignored){}
  stopForeground(true);stopSelf();
 }
 private void createChannel(){
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
   NotificationChannel c=new NotificationChannel(CHANNEL_ID,"تحديث الموقع الدوري",NotificationManager.IMPORTANCE_LOW);
   c.setDescription("إشعار مؤقت أثناء أخذ تحديث قصير للموقع");
   NotificationManager m=getSystemService(NotificationManager.class);if(m!=null)m.createNotificationChannel(c);
  }
 }
 @Override public void onDestroy(){if(locationManager!=null&&listener!=null)try{locationManager.removeUpdates(listener);}catch(SecurityException ignored){}super.onDestroy();}
 @Override public IBinder onBind(Intent intent){return null;}
}