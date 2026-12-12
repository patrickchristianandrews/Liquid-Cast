package com.liquidcast.app;
import android.content.*;import android.net.Uri;import android.widget.*;import java.io.*;import java.util.*;
/** Reviewed plugin catalog. Import validates byte-for-byte against bundled sources before enabling. */
final class NovaPluginManager {
 static final int IMPORT_REQUEST=101;
 static final String[] IDS={"torrentscsv","solidtorrents"};
 static final String[] NAMES={"torrents-csv","Solid Torrents"};
 static final String[] DETAILS={"Original upstream qBittorrent plugin · v1.8","Original upstream qBittorrent plugin · v2.9"};
 final MainActivity a;final SharedPreferences prefs;
 NovaPluginManager(MainActivity a){this.a=a;prefs=a.getSharedPreferences("cinema",0);}
 static boolean installed(SharedPreferences p,String id){return p.getBoolean("nova_installed_"+id,true);}
 static boolean enabled(SharedPreferences p,String id){return installed(p,id)&&p.getBoolean("nova_enabled_"+id,true);}
 void set(String id,boolean installed,boolean enabled){prefs.edit().putBoolean("nova_installed_"+id,installed).putBoolean("nova_enabled_"+id,enabled).apply();}
 void show(){LinearLayout c=a.scroll();c.addView(a.text("Search plugins",30));LinearLayout header=a.surface(c,0xffe5ddfa);header.addView(a.text("qBittorrent Nova3",23));header.addView(a.text("Actual upstream Python dispatcher • Android adapter • v1.56",14));header.addView(a.text("Install, enable, disable or remove reviewed search providers. Changes are saved automatically.",14));
 for(int n=0;n<IDS.length;n++){final String id=IDS[n];boolean has=installed(prefs,id);LinearLayout card=a.surface(c,0xffe5f3ed);card.addView(a.text(NAMES[n],20));card.addView(a.text(DETAILS[n],13));card.addView(a.text(has?"Installed":"Available to install",13));if(has){Switch toggle=new Switch(a);toggle.setText("Enabled for search");toggle.setTextColor(MainActivity.INK);toggle.setChecked(enabled(prefs,id));toggle.setOnCheckedChangeListener((v,b)->set(id,true,b));card.addView(toggle);a.add(card,"Remove plugin",()->{set(id,false,false);show();});}else a.primaryAdd(card,"Install plugin",()->{set(id,true,true);show();});}
 a.primaryAdd(c,"Install from .py file",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);a.startActivityForResult(i,IMPORT_REQUEST);});
 a.add(c,"Check engine & installed plugin capabilities",()->{TextView status=a.text("Checking upstream dispatcher…",13);c.addView(status);new Thread(()->{try{String xml=NovaSearchBridge.capabilities(a.getApplicationContext());a.runOnUiThread(()->{if(!a.isDestroyed()&&status.isAttachedToWindow())status.setText(xml);});}catch(Exception e){a.runOnUiThread(()->{if(!a.isDestroyed()&&status.isAttachedToWindow())status.setText("Engine diagnostic failed. Reopen and retry.");});}}).start();});
 a.add(c,"Optional Torznab feeds",()->{if(a.cinema==null)a.cinema=new LiquidCinema(a);a.cinema.sources();});a.add(c,"Back to qBittorrent Search",a::torrentSearch);c.addView(a.text("For safety, executable imports must match a reviewed bundled plugin. Unreviewed scripts are not executed. Plugin code updates ship with verified app releases; this screen does not download arbitrary code.",13));}
 void importFile(Uri uri){new Thread(()->{String matched=null;try(InputStream in=a.getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open file");byte[] raw=TorrentCatalog.read(in,200000);for(String id:IDS)try(InputStream asset=a.getAssets().open("nova-reviewed/"+id+".py")){byte[] expected=TorrentCatalog.read(asset,200000);if(Arrays.equals(raw,expected)){matched=id;break;}}}catch(Exception ignored){}String id=matched;a.runOnUiThread(()->{if(a.isDestroyed())return;if(id==null){a.say("Plugin is not a reviewed compatible version. No code was executed.");return;}set(id,true,true);show();a.say("Reviewed plugin installed.");});}).start();}
}
