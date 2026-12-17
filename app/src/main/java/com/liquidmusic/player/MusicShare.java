package com.liquidmusic.player;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Copies songs from LM Pastel on a phone to LM Pastel TV over the same private,
 * token-scoped Wi-Fi address used for TV visuals. Plain Java so it can be tested off-device.
 */
final class MusicShare {
 static final String HEADER="LM-PASTEL-SONGS 1";
 static final long MAX_SONG=2L*1024*1024*1024;
 static final int MAX_LISTING=32*1024*1024;
 private MusicShare(){}

 interface Progress{void bytes(long done,long total);boolean cancelled();}

 static final class Song{
  final int index;final long size;final String name,mime,title,artist,album;
  Song(int index,long size,String name,String mime,String title,String artist,String album){this.index=index;this.size=size;this.name=clean(name);this.mime=clean(mime);this.title=clean(title);this.artist=clean(artist);this.album=clean(album);}
 }

 static String clean(String s){if(s==null)return "";StringBuilder b=new StringBuilder(s.length());for(int i=0;i<s.length();i++){char c=s.charAt(i);b.append(c=='\t'||c=='\r'||c=='\n'||Character.isISOControl(c)?' ':c);}return b.toString().trim();}

 /** Phone side: the song list served at songs.txt. */
 static String listing(List<Song> songs){StringBuilder b=new StringBuilder(HEADER).append('\n');for(Song s:songs)b.append(s.index).append('\t').append(s.size).append('\t').append(s.name).append('\t').append(s.mime).append('\t').append(s.title).append('\t').append(s.artist).append('\t').append(s.album).append('\n');return b.toString();}

 /** TV side: reads songs.txt. */
 static List<Song> parse(String body)throws IOException{
  String[] lines=body.split("\n",-1);if(lines.length==0||!lines[0].trim().equals(HEADER))throw new IOException("This phone's LM Pastel is too old to send music. Update it first.");
  ArrayList<Song> out=new ArrayList<>();
  for(int i=1;i<lines.length;i++){String line=lines[i];if(line.isEmpty())continue;String[] f=line.split("\t",-1);if(f.length!=7)throw new IOException("Unreadable song list");
   int index;long size;try{index=Integer.parseInt(f[0]);size=Long.parseLong(f[1]);}catch(NumberFormatException e){throw new IOException("Unreadable song list");}
   if(index<0||size<-1||size>MAX_SONG)throw new IOException("Unreadable song list");out.add(new Song(index,size,f[2],f[3],f[4],f[5],f[6]));}
  return out;
 }

 /** Phone side: "/token/song/12" gives 12, anything else gives -1. */
 static int songIndex(String path,String prefix){
  if(path==null||prefix==null)return -1;int q=path.indexOf('?');String p=q>=0?path.substring(0,q):path;String head=prefix+"song/";if(!p.startsWith(head))return -1;String rest=p.substring(head.length());
  if(rest.isEmpty()||rest.length()>7)return -1;for(int i=0;i<rest.length();i++)if(rest.charAt(i)<'0'||rest.charAt(i)>'9')return -1;return Integer.parseInt(rest);
 }

 static String extension(String name){if(name==null)return "";int dot=name.lastIndexOf('.');if(dot<=0||dot>=name.length()-1||name.length()-dot>6)return "";return name.substring(dot+1).toLowerCase(Locale.ROOT);}

 static String extensionFor(String mime){if(mime==null)return "";switch(mime.toLowerCase(Locale.ROOT)){case "audio/mpeg":case "audio/mp3":return ".mp3";case "audio/flac":case "audio/x-flac":return ".flac";case "audio/mp4":case "audio/x-m4a":case "audio/m4a":return ".m4a";case "audio/aac":return ".aac";case "audio/ogg":case "application/ogg":return ".ogg";case "audio/opus":return ".opus";case "audio/wav":case "audio/x-wav":case "audio/wave":return ".wav";case "audio/x-aiff":case "audio/aiff":return ".aiff";case "audio/amr":return ".amr";case "audio/midi":return ".mid";default:return "";}}

 /** TV side: the audio type Android should store the file as, or null to skip a file that is not audio. */
 static String audioMime(String name,String reported){
  String r=reported==null?"":reported.toLowerCase(Locale.ROOT);
  switch(extension(name)){case "mp3":return "audio/mpeg";case "flac":return "audio/flac";case "m4a":case "m4b":case "mp4":return "audio/mp4";case "aac":return "audio/aac";case "ogg":case "oga":case "opus":return "audio/ogg";case "wav":return "audio/x-wav";case "aif":case "aiff":return "audio/x-aiff";case "amr":return "audio/amr";case "mid":case "midi":return "audio/midi";case "wma":return "audio/x-ms-wma";default:break;}
  return r.startsWith("audio/")&&!r.equals("audio/*")?r:null;
 }

 static String safeName(Song s){
  String n=s.name.replaceAll("[\\\\/:*?\"<>|]","_").trim();while(n.startsWith("."))n=n.substring(1).trim();
  if(extension(n).isEmpty()){String ext=extensionFor(s.mime);if(n.isEmpty())n=s.title.replaceAll("[\\\\/:*?\"<>|]","_").trim();if(n.isEmpty())n="Song "+(s.index+1);n=n+ext;}
  String ext=extension(n).isEmpty()?"":"."+extension(n);String stem=n.substring(0,n.length()-ext.length()).trim();if(stem.isEmpty())stem="Song "+(s.index+1);if(stem.length()>120)stem=stem.substring(0,120).trim();
  return stem+ext;
 }

 /** TV side: one file name per song, made unique so two "01 Intro.mp3" files never overwrite each other. */
 static List<String> fileNames(List<Song> songs){
  ArrayList<String> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();
  for(Song s:songs){String n=safeName(s);if(seen.contains(n.toLowerCase(Locale.ROOT))){String e=extension(n),ext=e.isEmpty()?"":"."+e,stem=n.substring(0,n.length()-ext.length());int k=2;String c;do{c=stem+" ("+(k++)+")"+ext;}while(seen.contains(c.toLowerCase(Locale.ROOT)));n=c;}seen.add(n.toLowerCase(Locale.ROOT));out.add(n);}
  return out;
 }

 /** TV side: the same address rules as the visuals receiver; only private, same-Wi-Fi phones. */
 static URL baseUrl(String raw)throws Exception{
  URI u=new URI(raw==null?"":raw.trim());
  if(!"http".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||u.getPort()<1||u.getPort()>65535||u.getHost()==null||u.getRawPath()==null||!u.getRawPath().matches("/[0-9a-f]{32}/"))throw new IllegalArgumentException("Enter the complete address from LM Pastel.");
  String[] octets=u.getHost().split("\\.");if(octets.length!=4)throw new IllegalArgumentException("Use the phone's private IPv4 address.");int[] ip=new int[4];for(int i=0;i<4;i++){ip[i]=Integer.parseInt(octets[i]);if(ip[i]<0||ip[i]>255)throw new IllegalArgumentException("Invalid address.");}
  if(!(ip[0]==10||(ip[0]==192&&ip[1]==168)||(ip[0]==172&&ip[1]>=16&&ip[1]<=31)))throw new IllegalArgumentException("Only private, same-Wi-Fi phone addresses are accepted.");
  return u.toURL();
 }

 /** Phone side: response headers in the same style as the visuals server. A negative length sends none. */
 static void sendHeaders(OutputStream o,String status,String mime,long length)throws IOException{
  StringBuilder b=new StringBuilder("HTTP/1.1 ").append(status).append("\r\nContent-Type: ").append(mime).append("\r\n");if(length>=0)b.append("Content-Length: ").append(length).append("\r\n");
  b.append("Access-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\nAccess-Control-Allow-Headers: Range, Content-Type\r\nAccess-Control-Allow-Private-Network: true\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n");
  o.write(b.toString().getBytes(StandardCharsets.US_ASCII));
 }

 /** Copies at most limit bytes and returns how many were copied. */
 static long copy(InputStream in,OutputStream out,long limit,long total,Progress p)throws IOException{
  byte[] buf=new byte[65536];long done=0;while(done<limit){if(p!=null&&p.cancelled())throw new InterruptedIOException("Stopped");int n=in.read(buf,0,(int)Math.min(buf.length,limit-done));if(n<0)break;out.write(buf,0,n);done+=n;if(p!=null)p.bytes(done,total);}return done;
 }

 static HttpURLConnection open(URL url,int readTimeout)throws IOException{HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(5000);c.setReadTimeout(readTimeout);return c;}

 /** TV side: asks the phone which songs it is sharing. */
 static List<Song> fetchListing(URL base)throws IOException{
  HttpURLConnection c=open(new URL(base,"songs.txt"),120000);
  try{int code=c.getResponseCode();if(code==404)throw new IOException("This phone is not sending music. On the phone choose Cast visuals, then Send my music to the TV.");if(code!=200)throw new IOException("The phone answered "+code);
   ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){long n=copy(in,b,MAX_LISTING,-1,null);if(n>=MAX_LISTING&&in.read()!=-1)throw new IOException("Song list too large");}
   return parse(new String(b.toByteArray(),StandardCharsets.UTF_8));}
  finally{c.disconnect();}
 }

 /** TV side: downloads one song into out, checking it arrived complete. */
 static long download(URL base,Song s,OutputStream out,Progress p)throws IOException{
  HttpURLConnection c=open(new URL(base,"song/"+s.index),30000);
  try{int code=c.getResponseCode();if(code!=200)throw new IOException("The phone answered "+code);long expected=c.getContentLengthLong();
   if(s.size>=0&&expected>=0&&s.size!=expected)throw new IOException("The song changed on the phone");if(expected>MAX_SONG)throw new IOException("Song too large");
   long total=expected>=0?expected:s.size;long n;
   try(InputStream in=c.getInputStream()){n=copy(in,out,expected>=0?expected:MAX_SONG,total,p);if(expected<0&&n>=MAX_SONG&&in.read()!=-1)throw new IOException("Song too large");}
   if(expected>=0&&n!=expected)throw new IOException("The copy was cut short");
   return n;}
  finally{c.disconnect();}
 }
}
