package com.my.newproject59;
import android.app.Activity;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import com.google.android.gms.ads.*;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.interstitial.*;
import com.google.android.gms.ads.rewarded.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class DeckAds {
 static final String TEST_APP="ca-app-pub-3940256099942544~3347511713", PREFIX="ca-app-pub-3940256099942544/";
 static final String BANNER=PREFIX+"9214589741", INTER=PREFIX+"1033173712", REWARD=PREFIX+"5224354917", OPEN=PREFIX+"9257395921";
 interface Done{void result(boolean earned);}
 final Activity a; final DeckStore store; final android.os.Handler h=new android.os.Handler(android.os.Looper.getMainLooper());
 AdView banner; InterstitialAd inter; RewardedAd reward; AppOpenAd open;
 boolean bannerReady; long lastBannerAttempt; boolean init,loadingI,loadingR,loadingO,showing,closed; long born=SystemClock.elapsedRealtime(),lastFull=born,lastReward=0;
 int transitions; long openLoaded; int launchCount; boolean openingAttempt;
 DeckAds(Activity a,DeckStore store){this.a=a;this.store=store;launchCount=a.getPreferences(0).getInt("launches",0)+1;a.getPreferences(0).edit().putInt("launches",launchCount).apply();}
 void initialize(){if(init||closed||!store.online())return;init=true;try{MobileAds.initialize(a, s->a.runOnUiThread(()->{load();}));}catch(RuntimeException ex){init=false;}}
 void load(){if(closed||!init||!store.online())return;
 if(inter==null&&!loadingI){loadingI=true;InterstitialAd.load(a,INTER,new AdRequest.Builder().build(),new InterstitialAdLoadCallback(){public void onAdLoaded(InterstitialAd ad){loadingI=false;if(!closed)inter=ad;}public void onAdFailedToLoad(LoadAdError err){loadingI=false;}});}
 if(reward==null&&!loadingR){loadingR=true;RewardedAd.load(a,REWARD,new AdRequest.Builder().build(),new RewardedAdLoadCallback(){public void onAdLoaded(RewardedAd ad){loadingR=false;if(!closed)reward=ad;}public void onAdFailedToLoad(LoadAdError err){loadingR=false;}});}
 if(open==null&&!loadingO){loadingO=true;AppOpenAd.load(a,OPEN,new AdRequest.Builder().build(),new AppOpenAd.AppOpenAdLoadCallback(){public void onAdLoaded(AppOpenAd ad){loadingO=false;if(!closed){open=ad;openLoaded=SystemClock.elapsedRealtime();}}public void onAdFailedToLoad(LoadAdError err){loadingO=false;}});}
 }
 void banner(LinearLayout holder,boolean show){if(!show||!store.online()||showing||closed){holder.setVisibility(View.GONE);if(banner!=null)banner.pause();return;}initialize();if(!init)return;
 if(banner==null){banner=new AdView(a);int dp=Math.max(1,(int)(a.getResources().getDisplayMetrics().widthPixels/a.getResources().getDisplayMetrics().density));banner.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(a,dp));banner.setAdUnitId(BANNER);holder.addView(banner,new LinearLayout.LayoutParams(-1,-2));banner.setAdListener(new AdListener(){@Override public void onAdLoaded(){bannerReady=true;if(store.online()&&holder.getParent()!=null&&holder.getTag()==Boolean.TRUE)holder.setVisibility(View.VISIBLE);}@Override public void onAdFailedToLoad(LoadAdError e){bannerReady=false;holder.setVisibility(View.GONE);}});lastBannerAttempt=SystemClock.elapsedRealtime();banner.loadAd(new AdRequest.Builder().build());}else{banner.resume();if(bannerReady&&holder.getTag()==Boolean.TRUE)holder.setVisibility(View.VISIBLE);else if(!bannerReady&&SystemClock.elapsedRealtime()-lastBannerAttempt>60000){lastBannerAttempt=SystemClock.elapsedRealtime();banner.loadAd(new AdRequest.Builder().build());}}
 }
 boolean readyReward(){return !closed&&store.online()&&reward!=null&&!showing;}
 void transition(Runnable next){transitions++;long now=SystemClock.elapsedRealtime();if(closed||a.isFinishing()||!store.online()||showing||inter==null||transitions<3||now-born<120000||now-lastFull<120000||(lastReward>0&&now-lastReward<300000)){next.run();load();return;}
  InterstitialAd ad=inter;inter=null;showing=true;AtomicBoolean once=new AtomicBoolean();Runnable end=()->{if(once.compareAndSet(false,true)){showing=false;lastFull=SystemClock.elapsedRealtime();load();next.run();}};ad.setFullScreenContentCallback(new FullScreenContentCallback(){public void onAdShowedFullScreenContent(){transitions=0;}public void onAdDismissedFullScreenContent(){end.run();}public void onAdFailedToShowFullScreenContent(AdError e){end.run();}});try{ad.show(a);}catch(RuntimeException ex){end.run();}
 }
 void reward(Done done){if(!readyReward()){load();done.result(false);return;}RewardedAd ad=reward;reward=null;showing=true;AtomicBoolean earned=new AtomicBoolean(),once=new AtomicBoolean();Runnable finish=()->{if(once.compareAndSet(false,true)){showing=false;lastFull=SystemClock.elapsedRealtime();if(earned.get())lastReward=lastFull;load();done.result(earned.get());}};ad.setFullScreenContentCallback(new FullScreenContentCallback(){public void onAdDismissedFullScreenContent(){finish.run();}public void onAdFailedToShowFullScreenContent(AdError e){finish.run();}});try{ad.show(a,r->earned.set(true));}catch(RuntimeException ex){finish.run();}
 }
 void maybeOpen(boolean onHub){if(openingAttempt||!onHub||closed)return;openingAttempt=true;long now=SystemClock.elapsedRealtime();if(launchCount%5!=0||now-born>2000||!store.online()||showing||open==null||now-openLoaded>14400000)return;AppOpenAd ad=open;open=null;showing=true;Runnable end=()->{showing=false;lastFull=SystemClock.elapsedRealtime();load();};ad.setFullScreenContentCallback(new FullScreenContentCallback(){public void onAdDismissedFullScreenContent(){end.run();}public void onAdFailedToShowFullScreenContent(AdError e){end.run();}});try{ad.show(a);}catch(RuntimeException e){end.run();}}
 void destroy(){closed=true;h.removeCallbacksAndMessages(null);if(banner!=null){banner.destroy();banner=null;}inter=null;reward=null;open=null;}
}
