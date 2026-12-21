package com.my.newproject59;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
public final class DeckLinkActivity extends Activity {
 @Override public void onCreate(Bundle b){super.onCreate(b);String id=Deck.route(getIntent());Intent i=new Intent(this,MainActivity.class);if(!id.isEmpty())i.setData(android.net.Uri.parse("playdeck://play/"+id));i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);startActivity(i);finish();}
}
