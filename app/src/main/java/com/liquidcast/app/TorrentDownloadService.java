package com.liquidcast.app;
import android.app.*;import android.content.*;import android.os.*;import android.net.Uri;import java.io.*;import java.util.*;import java.util.concurrent.*;
/** Owns downloads independently of activities and the casting relay. Files are hash-checked on restart. */
public final class TorrentDownloadService extends Service {
 static final String START="start",RESTORE="restore",PAUSE="pause",RESUME="resume",CANCEL="cancel",SELECT="select";
 static final int NOTICE=27;static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static volatile String status="";static volatile int progress=0;static volatile boolean working=false;static volatile String[] names=new String[0];static volatile int[] indices=new int[0];
 volatile boolean stopping=false,cancel=false;volatile int selected=-1;volatile DownloadJournal.Job job;volatile TorrentMedia.Task task;boolean launched=false;Handler handler=new Handler(Looper.getMainLooper());
 static void command(Context c,String action){Intent i=new Intent(c,TorrentDownloadService.class).setAction(action);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}
 static void start(Context c,String link,Uri uri){Intent i=new Intent(c,TorrentDownloadService.class).setAction(START).putExtra("link",link);if(uri!=null){i.setData(uri);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);}if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}
 static void choose(Context c,int index){Intent i=new Intent(c,TorrentDownloadService.class).setAction(SELECT).putExtra("index",index);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);}
 static boolean pending(Context c){return DownloadJournal.load(c)!=null;}
 Notification notification(){Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"torrent-downloads"):new Notification.Builder(this);PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).putExtra("open_cinema",true),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.setSmallIcon(R.drawable.ic_cast).setContentTitle(job==null||job.name.isEmpty()?"Liquid Cast download":job.name).setContentText(status.isEmpty()?"Preparing download":status).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(true).setProgress(100,progress,progress==0);return b.build();}
 void update(String s,int p){status=s;progress=p;handler.post(()->{if(!stopping)getSystemService(NotificationManager.class).notify(NOTICE,notification());});}
 @Override public int onStartCommand(Intent i,int flags,int startId){NotificationManager nm=getSystemService(NotificationManager.class);if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(new NotificationChannel("torrent-downloads","Torrent downloads",NotificationManager.IMPORTANCE_LOW));startForeground(NOTICE,notification());String action=i==null?RESTORE:i.getAction();try{
 if(START.equals(action)){if(launched||pending(this)||TorrentMedia.active!=null){if(!launched)stopSelf();return START_NOT_STICKY;}Uri uri=i.getData();job=DownloadJournal.create(this,i.getStringExtra("link"),uri==null?"":uri.toString());if(uri!=null){try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}}}
 else if(job==null)job=DownloadJournal.load(this);
 if(job==null){stopSelf();return START_NOT_STICKY;}
 if(CANCEL.equals(action)){cancel=true;if(task!=null)task.canceled=true;else if(TorrentMedia.active!=null&&TorrentMedia.active.persistent)TorrentMedia.active.canceled=true;if(!launched){DownloadJournal.clear(this,job);TorrentMedia.delete(DownloadJournal.dir(this,job));stopSelf();}return START_NOT_STICKY;}
 if(PAUSE.equals(action)||RESUME.equals(action)){job.paused=PAUSE.equals(action);DownloadJournal.save(this,job);if(task!=null&&task.selected>=0){if(job.paused)TorrentMedia.pause(task);else TorrentMedia.resume(task);}}
 if(SELECT.equals(action)){selected=i.getIntExtra("index",-1);}
 if(!launched){launched=true;stopping=false;working=true;progress=0;status="Preparing download";worker.execute(this::runDownload);}
 return START_STICKY;
 }catch(Exception e){update("Cannot start download: "+e.getMessage(),0);stopSelf();return START_NOT_STICKY;}}
 void runDownload(){DownloadJournal.Job j=job;TorrentMedia.Task t=null;boolean done=false;PowerManager.WakeLock wake=null;try{
 if(stopping||cancel)return;PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);if(pm!=null){wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"LiquidCast:Download");wake.setReferenceCounted(false);wake.acquire(10*60*1000L);}update("Preparing download",0);
 if(!j.destination.isEmpty()){File saved=DownloadJournal.target(this,j);if(DownloadJournal.validCompleted(saved,j)){done=true;return;}if(saved.exists())throw new IOException("Saved file size could not be verified; preserve it and cancel this transfer before retrying.");}
 byte[] bytes=null;String magnet=TorrentFeed.magnet(j.link)?j.link:null;File metadata=DownloadJournal.metadata(this,j);
 if(metadata.isFile())try(InputStream in=new FileInputStream(metadata)){bytes=TorrentCatalog.read(in,5000000);}
 else if(magnet==null){if(!j.uri.isEmpty()){try(InputStream in=getContentResolver().openInputStream(Uri.parse(j.uri))){if(in==null)throw new IOException("Torrent file unavailable");bytes=TorrentCatalog.read(in,5000000);}}else if(TorrentFeed.https(j.link))bytes=CinemaSources.get(j.link,5000000);else throw new IOException("Invalid torrent input");DownloadJournal.saveMetadata(this,j,bytes);}
 if(stopping||cancel)return;
 update("Finding peers and torrent metadata",0);
 t=TorrentMedia.beginIn(DownloadJournal.data(this,j),magnet,bytes,true);task=t;t.downloadOnly=true;
 if(stopping||cancel)return;
 ArrayList<Integer> files=TorrentMedia.files(t);if(files.isEmpty())throw new IOException("No supported video or audio in torrent");
 if(!files.contains(j.selected)){if(files.size()==1)j.selected=files.get(0);else{String[] labels=new String[files.size()];int[] ids=new int[files.size()];for(int k=0;k<files.size();k++){ids[k]=files.get(k);labels[k]=t.info.files().fileName(ids[k]);}indices=ids;names=labels;update("Choose media file in Cinema",0);while(!stopping&&!cancel&&!files.contains(selected))Thread.sleep(500);if(stopping||cancel)return;j.selected=selected;}}
 names=new String[0];indices=new int[0];j.name=t.info.files().fileName(j.selected);j.expectedBytes=t.info.files().fileSize(j.selected);j.destination=j.id.substring(0,8)+"-"+new File(j.name).getName();j.error="";DownloadJournal.save(this,j);
 TorrentMedia.select(t,j.selected);if(j.paused)TorrentMedia.pause(t);
 while(!stopping&&!cancel&&!t.canceled){if(wake!=null){if(j.paused){if(wake.isHeld())wake.release();}else if(!wake.isHeld())wake.acquire(10*60*1000L);}String fatal=TorrentMedia.fatalError(t);if(!fatal.isEmpty())throw new IOException(fatal);if(TorrentMedia.complete(t)){File target=DownloadJournal.target(this,j);if(target.exists())throw new IOException("Saved filename already exists");synchronized(TorrentMedia.LOCK){t.session.stop();if(t.file.length()!=j.expectedBytes)throw new IOException("Completed file size changed");if(!t.file.renameTo(target))throw new IOException("Could not move completed file to Cinema");t.savedFile=target;}update("Download complete",100);done=true;return;}update(j.paused?"Paused":TorrentMedia.status(t),TorrentMedia.percent(t));Thread.sleep(1500);}
 }catch(Throwable e){if(!cancel&&!stopping){try{j.error=e.getMessage()==null?"Download interrupted":e.getMessage();DownloadJournal.save(this,j);}catch(Exception ignored){}update("Interrupted — reopen or resume to retry",progress);}}
 finally{if(wake!=null&&wake.isHeld())wake.release();if(t!=null)TorrentMedia.release(t,false);task=null;names=new String[0];indices=new int[0];if(done||cancel){DownloadJournal.clear(this,j);TorrentMedia.delete(DownloadJournal.dir(this,j));}handler.post(()->{working=false;stopSelf();});}}
 @Override public void onTimeout(int startId,int fgsType){stopping=true;if(task!=null)task.canceled=true;else if(TorrentMedia.active!=null&&TorrentMedia.active.persistent)TorrentMedia.active.canceled=true;stopSelf();}
 @Override public void onDestroy(){stopping=true;if(task!=null)task.canceled=true;super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}