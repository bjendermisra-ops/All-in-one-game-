package com.my.newproject59;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.util.LruCache;
import java.util.*;

final class DeckUI {
 static final int BG=0xff101218, PANEL=0xff1a1e28, BORDER=0xff2d323e, TEXT=0xfff4f6f8, MUTE=0xffa3aab9, LIME=0xffc7f85b, VIOLET=0xffb69aff;
 final Deck deck;final Activity a;final LinearLayout root, header, body, banner, nav;final ScrollView scroll;
 final LruCache<String,Bitmap> covers=new LruCache<String,Bitmap>(6*1024*1024){@Override protected int sizeOf(String key,Bitmap b){return b.getByteCount();}};
 final Map<String,TextView> progressLabels=new HashMap<>();final Map<String,ProgressBar> progressViews=new HashMap<>();
 final Set<String> favorites=new HashSet<>();final List<String> recent=new ArrayList<>();
 String page="discover",category="All",query="";boolean changing;
 DeckUI(Deck d){deck=d;a=d.a;favorites.addAll(d.prefs.getStringSet("nativeFavorites",Collections.emptySet()));String history=d.prefs.getString("nativeRecent","");for(String id:history.split(","))if(d.store.items.containsKey(id)&&!recent.contains(id))recent.add(id);
  root=col();root.setBackgroundColor(BG);header=col();root.addView(header,new LinearLayout.LayoutParams(-1,-2));scroll=new ScrollView(a);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);body=col();body.setPadding(dp(16),dp(6),dp(16),dp(12));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));banner=new LinearLayout(a);banner.setGravity(Gravity.CENTER);banner.setVisibility(View.GONE);root.addView(banner,new LinearLayout.LayoutParams(-1,-2));nav=row();nav.setBackgroundColor(PANEL);root.addView(nav,new LinearLayout.LayoutParams(-1,dp(70)));render();
 }
 int dp(float value){return Math.round(value*a.getResources().getDisplayMetrics().density);}
 LinearLayout col(){LinearLayout v=new LinearLayout(a);v.setOrientation(1);return v;}
 LinearLayout row(){LinearLayout v=new LinearLayout(a);v.setOrientation(0);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 GradientDrawable framed(int color,int radius){GradientDrawable d=bg(color,radius);d.setStroke(dp(1),BORDER);return d;}
 void click(View v,Runnable action){v.setClickable(true);v.setFocusable(true);v.setForeground(new RippleDrawable(ColorStateList.valueOf(0x33c7f85b),null,bg(0xffffffff,14)));v.setOnClickListener(w->action.run());}
 TextView label(String text,int size,int color,boolean bold){TextView t=new TextView(a);t.setText(text);t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 TextView action(String text,int color,Runnable r){TextView b=label(text,14,color,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),dp(12),dp(12),dp(12));b.setBackground(framed(PANEL,14));click(b,r);return b;}
 void gap(LinearLayout parent,int height){View v=new View(a);parent.addView(v,new LinearLayout.LayoutParams(1,dp(height)));}
 void divider(LinearLayout parent){View v=new View(a);v.setBackgroundColor(BORDER);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.leftMargin=p.rightMargin=dp(15);parent.addView(v,p);}
 void title(String text){TextView l=label(text,23,TEXT,true);body.addView(l);gap(body,12);}
 void summary(String text){TextView l=label(text,14,MUTE,false);l.setLineSpacing(dp(3),1);body.addView(l);gap(body,15);}
 void save(){deck.prefs.edit().putStringSet("nativeFavorites",new HashSet<>(favorites)).putString("nativeRecent",android.text.TextUtils.join(",",recent)).apply();}
 void played(String id){recent.remove(id);recent.add(0,id);save();}
 Bitmap cover(DeckStore.Item g){Bitmap b=covers.get(g.id);if(b!=null)return b;int id=deck.store.resource("cover_"+g.id);if(id!=0){try(java.io.InputStream in=deck.store.resources.openRawResource(id)){BitmapFactory.Options opt=new BitmapFactory.Options();opt.inSampleSize=2;b=BitmapFactory.decodeStream(in,null,opt);if(b!=null)covers.put(g.id,b);}catch(Exception ignored){}}return b;}
 ImageView art(DeckStore.Item g,int radius){ImageView im=new ImageView(a);im.setScaleType(ImageView.ScaleType.CENTER_CROP);im.setBackground(bg(PANEL,radius));im.setClipToOutline(true);Bitmap b=cover(g);if(b!=null)im.setImageBitmap(b);return im;}
 void go(String to){if(page.equals(to))return;try{((InputMethodManager)a.getSystemService(Activity.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);}catch(Exception ignored){}page=to;query="";render();scroll.scrollTo(0,0);deck.updateBanner();}
 boolean back(){if(page.equals("offline")||page.equals("wallet")||page.equals("about")){go("settings");return true;}if(!page.equals("discover")){go("discover");return true;}return false;}
 void render(){
  changing=true;header.removeAllViews();body.removeAllViews();nav.removeAllViews();
  LinearLayout bar=row();bar.setPadding(dp(16),dp(14),dp(16),dp(12));header.addView(bar,new LinearLayout.LayoutParams(-1,-2));
  boolean nested=page.equals("offline")||page.equals("wallet")||page.equals("about");
  if(nested){TextView back=label("‹",34,LIME,true);back.setGravity(Gravity.CENTER);bar.addView(back,new LinearLayout.LayoutParams(dp(40),dp(44)));click(back,()->go("settings"));back.setContentDescription("Back");}
  TextView name=label(page.equals("discover")?"PlayDeck":page.equals("favorites")?"Favorites":page.equals("recent")?"Recently played":page.equals("settings")?"Settings":page.equals("offline")?"Offline library":page.equals("wallet")?"PlayDeck coins":"About PlayDeck",26,TEXT,true);
  if(page.equals("discover")){android.text.SpannableString logo=new android.text.SpannableString("PlayDeck");logo.setSpan(new android.text.style.ForegroundColorSpan(LIME),4,8,0);name.setText(logo);}
  bar.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  if(page.equals("discover")){TextView settings=action("⚙",LIME,()->go("settings"));settings.setContentDescription("Settings");bar.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(44)));}
  if(page.equals("recent")&&!recent.isEmpty()){TextView clear=action("Clear",MUTE,()->{recent.clear();save();render();});bar.addView(clear);}
  if(page.equals("discover")){
   EditText search=new EditText(a);search.setSingleLine(true);search.setTextSize(15);search.setTextColor(TEXT);search.setHintTextColor(MUTE);search.setHint("Search games");search.setPadding(dp(14),0,dp(14),0);search.setBackground(framed(PANEL,15));search.setText(query);LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(48));sp.setMargins(dp(16),0,dp(16),dp(8));header.addView(search,sp);
   search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int after){}public void onTextChanged(CharSequence s,int st,int before,int count){if(!changing){query=s.toString();collection();scroll.scrollTo(0,0);}}public void afterTextChanged(Editable e){}});
  }
  if(page.equals("discover")||page.equals("favorites")||page.equals("recent"))collection();else if(page.equals("settings"))settings();else if(page.equals("offline"))library();else if(page.equals("wallet"))wallet();else about();
  nav.setVisibility(nested?View.GONE:View.VISIBLE);
  for(String[] key:new String[][]{{"discover","⌂","Discover"},{"favorites","♡","Favorites"},{"recent","◷","Recent"},{"settings","⚙","Settings"}}){
   LinearLayout n=col();n.setGravity(Gravity.CENTER);int color=key[0].equals(page)?LIME:MUTE;TextView icon=label(key[1],25,color,true),caption=label(key[2],12,color,true);icon.setGravity(Gravity.CENTER);caption.setGravity(Gravity.CENTER);n.addView(icon);gap(n,3);n.addView(caption);nav.addView(n,new LinearLayout.LayoutParams(0,-1,1));click(n,()->go(key[0]));n.setContentDescription(key[2]);}
  changing=false;
 }
 void collection(){
  body.removeAllViews();List<DeckStore.Item> list=new ArrayList<>();
  if(page.equals("discover")){
   if(query.trim().isEmpty()&&!recent.isEmpty()&&deck.store.items.containsKey(recent.get(0))){title("Continue playing");featured(deck.store.items.get(recent.get(0)));gap(body,19);}
   title("All games");
   HorizontalScrollView hs=new HorizontalScrollView(a);hs.setHorizontalScrollBarEnabled(false);LinearLayout chips=row();hs.addView(chips);body.addView(hs);for(String c:new String[]{"All","Action","Puzzle","Adventure","Racing","Learning"}){boolean selected=c.equals(category);TextView choice=action(c,selected?BG:MUTE,()->{category=c;collection();});choice.setBackground(selected?bg(LIME,20):framed(PANEL,20));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(40));lp.rightMargin=dp(7);chips.addView(choice,lp);}gap(body,14);
   for(DeckStore.Item g:deck.store.items.values()){String q=query.trim().toLowerCase(Locale.ROOT);if((category.equals("All")||g.genre.equalsIgnoreCase(category))&&(g.name+" "+g.genre).toLowerCase(Locale.ROOT).contains(q))list.add(g);}
  }else if(page.equals("favorites")){for(DeckStore.Item g:deck.store.items.values())if(favorites.contains(g.id))list.add(g);}else{for(String id:recent){DeckStore.Item g=deck.store.items.get(id);if(g!=null)list.add(g);}}
  if(list.isEmpty()){gap(body,100);TextView icon=label(page.equals("favorites")?"♡":"⌕",46,LIME,true);icon.setGravity(Gravity.CENTER);body.addView(icon);gap(body,15);TextView t=label(page.equals("favorites")?"No favorites yet":page.equals("recent")?"No games played yet":"No matching games",21,TEXT,true);t.setGravity(Gravity.CENTER);body.addView(t);gap(body,12);TextView sub=label(page.equals("favorites")?"Tap a heart to save a game.":page.equals("recent")?"Your played games appear here.":"Try another search or category.",14,MUTE,false);sub.setGravity(Gravity.CENTER);body.addView(sub);gap(body,18);body.addView(action("Explore all games",LIME,()->{category="All";if(page.equals("discover")){query="";render();}else go("discover");}));return;}
  for(int i=0;i<list.size();i+=2){LinearLayout r=row();r.setGravity(Gravity.TOP);body.addView(r,new LinearLayout.LayoutParams(-1,-2));for(int j=0;j<2;j++){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);if(j==0)lp.rightMargin=dp(5);else lp.leftMargin=dp(5);if(i+j<list.size())r.addView(card(list.get(i+j)),lp);else r.addView(new View(a),lp);}gap(body,12);}
 }
 void featured(DeckStore.Item g){LinearLayout card=col();card.setBackground(framed(PANEL,18));card.setClipToOutline(true);card.addView(art(g,18),new LinearLayout.LayoutParams(-1,dp(148)));LinearLayout b=row();b.setPadding(dp(14),dp(13),dp(14),dp(13));TextView title=label(g.name,19,TEXT,true);b.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView play=action("▶ Play",BG,()->deck.play(g.id));play.setBackground(bg(LIME,22));b.addView(play);card.addView(b);body.addView(card,new LinearLayout.LayoutParams(-1,-2));click(card,()->deck.play(g.id));}
 LinearLayout card(DeckStore.Item g){LinearLayout card=col();card.setBackground(framed(PANEL,16));card.setClipToOutline(true);FrameLayout picture=new FrameLayout(a);picture.addView(art(g,14),new FrameLayout.LayoutParams(-1,-1));TextView fav=label(favorites.contains(g.id)?"♥":"♡",24,favorites.contains(g.id)?LIME:TEXT,true);fav.setGravity(Gravity.CENTER);fav.setBackground(bg(0xd91a1e28,22));FrameLayout.LayoutParams flp=new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.RIGHT|Gravity.TOP);flp.setMargins(0,dp(7),dp(7),0);picture.addView(fav,flp);click(fav,()->{if(!favorites.add(g.id))favorites.remove(g.id);save();if(page.equals("favorites"))collection();else{fav.setText(favorites.contains(g.id)?"♥":"♡");fav.setTextColor(favorites.contains(g.id)?LIME:TEXT);}});fav.setContentDescription("Favorite "+g.name);card.addView(picture,new LinearLayout.LayoutParams(-1,dp(112)));
  LinearLayout caption=col();caption.setPadding(dp(11),dp(11),dp(11),dp(12));TextView n=label(g.name,16,TEXT,true);n.setMaxLines(2);caption.addView(n,new LinearLayout.LayoutParams(-1,dp(42)));caption.addView(label(g.genre,12,MUTE,false));card.addView(caption);click(card,()->deck.play(g.id));card.setOnLongClickListener(v->{deck.share(g.id);return true;});return card;}
 LinearLayout group(String heading){TextView t=label(heading,12,MUTE,true);body.addView(t);gap(body,9);LinearLayout g=col();g.setPadding(dp(2),dp(3),dp(2),dp(3));g.setBackground(framed(PANEL,18));body.addView(g,new LinearLayout.LayoutParams(-1,-2));gap(body,20);return g;}
 void settingRow(LinearLayout parent,String symbol,String name,String detail,Runnable action,Boolean checked,android.widget.CompoundButton.OnCheckedChangeListener listener){
  LinearLayout r=row();r.setPadding(dp(14),dp(13),dp(14),dp(13));TextView i=label(symbol,22,VIOLET,true);i.setGravity(Gravity.CENTER);i.setBackground(bg(0xff292d3b,13));r.addView(i,new LinearLayout.LayoutParams(dp(44),dp(44)));LinearLayout words=col();words.setPadding(dp(12),0,dp(8),0);words.addView(label(name,16,TEXT,true));if(!detail.isEmpty()){gap(words,4);words.addView(label(detail,13,MUTE,false));}r.addView(words,new LinearLayout.LayoutParams(0,-2,1));
  if(checked!=null){Switch sw=new Switch(a);sw.setChecked(checked);sw.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{BG,TEXT}));sw.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked},{}},new int[]{LIME,0xff59606e}));sw.setOnCheckedChangeListener(listener);sw.setContentDescription(name);r.addView(sw);}else{TextView arrow=label("›",28,MUTE,false);r.addView(arrow);if(action!=null)click(r,action);}
  parent.addView(r,new LinearLayout.LayoutParams(-1,-2));
 }
 void settings(){
  LinearLayout g=group("PLAY EXPERIENCE");settingRow(g,"↓","Offline library",deck.store.installed.size()+" of 15 games downloaded",()->go("offline"),null,null);divider(g);
  settingRow(g,"◈","Prefer downloaded games","Use saved copies even when online",null,deck.prefs.getBoolean("preferOffline",true),(b,on)->deck.prefs.edit().putBoolean("preferOffline",on).apply());divider(g);
  settingRow(g,"⌁","Wi-Fi only","For manual offline downloads",null,deck.prefs.getBoolean("wifiOnly",true),(b,on)->deck.prefs.edit().putBoolean("wifiOnly",on).apply());divider(g);
  settingRow(g,"◈","PlayDeck coins",deck.coins()+" coins",()->go("wallet"),null,null);
  LinearLayout prefs=group("PREFERENCES");settingRow(prefs,"◷","Game reminders","Optional local reminders",null,DeckReminder.prefs(a).getBoolean("enabled",true),(b,on)->deck.reminders(on));divider(prefs);settingRow(prefs,"↗","Share PlayDeck","Share a game or the app",()->deck.share(""),null,null);divider(prefs);settingRow(prefs,"i","About PlayDeck","Hybrid edition • v4.0",()->go("about"),null,null);
  summary("Games play online by default. Save only the games you want to play without internet.");
 }
 void updateLibrary(){if(page.equals("offline")){int pos=scroll.getScrollY();body.removeAllViews();library();scroll.post(()->scroll.scrollTo(0,pos));}else if(page.equals("settings"))render();}
 void updateProgress(String id){if(!page.equals("offline"))return;int pct=deck.store.percents.getOrDefault(id,0);TextView text=progressLabels.get(id);ProgressBar bar=progressViews.get(id);if(text!=null)text.setText("Saving… "+pct+"%");if(bar!=null)bar.setProgress(pct);}
 void library(){
  progressLabels.clear();progressViews.clear();summary("Download selected games for travel or weak networks. Your home stays clean and games normally play online.");
  LinearLayout total=col();total.setPadding(dp(18),dp(18),dp(18),dp(18));total.setBackground(framed(PANEL,18));total.addView(label(deck.store.installed.size()+" / 15",30,LIME,true));gap(total,5);total.addView(label("Games saved offline",17,TEXT,true));gap(total,6);total.addView(label(String.format(Locale.US,"%.1f MB stored on this device",deck.store.used()/1e6),13,MUTE,false));body.addView(total);gap(body,14);
  body.addView(action("Refresh game list",MUTE,deck::refreshCatalog));gap(body,15);
  for(DeckStore.Item g:deck.store.items.values()){
   DeckStore.Item saved=deck.store.offline(g.id);boolean busy=deck.store.busy.contains(g.id);long bytes=deck.store.saved(g);boolean update=saved!=null&&!saved.version.equals(g.version);
   LinearLayout card=col();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(framed(PANEL,16));LinearLayout r=row();r.addView(art(g,11),new LinearLayout.LayoutParams(dp(66),dp(56)));LinearLayout words=col();words.setPadding(dp(12),0,dp(6),0);words.addView(label(g.name,16,TEXT,true));gap(words,5);
   String detail=busy?"Saving… "+deck.store.percents.getOrDefault(g.id,0)+"%":saved!=null?(update?"Update available":"✓ Available offline"):bytes>0?"Paused · "+(int)(bytes*100/g.bytes)+"%":String.format(Locale.US,"%.1f MB · Not downloaded",g.bytes/1e6);
   TextView stat=label(detail,13,saved!=null?LIME:MUTE,false);words.addView(stat);if(busy)progressLabels.put(g.id,stat);r.addView(words,new LinearLayout.LayoutParams(0,-2,1));card.addView(r);
   if(busy||bytes>0&&saved==null){gap(card,10);ProgressBar progress=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(100);progress.setProgress(busy?deck.store.percents.getOrDefault(g.id,0):(int)(bytes*100/g.bytes));progress.setProgressTintList(ColorStateList.valueOf(LIME));card.addView(progress,new LinearLayout.LayoutParams(-1,dp(7)));if(busy)progressViews.put(g.id,progress);}
   String err=deck.store.errors.get(g.id);if(err!=null&&!busy&&saved==null){gap(card,8);TextView error=label(err,12,MUTE,false);card.addView(error);}
   gap(card,10);LinearLayout buttons=row();if(busy){buttons.addView(action("Pause",LIME,()->deck.pause(g.id)),new LinearLayout.LayoutParams(-1,dp(43)));}
   else{String title=saved==null?(bytes>0?"Resume":"Download"):update?"Update":"Play";Runnable click=saved==null||update?()->deck.download(g.id):()->deck.play(g.id);TextView primary=action(title,BG,click);primary.setBackground(bg(LIME,14));buttons.addView(primary,new LinearLayout.LayoutParams(0,dp(43),1));if(saved!=null||bytes>0){TextView remove=action("Remove",MUTE,()->deck.remove(g.id));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(43),1);lp.leftMargin=dp(8);buttons.addView(remove,lp);}}
   card.addView(buttons);body.addView(card);gap(body,10);
  }
 }
 void wallet(){title(deck.coins()+" coins");summary("PlayDeck coins are local rewards with no cash value. Use them for extra moves in Bhakti Gems or a revive in Vrindavan Dash.");body.addView(action(deck.dailyAvailable()?"Claim daily gift · 50 coins":"Daily gift claimed",LIME,()->{deck.claimDaily();render();}));gap(body,12);body.addView(action("Watch optional test ad · 100 coins",LIME,()->deck.rewardCoins()));}
 void about(){title("PlayDeck Hybrid");summary("15 online games served from static hosting. Download individual games for offline play. Favorites, game progress and reminders stay on this device. Test advertising runs only with internet.");body.addView(action("Share PlayDeck",LIME,()->deck.share("")));}
 FrameLayout loader(DeckStore.Item g,boolean offline,Runnable cancel){FrameLayout panel=new FrameLayout(a);panel.setBackgroundColor(BG);LinearLayout c=col();c.setGravity(Gravity.CENTER_HORIZONTAL);c.setPadding(dp(24),dp(16),dp(24),dp(16));FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);panel.addView(c,cp);int height=a.getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE?120:200;c.addView(art(g,20),new LinearLayout.LayoutParams(-1,dp(height)));gap(c,19);TextView name=label(g.name,25,TEXT,true);name.setGravity(Gravity.CENTER);c.addView(name);gap(c,8);c.addView(label(offline?"Opening saved game…":"Connecting to game…",15,MUTE,false));gap(c,17);ProgressBar p=new ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal);p.setIndeterminate(true);p.setIndeterminateTintList(ColorStateList.valueOf(LIME));c.addView(p,new LinearLayout.LayoutParams(-1,dp(7)));gap(c,14);c.addView(label(offline?"No internet needed":"Online play",13,LIME,true));gap(c,16);c.addView(action("Cancel",MUTE,cancel));return panel;}
}
