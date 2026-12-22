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
import org.json.JSONObject;
import java.io.ByteArrayInputStream;
import java.util.*;

final class Deck implements Application.ActivityLifecycleCallbacks {
 static final Map<Activity,Deck> DECKS=new WeakHashMap<>();
 final Activity a;final DeckStore store;final DeckHooks hooks;final DeckAds ads;final SharedPreferences prefs;final FrameLayout root;final DeckUI ui;
 final Handler handler=new Handler(Looper.getMainLooper());WebView game;View loader;volatile DeckStore.Item active;
 boolean switching,closed,foreground=true,gameFailed;WebView warm;volatile boolean playingOffline;long lastDownloadUi;String lastPlayed="",rewardTicket="";int rewardCount;
 static void install(Activity a){try{Deck d=new Deck(a);DECKS.put(a,d);}catch(Exception e){new AlertDialog.Builder(a).setTitle("PlayDeck could not start").setMessage("The local game catalog could not be opened. "+e.getClass().getSimpleName()).setPositiveButton("Close",(x,y)->a.finish()).show();}}
 static void back(Activity a){Deck d=DECKS.get(a);if(d==null){a.finish();return;}if(d.ads.showing||d.switching)return;if(d.active!=null){d.leave();return;}if(d.ui.back())return;new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert).setTitle("Exit PlayDeck?").setMessage("Downloaded games will remain saved on this device.").setNegativeButton("Keep playing",null).setPositiveButton("Exit",(x,y)->a.finish()).show();}
 Deck(Activity a)throws Exception{
  this.a=a;store=new DeckStore(a);hooks=new DeckHooks(store);prefs=a.getSharedPreferences("playdeck",0);ads=new DeckAds(a,store);
  if(a instanceof androidx.appcompat.app.AppCompatActivity){androidx.appcompat.app.ActionBar bar=((androidx.appcompat.app.AppCompatActivity)a).getSupportActionBar();if(bar!=null)bar.hide();}
  a.getWindow().setStatusBarColor(DeckUI.BG);a.getWindow().setNavigationBarColor(DeckUI.PANEL);
  if(Build.VERSION.SDK_INT>=29)a.getWindow().setNavigationBarContrastEnforced(false);
  if(Build.VERSION.SDK_INT>=30)a.getWindow().setDecorFitsSystemWindows(false);
  root=new FrameLayout(a);root.setBackgroundColor(DeckUI.BG);ui=new DeckUI(this);root.addView(ui.root,new FrameLayout.LayoutParams(-1,-1));a.setContentView(root);
  root.setOnApplyWindowInsetsListener((v,insets)->{if(active==null){if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(bars.left,bars.top,bars.right,bars.bottom);}else root.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());}else root.setPadding(0,0,0,0);return insets;});
  a.getApplication().registerActivityLifecycleCallbacks(this);a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);fullscreen(false);
  // Online assets use Chromium networking; only saved assets and pinned adapters are intercepted.
  try{ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowContentAccess(false);ServiceWorkerController.getInstance().getServiceWorkerWebSettings().setAllowFileAccess(false);ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient(){@Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest r){DeckStore.Item g=active;Uri u=r.getUrl();if(g==null||!allowed(g,u))return null;if(!"GET".equals(r.getMethod()))return DeckStore.reply(403,"Forbidden","Blocked");try{return asset(g,path(g,u),range(r),false,playingOffline);}catch(Exception e){return DeckStore.reply(503,"Unavailable","Game asset unavailable");}}});}catch(Exception ignored){}
  store.refresh(false,()->post(()->{if(active==null)ui.render();}));
  String link=route(a.getIntent());if(link.isEmpty())link=prefs.getString("pendingReferral","");final String initialLink=link;if(store.items.containsKey(link)){prefs.edit().remove("pendingReferral").putBoolean("referrerChecked",true).apply();handler.post(()->play(initialLink));}else DeckReferrer.check(this);
  DeckReminder.schedule(a);handler.postDelayed(()->{if(!closed&&active==null&&foreground&&DeckReminder.prefs(a).getBoolean("enabled",true)&&!prefs.getBoolean("noticeRequested",false)){prefs.edit().putBoolean("noticeRequested",true).apply();reminders(true);}},2500);
  handler.postDelayed(()->{if(!closed&&foreground&&active==null&&!switching&&warm==null)try{warm=create();}catch(RuntimeException ignored){}},200);
  handler.postDelayed(()->{if(!closed&&foreground&&active==null&&!switching){ads.initialize();ads.load();updateBanner();}},700);
  handler.postDelayed(()->{if(!closed&&foreground&&active==null&&!switching)ads.maybeOpen(true);},1700);
  handler.postDelayed(tick,15000);
 }
 final Runnable tick=new Runnable(){@Override public void run(){if(closed)return;if(foreground){ads.initialize();ads.load();updateBanner();}handler.postDelayed(this,15000);}};
 void updateBanner(){if(closed)return;boolean show=foreground&&active==null&&!switching&&ui.page.equals("discover")&&!ads.showing;ui.banner.setTag(show?Boolean.TRUE:Boolean.FALSE);ads.banner(ui.banner,show);}
 static String route(Intent i){if(i==null||i.getData()==null)return "";Uri u=i.getData();String id="";if("playdeck".equals(u.getScheme())&&"play".equals(u.getHost()))id=u.getLastPathSegment();else if("https".equals(u.getScheme())&&"all-in-one-game-two.vercel.app".equals(u.getHost())&&("/".equals(u.getPath())||"/play.html".equals(u.getPath())))id=u.getQueryParameter("game");return id!=null&&id.matches("[a-z]{2,10}")?id:"";}
 static boolean allowed(DeckStore.Item g,Uri u){Uri base=Uri.parse(g.url);String p=u.getPath();return "https".equals(u.getScheme())&&base.getHost().equals(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&p!=null&&p.startsWith(base.getPath());}
 static String path(DeckStore.Item g,Uri u){String p=u.getPath().substring(Uri.parse(g.url).getPath().length());return p.isEmpty()?"index.html":p;}
 static String range(WebResourceRequest r){for(Map.Entry<String,String> h:r.getRequestHeaders().entrySet())if("Range".equalsIgnoreCase(h.getKey()))return h.getValue();return null;}
 void fullscreen(boolean playing){
  if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=a.getWindow().getInsetsController();if(c!=null){c.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);if(playing)c.hide(WindowInsets.Type.systemBars());else c.show(WindowInsets.Type.systemBars());}}
  else {int flags=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;if(playing)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;a.getWindow().getDecorView().setSystemUiVisibility(flags);}
  if(playing){root.setPadding(0,0,0,0);a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  root.requestApplyInsets();
 }
 void toast(String message){Toast.makeText(a,message,Toast.LENGTH_SHORT).show();}
 void post(Runnable r){handler.post(()->{if(!closed&&!a.isFinishing())r.run();});}
 WebView create(){WebView w=new WebView(a);w.setBackgroundColor(DeckUI.BG);w.setOverScrollMode(View.OVER_SCROLL_NEVER);w.setVerticalScrollBarEnabled(false);w.setHorizontalScrollBarEnabled(false);WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setDatabaseEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setSupportZoom(false);s.setDisplayZoomControls(false);s.setBuiltInZoomControls(false);s.setMediaPlaybackRequiresUserGesture(true);s.setCacheMode(WebSettings.LOAD_DEFAULT);s.setJavaScriptCanOpenWindowsAutomatically(false);w.setWebChromeClient(new WebChromeClient(){@Override public void onPermissionRequest(PermissionRequest r){r.deny();}@Override public boolean onCreateWindow(WebView v,boolean d,boolean g,Message m){return false;}});return w;}
 void play(String id){
  DeckStore.Item current=store.items.get(id),saved=store.offline(id);if(current==null||active!=null||switching||ads.showing)return;
  boolean net=store.online(),local=saved!=null&&(!net||prefs.getBoolean("preferOffline",true));if(!net&&!local){new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert).setTitle("Internet needed").setMessage("Connect once to play online, or download this game from Settings for offline play.").setPositiveButton("OK",null).setNeutralButton("Offline library",(d,w)->ui.go("offline")).show();return;}
  final DeckStore.Item g=local?saved:current;final boolean offline=local;
  switching=true;updateBanner();Runnable next=()->{if(closed)return;switching=false;showGame(g,offline);};if(!lastPlayed.isEmpty()&&!lastPlayed.equals(id))ads.transition(next);else next.run();
 }
 void showGame(DeckStore.Item g,boolean offline){
  active=g;playingOffline=offline;lastPlayed=g.id;gameFailed=false;rewardTicket="";rewardCount=0;ui.played(g.id);DeckReminder.visit(a,g.id,g.name);
  if(g.orientation.startsWith("landscape"))a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);else if(g.orientation.startsWith("portrait"))a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);else a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
  fullscreen(true);ui.root.setVisibility(View.GONE);loader=ui.loader(g,offline,this::leave);root.addView(loader,new FrameLayout.LayoutParams(-1,-1));
  handler.postDelayed(()->{if(!closed&&active==g)startGame(g);},60);
 }
 WebResourceResponse asset(DeckStore.Item g,String p,String range,boolean head,boolean offline)throws Exception{
  if(p.equals("sw.js"))return DeckStore.reply(403,"Forbidden","Native asset route");
  if(p.equals("scripts/register-sw.js"))return new WebResourceResponse("application/javascript","UTF-8",new ByteArrayInputStream("window.C3_RegisterSW=async function(){};".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
  String key=g.id.equals("gems")&&p.equals("index.html")?"gems":g.id.equals("dash")&&p.equals("game.mjs")?"dash":"";
  if(!key.isEmpty()&&!head){int patch=store.resource("deck_"+key+"_patch"),hash=store.resource("deck_"+key+"_hash");JSONObject f=g.files.optJSONObject(p);if(patch!=0&&hash!=0&&f!=null&&DeckStore.read(store.resources.openRawResource(hash),100).trim().equals(f.optString("sha")))return new WebResourceResponse(key.equals("gems")?"text/html":"application/javascript","UTF-8",store.resources.openRawResource(patch));}
  WebResourceResponse patch=hooks.get(g,p,head);if(patch!=null)return patch;
  return offline?store.local(g,p,range,head):null;
 }
 void startGame(DeckStore.Item g){
  if(active!=g||game!=null)return;
  final WebView w;try{w=warm==null?create():warm;warm=null;}catch(RuntimeException e){failed(null);return;}game=w;final boolean localMode=playingOffline;
  w.addJavascriptInterface(new GameBridge(w,g),"DeckGame");
  w.setWebViewClient(new WebViewClient(){
   @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){Uri u=r.getUrl();return !allowed(g,u);}
   @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
    Uri u=r.getUrl();String verb=r.getMethod();if(!allowed(g,u)||(!"GET".equals(verb)&&!"HEAD".equals(verb)))return DeckStore.reply(403,"Forbidden","Blocked external content");
    String p=path(g,u);if(p.equals("sw.js"))return DeckStore.reply(403,"Forbidden","Native assets");
    try{WebResourceResponse response=asset(g,p,range(r),"HEAD".equals(verb),localMode);if(response!=null&&response.getStatusCode()>=400&&(r.isForMainFrame()||p.endsWith(".mjs")||p.endsWith(".wasm")||p.endsWith(".js")))post(()->failed(w));return response;}catch(Exception e){if(r.isForMainFrame()||p.endsWith(".mjs")||p.endsWith(".js")||p.endsWith(".wasm"))post(()->failed(w));return DeckStore.reply(503,"Unavailable","Asset unavailable");}
   }
   @Override public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError error){if(r.isForMainFrame()||critical(r.getUrl()))failed(w);}
   @Override public void onReceivedHttpError(WebView v,WebResourceRequest r,WebResourceResponse response){if(r.isForMainFrame()||critical(r.getUrl()))failed(w);}
   boolean critical(Uri u){String p=u.getPath();return p!=null&&(p.endsWith("c3runtime.js")||p.endsWith("c2runtime.js")||p.endsWith("main.js")||p.endsWith("data.json")||p.endsWith("data.js")||p.endsWith("game.mjs")||p.endsWith(".wasm"));}
   @Override public void onPageCommitVisible(WebView v,String url){visible(w);}
   @Override public void onPageFinished(WebView v,String url){
    if(w!=game||gameFailed)return;v.evaluateJavascript("window.GameHub=window.GameHub||{};window.GameHub.onGameExit=function(){DeckGame.exit()};window.addEventListener('message',function(e){if(e.origin===location.origin&&e.data&&e.data.type==='gamehub:exit')DeckGame.exit()});",null);
    v.postVisualStateCallback(SystemClock.elapsedRealtime(),new WebView.VisualStateCallback(){@Override public void onComplete(long id){visible(w);}});
   }
   @Override public boolean onRenderProcessGone(WebView v,RenderProcessGoneDetail detail){post(()->{if(game==w){leave();toast("Game closed to recover memory. Reopen it anytime.");}});return true;}
  });
  // The loader covers the game until the first rendered page. Never reserve a black banner area in games.
  root.addView(w,0,new FrameLayout.LayoutParams(-1,-1));loader.bringToFront();w.loadUrl(g.url+"index.html");
  handler.postDelayed(()->{if(w==game&&loader!=null&&!gameFailed)failed(w);},35000);
 }
 void visible(WebView w){if(w!=game||gameFailed)return;if(loader!=null){root.removeView(loader);loader=null;}w.requestFocus();}
 void failed(WebView w){if(w!=game||gameFailed||active==null)return;gameFailed=true;DeckStore.Item item=active,saved=store.offline(item.id);final boolean localMode=playingOffline;AlertDialog.Builder b=new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert).setTitle("Game couldn’t open").setMessage(localMode?"Saved game may be incomplete. Try online or remove and download again.":"Connection may be weak. Retry or use an offline copy.").setNegativeButton("Home",(x,y)->leave()).setPositiveButton("Retry",(x,y)->{leave();showGame(item,localMode);}).setCancelable(false);
  if(!localMode&&saved!=null)b.setNeutralButton("Play offline",(x,y)->{leave();showGame(saved,true);});else if(localMode&&store.online())b.setNeutralButton("Play online",(x,y)->{leave();DeckStore.Item current=store.items.get(item.id);if(current!=null)showGame(current,false);});b.show();
 }
 void leave(){if(active==null)return;WebView old=game;game=null;active=null;playingOffline=false;rewardTicket="";if(loader!=null){root.removeView(loader);loader=null;}if(old!=null){root.removeView(old);old.removeJavascriptInterface("DeckGame");try{old.stopLoading();old.onPause();old.destroy();}catch(RuntimeException ignored){}}
  a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);fullscreen(false);ui.root.setVisibility(View.VISIBLE);ui.render();updateBanner();}
 long coins(){return Math.max(0,prefs.getLong("coins",0));}
 void addCoins(long n){prefs.edit().putLong("coins",Math.max(0,Math.min(1000000,coins()+n))).apply();if(active==null&&ui.page.equals("wallet"))ui.render();}
 String day(){return new java.text.SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date());}
 boolean dailyAvailable(){return !day().equals(prefs.getString("daily",""));}
 void claimDaily(){if(dailyAvailable()){prefs.edit().putString("daily",day()).apply();addCoins(50);toast("50 coins added");}}
 void rewardCoins(){ads.reward(ok->{if(ok)addCoins(100);toast(ok?"100 coins added":"Ad unavailable or reward not earned");});}
 void download(String id){DeckStore.Item g=store.items.get(id);if(g==null)return;boolean wifiOnly=prefs.getBoolean("wifiOnly",true);if(!store.online()||(wifiOnly&&!store.wifi())){toast(wifiOnly?"Connect to Wi-Fi to download":"Connect to internet to download");return;}if(!store.save(g,wifiOnly,(key,done,error)->post(()->{long now=SystemClock.elapsedRealtime();if(active==null&&(done||now-lastDownloadUi>350)){lastDownloadUi=now;if(done)ui.updateLibrary();else ui.updateProgress(key);}if(done){toast(error==null?g.name+" saved offline":error);if(error!=null&&error.contains("version"))store.refresh(true,()->post(()->ui.updateLibrary()));}})))toast("One game download at a time");ui.updateLibrary();}
 void pause(String id){store.pause(id);toast("Pausing download…");}
 void remove(String id){new AlertDialog.Builder(a,android.R.style.Theme_Material_Dialog_Alert).setTitle("Remove offline files?").setMessage("You can still play online. Your saved game progress will remain.").setNegativeButton("Cancel",null).setPositiveButton("Remove",(d,w)->{if(store.remove(id))ui.updateLibrary();else toast("Pause the download first");}).show();}
 void refreshCatalog(){store.refresh(true,()->post(()->{ui.updateLibrary();toast("Game list refreshed");}));}
 void reminders(boolean enabled){DeckReminder.enable(a,enabled);if(enabled&&Build.VERSION.SDK_INT>=33&&a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},77);}
 void share(String id){DeckStore.Item g=store.items.get(id);String message=g==null?"PlayDeck — 15 games in one app: https://all-in-one-game-two.vercel.app/":"Play "+g.name+" in PlayDeck: https://all-in-one-game-two.vercel.app/play.html?game="+id;Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,message);a.startActivity(Intent.createChooser(i,"Share PlayDeck"));}
 final class GameBridge{
  final Set<String> usedTickets=new HashSet<>();final WebView w;final DeckStore.Item g;GameBridge(WebView w,DeckStore.Item g){this.w=w;this.g=g;}
  @JavascriptInterface public void exit(){post(()->{if(w==game)leave();});}
  @JavascriptInterface public void share(){post(()->{if(w==game)Deck.this.share(g.id);});}
  @JavascriptInterface public void round(String token){post(()->{if(w==game&&token!=null&&token.matches("[a-zA-Z0-9_-]{1,80}")&&!token.equals(rewardTicket)){rewardTicket=token;rewardCount=0;}});}
  @JavascriptInterface public void request(String token,boolean payCoins){post(()->{if(w!=game||(!g.id.equals("gems")&&!g.id.equals("dash"))||token==null||!token.matches("[A-Za-z0-9_-]{1,80}"))return;if(rewardTicket.isEmpty()||!usedTickets.add(token)||rewardCount>=2||ads.showing){deliver(token,false);return;}if(payCoins){if(coins()>=100){addCoins(-100);rewardCount++;deliver(token,true);}else deliver(token,false);return;}String round=rewardTicket;ads.reward(ok->{boolean valid=w==game&&round.equals(rewardTicket);if(ok&&valid)rewardCount++;deliver(token,ok&&valid);});});}
  final Set<String> breaks=new HashSet<>();
  @JavascriptInterface public void roundBreak(String token){post(()->{
    if(w!=game||token==null||!token.matches("[A-Za-z0-9_-]{1,80}")||!breaks.add(token))return;
    if(breaks.size()>128)breaks.clear();callback("__pdAck",token);
    if(!foreground||closed){callback("__pdDone",token);return;}
    ads.transition(()->callback("__pdDone",token));
  });}
  void callback(String method,String ticket){if(w==game)w.evaluateJavascript("(function f(w){try{if(typeof w."+method+"==='function')w."+method+"("+JSONObject.quote(ticket)+");for(var i=0;i<w.frames.length;i++)f(w.frames[i]);}catch(e){}})(window)",null);}
  void deliver(String ticket,boolean earned){if(w==game)w.evaluateJavascript("window.deckRewardResult&&window.deckRewardResult("+JSONObject.quote(ticket)+","+earned+")",null);}
 }
 public void onActivityCreated(Activity x,Bundle b){}public void onActivityStarted(Activity x){}public void onActivitySaveInstanceState(Activity x,Bundle b){}
 public void onActivityResumed(Activity x){if(x==a){foreground=true;if(active!=null){if(game!=null)game.onResume();fullscreen(true);}else fullscreen(false);updateBanner();}}
 public void onActivityPaused(Activity x){if(x==a){foreground=false;if(game!=null)game.onPause();updateBanner();}}
 public void onActivityStopped(Activity x){}
 public void onActivityDestroyed(Activity x){if(x!=a)return;closed=true;DECKS.remove(a);handler.removeCallbacksAndMessages(null);a.getApplication().unregisterActivityLifecycleCallbacks(this);ads.destroy();if(warm!=null){warm.destroy();warm=null;}if(game!=null){root.removeView(game);game.destroy();game=null;}ui.covers.evictAll();store.close();}
}
