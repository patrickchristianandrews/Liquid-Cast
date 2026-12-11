package com.liquidcast.app;
import java.util.Locale;
final class MediaTypes {
 static String guess(String s){ String x=s.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
 if(x.endsWith(".m3u8"))return "application/x-mpegURL"; if(x.endsWith(".mpd"))return "application/dash+xml";
 if(x.endsWith(".mp4")||x.endsWith(".m4v"))return "video/mp4"; if(x.endsWith(".webm"))return "video/webm"; if(x.endsWith(".ogv"))return "video/ogg"; if(x.endsWith(".mkv"))return "video/x-matroska"; if(x.endsWith(".mov"))return "video/quicktime";
 if(x.endsWith(".mp3"))return "audio/mpeg"; if(x.endsWith(".m4a")||x.endsWith(".aac"))return "audio/mp4"; if(x.endsWith(".wav"))return "audio/wav"; if(x.endsWith(".flac"))return "audio/flac";
 if(x.endsWith(".jpg")||x.endsWith(".jpeg"))return "image/jpeg"; if(x.endsWith(".png"))return "image/png"; if(x.endsWith(".gif"))return "image/gif"; return null; }
 static boolean http(String s){try{java.net.URI u=new java.net.URI(s); return ("http".equalsIgnoreCase(u.getScheme())||"https".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null;}catch(Exception e){return false;}}
 static String rokuFormat(String mime){if(mime==null)return "mp4"; if(mime.toLowerCase(Locale.ROOT).contains("mpegurl"))return "hls"; if(mime.contains("dash"))return "dash"; if(mime.contains("matroska"))return "mkv"; if(mime.contains("mpeg")&&mime.startsWith("audio"))return "mp3"; return "mp4";}
}