/*
 * Adapted from XCast TweetParser and TweetVideoResolver (MIT).
 * Copyright (c) 2026 XCast contributors.
 * See assets/XCast-LICENSE.txt.
 */
package com.liquidcast.app;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
final class XPublicVideo {
 static final Pattern STATUS=Pattern.compile("https?://(?:www\\.)?(?:mobile\\.)?(?:x\\.com|twitter\\.com|vxtwitter\\.com|fxtwitter\\.com)/[^/\\s]+/status(?:es)?/(\\d{8,25})(?!\\d)",Pattern.CASE_INSENSITIVE);
 static final Pattern SIZE=Pattern.compile("(\\d{2,5})x(\\d{2,5})");
 static String id(String s){if(s==null)return null;Matcher m=STATUS.matcher(s);if(m.find())return m.group(1);return s.trim().matches("\\d{8,25}")?s.trim():null;}
 static boolean cdn(String url){try{URI u=new URI(url);String h=u.getHost();return "https".equalsIgnoreCase(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&h!=null&&h.equalsIgnoreCase("video.twimg.com")&&u.getPath()!=null&&u.getPath().toLowerCase(Locale.ROOT).endsWith(".mp4");}catch(Exception e){return false;}}
 static class Variant{final String url;final int width,height,bitrate;Variant(String u,int b){url=u;bitrate=b;Matcher m=SIZE.matcher(u);int w=0,h=0;if(m.find()){w=Integer.parseInt(m.group(1));h=Integer.parseInt(m.group(2));}width=w;height=h;}String label(){return (width>0&&height>0?width+" × "+height:"MP4 • resolution unknown")+(bitrate>0?String.format(Locale.US," • %.1f Mbps",bitrate/1000000.0):"");}int rank(){int shortSide=Math.min(width,height),longSide=Math.max(width,height);return shortSide>1080||longSide>1920?0:shortSide==0?1:2;} }
 static class Video{String id,title,author;long duration;ArrayList<Variant> variants=new ArrayList<>();}
 static void add(Map<String,Variant> out,String u,int b){if(cdn(u)&&(!out.containsKey(u)||out.get(u).bitrate<b))out.put(u,new Variant(u,b));}
 static Video resolve(String id)throws Exception{if(id==null||!id.matches("\\d{8,25}"))throw new IOException("Invalid post ID");for(String endpoint:new String[]{"https://api.fxtwitter.com/status/","https://api.vxtwitter.com/i/status/"}){try{HttpURLConnection c=(HttpURLConnection)new URL(endpoint+id).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");JSONObject root;try{if(c.getResponseCode()!=200)continue;try(InputStream in=c.getInputStream()){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>2000000)throw new IOException("Lookup too large");out.write(buf,0,n);}root=new JSONObject(out.toString("UTF-8"));}}finally{c.disconnect();}
 Video resolved=parse(id,root);if(resolved!=null)return resolved;
 }catch(Exception ignored){} }throw new IOException("No public MP4 found. The post may be private, restricted, live-only or unavailable.");}
 static Video parse(String id,JSONObject root){ JSONObject t=root.optJSONObject("tweet");if(t==null)t=root;JSONObject media=t.optJSONObject("media");JSONArray videos=media==null?null:media.optJSONArray("videos");Video v=new Video();v.id=id;v.title=t.optString("text",t.optString("full_text","X video"));if(v.title.trim().isEmpty())v.title="X video";if(v.title.length()>160)v.title=v.title.substring(0,157)+"…";JSONObject a=t.optJSONObject("author");v.author=a==null?"":a.optString("screen_name",a.optString("username",""));Map<String,Variant> variants=new LinkedHashMap<>();
 if(videos!=null&&videos.length()>0){JSONObject video=videos.optJSONObject(0);if(video!=null){v.duration=video.has("duration_millis")?video.optLong("duration_millis"):Math.round(video.optDouble("duration",0)*1000);add(variants,video.optString("url"),0);for(String key:new String[]{"variants","formats"}){JSONArray arr=video.optJSONArray(key);if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject obj=arr.optJSONObject(i);if(obj!=null)add(variants,obj.optString("url"),obj.optInt("bitrate"));}}}}
 if(variants.isEmpty()){JSONArray arr=t.optJSONArray("media_extended");if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o!=null&&"video".equals(o.optString("type")))add(variants,o.optString("url"),0);}}
 v.variants.addAll(variants.values());v.variants.sort((x,y)->{int cmp=Integer.compare(y.rank(),x.rank());if(cmp!=0)return cmp;cmp=Long.compare((long)y.width*y.height,(long)x.width*x.height);return cmp!=0?cmp:Integer.compare(y.bitrate,x.bitrate);});if(!v.variants.isEmpty())return v;return null;
 }
}