package com.my.newproject59;
import android.content.Context;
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
  final String id,name,url,orientation,version; final JSONObject files; final long bytes;
  Item(JSONObject o)throws JSONException{id=o.getString("id");name=o.getString("name");url=o.getString("url");orientation=o.optString("orientation");version=o.getString("version");files=o.getJSONObject("files");bytes=o.getLong("bytes");}
  String origin(){return "https://"+id+".playdeck.invalid/";}
 }
 final Context ctx; final File root,objects; final Map<String,Item> items=new LinkedHashMap<>();
 final Set<String> busy=Collections.newSetFromMap(new ConcurrentHashMap<String,Boolean>());
 final Object[] locks=new Object[64]; final ExecutorService prefetch=Executors.newSingleThreadExecutor();
 DeckStore(Context c)throws Exception{ctx=c.getApplicationContext();root=new File(ctx.getFilesDir(),"playdeck");objects=new File(root,"objects");objects.mkdirs();for(int i=0;i<locks.length;i++)locks[i]=new Object();
  int res=c.getResources().getIdentifier("playdeck_catalog","raw",c.getPackageName());
  JSONObject baked=new JSONObject(read(c.getResources().openRawResource(res),2*1024*1024));
  Map<String,Item> base=parse(baked,null);items.putAll(base);
  File update=new File(root,"catalog.json");if(update.isFile())try{Map<String,Item> latest=parse(new JSONObject(read(new FileInputStream(update),2*1024*1024)),base);items.clear();items.putAll(latest);}catch(Exception ignored){}
 }
 static String read(InputStream in,int cap)throws IOException{try(InputStream s=in;ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=s.read(b))!=-1){if(out.size()+n>cap)throw new IOException("Too large");out.write(b,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}}
 static Map<String,Item> parse(JSONObject obj,Map<String,Item> trusted)throws Exception{
  if(obj.getInt("schema")!=1)throw new IOException("schema");JSONArray arr=obj.getJSONArray("games");if(arr.length()!=15)throw new IOException("catalog count");
  Map<String,Item> map=new LinkedHashMap<>();for(int i=0;i<arr.length();i++){Item g=new Item(arr.getJSONObject(i));if(!g.id.matches("[a-z]{2,10}")||map.containsKey(g.id)||g.bytes<=0||g.bytes>100L*1024*1024||g.files.length()>1500||!g.files.has("index.html"))throw new IOException("Invalid game");
   if(trusted!=null&&(!trusted.containsKey(g.id)||!trusted.get(g.id).url.equals(g.url)))throw new IOException("Changed origin");
   URI u=new URI(g.url);if(!"https".equals(u.getScheme())||u.getHost()==null||!u.getHost().endsWith(".vercel.app")||!g.url.endsWith("/"))throw new IOException("Bad origin");
   long total=0;Iterator<String> names=g.files.keys();while(names.hasNext()){String p=names.next();JSONObject f=g.files.getJSONObject(p);long n=f.getLong("n");if(!safe(p)||n<0||n>MAX_FILE||!f.getString("sha").matches("[0-9a-f]{64}"))throw new IOException("Bad file");total+=n;}if(total!=g.bytes)throw new IOException("Size");map.put(g.id,g);}
  return map;
 }
 static boolean safe(String p){return p!=null&&!p.isEmpty()&&!p.startsWith("/")&&!p.contains("\\")&&!p.contains(":")&&!p.contains("?")&&!p.contains("#")&&!p.contains("%")&&!Arrays.asList(p.split("/",-1)).contains("..")&&!Arrays.asList(p.split("/",-1)).contains(".")&&!Arrays.asList(p.split("/",-1)).contains("");}
 boolean online(){try{ConnectivityManager cm=(ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE);NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());return n!=null&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)&&n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);}catch(Exception e){return false;}}
 boolean wifi(){try{return !((ConnectivityManager)ctx.getSystemService(Context.CONNECTIVITY_SERVICE)).isActiveNetworkMetered();}catch(Exception e){return false;}}
 File entry(JSONObject f){return new File(objects,f.optString("sha"));}
 boolean exists(JSONObject f){File p=entry(f);return p.isFile()&&p.length()==f.optLong("n");}
 long saved(Item g){long n=0;Iterator<String> it=g.files.keys();while(it.hasNext()){JSONObject f=g.files.optJSONObject(it.next());if(exists(f))n+=f.optLong("n");}return n;}
 boolean ready(Item g){Iterator<String> it=g.files.keys();while(it.hasNext())if(!exists(g.files.optJSONObject(it.next())))return false;return true;}
 long used(){long n=0;File[] ff=objects.listFiles();if(ff!=null)for(File f:ff)if(f.isFile())n+=f.length();return n;}
 static HttpURLConnection connect(String url)throws IOException{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","identity");if(c.getResponseCode()!=200){c.disconnect();throw new IOException("HTTP request failed");}return c;}
 File get(Item g,String path)throws Exception{
  JSONObject f=g.files.optJSONObject(path);if(f==null||!safe(path))throw new FileNotFoundException(path);
  String sha=f.getString("sha");synchronized(locks[(sha.hashCode()&0x7fffffff)%locks.length]){
   File dst=entry(f);if(exists(f))return dst;if(!online())throw new IOException("Offline");
   long size=f.getLong("n");if(objects.getUsableSpace()<size+24L*1024*1024||used()+size>LIMIT)throw new IOException("Storage full");
   File temp=File.createTempFile("part-",".tmp",objects);HttpURLConnection con=null;
   try{String encoded=Uri.encode(path,"/");con=connect(g.url+encoded);MessageDigest h=MessageDigest.getInstance("SHA-256");long total=0;
    try(InputStream in=con.getInputStream();FileOutputStream out=new FileOutputStream(temp)){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){total+=n;if(total>size)throw new IOException("Changed file");out.write(b,0,n);h.update(b,0,n);}out.getFD().sync();}
    StringBuilder hex=new StringBuilder();for(byte b:h.digest())hex.append(String.format(Locale.US,"%02x",b&255));if(total!=size||!hex.toString().equals(sha))throw new IOException("Release changed; update catalog");
    if(dst.exists()&&!dst.delete())throw new IOException("Replace failed");if(!temp.renameTo(dst))throw new IOException("Commit failed");return dst;
   }finally{if(con!=null)con.disconnect();temp.delete();}
  }
 }
 interface Progress{void change(String id,boolean done,String error);}
 void save(Item g,boolean onlyWifi,Progress p){if(ready(g)||!busy.add(g.id))return;prefetch.execute(()->{String error=null;try{if(onlyWifi&&!wifi())throw new IOException("Waiting for Wi-Fi");List<String> paths=new ArrayList<>();g.files.keys().forEachRemaining(paths::add);paths.sort((a,b)->Boolean.compare(!a.equals("index.html"),!b.equals("index.html")));for(String path:paths){if(onlyWifi&&!wifi())throw new IOException("Waiting for Wi-Fi");get(g,path);p.change(g.id,false,null);}}catch(Exception e){error=e.getMessage();}finally{busy.remove(g.id);p.change(g.id,true,error);}});}
 synchronized void remove(Item g){if(busy.contains(g.id))return;Set<String> shared=new HashSet<>();for(Item x:items.values())if(x!=g){Iterator<String> it=x.files.keys();while(it.hasNext())shared.add(x.files.optJSONObject(it.next()).optString("sha"));}Iterator<String> it=g.files.keys();while(it.hasNext()){JSONObject f=g.files.optJSONObject(it.next());if(!shared.contains(f.optString("sha")))entry(f).delete();}}
 void refresh(){prefetch.execute(()->{if(!online())return;File file=new File(root,"catalog.json");if(file.exists()&&System.currentTimeMillis()-file.lastModified()<86400000)return;HttpURLConnection con=null;File temp=null;try{con=connect(CATALOG);String raw=read(con.getInputStream(),2*1024*1024);parse(new JSONObject(raw),items);temp=new File(root,"catalog.tmp");try(FileOutputStream out=new FileOutputStream(temp)){out.write(raw.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}if(!temp.renameTo(file))temp.delete();}catch(Exception ignored){}finally{if(con!=null)con.disconnect();if(temp!=null)temp.delete();}});}
 static String mime(String p){String t=p.toLowerCase(Locale.US);if(t.endsWith(".mjs")||t.endsWith(".js"))return "application/javascript";if(t.endsWith(".html"))return "text/html";if(t.endsWith(".css"))return "text/css";if(t.endsWith(".json")||t.endsWith(".webmanifest"))return "application/json";if(t.endsWith(".wasm"))return "application/wasm";if(t.endsWith(".png"))return "image/png";if(t.endsWith(".jpg")||t.endsWith(".jpeg"))return "image/jpeg";if(t.endsWith(".svg"))return "image/svg+xml";if(t.endsWith(".mp3"))return "audio/mpeg";if(t.endsWith(".wav"))return "audio/wav";if(t.endsWith(".webm"))return "video/webm";if(t.endsWith(".mp4"))return "video/mp4";if(t.endsWith(".webp"))return "image/webp";if(t.endsWith(".ogg")||t.endsWith(".opus"))return "audio/ogg";if(t.endsWith(".m4a"))return "audio/mp4";if(t.endsWith(".woff2"))return "font/woff2";String m=URLConnection.guessContentTypeFromName(p);return m==null?"application/octet-stream":m;}
 static WebResourceResponse reply(int code,String reason,String body){return new WebResourceResponse("text/plain","UTF-8",code,reason,Collections.emptyMap(),new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));}
 static WebResourceResponse serve(File f,String path,String range)throws Exception{
  long length=f.length(),a=0,b=length-1;boolean partial=false;
  if(range!=null&&range.matches("bytes=[0-9]+-[0-9]*")){String[] r=range.substring(6).split("-",-1);try{a=Long.parseLong(r[0]);if(!r[1].isEmpty())b=Math.min(b,Long.parseLong(r[1]));partial=a<=b&&a<length;}catch(Exception ignored){}if(!partial)return reply(416,"Range Not Satisfiable","");}
  final FileInputStream stream=new FileInputStream(f);if(a>0)stream.getChannel().position(a);final long count=b-a+1;
  Map<String,String> headers=new HashMap<>();headers.put("Content-Length",Long.toString(count));headers.put("Accept-Ranges","bytes");headers.put("Cache-Control","no-store");headers.put("X-Content-Type-Options","nosniff");if(partial)headers.put("Content-Range","bytes "+a+"-"+b+"/"+length);
  InputStream bounded=new FilterInputStream(stream){long left=count;public int read()throws IOException{if(left<=0)return -1;int v=super.read();if(v>=0)left--;return v;}public int read(byte[] x,int off,int len)throws IOException{if(left<=0)return -1;int n=super.read(x,off,(int)Math.min(left,len));if(n>0)left-=n;return n;}};
  String type=mime(path);return new WebResourceResponse(type,type.startsWith("text/")||type.contains("javascript")||type.contains("json")?"UTF-8":null,partial?206:200,partial?"Partial Content":"OK",headers,bounded);
 }
}
