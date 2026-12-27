package com.nooralsalah.app;
import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
public class LocationRefreshReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  LocationRefreshScheduler.schedule(c);
  boolean allowed=c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED||c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED;
  boolean background=Build.VERSION.SDK_INT<29||c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)==PackageManager.PERMISSION_GRANTED;
  if(allowed&&background)try{LocationTrackingService.start(c);}catch(RuntimeException ignored){}
 }
}