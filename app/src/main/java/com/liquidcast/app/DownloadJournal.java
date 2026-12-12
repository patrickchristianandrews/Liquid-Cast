package com.liquidcast.app;
import android.content.Context;import android.util.AtomicFile;import org.json.JSONObject;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.UUID;
final class DownloadJournal {
 static final class Job {
 String id="",link="",uri="";volatile String name="",destination="",error="";volatile long expectedBytes=-1;volatile int selected=-1;volatile boolean paused=false,requireShield=false;
 JSONObject json()throws Exception{return new JSONObject().put("id",id).put("link",link).put("uri",uri).put("name",name).put("destination",destination).put("error",error).put("selected",selected).put("expectedBytes",expectedBytes).put("paused",paused).put("requireShield",requireShield);}
 static Job from(JSONObject j)throws Exception{Job b=new Job();b.id=j.getString("id");if(!b.id.matches("[a-f0-9-]{36}"))throw new IOException("Invalid download ID");b.link=j.optString("link");b.uri=j.optString("uri");b.name=j.optString("name");b.destination=j.optString("destination");b.error=j.optString("error");b.selected=j.optInt("selected",-1);b.expectedBytes=j.optLong("expectedBytes",-1);b.paused=j.optBoolean("paused");b.requireShield=j.optBoolean("requireShield",false);return b;}
 }
 static File root(Context c){return new File(c.getFilesDir(),"torrent-jobs");}
 static File dir(Context c,Job j){return new File(root(c),j.id);}
 static File data(Context c,Job j){return new File(dir(c,j),"data");}
 static File metadata(Context c,Job j){return new File(dir(c,j),"source.torrent");}
 static AtomicFile journal(Context c){return new AtomicFile(new File(root(c),"active.json"));}
 static synchronized Job load(Context c){try{AtomicFile a=journal(c);return Job.from(new JSONObject(new String(a.readFully(),StandardCharsets.UTF_8)));}catch(Exception e){return null;}}
 static synchronized void save(Context c,Job j)throws Exception{File root=root(c);if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Unable to create download storage");AtomicFile a=journal(c);FileOutputStream out=a.startWrite();try{out.write(j.json().toString().getBytes(StandardCharsets.UTF_8));a.finishWrite(out);}catch(Exception e){a.failWrite(out);throw e;}}
 static synchronized Job create(Context c,String link,String uri)throws Exception{if(load(c)!=null)throw new IOException("Finish or cancel the current download first.");Job j=new Job();j.id=UUID.randomUUID().toString();j.link=link==null?"":link;j.uri=uri==null?"":uri;save(c,j);return j;}
 static synchronized void clear(Context c,Job j){Job old=load(c);if(old!=null&&old.id.equals(j.id))journal(c).delete();}
 static boolean validCompleted(File f,Job j){return j.expectedBytes>0&&f.isFile()&&f.length()==j.expectedBytes;}
 static File target(Context c,Job j)throws Exception{File library=new File(c.getFilesDir(),"cinema-downloads");if(!library.isDirectory()&&!library.mkdirs())throw new IOException("Cannot create Cinema library");if(j.destination.isEmpty()||!new File(j.destination).getName().equals(j.destination))throw new IOException("Invalid saved filename");return new File(library,j.destination);}
 static void saveMetadata(Context c,Job j,byte[] bytes)throws Exception{File dir=dir(c,j);if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Unable to create download folder");AtomicFile a=new AtomicFile(metadata(c,j));FileOutputStream out=a.startWrite();try{out.write(bytes);a.finishWrite(out);}catch(Exception e){a.failWrite(out);throw e;}}
}