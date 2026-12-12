package com.liquidcast.app;
import android.content.Context;
import com.chaquo.python.Python;
import com.chaquo.python.PyObject;
import com.chaquo.python.android.AndroidPlatform;
import java.io.*;
import java.util.*;
import org.json.*;
final class NovaSearchBridge {
 static boolean configured=false;
 static synchronized Python runtime(Context context){if(!Python.isStarted())Python.start(new AndroidPlatform(context.getApplicationContext()));return Python.getInstance();}
 static synchronized PyObject module(Context context)throws Exception{
  PyObject mod=runtime(context).getModule("nova_runner");
  if(!configured){
   JSONArray bundles=new JSONArray();
   String[] files=context.getAssets().list("nova-reviewed");
   if(files!=null)for(String file:files){if(!file.endsWith(".py"))continue;JSONObject o=new JSONObject();try(InputStream in=context.getAssets().open("nova-reviewed/"+file)){o.put("source",new String(TorrentCatalog.read(in,200000),java.nio.charset.StandardCharsets.UTF_8));}
   o.put("origin","https://raw.githubusercontent.com/qbittorrent/search-plugins/master/nova3/engines/"+file);bundles.put(o);}
   mod.callAttr("configure",new File(context.getFilesDir(),"nova3/engines").getAbsolutePath(),bundles.toString());
   configured=true;
  }return mod;
 }
 static JSONArray catalog(Context c)throws Exception{return new JSONArray(module(c).callAttr("catalog").toString());}
 static JSONObject inspect(Context c,String s)throws Exception{return new JSONObject(module(c).callAttr("inspect",s).toString());}
 static String install(Context c,String s,String origin,String sha)throws Exception{return module(c).callAttr("install",s,origin,sha).toString();}
 static void restore(Context c,String id)throws Exception{module(c).callAttr("restore",id);}
 static void remove(Context c,String id)throws Exception{module(c).callAttr("remove",id);}
 static String source(Context c,String id)throws Exception{return module(c).callAttr("source",id).toString();}
 static ArrayList<LiquidTorrentSearch.Hit> run(Context context,String plugin,String label,String q,int category)throws Exception{
 String cat=LiquidTorrentSearch.CATEGORIES[category];
 String json=module(context).callAttr("run",plugin,q,cat).toString();
 JSONArray rows=new JSONArray(json);ArrayList<LiquidTorrentSearch.Hit> out=new ArrayList<>();
 for(int n=0;n<rows.length();n++){JSONObject r=rows.getJSONObject(n);String url=r.optString("link");if(!TorrentFeed.magnet(url)&&!TorrentFeed.file(url))continue;LiquidTorrentSearch.Hit h=new LiquidTorrentSearch.Hit();h.title=r.optString("name");if(h.title.trim().isEmpty())continue;h.source=label;h.license="Confirm you have permission to download and share";h.url=url;h.hash=TorrentFeed.hash(url);h.page=r.optString("desc_link");h.size=r.optLong("size",-1);h.seeds=r.optInt("seeds",-1);h.peers=r.optInt("leech",-1);h.verifiedTorrent=true;out.add(h);}
 return out;
 }
}
