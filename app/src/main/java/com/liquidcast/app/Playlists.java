package com.liquidcast.app;
import java.util.*;
/** Reads M3U channel lists and turns SRT subtitles into the kind a TV understands. No Android parts, so it can be tested anywhere. */
final class Playlists {
 static final class Entry{final String name,group,url;Entry(String n,String g,String u){name=n;group=g;url=u;}}
 static ArrayList<Entry> m3u(String text){ArrayList<Entry> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();String name="",group="";for(String raw:text.replace("\uFEFF","").split("\\r?\\n|\\r")){String l=raw.trim();if(l.isEmpty())continue;
  if(l.regionMatches(true,0,"#EXTINF:",0,8)){boolean q=false;int cut=-1;for(int i=8;i<l.length();i++){char c=l.charAt(i);if(c=='"')q=!q;else if(c==','&&!q){cut=i;break;}}name=cut<0?"":l.substring(cut+1).trim();group=attr(l,"group-title");if(name.isEmpty())name=attr(l,"tvg-name");continue;}
  if(l.regionMatches(true,0,"#EXTGRP:",0,8)){group=l.substring(8).trim();continue;}if(l.startsWith("#"))continue;
  int bar=l.indexOf('|');if(bar>0)l=l.substring(0,bar);if(MediaTypes.http(l)&&seen.add(l)&&out.size()<20000)out.add(new Entry(name.isEmpty()?last(l):name,group,l));name="";group="";}return out;}
 static String attr(String l,String key){int i=l.toLowerCase(Locale.ROOT).indexOf(key+"=\"");if(i<0)return "";int s=i+key.length()+2,e=l.indexOf('"',s);return e<0?"":l.substring(s,e).trim();}
 static String last(String u){String p=u.split("[?#]")[0];String n=p.substring(p.lastIndexOf('/')+1);return n.isEmpty()?u:n;}
 static boolean looksLikeList(String t){String s=t.replace("\uFEFF","").trim();return s.startsWith("#EXTM3U")&&!s.contains("#EXT-X-")||s.contains("#EXTINF:")&&!s.contains("#EXT-X-TARGETDURATION");}
 static String vtt(String s){s=s.replace("\uFEFF","").replace("\r\n","\n").replace('\r','\n').trim();if(s.startsWith("WEBVTT"))return s+"\n";StringBuilder b=new StringBuilder("WEBVTT\n\n");java.util.regex.Pattern t=java.util.regex.Pattern.compile("(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d{1,2}):(\\d{2}):(\\d{2})[,.](\\d{1,3}).*");int cues=0;
  for(String block:s.split("\\n[ \\t]*\\n+")){String[] l=block.split("\\n");for(int i=0;i<l.length;i++){java.util.regex.Matcher m=t.matcher(l[i].trim());if(!m.matches())continue;StringBuilder words=new StringBuilder();for(int j=i+1;j<l.length;j++){String w=l[j].replaceAll("\\{\\\\[^}]*\\}","").replaceAll("</?font[^>]*>","").replace("-->","→").trim();if(!w.isEmpty())words.append(w).append('\n');}if(words.length()>0){b.append(stamp(m,1)).append(" --> ").append(stamp(m,5)).append('\n').append(words).append('\n');cues++;}break;}}
  return cues==0?null:b.toString();}
 static String stamp(java.util.regex.Matcher m,int g){String ms=(m.group(g+3)+"00").substring(0,3);return String.format(Locale.US,"%02d:%s:%s.%s",Integer.parseInt(m.group(g)),m.group(g+1),m.group(g+2),ms);}
 static String time(long ms){long s=Math.max(0,ms/1000);return s>=3600?String.format(Locale.US,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.US,"%d:%02d",s/60,s%60);}
}
