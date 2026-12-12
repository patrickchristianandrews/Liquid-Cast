package com.liquidcast.app;
import android.content.SharedPreferences;
import android.widget.*;
import org.json.*;
final class NativeSearchSettings {
 final MainActivity a;final SharedPreferences prefs;
 NativeSearchSettings(MainActivity a){this.a=a;prefs=a.getSharedPreferences("cinema",0);}
 void show(){LinearLayout c=a.scroll();c.addView(a.text("Search providers",30));c.addView(a.text("Built-in TorrentSearch providers. Enable the sources you want to query.",15));JSONArray rows=NativeTorrentSearch.catalog();
 for(int i=0;i<rows.length();i++){JSONObject r=rows.optJSONObject(i);if(r==null)continue;String id=r.optString("id");LinearLayout card=a.surface(c,0xffe5f3ed);Switch s=new Switch(a);s.setText(r.optString("name"));s.setTextColor(MainActivity.INK);s.setChecked(NovaPluginManager.enabled(prefs,r));s.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("nova_enabled_"+id,b).apply());card.addView(s);card.addView(a.text(r.optString("url"),12));card.addView(a.text("Categories: "+r.optJSONArray("categories"),12));}
 a.add(c,"Optional Torznab feeds",()->{if(a.cinema==null)a.cinema=new LiquidCinema(a);a.cinema.sources();});
 Switch advanced=new Switch(a);advanced.setText("Include advanced qBittorrent Python plugins");advanced.setTextColor(MainActivity.INK);advanced.setChecked(prefs.getBoolean("enable_advanced_nova",false));advanced.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("enable_advanced_nova",b).apply());c.addView(advanced);a.add(c,"Manage advanced Python plugins",a::novaPlugins);a.primaryAdd(c,"Back to Torrent Search",a::torrentSearch);}
}
