package com.nooralsalah.app;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
public final class LocationRefreshScheduler {
 private static final int REQUEST_CODE=7303;
 private static final long INTERVAL=3L*60L*60L*1000L;
 private LocationRefreshScheduler(){}
 public static void schedule(Context c){
  AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(a==null)return;
  PendingIntent p=pending(c);long when=System.currentTimeMillis()+INTERVAL;
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.M)a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,p);else a.set(AlarmManager.RTC_WAKEUP,when,p);
 }
 public static void cancel(Context c){AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(a!=null)a.cancel(pending(c));}
 private static PendingIntent pending(Context c){
  Intent i=new Intent(c,LocationRefreshReceiver.class);int f=PendingIntent.FLAG_UPDATE_CURRENT;
  if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.M)f|=PendingIntent.FLAG_IMMUTABLE;
  return PendingIntent.getBroadcast(c,REQUEST_CODE,i,f);
 }
}