package com.liquidcast.app;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.util.*;import java.util.regex.*;
/** Relay public X HLS while preserving playlist timing and never forwarding partial segments. */
final class XLiveRelay {
 static final Pattern URI_ATTR=Pattern.compile("(?<![A-Z0-9-])URI=\"([^\"]+)\"");
 static final int MAX_PLAYLIST=2_000_000,MAX_SEGMENT=32*1024*1024,MAX_ATTEMPTS=3;
 static final Map<String,Session> sessions=new LinkedHashMap<>();
 static final class Session {
  final String id=UUID.randomUUID().toString();
  final Map<String,String> urls=new LinkedHashMap<>(128,0.75f,true);
  final Map<String,String> playlists=new LinkedHashMap<>();
  synchronized String register(String url)throws IOException {
   if(!allowed(url))throw new IOException("Unsupported X media host");
   String hash;try{byte[] digest=MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));StringBuilder hex=new StringBuilder(64);for(byte value:digest)hex.append(String.format(Locale.ROOT,"%02x",value&255));hash=hex.toString();}catch(Exception e){throw new IOException(e);}
   String path=URI.create(url).getPath().toLowerCase(Locale.ROOT);
   String ext=path.endsWith(".m3u8")?".m3u8":path.endsWith(".ts")?".ts":path.endsWith(".m4s")?".m4s":path.endsWith(".mp4")?".mp4":"";
   String key=hash+ext;if(ext.equals(".m3u8")){if(!playlists.containsKey(key)&&playlists.size()>=256)throw new IOException("Too many playlists");playlists.put(key,url);return key;}urls.put(key,url);
   while(urls.size()>4096)urls.remove(urls.keySet().iterator().next());return key;
  }
  synchronized String get(String key){return playlists.containsKey(key)?playlists.get(key):urls.get(key);}
 }
 static boolean allowed(String url){
  try{URI u=new URI(url);String h=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||u.getRawFragment()!=null)return false;
   h=h.toLowerCase(Locale.ROOT);return h.equals("video.twimg.com")||h.equals("video.pscp.tv")||h.endsWith(".video.pscp.tv")||h.equals("video.twitter.com")||h.endsWith(".video.twitter.com");
  }catch(Exception e){return false;}
 }
 static synchronized String register(String source)throws IOException{
  if(!XBroadcast.playlist(source))throw new IOException("Not a public X HLS playlist");
  Session s=new Session();String key=s.register(source);sessions.put(s.id,s);
  while(sessions.size()>4)sessions.remove(sessions.keySet().iterator().next());
  return s.id+"/"+key;
 }
 static synchronized Session session(String id){return sessions.get(id);}
 static synchronized void clear(){sessions.clear();}
 static String map(Session s,String source,String ref)throws IOException{
  try{return s.register(URI.create(source).resolve(ref).toString());}catch(IllegalArgumentException e){throw new IOException(e);}
 }
 static String rewrite(Session s,String source,String manifest)throws IOException{
  if(!manifest.trim().startsWith("#EXTM3U"))throw new IOException("Invalid playlist");
  StringBuilder out=new StringBuilder();
  for(String raw:manifest.split("\\r?\\n",-1)){
   String line=raw.trim();
   if(!line.isEmpty()&&!line.startsWith("#"))out.append(map(s,source,line));
   else if(line.startsWith("#EXT")){Matcher m=URI_ATTR.matcher(raw);StringBuffer b=new StringBuffer();while(m.find())m.appendReplacement(b,Matcher.quoteReplacement("URI=\""+map(s,source,m.group(1))+"\""));m.appendTail(b);out.append(b);}
   else out.append(raw);out.append('\\n');
  }return out.toString();
 }
 static void header(OutputStream out,String status,String type,long len,String extra)throws IOException{
  out.write(("HTTP/1.1 "+status+"\\r\\nContent-Type: "+type+"\\r\\nAccess-Control-Allow-Origin: *\\r\\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\\r\\nAccess-Control-Allow-Headers: Range\\r\\nAccess-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges\\r\\nAccept-Ranges: bytes\\r\\nCache-Control: no-store\\r\\nConnection: close\\r\\n"+(len>=0?"Content-Length: "+len+"\\r\\n":"")+extra+"\\r\\n").getBytes(StandardCharsets.US_ASCII));
 }
 static final class Upstream {
  final int status;final String type,contentRange,source;final byte[] body;final long length;
  Upstream(int s,String t,String cr,byte[] b,long l,String u){status=s;type=t;contentRange=cr;body=b;length=l;source=u;}
 }
 static byte[] readBounded(InputStream in,int max,long expected)throws IOException{
  ByteArrayOutputStream out=new ByteArrayOutputStream(expected>0&&expected<=max?(int)expected:8192);
  byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Upstream segment exceeds safe 32 MB buffer");out.write(buf,0,n);}
  byte[] bytes=out.toByteArray();if(expected>=0&&bytes.length!=expected)throw new IOException("Incomplete upstream segment ("+bytes.length+"/"+expected+" bytes)");return bytes;
 }
 static Upstream fetch(String initial,boolean playlist,String method,String range)throws IOException{
  IOException last=null;
  for(int attempt=0;attempt<MAX_ATTEMPTS;attempt++){
   HttpURLConnection c=null;
   try{
    String source=initial;int status=0;
    for(int hop=0;hop<4;hop++){
     c=(HttpURLConnection)new URL(source).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(30000);c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("User-Agent","LiquidCast-HLS/1.0");c.setRequestMethod(playlist?"GET":method);if(!playlist&&range!=null)c.setRequestProperty("Range",range);
     status=c.getResponseCode();
     if(status>=300&&status<400){String location=c.getHeaderField("Location");c.disconnect();c=null;if(location==null)throw new IOException("Invalid upstream redirect");source=URI.create(source).resolve(location).toString();if(!allowed(source))throw new IOException("Unsupported X media redirect");continue;}
     break;
    }
    if(c==null)throw new IOException("Too many upstream redirects");
    if(status==408||status==425||status==429||status>=500){String retry=c.getHeaderField("Retry-After");throw new RetryableIOException("Temporary upstream HTTP "+status,retry);}
    if(status!=200&&status!=206)throw new IOException("Upstream status "+status);
    if(playlist&&status!=200)throw new IOException("Partial playlist response");
    String cr=c.getHeaderField("Content-Range");if(status==206&&(cr==null||!cr.matches("bytes \\d+-\\d+/(?:\\d+|\\*)")))throw new IOException("Invalid upstream Content-Range");
    long len=c.getContentLengthLong();byte[] body=new byte[0];
    if(!"HEAD".equals(method)){try(InputStream in=c.getInputStream()){body=readBounded(in,playlist?MAX_PLAYLIST:MAX_SEGMENT,len);}}
    return new Upstream(status,c.getContentType(),cr,body,len,source);
   }catch(RetryableIOException e){last=e;long delay=Math.min(1500,250L*(1L<<attempt));if(e.retryAfter!=null)try{delay=Math.min(2000,Math.max(delay,Long.parseLong(e.retryAfter.trim())*1000L));}catch(Exception ignored){}if(attempt+1<MAX_ATTEMPTS)try{Thread.sleep(delay);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IOException("Relay retry interrupted",interrupted);}
   }catch(IOException e){last=e;if(attempt+1<MAX_ATTEMPTS)try{Thread.sleep(250L*(attempt+1));}catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new IOException("Relay retry interrupted",interrupted);}
   }finally{if(c!=null)c.disconnect();}
  }
  throw last==null?new IOException("Upstream unavailable"):last;
 }
 static final class RetryableIOException extends IOException{final String retryAfter;RetryableIOException(String m,String r){super(m);retryAfter=r;}}
 static boolean serve(String path,String method,String range,OutputStream out)throws IOException{
  int query=path.indexOf('?');if(query>=0)path=path.substring(0,query);String[] p=path.split("/",-1);if(p.length!=2)return false;Session s=session(p[0]);if(s==null)return false;String source=s.get(p[1]);if(source==null)return false;
  if(!"GET".equals(method)&&!"HEAD".equals(method)&&!"OPTIONS".equals(method)){header(out,"405 Method Not Allowed","text/plain",0,"Allow: GET, HEAD, OPTIONS\\r\\n");out.flush();return true;}
  if("OPTIONS".equals(method)){header(out,"204 No Content","text/plain",0,"");out.flush();return true;}
  if(range!=null&&!range.matches("bytes=(?:\\d+-\\d*|-\\d+)")){header(out,"416 Range Not Satisfiable","text/plain",0,"");out.flush();return true;}
  boolean playlist=XBroadcast.playlist(source);
  try{
   Upstream u=fetch(source,playlist,method,range);
   if(playlist){
    String manifest=new String(u.body,StandardCharsets.UTF_8);byte[] bytes=rewrite(s,u.source,manifest).getBytes(StandardCharsets.UTF_8);
    header(out,"200 OK","application/x-mpegURL",bytes.length,"");if(!"HEAD".equals(method))out.write(bytes);
   }else{
    String type=u.type;if(type==null||!type.matches("[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+(?:;[^\\r\\n]*)?"))type="application/octet-stream";
    header(out,u.status==206?"206 Partial Content":"200 OK",type,"HEAD".equals(method)?u.length:u.body.length,u.status==206?"Content-Range: "+u.contentRange+"\\r\\n":"");
    if(!"HEAD".equals(method))out.write(u.body);
   }
   out.flush();return true;
  }catch(IOException e){header(out,"502 Upstream unavailable","text/plain",0,"");out.flush();return true;}
 }
}
