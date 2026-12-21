package com.my.newproject59;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.*;

public final class DeckReminder extends BroadcastReceiver {
 static final String ACTION="com.my.newproject59.DECK_REMINDER", CH="playdeck_reminder";
 static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("deck_habits",0);}
 static void visit(Context c,String id,String name){Calendar now=Calendar.getInstance();int hour=now.get(Calendar.HOUR_OF_DAY);android.content.SharedPreferences p=prefs(c);p.edit().putString("lastId",id).putString("lastName",name).putLong("lastPlay",System.currentTimeMillis()).putInt("h"+hour,p.getInt("h"+hour,0)+1).apply();schedule(c);}
 static PendingIntent pi(Context c){return PendingIntent.getBroadcast(c,74,new Intent(c,DeckReminder.class).setAction(ACTION),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 static void schedule(Context c){AlarmManager mgr=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(mgr==null)return;mgr.cancel(pi(c));android.content.SharedPreferences p=prefs(c);if(!p.getBoolean("enabled",false)||!p.contains("lastId"))return;
  int best=18,max=0;for(int h=9;h<=20;h++){int n=p.getInt("h"+h,0);if(n>max){max=n;best=h;}}Calendar next=Calendar.getInstance();next.set(Calendar.HOUR_OF_DAY,best);next.set(Calendar.MINUTE,0);next.set(Calendar.SECOND,0);next.set(Calendar.MILLISECOND,0);if(next.getTimeInMillis()<=System.currentTimeMillis()+7200000)next.add(Calendar.DAY_OF_YEAR,1);mgr.setWindow(AlarmManager.RTC_WAKEUP,next.getTimeInMillis(),3600000,pi(c));}
 static void enable(Context c,boolean enabled){prefs(c).edit().putBoolean("enabled",enabled).apply();schedule(c);}
 public void onReceive(Context c,Intent i){String action=i.getAction();if(!ACTION.equals(action)){schedule(c);return;}android.content.SharedPreferences p=prefs(c);if(!p.getBoolean("enabled",false))return;long now=System.currentTimeMillis();int h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);String id=p.getString("lastId","");if(h>=9&&h<22&&now-p.getLong("lastPlay",0)>12*3600000L&&now-p.getLong("lastNotice",0)>20*3600000L&&id.matches("[a-z]{2,10}")&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")==PackageManager.PERMISSION_GRANTED)){
  NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm!=null&&nm.areNotificationsEnabled()){nm.createNotificationChannel(new NotificationChannel(CH,"Game reminders",NotificationManager.IMPORTANCE_DEFAULT));Intent open=new Intent(c,DeckLinkActivity.class).setData(android.net.Uri.parse("playdeck://play/"+id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);String name=p.getString("lastName","your favorite game");Notification n=new Notification.Builder(c,CH).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("Ready for a gaming break?").setContentText("Continue "+name+" whenever you're free.").setContentIntent(PendingIntent.getActivity(c,75,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build();nm.notify(74,n);p.edit().putLong("lastNotice",now).apply();}}
  schedule(c);
 }
}
