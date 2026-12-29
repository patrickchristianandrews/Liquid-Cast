package com.liquidcast.app;
import android.content.*;import android.net.Uri;import android.os.*;import java.io.*;import java.util.*;import com.google.android.gms.cast.*;import com.google.android.gms.cast.framework.*;import com.google.android.gms.cast.framework.media.RemoteMediaClient;import org.json.*;
/** What is playing on the TV, what comes next, and what was watched before. It outlives the screens. */
final class Stage {
 static final class Item{String url="",mime="",title="",origin="",sub="";Uri local;boolean live;XCastHls.Format format=XCastHls.Format.UNKNOWN;final ArrayList<String> spare=new ArrayList<>();long pos,dur,when;
  boolean picture(){return mime.startsWith("image/");}boolean sound(){return mime.startsWith("audio/");}
  String key(){return local!=null?local.toString():!origin.isEmpty()?origin:url;}
  Item again(){Item i=new Item();i.url=url;i.mime=mime;i.title=title;i.origin=origin;i.local=local;i.live=live;i.format=format;i.spare.addAll(spare);i.pos=pos;i.dur=dur;return i;}}
 interface Watcher{void changed();void failed(Item i,String why);void choose(Item i);void open(Item i);}
 static Stage me;static Stage get(Context c){if(me==null)me=new Stage(c.getApplicationContext());return me;}
 final Context c;final Handler h=new Handler(Looper.getMainLooper());final ArrayList<Item> queue=new ArrayList<>();int at=-1,turn=0;Item waiting;boolean roku;Watcher watcher;CastContext cast;RemoteMediaClient heard;long sleepAt;boolean ending,slides=true;long lastSave;
 Stage(Context c){this.c=c;try{cast=CastContext.getSharedInstance(c);cast.getSessionManager().addSessionManagerListener(sessions,CastSession.class);listen();}catch(Exception e){cast=null;}}
 Item now(){return at>=0&&at<queue.size()?queue.get(at):null;}
 CastSession session(){if(cast==null)return null;try{CastSession s=cast.getSessionManager().getCurrentCastSession();return s!=null&&s.isConnected()?s:null;}catch(RuntimeException e){return null;}}
 RemoteMediaClient client(){CastSession s=session();return s==null?null:s.getRemoteMediaClient();}
 boolean linked(){return roku||session()!=null;}
 String tv(){if(roku)return "your Roku";CastSession s=session();String n=s==null||s.getCastDevice()==null?null:s.getCastDevice().getFriendlyName();return n==null||n.isEmpty()?"your TV":n;}
 boolean busy(){RemoteMediaClient r=client();return roku?now()!=null:r!=null&&r.hasMediaSession();}
 void tell(){if(watcher!=null)watcher.changed();}
 /* ---- connecting ---- */
 final SessionManagerListener<CastSession> sessions=new SessionManagerListener<CastSession>(){
  public void onSessionStarted(CastSession s,String id){roku=false;listen();Item w=waiting;waiting=null;if(w!=null){int i=queue.indexOf(w);if(i>=0){at=i;load(w);}}tell();}
  public void onSessionResumed(CastSession s,boolean b){listen();tell();}
  public void onSessionEnded(CastSession s,int e){keep();heard=null;sleepAt=0;turn++;rest();tell();}
  public void onSessionStartFailed(CastSession s,int e){if(watcher!=null)watcher.failed(null,"The TV did not answer. Check that it is on and on the same Wi-Fi as this phone.");}
  public void onSessionStarting(CastSession s){}public void onSessionEnding(CastSession s){keep();}public void onSessionResuming(CastSession s,String i){}public void onSessionResumeFailed(CastSession s,int e){tell();}public void onSessionSuspended(CastSession s,int r){tell();}};
 final RemoteMediaClient.Callback ears=new RemoteMediaClient.Callback(){@Override public void onStatusUpdated(){status();}@Override public void onMetadataUpdated(){tell();}};
 void listen(){RemoteMediaClient r=client();if(r==heard)return;if(heard!=null)heard.unregisterCallback(ears);heard=r;if(r!=null){r.registerCallback(ears);h.removeCallbacks(beat);h.post(beat);}}
 /** nothing is shared any more, so the phone can rest */
 void rest(){if(!roku&&TorrentMedia.active==null)try{c.stopService(new Intent(c,RelayService.class));}catch(RuntimeException ignored){}}
 final Runnable beat=new Runnable(){public void run(){RemoteMediaClient r=client();if(r==null)return;Item i=now();if(i!=null&&r.isPlaying()&&!i.live&&!i.picture()){i.pos=r.getApproximateStreamPosition();i.dur=Math.max(0,r.getStreamDuration());if(SystemClock.elapsedRealtime()-lastSave>8000)keep();}if(sleepAt>0&&SystemClock.elapsedRealtime()>=sleepAt){sleepAt=0;if(r.isPlaying())r.pause();}tell();h.postDelayed(this,1000);}};
 void status(){RemoteMediaClient r=client();if(r==null)return;MediaStatus s=r.getMediaStatus();if(s!=null&&s.getPlayerState()==MediaStatus.PLAYER_STATE_IDLE&&!ending){int why=s.getIdleReason();Item i=now();if(i!=null&&i.picture()){tell();return;}if(why==MediaStatus.IDLE_REASON_FINISHED&&i!=null){ending=true;i.pos=0;keep();if(!i.live&&at+1<queue.size())go(at+1);else if(i.live)broke(i);}else if(why==MediaStatus.IDLE_REASON_ERROR&&i!=null){ending=true;broke(i);}}tell();}
 /* ---- playing ---- */
 /** a fresh pick: replaces the list */
 void play(List<Item> items,int start){if(items.isEmpty())return;queue.clear();queue.addAll(items);at=Math.max(0,Math.min(items.size()-1,start));turn++;Item i=now();if(!linked()){waiting=i;if(watcher!=null)watcher.choose(i);tell();return;}load(i);}
 void add(List<Item> items){queue.addAll(items);if(at<0&&!queue.isEmpty()){at=0;if(linked())load(now());}tell();}
 void go(int n){if(n<0||n>=queue.size())return;keep();at=n;Item i=now();if(linked())load(i);else{waiting=i;if(watcher!=null)watcher.choose(i);}}
 void drop(int n){if(n<0||n>=queue.size()||n==at)return;queue.remove(n);if(n<at)at--;tell();}
 void load(Item i){load(i,resume(i),false);}
 static long resume(Item i){return !i.live&&!i.picture()&&i.pos>60000&&(i.dur<=0||i.pos<i.dur-60000)?i.pos:0;}
 void load(Item i,long from,boolean same){int t=++turn;h.removeCallbacks(slide);i.when=System.currentTimeMillis();remember(i);tell();
  if(i.local!=null){fetch(i,t,()->send(i,from,t));return;}if(i.sub.isEmpty()&&!ours(i.url))send(i,from,t);else share(ready->{if(t==turn)send(i,from,t);});}
 static boolean ours(String u){return u.contains(":"+RelayService.PORT+"/")||u.contains("127.0.0.1");}
 /** opens the phone's own file for the TV, without copying it first */
 void fetch(Item i,int t,Runnable then){new Thread(()->{try{RelayService.Prepared p=RelayService.prepare(c,i.local,i.mime);h.post(()->{if(t!=turn&&t>=0)return;share(ready->{RelayService.media.put(p.id,p);i.url=ready+"/"+RelayService.token+"/media/"+p.id;then.run();});});}catch(Exception e){h.post(()->{if(watcher!=null&&(t==turn||t<0))watcher.failed(i,"This file could not be opened. It may have been moved or deleted.");});}},"liquid-open").start();}
 void share(java.util.function.Consumer<String> then){Intent s=new Intent(c,RelayService.class);try{if(Build.VERSION.SDK_INT>=26)c.startForegroundService(s);else c.startService(s);}catch(RuntimeException e){}long until=SystemClock.elapsedRealtime()+10000;h.post(new Runnable(){public void run(){String b=RelayService.base(c);if(b!=null&&Uri.parse(b).getHost().equals(RelayService.boundHost)){then.accept(b);return;}if(SystemClock.elapsedRealtime()>=until){if(watcher!=null)watcher.failed(now(),"Join the same Wi-Fi as your TV, then try again.");return;}h.postDelayed(this,150);}});}
 void send(Item i,long from,int t){if(t!=turn)return;
  if(roku){RelayService.publish(i.url,i.mime,i.title);tell();return;}
  RemoteMediaClient r=client();if(r==null){waiting=i;if(watcher!=null)watcher.choose(i);return;}listen();
  MediaMetadata m=new MediaMetadata(i.picture()?MediaMetadata.MEDIA_TYPE_PHOTO:i.sound()?MediaMetadata.MEDIA_TYPE_MUSIC_TRACK:MediaMetadata.MEDIA_TYPE_MOVIE);m.putString(MediaMetadata.KEY_TITLE,i.title);
  MediaInfo.Builder b=new MediaInfo.Builder(i.url).setContentType(i.mime).setStreamType(i.picture()?MediaInfo.STREAM_TYPE_NONE:i.live?MediaInfo.STREAM_TYPE_LIVE:MediaInfo.STREAM_TYPE_BUFFERED).setMetadata(m);
  if(i.format==XCastHls.Format.TS){b.setHlsSegmentFormat(HlsSegmentFormat.TS);b.setHlsVideoSegmentFormat(HlsVideoSegmentFormat.MPEG2_TS);}else if(i.format==XCastHls.Format.FMP4){b.setHlsSegmentFormat(HlsSegmentFormat.FMP4);b.setHlsVideoSegmentFormat(HlsVideoSegmentFormat.FMP4);}
  MediaLoadRequestData.Builder q=new MediaLoadRequestData.Builder();
  if(!i.sub.isEmpty()){b.setMediaTracks(Collections.singletonList(new MediaTrack.Builder(1,MediaTrack.TYPE_TEXT).setSubtype(MediaTrack.SUBTYPE_SUBTITLES).setName("Subtitles").setLanguage("en").setContentId(i.sub).setContentType("text/vtt").build()));TextTrackStyle st=new TextTrackStyle();st.setBackgroundColor(0x99000000);st.setForegroundColor(0xffffffff);b.setTextTrackStyle(st);q.setActiveTrackIds(new long[]{1});}
  if(from>0)q.setCurrentTime(from);
  r.load(q.setMediaInfo(b.build()).setAutoplay(true).build()).setResultCallback(x->{if(t!=turn)return;if(x.getStatus().isSuccess()){ending=false;if(i.picture()&&slides&&at+1<queue.size())h.postDelayed(slide,7000);tell();}else if(!ending||x.getStatus().getStatusCode()!=2103)broke(i);});ending=false;}
 final Runnable slide=()->{Item i=now();if(i!=null&&i.picture()&&slides&&at+1<queue.size()&&session()!=null)go(at+1);};
 /** a channel often has more than one address: try the next one before giving up */
 void broke(Item i){if(i!=now())return;if(!i.spare.isEmpty()){i.url=i.spare.remove(0);String m=MediaTypes.guess(i.url);if(m!=null)i.mime=m;load(i,0,true);return;}turn++;if(watcher!=null)watcher.failed(i,i.live?"This channel is not answering right now.":"Your TV could not play this one. It may use a format the TV does not know.");}
 /* ---- the remote ---- */
 boolean playing(){RemoteMediaClient r=client();return r!=null&&(r.isPlaying()||r.isBuffering());}
 void toggle(){if(roku){RelayService.command("toggle");return;}RemoteMediaClient r=client();if(r==null){Item i=now();if(i!=null){waiting=i;if(watcher!=null)watcher.choose(i);}return;}if(!r.hasMediaSession()||r.getPlayerState()==MediaStatus.PLAYER_STATE_IDLE){Item i=now();if(i!=null)load(i);return;}if(r.isPlaying()||r.isBuffering())r.pause();else r.play();}
 void seek(long ms){RemoteMediaClient r=client();if(r==null||!r.hasMediaSession())return;long d=r.getStreamDuration();r.seek(new MediaSeekOptions.Builder().setPosition(Math.max(0,d>0?Math.min(ms,d-1000):ms)).build());}
 void nudge(long by){RemoteMediaClient r=client();if(r!=null)seek(r.getApproximateStreamPosition()+by);}
 void speed(double v){RemoteMediaClient r=client();if(r!=null)r.setPlaybackRate(v);}
 double volume(){CastSession s=session();try{return s==null?0:s.getVolume();}catch(RuntimeException e){return 0;}}
 void volume(double v){CastSession s=session();if(s!=null)try{s.setVolume(Math.max(0,Math.min(1,v)));}catch(Exception ignored){}}
 void stop(){keep();turn++;h.removeCallbacks(slide);ending=true;sleepAt=0;if(roku){RelayService.command("stop");at=-1;queue.clear();tell();return;}RemoteMediaClient r=client();if(r!=null&&r.hasMediaSession())r.stop();at=-1;queue.clear();tell();}
 void leave(){keep();turn++;waiting=null;sleepAt=0;if(roku){RelayService.command("stop");roku=false;}if(cast!=null)cast.getSessionManager().endCurrentSession(true);rest();tell();}
 /** puts words from a file on the TV picture */
 void subtitles(Uri u){Item i=now();if(i==null)return;int t=turn;new Thread(()->{try{byte[] b;try(InputStream in=c.getContentResolver().openInputStream(u);ByteArrayOutputStream o=new ByteArrayOutputStream()){byte[] k=new byte[16384];int n;while((n=in.read(k))!=-1){if(o.size()+n>5000000)throw new IOException();o.write(k,0,n);}b=o.toByteArray();}String s;try{s=java.nio.charset.StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(b)).toString();}catch(java.nio.charset.CharacterCodingException e){s=new String(b,"windows-1252");}String v=Playlists.vtt(s);if(v==null)throw new IOException();File f=new File(c.getCacheDir(),"liquid-sub-"+UUID.randomUUID());try(FileOutputStream o=new FileOutputStream(f)){o.write(v.getBytes("UTF-8"));}h.post(()->{if(t!=turn||i!=now())return;share(ready->{String id=UUID.randomUUID().toString();RelayService.media.put(id,new RelayService.Prepared(id,"Subtitles","text/vtt",f));i.sub=ready+"/"+RelayService.token+"/media/"+id;RemoteMediaClient r=client();load(i,r==null?i.pos:r.getApproximateStreamPosition(),true);});});}catch(Exception e){h.post(()->{if(watcher!=null)watcher.failed(null,"That subtitle file could not be read. Use an .srt or .vtt file.");});}},"liquid-words").start();}
 void words(boolean on){RemoteMediaClient r=client();if(r!=null)r.setActiveMediaTracks(on?new long[]{1}:new long[0]);}
 /* ---- history ---- */
 SharedPreferences prefs(){return c.getSharedPreferences("liquid_stage",0);}
 void keep(){lastSave=SystemClock.elapsedRealtime();Item i=now();if(i!=null&&!i.live&&!i.picture())remember(i);}
 synchronized ArrayList<Item> recent(){ArrayList<Item> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs().getString("recent","[]"));for(int n=0;n<a.length();n++){JSONObject o=a.getJSONObject(n);Item i=new Item();i.url=o.optString("url");i.mime=o.optString("mime");i.title=o.optString("title");i.origin=o.optString("origin");String l=o.optString("local");i.local=l.isEmpty()?null:Uri.parse(l);i.live=o.optBoolean("live");i.pos=o.optLong("pos");i.dur=o.optLong("dur");i.when=o.optLong("when");JSONArray s=o.optJSONArray("spare");if(s!=null)for(int k=0;k<s.length();k++)i.spare.add(s.getString(k));out.add(i);}}catch(JSONException ignored){}return out;}
 /** only things that can be opened again are kept */
 synchronized void remember(Item i){if(i.local==null&&i.origin.isEmpty()&&(i.url.isEmpty()||ours(i.url)))return;if(i.picture())return;ArrayList<Item> l=recent();for(Iterator<Item> it=l.iterator();it.hasNext();)if(it.next().key().equals(i.key()))it.remove();l.add(0,i);while(l.size()>30)l.remove(l.size()-1);write(l);}
 synchronized void forget(Item i){ArrayList<Item> l=recent();for(Iterator<Item> it=l.iterator();it.hasNext();)if(it.next().key().equals(i.key()))it.remove();write(l);}
 synchronized void write(List<Item> l){JSONArray a=new JSONArray();try{for(Item i:l)a.put(new JSONObject().put("url",i.local!=null||ours(i.url)?"":i.url).put("mime",i.mime).put("title",i.title).put("origin",i.origin).put("local",i.local==null?"":i.local.toString()).put("live",i.live).put("pos",i.pos).put("dur",i.dur).put("when",i.when).put("spare",new JSONArray(i.spare)));}catch(JSONException ignored){}prefs().edit().putString("recent",a.toString()).apply();}
 /* ---- favorite channels ---- */
 LinkedHashSet<String> stars(){LinkedHashSet<String> s=new LinkedHashSet<>();for(String k:prefs().getString("stars","").split("\n"))if(!k.isEmpty())s.add(k);return s;}
 boolean star(String key){LinkedHashSet<String> s=stars();boolean on=!s.remove(key);if(on)s.add(key);prefs().edit().putString("stars",String.join("\n",s)).apply();return on;}
}
