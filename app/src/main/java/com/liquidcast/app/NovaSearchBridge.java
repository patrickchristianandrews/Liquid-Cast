package com.liquidcast.app;
import android.content.Context;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import java.util.*;
import org.json.*;
/** Calls the embedded Python interpreter, not the Java catalog fallback. */
final class NovaSearchBridge {
 static synchronized Python runtime(Context context){if(!Python.isStarted())Python.start(new AndroidPlatform(context.getApplicationContext()));return Python.getInstance();}
 static ArrayList<LiquidTorrentSearch.Hit> run(Context context,String plugin,String q,int category)throws Exception{
 String cat=category==LiquidTorrentSearch.VIDEO?"movies":category==LiquidTorrentSearch.AUDIO?"music":"all";
 String json=runtime(context).getModule("nova_runner").callAttr("run",plugin,q,cat).toString();
 JSONArray rows=new JSONArray(json);ArrayList<LiquidTorrentSearch.Hit> out=new ArrayList<>();
 for(int n=0;n<rows.length();n++){JSONObject r=rows.getJSONObject(n);String id=r.optString("archive_id"),license=r.optString("license");if("publicdomain".equals(plugin)){String page=r.optString("desc_link");if(!TorrentFeed.https(page)||!java.util.Arrays.asList("publicdomaintorrents.info","www.publicdomaintorrents.info","publicdomaintorrents.com","www.publicdomaintorrents.com").contains(new java.net.URI(page).getHost())||!"/nshowmovie.html".equals(new java.net.URI(page).getPath()))continue;LiquidTorrentSearch.Hit h=new LiquidTorrentSearch.Hit();h.title=r.optString("name");h.source="Public Domain Torrents";h.license=license;h.page=page;h.resolver="publicdomain";out.add(h);continue;}if(!id.matches("[A-Za-z0-9_.-]{1,180}")||!(TorrentCatalog.allowedLicense(license)||"Public domain (uploader metadata)".equals(license)))continue;LiquidTorrentSearch.Hit h=new LiquidTorrentSearch.Hit();h.title=r.optString("name",id);h.source="Python plugin · Internet Archive";h.license=license;h.archive=new TorrentCatalog.Item(id,h.title,r.optString("mediatype"),license);h.page="https://archive.org/details/"+id;out.add(h);}
 return out;
 }
 static String capabilities(Context context){return runtime(context).getModule("nova_runner").callAttr("capabilities").toString();}
 static String resolve(Context context,String plugin,String page)throws Exception{return runtime(context).getModule("nova_runner").callAttr("resolve",plugin,page).toString();}
}
