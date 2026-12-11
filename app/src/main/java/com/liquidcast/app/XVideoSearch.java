package com.liquidcast.app;
import org.json.*;
import java.util.*;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
final class XVideoSearch {
 static class Video{final String duration,posted,text,url;Video(String d,String p,String t,String u){duration=d;posted=p;text=t;url=u;}}
 static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
 static String date(long millis){SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US);f.setTimeZone(TimeZone.getTimeZone("UTC"));return f.format(new Date(millis));}
 static boolean matches(long ms,int band){if(ms<=0)return false;switch(band){case 1:return ms<60000;case 2:return ms>=60000&&ms<300000;case 3:return ms>=300000&&ms<900000;case 4:return ms>=900000&&ms<1800000;case 5:return ms>=1800000;default:return true;}}
 static ArrayList<Video> search(String query,int age,int band,String token)throws Exception{
  boolean archive=age==0||age>=5;String q=query.trim();if(q.isEmpty())q="has:videos -is:retweet";else q="("+q+") has:videos -is:retweet";
  String base="https://api.x.com/2/tweets/search/"+(archive?"all":"recent")+"?query="+enc(q)+"&max_results=50&tweet.fields=created_at,attachments&expansions=attachments.media_keys&media.fields=type,duration_ms";
  if(age>0){Calendar c=Calendar.getInstance();if(age==1){c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);}else c.add(Calendar.DAY_OF_YEAR,-new int[]{0,0,1,3,7,30,365}[age]);long start=c.getTimeInMillis();if(age==4)start+=60000;if(System.currentTimeMillis()-start<30000)start=System.currentTimeMillis()-30000;base+="&start_time="+enc(date(start));}
  ArrayList<Video> result=new ArrayList<>();Set<String> seen=new HashSet<>();String next=null;
  for(int page=0;page<3;page++){HttpURLConnection conn=(HttpURLConnection)new URL(base+(next==null?"":"&next_token="+enc(next))).openConnection();conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(20000);conn.setRequestProperty("Authorization","Bearer "+token);conn.setRequestProperty("Accept","application/json");JSONObject obj;try{if(conn.getResponseCode()!=200)throw new IOException("X API status "+conn.getResponseCode());try(InputStream in=conn.getInputStream()){obj=new JSONObject(LiveCatalog.read(in));}}finally{conn.disconnect();}
   HashMap<String,Long> duration=new HashMap<>();JSONObject inc=obj.optJSONObject("includes");JSONArray media=inc==null?null:inc.optJSONArray("media");if(media!=null)for(int i=0;i<media.length();i++){JSONObject m=media.optJSONObject(i);if(m!=null&&"video".equals(m.optString("type")))duration.put(m.optString("media_key"),m.optLong("duration_ms",0));}
   JSONArray data=obj.optJSONArray("data");if(data!=null)for(int i=0;i<data.length();i++){JSONObject t=data.optJSONObject(i);if(t==null)continue;String id=t.optString("id");if(!id.matches("[0-9]+"))continue;JSONObject a=t.optJSONObject("attachments");JSONArray keys=a==null?null:a.optJSONArray("media_keys");if(keys==null)continue;for(int j=0;j<keys.length();j++){long ms=duration.getOrDefault(keys.optString(j),0L);if(!matches(ms,band)||!seen.add(id))continue;String d=String.format(Locale.US,"%d:%02d",ms/60000,(ms/1000)%60);String desc=t.optString("text").replaceAll("\\s+"," ");if(desc.length()>160)desc=desc.substring(0,157)+"…";result.add(new Video(d,t.optString("created_at").replace("T"," ").replace("Z"," UTC"),desc,"https://x.com/i/status/"+id));break;}}
   JSONObject meta=obj.optJSONObject("meta");next=meta==null?null:meta.optString("next_token",null);if(next==null||next.isEmpty())break;
  }return result;
 }
}