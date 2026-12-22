package com.my.newproject59;
import android.content.*;
import android.net.Uri;
import android.os.*;
import java.util.concurrent.atomic.AtomicBoolean;

// Google Play's documented Install Referrer Binder interface. No third-party library required.
final class DeckReferrer {
 static void check(Deck d){
  if(d.prefs.getBoolean("referrerChecked",false)||!d.store.online())return;
  final AtomicBoolean finished=new AtomicBoolean(),bound=new AtomicBoolean();
  final Context context=d.a.getApplicationContext();
  final ServiceConnection[] holder=new ServiceConnection[1];
  Runnable stop=()->{if(bound.compareAndSet(true,false))try{context.unbindService(holder[0]);}catch(Exception ignored){}};
  holder[0]=new ServiceConnection(){
   public void onServiceConnected(ComponentName n,IBinder b){
    new Thread(()->{
     String ref=null;boolean ok=false;Parcel data=Parcel.obtain(),reply=Parcel.obtain();
     try{
      String descriptor="com.google.android.finsky.externalreferrer.IGetInstallReferrerService";
      if(!descriptor.equals(b.getInterfaceDescriptor()))return;
      data.writeInterfaceToken(descriptor);Bundle request=new Bundle();request.putString("package_name",context.getPackageName());data.writeInt(1);request.writeToParcel(data,0);
      if(b.transact(IBinder.FIRST_CALL_TRANSACTION,data,reply,0)){reply.readException();Bundle result=reply.readInt()!=0?Bundle.CREATOR.createFromParcel(reply):null;if(result!=null){ref=result.getString("install_referrer","");ok=true;}}
     }catch(Exception ignored){}finally{
      data.recycle();reply.recycle();final String value=ref;final boolean success=ok;
      d.handler.post(()->{if(!finished.compareAndSet(false,true))return;stop.run();if(!success||d.closed)return;
       String id=Uri.parse("https://local.invalid/?"+value).getQueryParameter("game");
       if(id!=null&&d.store.items.containsKey(id)){if(d.active==null&&!d.switching&&d.foreground&&!d.ads.showing){d.prefs.edit().putBoolean("referrerChecked",true).apply();d.play(id);}else d.prefs.edit().putString("pendingReferral",id).putBoolean("referrerChecked",true).apply();}
       else d.prefs.edit().putBoolean("referrerChecked",true).apply();
      });
     }
    },"playdeck-referrer").start();
   }
   public void onServiceDisconnected(ComponentName n){if(finished.compareAndSet(false,true))stop.run();}
  };
  Intent intent=new Intent("com.google.android.finsky.BIND_GET_INSTALL_REFERRER_SERVICE").setComponent(new ComponentName("com.android.vending","com.google.android.finsky.externalreferrer.GetInstallReferrerService"));
  try{bound.set(context.bindService(intent,holder[0],Context.BIND_AUTO_CREATE));}catch(Exception ignored){}
  if(bound.get())new Handler(Looper.getMainLooper()).postDelayed(()->{if(finished.compareAndSet(false,true))stop.run();},4500);
 }
}
