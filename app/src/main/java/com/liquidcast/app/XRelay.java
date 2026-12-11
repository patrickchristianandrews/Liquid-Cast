/*
 * XCast LAN proxy concept adapted for Liquid Cast's token-scoped relay.
 * Copyright (c) 2026 XCast contributors. MIT, see assets/XCast-LICENSE.txt.
 */
package com.liquidcast.app;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
final class XRelay {
 static final Map<String,String> sources=new ConcurrentHashMap<>();
 static synchronized String register(String url){if(!XPublicVideo.cdn(url))throw new IllegalArgumentException("Unsupported source");if(sources.size()>=24)sources.clear();String id=UUID.randomUUID().toString();sources.put(id,url);return id;}
 static boolean serve(String id,String method,String range,OutputStream out)throws IOException{
 String u=sources.get(id);if(u==null)return false;
 if("OPTIONS".equals(method)){out.write(("HTTP/1.1 204 No Content\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\nAccess-Control-Allow-Headers: Range\r\nAccess-Control-Max-Age: 600\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.flush();return true;}
 if(range!=null&&!range.matches("bytes=(?:\\d+-\\d*|-\\d+)")){error(out,416,"Range Not Satisfiable");return true;}
 HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(90000);c.setRequestMethod(method);c.setRequestProperty("Accept-Encoding","identity");if(range!=null)c.setRequestProperty("Range",range);
 try{int code=c.getResponseCode();if(code==416){String cr=c.getHeaderField("Content-Range");String h="HTTP/1.1 416 Range Not Satisfiable\r\nContent-Length: 0\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n"+(cr!=null&&cr.matches("bytes \\*/\\d+")?"Content-Range: "+cr+"\r\n":"")+"\r\n";out.write(h.getBytes(StandardCharsets.US_ASCII));out.flush();return true;}if(code!=200&&code!=206){error(out,502,"Upstream unavailable");return true;}
 String type=c.getContentType();if(type!=null&&!type.toLowerCase(Locale.ROOT).startsWith("video/mp4")&&!type.toLowerCase(Locale.ROOT).startsWith("application/octet-stream")){error(out,502,"Unexpected media type");return true;}
 String length=c.getHeaderField("Content-Length"),cr=c.getHeaderField("Content-Range");if(code==206&&(cr==null||!cr.matches("bytes \\d+-\\d+/(?:\\d+|\\*)"))){error(out,502,"Invalid upstream range");return true;}
 String h="HTTP/1.1 "+(code==206?"206 Partial Content":"200 OK")+"\r\nContent-Type: video/mp4\r\nAccept-Ranges: bytes\r\nAccess-Control-Allow-Origin: *\r\nAccess-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges\r\nCache-Control: no-store\r\nConnection: close\r\n"+(length!=null&&length.matches("\\d+")?"Content-Length: "+length+"\r\n":"")+(code==206?"Content-Range: "+cr+"\r\n":"")+"\r\n";
 out.write(h.getBytes(StandardCharsets.US_ASCII));if(!"HEAD".equals(method))try(InputStream in=c.getInputStream()){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}out.flush();return true;
 }finally{c.disconnect();}
 }
 static void error(OutputStream o,int code,String reason)throws IOException{o.write(("HTTP/1.1 "+code+" "+reason+"\r\nContent-Length: 0\r\nConnection: close\r\nAccess-Control-Allow-Origin: *\r\n\r\n").getBytes(StandardCharsets.US_ASCII));o.flush();}
}