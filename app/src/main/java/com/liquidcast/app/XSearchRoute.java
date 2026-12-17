package com.liquidcast.app;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.regex.*;
final class XSearchRoute {
 static final Pattern STATUS=Pattern.compile("^/(?:[A-Za-z0-9_]{1,40}/status(?:es)?/|i/web/status/)([0-9]{8,25})(?:/.*)?$");
 static boolean xHost(String h){return "x.com".equals(h)||"www.x.com".equals(h)||"mobile.x.com".equals(h)||"twitter.com".equals(h)||"www.twitter.com".equals(h)||"mobile.twitter.com".equals(h);}
 static boolean searchHost(String h){return "www.google.com".equals(h)||"google.com".equals(h)||"duckduckgo.com".equals(h)||"www.duckduckgo.com".equals(h)||"html.duckduckgo.com".equals(h);}
 static URI safe(String url){try{URI u=new URI(url);if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return null;return u;}catch(Exception e){return null;}}
 static boolean isSearch(String url){URI u=safe(url);return u!=null&&searchHost(u.getHost().toLowerCase(Locale.ROOT));}
 static String id(String url){return extract(url,0,false);}
 static String broadcastId(String url){return extract(url,0,true);}
 static String extract(String url,int depth,boolean broadcast){if(depth>1)return null;URI u=safe(url);if(u==null)return null;String h=u.getHost().toLowerCase(Locale.ROOT);if(xHost(h)){Matcher m=(broadcast?Pattern.compile("^/i/broadcasts/([A-Za-z0-9]{8,40})/?$"):STATUS).matcher(u.getPath());return m.matches()?m.group(1):null;}if(!searchHost(h))return null;String p=u.getPath();if(!("/url".equals(p)||"/l/".equals(p)||"/l".equals(p)))return null;String raw=u.getRawQuery();if(raw==null)return null;for(String part:raw.split("&")){int i=part.indexOf('=');if(i<0)continue;String k=part.substring(0,i);if(!("q".equals(k)||"url".equals(k)||"uddg".equals(k)))continue;try{String result=extract(URLDecoder.decode(part.substring(i+1),"UTF-8"),depth+1,broadcast);if(result!=null)return result;}catch(Exception ignored){}}return null;}
 static String search(String term,boolean duck,int days){return search(term,duck,days,1);}
 static String query(String term,int kind){return (term.trim()+" (site:x.com OR site:twitter.com) "+(kind==2?"inurl:broadcasts":kind==1?"inurl:status video":"(inurl:status video OR inurl:broadcasts)")).trim();}
 static String search(String term,boolean duck,int days,int kind){try{String q=query(term,kind);String enc=URLEncoder.encode(q,"UTF-8");if(duck)return "https://duckduckgo.com/?q="+enc+(days==1?"&df=d":days>1&&days<=7?"&df=w":days>7&&days<=30?"&df=m":days>30?"&df=y":"");return "https://www.google.com/search?q="+enc+(days==1?"&tbs=qdr:d":days>1&&days<=7?"&tbs=qdr:w":days>7&&days<=30?"&tbs=qdr:m":days>30?"&tbs=qdr:y":"");}catch(Exception e){throw new IllegalArgumentException(e);}}
}