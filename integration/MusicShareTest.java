package com.liquidmusic.player;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

public final class MusicShareTest {
 static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static <T extends Throwable> void fails(Class<T> type,ThrowingRunnable r,String why){try{r.run();}catch(Throwable t){if(type.isInstance(t))return;throw new AssertionError(why+": wrong error "+t);}throw new AssertionError(why+": no error");}
 interface ThrowingRunnable{void run()throws Exception;}

 public static void main(String[] args)throws Exception{
  // song list survives tabs and new lines in tags
  List<MusicShare.Song> songs=Arrays.asList(
   new MusicShare.Song(0,1234,"01 Intro.mp3","audio/mpeg","Intro\tPart","Artist\nOne","Album"),
   new MusicShare.Song(1,-1,"01 Intro.mp3","audio/mpeg","Intro","Other","Other album"),
   new MusicShare.Song(2,99,"track","audio/flac","Night/Day","A","B"),
   new MusicShare.Song(3,5,"..hidden.ogg","application/ogg","","",""),
   new MusicShare.Song(4,5,"notes.txt","text/plain","","",""));
  List<MusicShare.Song> back=MusicShare.parse(MusicShare.listing(songs));
  require(back.size()==5,"round trip count");require(back.get(0).title.equals("Intro Part")&&back.get(0).artist.equals("Artist One"),"tags cleaned");require(back.get(1).size==-1,"unknown size kept");
  fails(IOException.class,()->MusicShare.parse("<html>"),"old phone rejected");
  fails(IOException.class,()->MusicShare.parse(MusicShare.HEADER+"\nx\t1\ta\tb\tc\td\te\n"),"bad index rejected");
  // file names: unique, safe, with an extension
  List<String> names=MusicShare.fileNames(back);
  require(names.get(0).equals("01 Intro.mp3"),"first name "+names.get(0));require(names.get(1).equals("01 Intro (2).mp3"),"duplicate renamed "+names.get(1));
  require(names.get(2).equals("track.flac"),"extension added "+names.get(2));require(names.get(3).equals("hidden.ogg"),"leading dots removed "+names.get(3));
  require(MusicShare.audioMime(names.get(2),"audio/flac").equals("audio/flac"),"flac type");require(MusicShare.audioMime("x.ogg","application/ogg").equals("audio/ogg"),"ogg type");
  require(MusicShare.audioMime(names.get(4),"text/plain")==null,"text skipped");require(MusicShare.audioMime("song","audio/*")==null,"vague type skipped");
  // paths
  require(MusicShare.songIndex("/abc/song/12","/abc/")==12,"index");require(MusicShare.songIndex("/abc/song/12?x=1","/abc/")==12,"query ignored");
  require(MusicShare.songIndex("/abc/song/-1","/abc/")==-1,"negative");require(MusicShare.songIndex("/abc/song/../x","/abc/")==-1,"traversal");require(MusicShare.songIndex("/zzz/song/1","/abc/")==-1,"wrong token");require(MusicShare.songIndex("/abc/song/12345678","/abc/")==-1,"too long");
  // addresses
  String token="0123456789abcdef0123456789abcdef";
  require(MusicShare.baseUrl("http://192.168.1.20:41234/"+token+"/").toString().endsWith("/"+token+"/"),"private address");
  fails(IllegalArgumentException.class,()->MusicShare.baseUrl("http://8.8.8.8:4000/"+token+"/"),"public address rejected");
  fails(IllegalArgumentException.class,()->MusicShare.baseUrl("http://192.168.1.20:41234/"+token),"missing slash rejected");
  fails(Exception.class,()->MusicShare.baseUrl("https://192.168.1.20:41234/"+token+"/"),"https rejected");

  // end to end over a real socket: a phone-style server and the TV client
  byte[] song=new byte[3*1024*1024+17];new Random(7).nextBytes(song);
  List<MusicShare.Song> served=Arrays.asList(new MusicShare.Song(0,song.length,"a.mp3","audio/mpeg","A","B","C"),new MusicShare.Song(1,-1,"b.mp3","audio/mpeg","A","B","C"),new MusicShare.Song(2,song.length,"c.mp3","audio/mpeg","A","B","C"));
  String prefix="/"+token+"/";
  ServerSocket ss=new ServerSocket(0,50,InetAddress.getLoopbackAddress());
  Thread server=new Thread(()->{while(!ss.isClosed())try(Socket s=ss.accept()){BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),StandardCharsets.US_ASCII));String path=in.readLine().split(" ")[1];OutputStream o=s.getOutputStream();
    int i=MusicShare.songIndex(path,prefix);
    if(path.equals(prefix+"songs.txt")){byte[] b=MusicShare.listing(served).getBytes(StandardCharsets.UTF_8);MusicShare.sendHeaders(o,"200 OK","text/plain; charset=utf-8",b.length);o.write(b);}
    else if(i==0){MusicShare.sendHeaders(o,"200 OK","audio/mpeg",song.length);MusicShare.copy(new ByteArrayInputStream(song),o,song.length,song.length,null);}
    else if(i==1){MusicShare.sendHeaders(o,"200 OK","audio/mpeg",-1);o.write(song);}
    else if(i==2){MusicShare.sendHeaders(o,"200 OK","audio/mpeg",song.length);o.write(song,0,1000);}
    else MusicShare.sendHeaders(o,"404 Not Found","text/plain",0);o.flush();}catch(IOException ignored){}});
  server.setDaemon(true);server.start();
  URL base=new URL("http://127.0.0.1:"+ss.getLocalPort()+prefix);
  List<MusicShare.Song> got=MusicShare.fetchListing(base);require(got.size()==3,"listing over network");
  AtomicLong seen=new AtomicLong();MusicShare.Progress p=new MusicShare.Progress(){public void bytes(long d,long t){seen.set(d);}public boolean cancelled(){return false;}};
  ByteArrayOutputStream a=new ByteArrayOutputStream();require(MusicShare.download(base,got.get(0),a,p)==song.length,"length");require(Arrays.equals(a.toByteArray(),song),"bytes identical");require(seen.get()==song.length,"progress complete");
  ByteArrayOutputStream b=new ByteArrayOutputStream();MusicShare.download(base,got.get(1),b,null);require(Arrays.equals(b.toByteArray(),song),"no length still identical");
  fails(IOException.class,()->MusicShare.download(base,got.get(2),new ByteArrayOutputStream(),null),"short copy detected");
  fails(IOException.class,()->MusicShare.download(base,new MusicShare.Song(9,-1,"z.mp3","audio/mpeg","","",""),new ByteArrayOutputStream(),null),"missing song detected");
  MusicShare.Progress stop=new MusicShare.Progress(){public void bytes(long d,long t){}public boolean cancelled(){return true;}};
  fails(InterruptedIOException.class,()->MusicShare.download(base,got.get(0),new ByteArrayOutputStream(),stop),"cancel works");
  ss.close();
  System.out.println("MusicShare: all checks passed");
 }
}
