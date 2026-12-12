package com.liquidmusic.player;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.nio.*;
import java.util.*;
import nl.neerdael.projectm.core.*;

public final class MainActivity extends Activity {
 static final int INK=0xff34304b, MUTED=0xff68617e, BG=0xfff9f5ff, LILAC=0xffe1d6fa, MINT=0xffc9eee0, PEACH=0xffffded6, BLUE=0xffd7e8fc, WHITE=0xfffffdff;
 static final Handler UI=new Handler(Looper.getMainLooper());
 static Playback engine;
 static synchronized Playback playback(Context c){if(engine==null)engine=new Playback(c.getApplicationContext());return engine;}
 Playback p; LinearLayout root, controls; FrameLayout stage; VisualizerView gl; WaveView wave; TextView title,subtitle,clock,diagnostics,mode; Button play,shuffle,repeat,visualButton; SeekBar seek;
 boolean dragging,visible,expanded,projectReady; volatile boolean micOn; AudioRecord mic; Thread micThread; volatile boolean visualFailed; volatile float fps; long lastFrame; int stagnant; 
 final Runnable refresh=new Runnable(){public void run(){if(!visible)return;renderState();UI.postDelayed(this,150);}};
 @Override public void onCreate(Bundle b){
  super.onCreate(b);p=playback(this);
  getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  if(Build.VERSION.SDK_INT>=29)getWindow().setNavigationBarContrastEnforced(false);
  root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(18),dp(12),dp(18),dp(12));root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{BG,0xfff4fbfb,0xfffff0e9}));
  if(Build.VERSION.SDK_INT>=23)root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(18)+i.getSystemWindowInsetLeft(),dp(10)+i.getSystemWindowInsetTop(),dp(18)+i.getSystemWindowInsetRight(),dp(10)+i.getSystemWindowInsetBottom());return i;});
  LinearLayout head=row(root);TextView brand=text("liquid music",27,true,INK);head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));pill(head,"Search",MINT,v->navigate("search"));pill(head,"Downloads",BLUE,v->navigate("downloads"));
  mode=text("NOW PLAYING  /  LIVE VISUALS",11,true,MUTED);root.addView(mode);
  stage=new FrameLayout(this);stage.setBackground(round(0xff29233c,24));stage.setClipToOutline(true);
  LinearLayout.LayoutParams st=new LinearLayout.LayoutParams(-1,0,1);st.topMargin=dp(12);st.bottomMargin=dp(12);root.addView(stage,st);
  wave=new WaveView(this);stage.addView(wave,new FrameLayout.LayoutParams(-1,-1));
  try{
   ProjectMCore.init(getApplicationContext());ProjectMJNI.setBlankDetection(true);ProjectMJNI.setTransitionMode(ProjectMJNI.TRANSITION_LIGHTWEIGHT,false);ProjectMJNI.setPresetDuration(30);
   gl=new VisualizerView(this);gl.start(new VisualizerRenderer(new VisualizerRenderer.StatsListener(){public void onFpsSample(float f){fps=f;}public void onPresetChanged(){}}));
   stage.addView(gl,new FrameLayout.LayoutParams(-1,-1));projectReady=true;p.nativeReady=true;
  }catch(RuntimeException|LinkageError e){visualFailed=true;p.nativeReady=false;}
  stage.setOnClickListener(v->expand()); 
  controls=new LinearLayout(this);controls.setOrientation(1);root.addView(controls);
  title=text("Choose a track",23,true,INK);title.setMaxLines(1);title.setEllipsize(TextUtils.TruncateAt.END);controls.addView(title);
  subtitle=text("Your library and downloads in one place",13,false,MUTED);subtitle.setMaxLines(2);controls.addView(subtitle);
  seek=new SeekBar(this);seek.setProgressTintList(ColorStateList.valueOf(0xff8a75c2));seek.setThumbTintList(ColorStateList.valueOf(0xff8a75c2));controls.addView(seek);
  seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user)clock.setText(time(n)+" / "+time(p.duration));}public void onStartTrackingTouch(SeekBar b){dragging=true;}public void onStopTrackingTouch(SeekBar b){dragging=false;p.seek(b.getProgress());}});
  clock=text("0:00 / 0:00",12,false,MUTED);controls.addView(clock);
  LinearLayout transport=row(controls);shuffle=pill(transport,"Shuffle",LILAC,v->{p.shuffle=!p.shuffle;});pill(transport,"‹‹",BLUE,v->p.step(-1));play=pill(transport,"▶ Play",MINT,v->{if(!p.hasTrack())pick();else p.toggle();});pill(transport,"››",BLUE,v->p.step(1));repeat=pill(transport,"Repeat",PEACH,v->{p.repeat=!p.repeat;});
  LinearLayout nav=row(controls);pill(nav,"Library",LILAC,v->library());pill(nav,"Add files",MINT,v->pick());pill(nav,"Queue",BLUE,v->queue());pill(nav,"Visuals",PEACH,v->visualMenu());
  diagnostics=text("Music input · direct decoded audio",11,false,MUTED);controls.addView(diagnostics);
  visualButton=pill(row(controls),"Audio source / visual settings",WHITE,v->visualMenu());
  setContentView(root);handle(getIntent());
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 void handle(Intent i){if(i==null)return;Uri u=i.getData();if(u!=null){int n=p.add(u);if(n>=0)p.start(n,0);}if(i.getBooleanExtra("toggle",false))p.toggle();}
 int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 GradientDrawable round(int color,float rad){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rad));return d;}
 TextView text(String s,int sp,boolean bold,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(c);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 LinearLayout row(LinearLayout host){LinearLayout r=new LinearLayout(this);r.setOrientation(0);r.setGravity(Gravity.CENTER_VERTICAL);host.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
 Button pill(LinearLayout r,String s,int c,View.OnClickListener click){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(INK);b.setTextSize(12);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(7),dp(8),dp(7),dp(8));b.setBackground(round(c,18));b.setOnClickListener(click);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(43),1);lp.setMargins(dp(3),dp(4),dp(3),dp(4));r.addView(b,lp);return b;}
 void navigate(String page){getSharedPreferences("liquid_music",0).edit().putString("nav",page).apply();finish();}
 void expand(){expanded=!expanded;controls.setVisibility(expanded?View.GONE:View.VISIBLE);mode.setText(expanded?"LIVE VISUALS  /  TAP TO EXIT":"NOW PLAYING  /  LIVE VISUALS");}
 void renderState(){
  String n=p.label;title.setText(n==null?"Choose a track":n);subtitle.setText(p.status);
  play.setText(p.playing?"Ⅱ Pause":"▶ Play");shuffle.setText(p.shuffle?"Shuffle ✓":"Shuffle");repeat.setText(p.repeat?"Repeat ✓":"Repeat");
  if(!dragging){seek.setMax(Math.max(1,p.duration));seek.setProgress(p.position);clock.setText(time(p.position)+" / "+time(p.duration));}
  String signal=micOn?"Microphone":p.playing?"Direct music PCM":"Audio idle";String rendering="Waveform fallback";
  if(projectReady&&!visualFailed){try{long f=ProjectMJNI.getRenderedFrameSerial();int count=ProjectMJNI.getPresetCount();if(f==lastFrame)stagnant++;else stagnant=0;lastFrame=f;rendering="ProjectM · "+count+" presets · "+Math.round(fps)+" fps";if(stagnant>120&&p.playing){gl.setVisibility(View.GONE);visualFailed=true;rendering="ProjectM stalled · waveform fallback";}}catch(RuntimeException|LinkageError e){gl.setVisibility(View.GONE);visualFailed=true;}}
  diagnostics.setText(signal+" · "+Math.round(p.level*100)+"%  |  "+rendering);wave.invalidate();
 }
 static String time(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,"%d:%02d",s/60,s%60);}
 void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,11);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=11||result!=RESULT_OK||data==null)return;int start=-1;if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++){int n=p.add(data.getClipData().getItemAt(i).getUri());if(start<0)start=n;}}else if(data.getData()!=null)start=p.add(data.getData());if(start>=0)p.start(start,0);}
 void queue(){ArrayList<Uri> uris=p.snapshot();if(uris.isEmpty()){pick();return;}String[] a=new String[uris.size()];for(int i=0;i<a.length;i++)a[i]=p.name(uris.get(i));new AlertDialog.Builder(this).setTitle("Your music queue").setItems(a,(d,n)->p.start(n,0)).setNegativeButton("Close",null).show();}
 void library(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO},22);return;}
  ArrayList<Uri> u=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
  try(Cursor c=getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,new String[]{"_id","title","artist"},null,null,"title COLLATE NOCASE")){if(c!=null)while(c.moveToNext()){u.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,c.getLong(0)));names.add(c.getString(1)+"  ·  "+c.getString(2));}}catch(Exception e){Toast.makeText(this,"Library unavailable. Use Add files.",Toast.LENGTH_LONG).show();}
  if(u.isEmpty()){pick();return;}new AlertDialog.Builder(this).setTitle("Music library · "+u.size()+" tracks").setItems(names.toArray(new String[0]),(d,n)->{int start=p.add(u.get(n));p.start(start,0);}).setNeutralButton("Add files",(d,w)->pick()).setNegativeButton("Close",null).show();
 }
 void visualMenu(){String[] a={"Previous preset","Next preset","Random preset","Full screen","Music input (no permission needed)","Microphone input","Retry ProjectM rendering"};new AlertDialog.Builder(this).setTitle("Liquid visuals").setItems(a,(d,n)->{try{switch(n){case 0:ProjectMJNI.previousPreset(false);break;case 1:ProjectMJNI.nextPreset(false);break;case 2:ProjectMJNI.randomPreset(false);break;case 3:expand();break;case 4:stopMic();break;case 5:if(p.playing)p.toggle();if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},23);else startMic();break;case 6:if(gl!=null){gl.setVisibility(View.VISIBLE);visualFailed=false;stagnant=0;ProjectMJNI.randomPreset(true);}break;}}catch(RuntimeException|LinkageError e){Toast.makeText(this,"ProjectM unavailable on this device",Toast.LENGTH_LONG).show();}}).show();}
 @Override public void onRequestPermissionsResult(int r,String[] a,int[] g){super.onRequestPermissionsResult(r,a,g);if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED){if(r==22)library();if(r==23)startMic();}else if(r==22)pick();}
 void startMic(){if(micOn)return;try{int rate=44100, min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IllegalStateException("Audio input unavailable");mic=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min,4096));if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Mic not initialized");mic.startRecording();micOn=true;final AudioRecord record=mic;micThread=new Thread(()->{short[] s=new short[1024];while(micOn&&record==mic){int n=record.read(s,0,s.length);if(n>0){byte[] b=new byte[n];for(int i=0;i<n;i++)b[i]=(byte)((s[i]>>8)+128);p.feed(b);}else if(n<0)break;}},"Liquid-mic");micThread.start();}catch(Exception e){stopMic();Toast.makeText(this,"Microphone unavailable: "+e.getMessage(),Toast.LENGTH_LONG).show();}}
 void stopMic(){micOn=false;AudioRecord a=mic;mic=null;if(a!=null){try{a.stop();}catch(Exception e){}try{if(micThread!=null)micThread.join(200);}catch(InterruptedException e){Thread.currentThread().interrupt();}a.release();}micThread=null;}
 @Override protected void onResume(){super.onResume();visible=true;if(gl!=null)gl.onResume();UI.removeCallbacks(refresh);UI.post(refresh);}
 @Override protected void onPause(){visible=false;UI.removeCallbacks(refresh);stopMic();if(gl!=null)gl.onPause();super.onPause();}
 @Override protected void onDestroy(){UI.removeCallbacks(refresh);stopMic();super.onDestroy();}
 final class WaveView extends View {final Paint paint=new Paint(3);WaveView(Context c){super(c);}protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();paint.setShader(new LinearGradient(0,0,w,h,new int[]{0xff26203d,0xff53577a,0xff2d625f},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);paint.setShader(null);byte[] b=p.last;paint.setStrokeWidth(dp(2));paint.setColor(0xffc8f3e1);paint.setStyle(Paint.Style.STROKE);Path path=new Path();if(b.length>1){for(int i=0;i<b.length;i++){float x=w*i/(b.length-1),y=h*.5f+((b[i]&255)-128)*h/340f;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}c.drawPath(path,paint);}paint.setStyle(Paint.Style.FILL);paint.setColor(0xfff1ddff);paint.setTextSize(dp(13));c.drawText("LIQUID • LIVE PCM",dp(18),dp(30),paint);}}
 static final class Playback {
  final Context ctx;final ArrayList<Uri> items=new ArrayList<>(); final Object lock=new Object();
  volatile boolean playing,repeat,shuffle,nativeReady;volatile int position,duration,index=-1;volatile String label,status="Ready · choose music";volatile float level;volatile byte[] last=new byte[0];volatile int generation;volatile AudioTrack output;volatile Thread thread;
  Playback(Context c){ctx=c;IntentFilter filter=new IntentFilter("com.liquidmusic.player.TOGGLE");BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){toggle();}};if(Build.VERSION.SDK_INT>=33)c.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);else c.registerReceiver(receiver,filter);try{String raw=c.getSharedPreferences("liquid_music",0).getString("queue","");for(String s:raw.split("\n"))if(!s.isEmpty())items.add(Uri.parse(s));}catch(Exception e){}}
  synchronized int add(Uri u){if(u==null)return -1;String scheme=u.getScheme();if(!"content".equals(scheme)&&!"file".equals(scheme))return -1;int n=items.indexOf(u);if(n>=0)return n;try{ctx.getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}items.add(u);StringBuilder b=new StringBuilder();for(Uri v:items)b.append(v).append('\n');ctx.getSharedPreferences("liquid_music",0).edit().putString("queue",b.toString()).apply();return items.size()-1;}
  synchronized ArrayList<Uri> snapshot(){return new ArrayList<>(items);}boolean hasTrack(){return index>=0||!snapshot().isEmpty();}
  String name(Uri u){try(Cursor c=ctx.getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception e){}return u.getLastPathSegment()==null?"Audio":u.getLastPathSegment();}
  void state(){ctx.getSharedPreferences("liquid_music",0).edit().putString("track",label==null?"Choose music":label).putBoolean("playing",playing).apply();}
  void feed(byte[] b){last=b;double sum=0;for(byte x:b){int v=(x&255)-128;sum+=v*v;}level=(float)Math.min(1,Math.sqrt(sum/Math.max(1,b.length))/85);if(nativeReady)try{ProjectMJNI.addWaveform(b,b.length);}catch(RuntimeException|LinkageError e){nativeReady=false;}}
  synchronized void start(int n,int ms){if(n<0||n>=items.size())return;int g=++generation;AudioTrack old=output;if(old!=null)try{old.pause();old.flush();}catch(Exception ignored){} synchronized(lock){lock.notifyAll();}index=n;Uri uri=items.get(n);label=name(uri);position=ms;duration=0;playing=true;status="Opening audio…";state();thread=new Thread(()->decode(uri,g,ms),"Liquid-PCM");thread.start();}
  void toggle(){if(index<0){if(!snapshot().isEmpty())start(0,0);return;}if(!playing&&(thread==null||!thread.isAlive())){start(index,position);return;}playing=!playing;AudioTrack a=output;if(a!=null)try{if(playing)a.play();else a.pause();}catch(Exception e){}status=playing?"Playing · direct music audio":"Paused";state();synchronized(lock){lock.notifyAll();}}
  void seek(int ms){if(index>=0)start(index,ms);}
  synchronized void step(int delta){if(items.isEmpty())return;int n=shuffle&&items.size()>1?Math.floorMod(index+1+new Random().nextInt(items.size()-1),items.size()):Math.floorMod(index+delta,items.size());start(n,0);}
  boolean valid(int g){return generation==g;}
  void waitPlay(int g)throws InterruptedException{ synchronized(lock){while(valid(g)&&!playing)lock.wait(100);}}
  static class Sample {long frame;byte[] b;Sample(long f,byte[] a){frame=f;b=a;}}
  void pump(AudioTrack a,ArrayDeque<Sample> q,int rate,long origin,int g){if(!valid(g))return;long h=Integer.toUnsignedLong(a.getPlaybackHeadPosition());position=(int)Math.min(Integer.MAX_VALUE,origin+h*1000/rate);while(!q.isEmpty()&&q.peek().frame<=h)feed(q.remove().b);}
  void decode(Uri uri,int g,int from){
   MediaExtractor ex=null;MediaCodec codec=null;AudioTrack a=null;boolean ended=false;
   try{
    ex=new MediaExtractor();ex.setDataSource(ctx,uri,null);MediaFormat fmt=null;for(int i=0;i<ex.getTrackCount();i++){MediaFormat x=ex.getTrackFormat(i);String m=x.getString(MediaFormat.KEY_MIME);if(m!=null&&m.startsWith("audio/")){fmt=x;ex.selectTrack(i);break;}}if(fmt==null)throw new IllegalArgumentException("No supported audio track");
    if(!valid(g))return;duration=fmt.containsKey(MediaFormat.KEY_DURATION)?(int)Math.min(Integer.MAX_VALUE,fmt.getLong(MediaFormat.KEY_DURATION)/1000):0;
    if(from>0)ex.seekTo(from*1000L,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
    String mime=fmt.getString(MediaFormat.KEY_MIME);fmt.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);codec=MediaCodec.createDecoderByType(mime);codec.configure(fmt,null,null,0);codec.start();
    MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();boolean inputEnd=false;int rate=0,ch=0,encoding=AudioFormat.ENCODING_PCM_16BIT,channels=0;long written=0,origin=from;ArrayDeque<Sample> pending=new ArrayDeque<>();
    while(valid(g)&&!ended){
     waitPlay(g);if(!valid(g))break;
     if(!inputEnd){int in=codec.dequeueInputBuffer(5000);if(in>=0){ByteBuffer buf=codec.getInputBuffer(in);if(buf==null)throw new IllegalStateException("Decoder input missing");buf.clear();int size=ex.readSampleData(buf,0);if(size<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);inputEnd=true;}else{codec.queueInputBuffer(in,0,size,ex.getSampleTime(),0);ex.advance();}}}
     int out=codec.dequeueOutputBuffer(bi,5000);
     if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED|| (out>=0&&a==null)){
      MediaFormat o=codec.getOutputFormat();rate=o.getInteger(MediaFormat.KEY_SAMPLE_RATE);ch=o.getInteger(MediaFormat.KEY_CHANNEL_COUNT);encoding=o.containsKey(MediaFormat.KEY_PCM_ENCODING)?o.getInteger(MediaFormat.KEY_PCM_ENCODING):AudioFormat.ENCODING_PCM_16BIT;channels=ch==1?1:2;int mask=channels==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO;
      if(a!=null)throw new IllegalStateException("Audio format changed mid-track");int min=AudioTrack.getMinBufferSize(rate,mask,AudioFormat.ENCODING_PCM_16BIT);if(min<=0)throw new IllegalStateException("Unsupported output format");
      a=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(mask).build()).setBufferSizeInBytes(Math.max(min,rate*channels*2/12)).setTransferMode(AudioTrack.MODE_STREAM).build();if(a.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException("AudioTrack initialization failed");if(!valid(g))return;output=a;if(playing)a.play();status="Playing · "+rate+" Hz · "+channels+" channel";state();
     }
     if(out>=0){
      ByteBuffer data=codec.getOutputBuffer(out);boolean eos=(bi.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
      if(data!=null&&bi.size>0&&a!=null){data.position(bi.offset);data.limit(bi.offset+bi.size);data.order(ByteOrder.LITTLE_ENDIAN);int bytes=encoding==AudioFormat.ENCODING_PCM_FLOAT?4:2;if(encoding!=AudioFormat.ENCODING_PCM_FLOAT&&encoding!=AudioFormat.ENCODING_PCM_16BIT)throw new IllegalStateException("Unexpected PCM encoding "+encoding);
       int frames=data.remaining()/(bytes*ch),skip=(int)Math.min(frames,Math.max(0,(from*1000L-bi.presentationTimeUs)*rate/1000000));data.position(data.position()+skip*bytes*ch);frames-=skip;
       while(frames>0&&valid(g)){waitPlay(g);if(!valid(g))break;int count=Math.min(frames,Math.max(128,rate/50));short[] pcm=new short[count*channels];byte[] mono=new byte[count];
        for(int i=0;i<count;i++){int l=0,r=0,total=0;for(int j=0;j<ch;j++){int v=bytes==4?(int)(Math.max(-1f,Math.min(1f,data.getFloat()))*32767):data.getShort();if(j==0)l=v;if(j==1)r=v;total+=v;}if(ch==1)r=l;if(channels==1)pcm[i]=(short)l;else{pcm[2*i]=(short)l;pcm[2*i+1]=(short)r;}mono[i]=(byte)(((total/ch)>>8)+128);}
        int off=0;while(off<pcm.length&&valid(g)){waitPlay(g);if(!valid(g))break;int n=a.write(pcm,off,pcm.length-off,AudioTrack.WRITE_NON_BLOCKING);if(n<0)throw new IllegalStateException("Audio write "+n);if(n==0){pump(a,pending,rate,origin,g);Thread.sleep(5);}else off+=n;}
        pending.add(new Sample(written,mono));written+=count;frames-=count;pump(a,pending,rate,origin,g);
        while(valid(g)&&playing&&written-Integer.toUnsignedLong(a.getPlaybackHeadPosition())>rate/12){pump(a,pending,rate,origin,g);Thread.sleep(5);}
       }
      }
      codec.releaseOutputBuffer(out,false);if(eos){if(a!=null)while(valid(g)&&Integer.toUnsignedLong(a.getPlaybackHeadPosition())<written){waitPlay(g);if(!valid(g))break;pump(a,pending,rate,origin,g);Thread.sleep(10);}ended=true;}
     }else if(a!=null)pump(a,pending,rate,origin,g);
    }
   }catch(Exception e){if(valid(g)){status="Cannot play: "+e.getClass().getSimpleName()+" · "+e.getMessage();playing=false;state();}}
   finally{if(a!=null){try{a.stop();}catch(Exception ignored){}a.release();if(output==a)output=null;}if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}if(ex!=null)ex.release();}
   if(valid(g)&&ended){UI.post(()->{if(!valid(g))return;if(repeat)start(index,0);else if(index+1<snapshot().size()||shuffle)step(1);else{playing=false;position=duration;status="Queue finished";state();}});}
  }
 }
}
