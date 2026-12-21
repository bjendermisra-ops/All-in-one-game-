package com.my.newproject59;
import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

final class Deck implements Application.ActivityLifecycleCallbacks {
 static final Map<Activity,Deck> DECKS=new WeakHashMap<>(); static final String HOME="https://hub.playdeck.invalid/";
 final Activity a; final DeckStore store; final DeckAds ads; final LinearLayout root,banner; final FrameLayout surface; final WebView hub;
 final Handler handler=new Handler(Looper.getMainLooper());
 final SharedPreferences prefs; WebView game; DeckStore.Item active; boolean switching,closed,foreground=true,gameFailed; String lastPlayed="",pending="";
 long lastRefresh; int rewardCount; String rewardTicket="";
 static void install(Activity a){try{Deck d=new Deck(a);DECKS.put(a,d);}catch(Exception e){new AlertDialog.Builder(a).setTitle("PlayDeck could not start").setMessage("Please reopen the app. "+e.getClass().getSimpleName()).setPositiveButton("Close",(x,y)->a.finish()).show();}}
 static void back(Activity a){Deck d=DECKS.get(a);if(d==null){a.finish();return;}if(d.ads.showing||d.switching)return;if(d.active!=null)d.leave();else new AlertDialog.Builder(a).setTitle("Exit PlayDeck?").setMessage("Downloaded games will be available next time.").setNegativeButton("Keep playing",null).setPositiveButton("Exit",(x,y)->a.finish()).show();}
 Deck(Activity a)throws Exception{this.a=a;store=new DeckStore(a);prefs=a.getSharedPreferences("playdeck",0);ads=new DeckAds(a,store);
  a.getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  if(a instanceof androidx.appcompat.app.AppCompatActivity){androidx.appcompat.app.ActionBar bar=((androidx.appcompat.app.AppCompatActivity)a).getSupportActionBar();if(bar!=null)bar.hide();}
  root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(Color.rgb(14,14,22));
  surface=new FrameLayout(a);root.addView(surface,new LinearLayout.LayoutParams(-1,0,1));
  banner=new LinearLayout(a);banner.setGravity(Gravity.CENTER);banner.setVisibility(View.GONE);root.addView(banner,new LinearLayout.LayoutParams(-1,-2));a.setContentView(root);
  hub=create();hub.addJavascriptInterface(new HubBridge(),"NativeDeck");
  hub.setWebViewClient(new WebViewClient(){@Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){Uri u=req.getUrl();if(!HOME.equals(u.toString())&&!((HOME+"index.html").equals(u.toString())))return DeckStore.reply(403,"Forbidden","Blocked");try{return new WebResourceResponse("text/html","UTF-8",a.getResources().openRawResource(a.getResources().getIdentifier("playdeck_hub","raw",a.getPackageName())));}catch(Exception e){return DeckStore.reply(500,"Unavailable","Hub unavailable");}}@Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return true;}@Override public void onPageFinished(WebView w,String url){refresh(true);if(!pending.isEmpty()){String id=pending;pending="";play(id);}}});
  surface.addView(hub,new FrameLayout.LayoutParams(-1,-1));pending=route(a.getIntent());hub.loadUrl(HOME);a.getApplication().registerActivityLifecycleCallbacks(this);fullscreen(false);banner.setTag(Boolean.TRUE);ads.initialize();ads.banner(banner,true);store.refresh();
  handler.postDelayed(()->{if(!closed&&foreground&&active==null&&!switching)ads.maybeOpen(true);},1250);
  handler.postDelayed(tick,10000);
  // Native cache is responsible for all content, never a service worker.
  if(Build.VERSION.SDK_INT>=24)try{ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowContentAccess(false);ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowFileAccess(false);ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){return DeckStore.reply(403,"Forbidden","Service worker disabled");}});}catch(Exception ignored){}
 }
 final Runnable tick=new Runnable(){public void run(){if(closed)return;if(foreground){ads.initialize();ads.load();if(active==null&&!ads.showing){banner.setTag(Boolean.TRUE);ads.banner(banner,true);}if(!store.online())banner.setVisibility(View.GONE);refresh(true);}handler.postDelayed(this,15000);}};
 WebView create(){WebView w=new WebView(a);w.setBackgroundColor(Color.rgb(14,14,22));w.setOverScrollMode(View.OVER_SCROLL_NEVER);w.setVerticalScrollBarEnabled(false);w.setHorizontalScrollBarEnabled(false);
  WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportZoom(false);s.setBuiltInZoomControls(false);s.setDisplayZoomControls(false);s.setMediaPlaybackRequiresUserGesture(true);s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setJavaScriptCanOpenWindowsAutomatically(false);
  w.setWebChromeClient(new WebChromeClient(){@Override public void onPermissionRequest(PermissionRequest r){r.deny();}@Override public boolean onCreateWindow(WebView v,boolean d,boolean g,Message m){return false;}});return w;}
 static String route(Intent i){if(i==null||i.getData()==null)return "";Uri u=i.getData();String id="";if("playdeck".equals(u.getScheme())&&"play".equals(u.getHost()))id=u.getLastPathSegment();else if("https".equals(u.getScheme())&&"all-in-one-game-two.vercel.app".equals(u.getHost())&&("/".equals(u.getPath())||"/play.html".equals(u.getPath())))id=u.getQueryParameter("game");return id!=null&&id.matches("[a-z]{2,10}")?id:"";}
 void fullscreen(boolean playing){int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE;if(playing)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;a.getWindow().getDecorView().setSystemUiVisibility(flags);}
 void refresh(boolean force){long now=SystemClock.elapsedRealtime();if(closed||(!force&&now-lastRefresh<500))return;lastRefresh=now;if(active==null)hub.evaluateJavascript("window.deckRefresh&&window.deckRefresh()",null);}
 void post(Runnable r){handler.post(()->{if(!closed&&!a.isFinishing())r.run();});}
 void toast(String text){Toast.makeText(a,text,Toast.LENGTH_SHORT).show();}
 void download(String id,boolean manual){DeckStore.Item g=store.items.get(id);if(g==null)return;if(store.ready(g)){toast("Available offline");return;}if(!store.online()){if(manual)toast("Connect to the internet to save this game.");return;}if(!manual&&prefs.getBoolean("wifiOnly",false)&&!store.wifi())return;
  store.save(g,!manual&&prefs.getBoolean("wifiOnly",false),(key,done,error)->post(()->{refresh(done);if(done&&manual)toast(error==null?g.name+" is ready offline":"Download paused. Reconnect and try again.");}));refresh(true);}
 void play(String id){DeckStore.Item g=store.items.get(id);if(g==null||active!=null||switching||ads.showing)return;if(!store.ready(g)&&!store.online()){toast("This game isn't saved yet. Connect once to download it.");return;}
  switching=true;banner.setTag(Boolean.FALSE);ads.banner(banner,false);Runnable next=()->{if(closed)return;switching=false;showGame(g);};if(!lastPlayed.isEmpty()&&!lastPlayed.equals(id))ads.transition(next);else next.run();}
 void showGame(DeckStore.Item g){active=g;lastPlayed=g.id;gameFailed=false;rewardCount=0;rewardTicket="";DeckReminder.visit(a,g.id,g.name);
  if(prefs.getBoolean("autoSave",true))download(g.id,false);
  if(g.orientation.startsWith("landscape"))a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);else if(g.orientation.startsWith("portrait"))a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);else a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
  fullscreen(true);hub.onPause();hub.setVisibility(View.GONE);game=create();final WebView w=game;w.addJavascriptInterface(new GameBridge(w,g),"DeckGame");
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !req.getUrl().toString().startsWith(g.origin());}
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){Uri u=req.getUrl();if(!"https".equals(u.getScheme())||!(g.id+".playdeck.invalid").equals(u.getHost())||!"GET".equals(req.getMethod()))return DeckStore.reply(403,"Forbidden","Blocked external content");String path=u.getPath();path=path==null||"/".equals(path)?"index.html":path.substring(1);
    if(path.equals("sw.js"))return DeckStore.reply(403,"Forbidden","Native offline cache");if(path.equals("scripts/register-sw.js"))return new WebResourceResponse("application/javascript","UTF-8",new ByteArrayInputStream(new byte[0]));
    try{File f=store.get(g,path);return patched(g,path,f,req.getRequestHeaders().get("Range"));}catch(Exception ex){if(req.isForMainFrame()||path.endsWith(".js")||path.endsWith(".mjs")||path.endsWith(".wasm"))post(()->failed(w));return DeckStore.reply(503,"Unavailable","Connect to download or refresh the game.");}}
   @Override public void onReceivedError(WebView v,WebResourceRequest req,WebResourceError error){if(req.isForMainFrame())failed(w);}
   @Override public void onPageFinished(WebView v,String url){if(w!=game||gameFailed)return;w.evaluateJavascript("window.addEventListener('message',function(e){if(e.origin===location.origin&&e.data&&e.data.type==='gamehub:exit')DeckGame.exit()});",null);}
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail d){post(()->{if(game==w){leave();toast("Game closed to recover memory. Open it again.");}});return true;}
  });surface.addView(w,new FrameLayout.LayoutParams(-1,-1));w.loadUrl(g.origin()+"index.html");}
 WebResourceResponse patched(DeckStore.Item g,String p,File f,String range)throws Exception{
  // Adapters are coupled to the audited source hash; silently fall back to unchanged upstream when updated.
  String key=g.id.equals("gems")&&p.equals("index.html")?"gems":g.id.equals("dash")&&p.equals("game.mjs")?"dash":"";
  if(!key.isEmpty()){int id=a.getResources().getIdentifier("deck_"+key+"_patch","raw",a.getPackageName());int hashId=a.getResources().getIdentifier("deck_"+key+"_hash","raw",a.getPackageName());if(id!=0&&hashId!=0){String expected=DeckStore.read(a.getResources().openRawResource(hashId),100).trim();if(expected.equals(f.getName()))return new WebResourceResponse(key.equals("gems")?"text/html":"application/javascript","UTF-8",a.getResources().openRawResource(id));}}
  return DeckStore.serve(f,p,range);
 }
 void failed(WebView w){if(game!=w||gameFailed)return;gameFailed=true;new AlertDialog.Builder(a).setTitle("Game couldn't load").setMessage("The connection may be weak or the game was updated. Return to the hub and try again.").setCancelable(false).setPositiveButton("Home",(x,y)->leave()).show();}
 void leave(){if(active==null)return;WebView old=game;game=null;active=null;rewardTicket="";if(old!=null){surface.removeView(old);old.removeJavascriptInterface("DeckGame");old.stopLoading();old.destroy();}
  a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);fullscreen(false);hub.setVisibility(View.VISIBLE);hub.onResume();banner.setTag(Boolean.TRUE);ads.banner(banner,true);refresh(true);}
 long coins(){return Math.max(0,prefs.getLong("coins",0));}
 void addCoins(long n){prefs.edit().putLong("coins",Math.max(0,Math.min(1000000,coins()+n))).apply();refresh(true);}
 void wallet(){String today=new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());boolean daily=!today.equals(prefs.getString("daily",""));new AlertDialog.Builder(a).setTitle("PlayDeck coins · "+coins()).setMessage("Coins are local, have no cash value, and can buy extra moves in Bhakti Gems or a revive in Vrindavan Dash. Ads are optional.").setNeutralButton(daily?"Claim 50":"Daily gift claimed",(d,w)->{if(daily){prefs.edit().putString("daily",today).apply();addCoins(50);}wallet();}).setNegativeButton("Close",null).setPositiveButton("Watch ad · +100",(d,w)->ads.reward(earned->{if(earned)addCoins(100);toast(earned?"100 coins added":"Reward not earned or ad unavailable");})).show();}
 void storage(){List<DeckStore.Item> list=new ArrayList<>(store.items.values());String[] labels=new String[list.size()];for(int i=0;i<list.size();i++){DeckStore.Item g=list.get(i);labels[i]=g.name+" · "+(store.ready(g)?"Offline ready":String.format(Locale.US,"%.1f / %.1f MB",store.saved(g)/1e6,g.bytes/1e6));}
  new AlertDialog.Builder(a).setTitle(String.format(Locale.US,"Downloads · %.1f MB used",store.used()/1e6)).setItems(labels,(d,i)->{DeckStore.Item g=list.get(i);new AlertDialog.Builder(a).setTitle(g.name).setMessage("Remove downloaded files without erasing game progress, or save the complete game.").setNegativeButton("Cancel",null).setNeutralButton("Remove",(x,y)->{if(store.busy.contains(g.id)){toast("Wait for the download to finish.");return;}store.remove(g);refresh(true);}).setPositiveButton("Save offline",(x,y)->download(g.id,true)).show();}).setNegativeButton("Close",null).show();}
 void settings(){String[] labels={"Automatically save played games","Use Wi-Fi for background downloads","Personalized local game reminders (optional)"};boolean[] checked={prefs.getBoolean("autoSave",true),prefs.getBoolean("wifiOnly",false),DeckReminder.prefs(a).getBoolean("enabled",false)};new AlertDialog.Builder(a).setTitle("Settings").setMultiChoiceItems(labels,checked,(d,i,on)->checked[i]=on).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{prefs.edit().putBoolean("autoSave",checked[0]).putBoolean("wifiOnly",checked[1]).apply();DeckReminder.enable(a,checked[2]);if(checked[2]&&Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},77);}).show();}
 void share(String id){if(!id.isEmpty()&&!store.items.containsKey(id))return;Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://all-in-one-game-two.vercel.app/"+(id.isEmpty()?"":"play.html?game="+id));a.startActivity(Intent.createChooser(i,"Share PlayDeck"));}
 final class HubBridge{
 @JavascriptInterface public void play(String id){post(()->Deck.this.play(id));}
 @JavascriptInterface public void download(String id){post(()->Deck.this.download(id,true));}
 @JavascriptInterface public void storage(){post(Deck.this::storage);}
 @JavascriptInterface public void settings(){post(Deck.this::settings);}
 @JavascriptInterface public void wallet(){post(Deck.this::wallet);}
 @JavascriptInterface public void share(String id){post(()->Deck.this.share(id));}
 @JavascriptInterface public long coins(){return Deck.this.coins();}
 @JavascriptInterface public String status(){JSONObject out=new JSONObject();for(DeckStore.Item g:store.items.values())try{boolean ready=store.ready(g);out.put(g.id,new JSONObject().put("ready",ready).put("busy",store.busy.contains(g.id)).put("percent",(int)(store.saved(g)*100/g.bytes)).put("mb",Math.round(g.bytes/1e6)));}catch(Exception ignored){}return out.toString();}
 }
 final class GameBridge{final Set<String> usedTickets=new HashSet<>();final WebView w;final DeckStore.Item g;GameBridge(WebView w,DeckStore.Item g){this.w=w;this.g=g;}
 @JavascriptInterface public void exit(){post(()->{if(w==game)leave();});}
 @JavascriptInterface public void share(){post(()->{if(w==game)Deck.this.share(g.id);});}
 @JavascriptInterface public void round(String token){post(()->{if(w==game&&token!=null&&token.matches("[a-zA-Z0-9_-]{1,80}")&&!token.equals(rewardTicket)){rewardTicket=token;rewardCount=0;}});}
 @JavascriptInterface public void request(String token,boolean payCoins){post(()->{
  if(w!=game||(!g.id.equals("gems")&&!g.id.equals("dash"))||token==null||!token.matches("[A-Za-z0-9_-]{1,80}"))return;
  if(rewardTicket.isEmpty()||!usedTickets.add(token)||rewardCount>=2||ads.showing){deliver(token,false);return;}if(payCoins){if(coins()>=100){addCoins(-100);rewardCount++;deliver(token,true);}else deliver(token,false);return;}
  String round=rewardTicket;ads.reward(ok->{boolean valid=w==game&&round.equals(rewardTicket);if(ok&&valid)rewardCount++;deliver(token,ok&&valid);});
 });}
 void deliver(String ticket,boolean earned){if(w==game)w.evaluateJavascript("window.deckRewardResult&&window.deckRewardResult("+JSONObject.quote(ticket)+","+earned+")",null);}
 }
 public void onActivityCreated(Activity x,Bundle b){}public void onActivityStarted(Activity x){}public void onActivitySaveInstanceState(Activity x,Bundle b){}
 public void onActivityResumed(Activity x){if(x==a){foreground=true;if(active!=null){game.onResume();fullscreen(true);}else{hub.onResume();banner.setTag(Boolean.TRUE);ads.banner(banner,true);}ads.initialize();ads.load();}}
 public void onActivityPaused(Activity x){if(x==a){foreground=false;if(game!=null)game.onPause();if(ads.banner!=null)ads.banner.pause();}}
 public void onActivityStopped(Activity x){}
 public void onActivityDestroyed(Activity x){if(x!=a)return;closed=true;DECKS.remove(a);handler.removeCallbacksAndMessages(null);a.getApplication().unregisterActivityLifecycleCallbacks(this);ads.destroy();if(game!=null){surface.removeView(game);game.destroy();}surface.removeView(hub);hub.destroy();store.prefetch.shutdownNow();}
}
