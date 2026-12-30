package com.liquidmusic.player;

import android.app.*;
import android.content.*;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.*;

public final class MusicService extends Service {
 static final int ID=7642;
 static final String CHANNEL="lm_music_playback";
 MainActivity.Playback p;
 MediaSession session;
 Handler handler=new Handler(Looper.getMainLooper());
 boolean foreground;String told="",posted="";android.graphics.Bitmap picture;
 /* after five quiet minutes the notice goes away by itself. Your place in the song is kept */
 static final long QUIET=300000;long quiet;
 final Runnable tick=new Runnable(){public void run(){long now=SystemClock.elapsedRealtime();if(p.playing||p.held||TvOutput.active())quiet=0;else if(quiet==0)quiet=now;else if(now-quiet>QUIET){stopSelf();return;}publish();handler.postDelayed(this,1000);}};
 /** swiped away: closing the app closes everything, the TV too */
 @Override public void onTaskRemoved(Intent i){p.saveResume();p.stop();if(TvOutput.active())TvOutput.stop();stopSelf();super.onTaskRemoved(i);}
 @Override public void onCreate(){
  super.onCreate();p=MainActivity.playback(this);
  if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"LM Pastel music playback",NotificationManager.IMPORTANCE_LOW);c.setDescription("Now playing and media controls");c.setSound(null,null);getSystemService(NotificationManager.class).createNotificationChannel(c);}
  session=new MediaSession(this,"LM Pastel");session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
  session.setCallback(new MediaSession.Callback(){
   @Override public void onPlay(){if(!p.playing)p.press();publish();}
   @Override public void onPause(){p.pause();publish();}
   @Override public void onSkipToNext(){p.step(1);publish();}
   @Override public void onSkipToPrevious(){p.step(-1);publish();}
   @Override public void onSeekTo(long pos){p.seek((int)Math.min(Integer.MAX_VALUE,pos));publish();}
   @Override public void onStop(){p.stop();stopSelf();}
  },handler);session.setActive(true);
 }
 PendingIntent command(String action,int request){return PendingIntent.getService(this,request,new Intent(this,MusicService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 PendingIntent open(){return PendingIntent.getActivity(this,10,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 Notification build(){
  Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
  if(picture!=null)b.setLargeIcon(picture);b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(p.label==null?"LM Pastel":p.label).setContentText(p.artist.isEmpty()?(p.playing?"Playing music":"Paused"):p.artist).setContentIntent(open()).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_TRANSPORT).setOnlyAlertOnce(true).setOngoing(p.playing).setShowWhen(false);
  b.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_previous,"Previous",command("previous",1)).build());
  b.addAction(new Notification.Action.Builder(p.playing?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,p.playing?"Pause":"Play",command("toggle",2)).build());
  b.addAction(new Notification.Action.Builder(android.R.drawable.ic_media_next,"Next",command("next",3)).build());
  b.addAction(new Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel,"Stop",command("stop",4)).build());
  b.setDeleteIntent(command("stop",4));b.setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1,2));return b.build();
 }
 void publish(){if(session==null)return;int state=p.playing?(p.status.startsWith("Opening")||p.status.startsWith("Buffering")?PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PLAYING):PlaybackState.STATE_PAUSED;
  MainActivity.Playback.Song now=p.now;String key=p.label+"|"+p.artist+"|"+p.duration+"|"+(now==null?0:System.identityHashCode(now));if(!key.equals(told)){told=key;android.graphics.Bitmap art=now==null?null:now.art;if(art!=null&&Math.max(art.getWidth(),art.getHeight())>512){float k=512f/Math.max(art.getWidth(),art.getHeight());art=android.graphics.Bitmap.createScaledBitmap(art,Math.max(1,Math.round(art.getWidth()*k)),Math.max(1,Math.round(art.getHeight()*k)),true);}if(art==null&&p.label!=null)art=Look.cover(now==null||now.album.isEmpty()?p.label:now.album);picture=art;MediaMetadata.Builder m=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,p.label==null?"LM Pastel":p.label).putString(MediaMetadata.METADATA_KEY_ARTIST,p.artist.isEmpty()?"LM Pastel":p.artist).putLong(MediaMetadata.METADATA_KEY_DURATION,p.duration);if(art!=null)m.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART,art);session.setMetadata(m.build());}
  session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_STOP).setState(state,p.position,state==PlaybackState.STATE_PLAYING?1f:0f,SystemClock.elapsedRealtime()).build());
  String sign=told+p.playing;if(foreground&&!sign.equals(posted)){posted=sign;getSystemService(NotificationManager.class).notify(ID,build());}
 }
 @Override public int onStartCommand(Intent i,int flags,int id){String a=i==null?null:i.getAction();
  if("stop".equals(a)){p.stop();if(TvOutput.active())TvOutput.stop();stopSelf();return START_NOT_STICKY;}
  if("toggle".equals(a))p.press();else if("previous".equals(a))p.step(-1);else if("next".equals(a))p.step(1);
  if(!foreground){if(Build.VERSION.SDK_INT>=29)startForeground(ID,build(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);else startForeground(ID,build());foreground=true;}
  handler.removeCallbacks(tick);handler.post(tick);return START_NOT_STICKY;
 }
 @Override public void onDestroy(){handler.removeCallbacks(tick);if(session!=null){session.setActive(false);session.release();session=null;}stopForeground(true);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
