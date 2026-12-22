package com.my.newproject59;

import android.content.Context;
import android.content.res.Resources;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.webkit.WebResourceResponse;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

final class DeckStore {
 static final String CATALOG="https://all-in-one-game-two.vercel.app/native/catalog.json";
 static final long LIMIT=350L*1024*1024, MAX_FILE=40L*1024*1024;
 static final class Item {
  final String id,name,url,orientation,genre,version;final long bytes;final JSONObject files,manifest;
  Item(JSONObject o,String genre)throws JSONException{manifest=o;id=o.getString("id");name=o.getString("name");url=o.getString("url");orientation=o.optString("orientation","auto");this.genre=genre==null?o.optString("genre","Arcade"):genre;version=o.getString("version");files=o.getJSONObject("files");bytes=o.getLong("bytes");}
  String origin(){return url;}
 }
 interface Progress{void changed(String id,boolean done,String message);}
 final Context ctx;final Resources resources;final File root,installs,objects;
 final Map<String,Integer> ids=new ConcurrentHashMap<>();final Map<String,Item> baked;
 volatile Map<String,Item> items;
 final Map<String,Item> installed=new ConcurrentHashMap<>();
 final Map<String,Integer> percents=new ConcurrentHashMap<>();final Map<String,String> errors=new ConcurrentHashMap<>();
 final Set<String> busy=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>()),cancelled=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
 final ExecutorService downloader=Executors.newSingleThreadExecutor(),catalogWorker=Executors.newSingleThreadExecutor();
 DeckStore(Context context)throws Exception{
  ctx=context.getApplicationContext();resources=ctx.getResources();root=new File(ctx.getFilesDir(),"playdeck_hybrid");installs=new File(root,"installed");objects=new File(root,"objects");installs.mkdirs();objects.mkdirs();
  baked=Collections.unmodifiableMap(parse(new JSONObject(read(resources.openRawResource(resource("playdeck_catalog")),2*1024*1024)),null));items=baked;
  File latest=new File(root,"catalog.json");if(latest.isFile())try{items=Collections.unmodifiableMap(parse(new JSONObject(read(new FileInputStream(latest),2*1024*1024)),baked));}catch(Exception ignored){}
  for(String id:baked.keySet()){File p=new File(installs,id+".json");if(p.isFile())try{Item g=validate(new JSONObject(read(new FileInputStream(p),1024*1024)),baked);if(ready(g))installed.put(id,g);}catch(Exception ignored){}}
  try{if(android.net.http.HttpResponseCache.getInstalled()==null)android.net.http.HttpResponseCache.install(new File(ctx.getCacheDir(),"deck_http"),48L*1024*1024);}catch(IOException ignored){}
 }
 int resource(String name){Integer cached=ids.get(name);if(cached!=null)return cached;int id=resources.getIdentifier(name,"raw",ctx.getPackageName());if(id!=0)ids.put(name,id);return id;}
 static String read(InputStream in,int cap)throws IOException{try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1){if(out.size()+n>cap)throw new IOException("Too large");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 static Map<String,Item> parse(JSONObject obj,Map<String,Item> trusted)throws Exception{
  if(obj.getInt("schema")!=1)throw new IOException("schema");JSONArray arr=obj.getJSONArray("games");if(arr.length()!=15)throw new IOException("catalog count");
  Map<String,Item> map=new LinkedHashMap<>();for(int i=0;i<arr.length();i++){Item g=validate(arr.getJSONObject(i),trusted);if(map.put(g.id,g)!=null)throw new IOException("duplicate");}return map;
 }
 static Item validate(JSONObject o,Map<String,Item> trusted)throws Exception{
  String id=o.getString("id");Item base=trusted==null?null:trusted.get(id),g=new Item(o,base==null?null:base.genre);if(!g.id.matches("[a-z]{2,10}")||!g.version.matches("[0-9a-f]{20}")||g.bytes<=0||g.bytes>100L*1024*1024||g.files.length()>1500||!g.files.has("index.html"))throw new IOException("Invalid game");
  if(trusted!=null&&(base==null||!base.url.equals(g.url)))throw new IOException("Changed origin");URI u=new URI(g.url);if(!"https".equals(u.getScheme())||u.getHost()==null||!u.getHost().endsWith(".vercel.app")||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null||!g.url.endsWith("/"))throw new IOException("Bad origin");
  long total=0;Iterator<String> names=g.files.keys();while(names.hasNext()){String p=names.next();JSONObject f=g.files.getJSONObject(p);long n=f.getLong("n");if(!safe(p)||n<0||n>MAX_FILE||!f.getString("sha").matches("[0-9a-f]{64}"))throw new IOException("Bad file");total+=n;}if(total!=g.bytes)throw new IOException("Size");
  return g;
 }
 static boolean safe(String p){return p!=null&&!p.isEmpty()&&!p.startsWith("/")&&!p.contains("\\")&&!p.contains(":")&&!p.contains("?")&&!p.contains("#")&&!p.contains("%")&&!Arrays.asList(p.split("/",-1)).contains("..")&&!Arrays.asList(p.split("/",-1)).contains(".")&&!Arrays.asList(p.split("/",-1)).contains("");}
 boolean online(){try{ConnectivityManager cm=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception e){return false;}}
 boolean wifi(){try{ConnectivityManager cm=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);NetworkCapabilities net=cm.getNetworkCapabilities(cm.getActiveNetwork());return net!=null&&net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!cm.isActiveNetworkMetered();}catch(Exception e){return false;}}
 File dir(Item g){File d=new File(objects,g.id);d.mkdirs();return d;}
 File entry(Item g,JSONObject f){return new File(dir(g),f.optString("sha"));}
 boolean exists(Item g,JSONObject f){File p=entry(g,f);return p.isFile()&&p.length()==f.optLong("n");}
 long saved(Item g){long n=0;Iterator<String> it=g.files.keys();while(it.hasNext()){JSONObject f=g.files.optJSONObject(it.next());if(exists(g,f))n+=f.optLong("n");}return n;}
 boolean ready(Item g){Iterator<String> it=g.files.keys();while(it.hasNext())if(!exists(g,g.files.optJSONObject(it.next())))return false;return true;}
 Item offline(String id){return installed.get(id);}
 long used(){long sum=0;File[] dirs=objects.listFiles();if(dirs!=null)for(File d:dirs){File[] files=d.listFiles();if(files!=null)for(File f:files)if(f.isFile())sum+=f.length();}return sum;}
 static HttpURLConnection connect(String start,String verb,String range,boolean cache)throws Exception{
  URL current=new URL(start),allowed=current;
  for(int i=0;i<4;i++){HttpURLConnection c=(HttpURLConnection)current.openConnection();c.setConnectTimeout(10000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setRequestMethod(verb);c.setUseCaches(cache);c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","PlayDeck/4.0 Android");if(range!=null)c.setRequestProperty("Range",range);
   int code;try{code=c.getResponseCode();}catch(Exception e){c.disconnect();throw e;}
   if(code>=300&&code<400&&code!=304){String href=c.getHeaderField("Location");c.disconnect();if(href==null)throw new IOException("Redirect without destination");URL next=new URL(current,href);if(!"https".equals(next.getProtocol())||!allowed.getHost().equals(next.getHost())||next.getUserInfo()!=null||next.getPort()!=allowed.getPort())throw new IOException("Blocked redirect");current=next;continue;}return c;
  }throw new IOException("Redirect loop");
 }
 String url(Item g,String p){return g.url+Uri.encode(p,"/");}
 // The online route begins streaming immediately; no full-game download or extraction blocks launch.
 WebResourceResponse stream(Item g,String path,String range,boolean head)throws Exception{
  if(!safe(path))return reply(403,"Forbidden","Blocked");
  HttpURLConnection c=connect(url(g,path),head?"HEAD":"GET",range,true);int code=c.getResponseCode();
  if(code!=200&&code!=206){c.disconnect();return reply(code==404?404:503,code==404?"Not Found":"Unavailable","Game server unavailable");}
  Map<String,String> h=new HashMap<>();for(String name:new String[]{"Content-Length","Content-Range","Accept-Ranges","Cache-Control","ETag","Last-Modified","Content-Encoding"}){String value=c.getHeaderField(name);if(value!=null)h.put(name,value);}
  String type=mime(path);if(head){c.disconnect();return new WebResourceResponse(type,encoding(type),code,code==206?"Partial Content":"OK",h,new ByteArrayInputStream(new byte[0]));}
  InputStream in;try{in=c.getInputStream();}catch(Exception e){c.disconnect();throw e;}
  InputStream stream=new FilterInputStream(in){@Override public void close()throws IOException{try{super.close();}finally{c.disconnect();}}};
  return new WebResourceResponse(type,encoding(type),code,code==206?"Partial Content":"OK",h,stream);
 }
 void fetch(Item g,String path,boolean onlyWifi)throws Exception{
  JSONObject f=g.files.getJSONObject(path);if(exists(g,f))return;String sha=f.getString("sha");File dst=entry(g,f);long size=f.getLong("n");if(dir(g).getUsableSpace()<size+24L*1024*1024)throw new IOException("Device storage full");Exception failure=null;
  for(int attempt=0;attempt<2;attempt++){if(cancelled.contains(g.id)||Thread.currentThread().isInterrupted()||(onlyWifi&&!wifi()))throw new InterruptedIOException("Download paused");File temp=File.createTempFile("part-",".tmp",dir(g));HttpURLConnection c=null;
   try{c=connect(url(g,path),"GET",null,attempt==0);if(c.getResponseCode()!=200)throw new IOException("Game server unavailable");MessageDigest digest=MessageDigest.getInstance("SHA-256");long total=0;
    try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(temp)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){if(cancelled.contains(g.id)||Thread.currentThread().isInterrupted()||(onlyWifi&&!wifi()))throw new InterruptedIOException("Download paused");total+=n;if(total>size)throw new IOException("Game version changed");out.write(b,0,n);digest.update(b,0,n);}out.getFD().sync();}
    StringBuilder hex=new StringBuilder();for(byte v:digest.digest()){int x=v&255;hex.append("0123456789abcdef".charAt(x>>4)).append("0123456789abcdef".charAt(x&15));}
    if(total!=size||!sha.equals(hex.toString()))throw new IOException("Game updated. Refresh catalog and retry.");
    if(dst.exists()&&!dst.delete())throw new IOException("Replace failed");if(!temp.renameTo(dst))throw new IOException("Save failed");return;
   }catch(InterruptedIOException e){if(cancelled.contains(g.id)||Thread.currentThread().isInterrupted()||(onlyWifi&&!wifi()))throw e;failure=e;}catch(Exception e){failure=e;}finally{if(c!=null)c.disconnect();temp.delete();}
  }throw failure==null?new IOException("Download failed"):failure;
 }
 synchronized boolean save(Item g,boolean onlyWifi,Progress p){
  if(!busy.isEmpty()||!busy.add(g.id))return false;cancelled.remove(g.id);errors.remove(g.id);percents.put(g.id,0);
  downloader.execute(()->{String error=null;try{if(!online()||(onlyWifi&&!wifi()))throw new IOException("Connect to "+(onlyWifi?"Wi-Fi":"internet"));long size=saved(g);if(used()+g.bytes-size>LIMIT)throw new IOException("Offline storage limit reached. Remove a saved game.");percents.put(g.id,(int)(size*100/g.bytes));p.changed(g.id,false,null);
    Iterator<String> paths=g.files.keys();while(paths.hasNext()){if(cancelled.contains(g.id))throw new InterruptedIOException("Download paused");String path=paths.next();JSONObject f=g.files.getJSONObject(path);if(!exists(g,f)){fetch(g,path,onlyWifi);size+=f.getLong("n");}percents.put(g.id,(int)Math.min(100,size*100/g.bytes));p.changed(g.id,false,null);}
    if(!ready(g)||cancelled.contains(g.id))throw new IOException("Download incomplete");write(new File(installs,g.id+".json"),g.manifest.toString());installed.put(g.id,g);percents.put(g.id,100);
   }catch(Exception e){error=e.getMessage()==null?"Download paused. Try again.":e.getMessage();errors.put(g.id,error);}finally{cancelled.remove(g.id);busy.remove(g.id);p.changed(g.id,true,error);}});return true;
 }
 void pause(String id){if(busy.contains(id))cancelled.add(id);}
 synchronized boolean remove(String id){if(busy.contains(id))return false;File manifest=new File(installs,id+".json");if(manifest.exists()&&!manifest.delete())return false;installed.remove(id);File d=new File(objects,id);File[] fs=d.listFiles();if(fs!=null)for(File f:fs)f.delete();d.delete();percents.remove(id);errors.remove(id);return true;}
 static void write(File f,String text)throws IOException{File tmp=new File(f.getParentFile(),f.getName()+".tmp");try(FileOutputStream out=new FileOutputStream(tmp)){out.write(text.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}if(!tmp.renameTo(f)){tmp.delete();throw new IOException("Could not save");}}
 void refresh(boolean force,Runnable done){catalogWorker.execute(()->{File local=new File(root,"catalog.json");if(!online()||(!force&&local.exists()&&System.currentTimeMillis()-local.lastModified()<86400000)){done.run();return;}HttpURLConnection c=null;try{c=connect(CATALOG,"GET",null,!force);if(c.getResponseCode()!=200)throw new IOException("Catalog unavailable");String text=read(c.getInputStream(),2*1024*1024);Map<String,Item> newItems=parse(new JSONObject(text),baked);write(local,text);items=Collections.unmodifiableMap(newItems);}catch(Exception ignored){}finally{if(c!=null)c.disconnect();done.run();}});}
 void close(){downloader.shutdownNow();catalogWorker.shutdownNow();}
 WebResourceResponse local(Item g,String path,String range,boolean head)throws Exception{JSONObject f=g.files.optJSONObject(path);if(!safe(path)||f==null||!exists(g,f))return reply(404,"Not Found","Not saved");File file=entry(g,f);long length=file.length(),a=0,b=length-1;boolean partial=false;
  if(range!=null&&!range.isEmpty()){if(!range.matches("bytes=([0-9]+-[0-9]*|-[0-9]+)"))return invalidRange(length);try{String[] r=range.substring(6).split("-",-1);if(r[0].isEmpty()){long last=Long.parseLong(r[1]);if(last<=0)return invalidRange(length);a=Math.max(0,length-last);}else{a=Long.parseLong(r[0]);if(!r[1].isEmpty())b=Math.min(b,Long.parseLong(r[1]));}if(a>=length||a>b)return invalidRange(length);partial=true;}catch(NumberFormatException e){return invalidRange(length);}}
  Map<String,String> h=new HashMap<>();long count=b-a+1;h.put("Content-Length",Long.toString(count));h.put("Accept-Ranges","bytes");h.put("Cache-Control","no-store");if(partial)h.put("Content-Range","bytes "+a+"-"+b+"/"+length);String type=mime(path);if(head)return new WebResourceResponse(type,encoding(type),partial?206:200,partial?"Partial Content":"OK",h,new ByteArrayInputStream(new byte[0]));
  FileInputStream in=new FileInputStream(file);if(a>0)in.getChannel().position(a);InputStream bounded=new FilterInputStream(in){long left=count;@Override public int read()throws IOException{if(left<=0)return -1;int v=super.read();if(v>=0)left--;return v;}@Override public int read(byte[] x,int off,int len)throws IOException{if(len==0)return 0;if(left<=0)return -1;int n=super.read(x,off,(int)Math.min(left,len));if(n>0)left-=n;return n;}};
  return new WebResourceResponse(type,encoding(type),partial?206:200,partial?"Partial Content":"OK",h,bounded);
 }
 static WebResourceResponse invalidRange(long length){Map<String,String> h=new HashMap<>();h.put("Content-Range","bytes */"+length);return new WebResourceResponse("text/plain","UTF-8",416,"Range Not Satisfiable",h,new ByteArrayInputStream(new byte[0]));}
 static String encoding(String type){return type.startsWith("text/")||type.contains("javascript")||type.contains("json")?"UTF-8":null;}
 static String mime(String p){String t=p.toLowerCase(Locale.US);if(t.endsWith(".mjs")||t.endsWith(".js"))return "application/javascript";if(t.endsWith(".html"))return "text/html";if(t.endsWith(".css"))return "text/css";if(t.endsWith(".json")||t.endsWith(".webmanifest"))return "application/json";if(t.endsWith(".wasm"))return "application/wasm";if(t.endsWith(".png"))return "image/png";if(t.endsWith(".jpg")||t.endsWith(".jpeg"))return "image/jpeg";if(t.endsWith(".svg"))return "image/svg+xml";if(t.endsWith(".mp3"))return "audio/mpeg";if(t.endsWith(".wav"))return "audio/wav";if(t.endsWith(".webm"))return "video/webm";if(t.endsWith(".mp4"))return "video/mp4";if(t.endsWith(".webp"))return "image/webp";if(t.endsWith(".ogg")||t.endsWith(".opus"))return "audio/ogg";if(t.endsWith(".m4a"))return "audio/mp4";if(t.endsWith(".woff2"))return "font/woff2";if(t.endsWith(".woff"))return "font/woff";String m=URLConnection.guessContentTypeFromName(p);return m==null?"application/octet-stream":m;}
 static WebResourceResponse reply(int code,String reason,String body){return new WebResourceResponse("text/plain","UTF-8",code,reason,Collections.emptyMap(),new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));}
}
