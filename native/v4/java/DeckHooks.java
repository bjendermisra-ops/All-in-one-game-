package com.my.newproject59;
import android.webkit.WebResourceResponse;
import org.json.JSONObject;
final class DeckHooks {
 final DeckStore store; final JSONObject catalog;
 DeckHooks(DeckStore s)throws Exception{store=s;catalog=new JSONObject(DeckStore.read(s.resources.openRawResource(s.resource("pd_hooks")),128*1024));}
 WebResourceResponse get(DeckStore.Item g,String path,boolean head){
  if(head)return null;
  JSONObject game=catalog.optJSONObject(g.id),file=g.files.optJSONObject(path);
  if(game==null||file==null)return null;
  java.util.Iterator<String> all=game.keys();while(all.hasNext()){String key=all.next();JSONObject f=g.files.optJSONObject(key),adapter=game.optJSONObject(key);if(f==null||adapter==null||!adapter.optString("sha").equals(f.optString("sha"))||store.resource(adapter.optString("res"))==0)return null;}
  JSONObject patch=game.optJSONObject(path);if(patch==null||!patch.optString("sha").equals(file.optString("sha")))return null;
  int res=store.resource(patch.optString("res"));if(res==0)return null;
  String mime=DeckStore.mime(path);return new WebResourceResponse(mime,DeckStore.encoding(mime),store.resources.openRawResource(res));
 }
}
