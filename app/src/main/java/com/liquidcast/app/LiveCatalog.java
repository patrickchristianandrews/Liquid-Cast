package com.liquidcast.app;
import android.content.Context;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class LiveCatalog {
 static final String[] PROVIDERS={"All sources","Famelack","FreeInterTV","TheDaddy","Zeam"};
 static final String[] PAGES={"","https://famelack.com/tv/us","https://www.freeintertv.com/","https://thedaddy.li/24-7-channels.php","https://zeam.com/live"};
 static final String FEED="https://raw.githubusercontent.com/famelack/famelack-data/main/tv/countries/us.json";
 static final String MINE="My lists";
 static ArrayList<Channel> mine(List<Playlists.Entry> l,String list){ArrayList<Channel> r=new ArrayList<>();for(Playlists.Entry e:l){Channel c=new Channel(e.name,MINE,e.url,e.group.isEmpty()?list:e.group,new ArrayList<>(Collections.singletonList(e.url)));c.list=list;r.add(c);}return r;}
 static class Channel {String list="";
  final String name,provider,page,details; final ArrayList<String> streams;
  Channel(String n,String p,String u,String d,ArrayList<String> s){name=n;provider=p;page=u;details=d;streams=s;}
  String key(){return provider+"|"+page;}
  JSONObject json() throws JSONException {return new JSONObject().put("name",name).put("provider",provider).put("page",page).put("details",details).put("list",list).put("streams",new JSONArray(streams));}
 }
 static int provider(String url){try{String h=new URI(url).getHost();if(h==null)return 0;h=h.toLowerCase(Locale.ROOT);for(int i=1;i<PAGES.length;i++){String p=new URI(PAGES[i]).getHost().replaceFirst("^www\\.","");if(h.equals(p)||h.endsWith("."+p))return i;}}catch(Exception ignored){}return 0;}
 static ArrayList<Channel> parseFamelack(String json) throws JSONException {
  JSONArray a=new JSONArray(json); LinkedHashMap<String,Channel> result=new LinkedHashMap<>();
  for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String id=o.optString("nanoid"),name=o.optString("name").trim();if(name.isEmpty()||!id.matches("[A-Za-z0-9_-]+"))continue;
   ArrayList<String> streams=new ArrayList<>();JSONObject sources=o.optJSONObject("sources");JSONArray links=sources==null?null:sources.optJSONArray("streams");if(links!=null)for(int k=0;k<links.length();k++){String u=links.optString(k);if(MediaTypes.http(u)&&!streams.contains(u))streams.add(u);}
   JSONArray langs=o.optJSONArray("languages");StringBuilder lang=new StringBuilder();if(langs!=null)for(int k=0;k<langs.length();k++){if(k>0)lang.append(", ");lang.append(langs.optString(k));}
   Channel c=new Channel(name,"Famelack","https://famelack.com/tv/us/"+id,"US"+(lang.length()>0?" • "+lang:"")+(o.optBoolean("isGeoBlocked")?" • Region restricted":""),streams);result.put(c.key(),c);
  }return new ArrayList<>(result.values());
 }
 static ArrayList<Channel> download() throws Exception {
  HttpURLConnection c=(HttpURLConnection)new URL(FEED).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(20000);c.setRequestProperty("Accept","application/json");
  try{if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());try(InputStream in=c.getInputStream()){return parseFamelack(read(in));}}finally{c.disconnect();}
 }
 static String read(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()+n>12_000_000)throw new IOException("Directory too large");b.write(buf,0,n);}return new String(b.toByteArray(),StandardCharsets.UTF_8);}
 static ArrayList<Channel> load(Context c){ArrayList<Channel> result=new ArrayList<>();try(InputStream in=c.openFileInput("live-catalog.json")){JSONArray a=new JSONArray(read(in));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);ArrayList<String>s=new ArrayList<>();JSONArray arr=o.optJSONArray("streams");if(arr!=null)for(int j=0;j<arr.length();j++)s.add(arr.getString(j));Channel k=new Channel(o.getString("name"),o.getString("provider"),o.getString("page"),o.optString("details"),s);k.list=o.optString("list");result.add(k);}}catch(Exception ignored){}return result;}
 static void save(Context c,Collection<Channel> channels)throws Exception{JSONArray a=new JSONArray();for(Channel ch:channels)a.put(ch.json());android.util.AtomicFile f=new android.util.AtomicFile(new File(c.getFilesDir(),"live-catalog.json"));FileOutputStream out=f.startWrite();try{out.write(a.toString().getBytes(StandardCharsets.UTF_8));f.finishWrite(out);}catch(Exception e){f.failWrite(out);throw e;}}
 static final String PAGE_LINKS="JSON.stringify(Array.from(document.querySelectorAll('a[href]')).filter(a=>a.getClientRects().length>0).map(a=>({url:a.href,name:(a.innerText||a.getAttribute('aria-label')||a.getAttribute('title')||a.querySelector('img')?.alt||'').trim()})).filter(x=>x.name&&x.name.length<=140))";
 static ArrayList<Channel> parsePage(String raw,int p)throws Exception{ArrayList<Channel> result=new ArrayList<>();if(p<2||p>4)return result;Object decoded=new JSONTokener(raw).nextValue();if(!(decoded instanceof String))return result;JSONArray a=new JSONArray((String)decoded);for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String name=o.optString("name").replaceAll("\\s+"," ").trim(),u=o.optString("url");if(name.isEmpty()||provider(u)!=p||!MediaTypes.http(u))continue;URI uri=new URI(u);String path=uri.getPath()==null?"":uri.getPath(),query=uri.getQuery()==null?"":uri.getQuery();boolean ok=p==2?(path.matches("/view/id-\\d+.*")||query.matches("(?i).*(^|&)idtv=\\d+(&.*|$)")):p==3?path.matches("(?i).*/(?:stream|watch|cast|channel)[-_]?\\d+(?:\\.php|\\.html)?/?"):query.matches("(?i)(?:.*&)?cid=\\d+(?:&.*)?");if(ok)result.add(new Channel(name,PROVIDERS[p],u,"Provider page",new ArrayList<>()));}return result;}
}