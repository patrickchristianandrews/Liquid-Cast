package com.liquidcast.app;
import android.content.Context;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import java.util.*;
import org.json.*;
/** Runs reviewed original qBittorrent plugins through the actual upstream Nova3 dispatcher. */
final class NovaSearchBridge {
 static synchronized Python runtime(Context context){if(!Python.isStarted())Python.start(new AndroidPlatform(context.getApplicationContext()));return Python.getInstance();}
 static ArrayList<LiquidTorrentSearch.Hit> run(Context context,String plugin,String q,int category)throws Exception{
 String cat=category==LiquidTorrentSearch.AUDIO?"music":"all";
 String json=runtime(context).getModule("nova_runner").callAttr("run",plugin,q,cat).toString();
 JSONArray rows=new JSONArray(json);ArrayList<LiquidTorrentSearch.Hit> out=new ArrayList<>();
 for(int n=0;n<rows.length();n++){JSONObject r=rows.getJSONObject(n);String url=r.optString("link");if(!TorrentFeed.magnet(url)&&!TorrentFeed.file(url))continue;LiquidTorrentSearch.Hit h=new LiquidTorrentSearch.Hit();h.title=r.optString("name");if(h.title.trim().isEmpty())continue;h.source="torrentscsv".equals(plugin)?"torrents-csv":"Solid Torrents";h.license="Confirm you have permission to download and share";h.url=url;h.hash=TorrentFeed.hash(url);h.page=r.optString("desc_link");h.size=r.optLong("size",-1);h.seeds=r.optInt("seeds",-1);h.peers=r.optInt("leech",-1);h.verifiedTorrent=true;out.add(h);}
 return out;
 }
 static String capabilities(Context context){return runtime(context).getModule("nova_runner").callAttr("capabilities").toString();}
}
