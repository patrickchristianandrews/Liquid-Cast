package com.liquidmusic.player;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.media.*;
import android.media.audiofx.Visualizer;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.*;
import java.util.*;
import nl.neerdael.projectm.core.ProjectMCore;
import nl.neerdael.projectm.core.ProjectMJNI;
import nl.neerdael.projectm.core.VisualizerView;
import nl.neerdael.projectm.core.VisualizerRenderer;

public final class MainActivity extends Activity {
 final ArrayList<Uri> tracks=new ArrayList<>();
 final Handler ui=new Handler(Looper.getMainLooper());
 MediaPlayer player; Visualizer tap; VisualizerView visuals;
 TextView title,status; SeekBar seek; Button play;
 int index=-1; boolean ready,active,dragging;
 final Runnable tick=new Runnable(){public void run(){if(ready&&player!=null&&!dragging){try{seek.setMax(Math.max(1,player.getDuration()));seek.setProgress(player.getCurrentPosition());}catch(Exception e){}}if(active)ui.postDelayed(this,500);}};
 @Override public void onCreate(Bundle state){
 super.onCreate(state);
 ProjectMCore.init(getApplicationContext());
 LinearLayout root=new LinearLayout(this); root.setOrientation(1);root.setPadding(16,16,16,16);root.setBackgroundColor(Color.rgb(12,16,25));
 title=new TextView(this);title.setText("LIQUID MUSIC");title.setTextSize(24);root.addView(title);
 status=new TextView(this);status.setText("Choose local music");root.addView(status);
 visuals=new VisualizerView(this);visuals.start(new VisualizerRenderer(new VisualizerRenderer.StatsListener(){public void onFpsSample(float fps){}public void onPresetChanged(){}}));
 root.addView(visuals,new LinearLayout.LayoutParams(-1,0,1));
 seek=new SeekBar(this);root.addView(seek);
 seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){}public void onStartTrackingTouch(SeekBar b){dragging=true;}public void onStopTrackingTouch(SeekBar b){dragging=false;if(ready&&player!=null)player.seekTo(b.getProgress());}});
 LinearLayout r=row(root);btn(r,"Previous",v->step(-1));play=btn(r,"Play",v->toggle());btn(r,"Next",v->step(1));
 r=row(root);btn(r,"Prev visual",v->ProjectMJNI.previousPreset(false));btn(r,"Random",v->ProjectMJNI.randomPreset(false));btn(r,"Next visual",v->ProjectMJNI.nextPreset(false));
 r=row(root);btn(r,"Open music",v->pick());btn(r,"Queue",v->queue());btn(r,"Save audio",v->download());
 r=row(root);btn(r,"Spotify",v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://open.spotify.com/")));}catch(Exception e){status.setText("No Spotify handler");}});btn(r,"Visual audio",v->enable());
 setContentView(root);
 }
 LinearLayout row(LinearLayout root){LinearLayout l=new LinearLayout(this);root.addView(l);return l;}
 Button btn(LinearLayout l,String s,View.OnClickListener c){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(c);l.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;}
 void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,11);}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=11||result!=RESULT_OK||data==null)return;int start=tracks.size();if(data.getClipData()!=null){for(int i=0;i<data.getClipData().getItemCount();i++)add(data.getClipData().getItemAt(i).getUri());}else if(data.getData()!=null)add(data.getData());if(tracks.size()>start)startTrack(start);}
 void add(Uri u){if(!"content".equals(u.getScheme()))return;try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception e){}tracks.add(u);}
 String name(Uri u){try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception e){}return "Audio";}
 void queue(){if(tracks.isEmpty()){status.setText("Queue empty");return;}String[] labels=new String[tracks.size()];for(int i=0;i<labels.length;i++)labels[i]=name(tracks.get(i));new AlertDialog.Builder(this).setTitle("Queue").setItems(labels,(d,n)->startTrack(n)).show();}
 void startTrack(int n){if(n<0||n>=tracks.size())return;releasePlayer();index=n;title.setText(name(tracks.get(n)));status.setText("Loading");try{MediaPlayer p=new MediaPlayer();player=p;p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());p.setDataSource(this,tracks.get(n));p.setOnPreparedListener(m->{if(player!=m)return;ready=true;seek.setMax(Math.max(1,m.getDuration()));if(active){m.start();play.setText("Pause");attach();}status.setText("Local audio");});p.setOnCompletionListener(m->{if(player!=m)return;if(index+1<tracks.size())startTrack(index+1);else{play.setText("Play");status.setText("Queue finished");}});p.setOnErrorListener((m,w,e)->{if(player==m){releasePlayer();status.setText("Unable to play file");}return true;});p.prepareAsync();}catch(Exception e){releasePlayer();status.setText("Cannot open file");}}
 void step(int delta){if(!tracks.isEmpty())startTrack(Math.floorMod(index+delta,tracks.size()));}
 void toggle(){if(player==null){if(tracks.isEmpty())pick();else startTrack(Math.max(0,index));return;}if(!ready)return;if(player.isPlaying()){player.pause();play.setText("Play");}else{player.start();play.setText("Pause");attach();}}
 void enable(){if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},12);else attach();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==12&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)attach();}
 void attach(){releaseTap();if(!active||!ready||player==null||checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return;try{int s=player.getAudioSessionId();if(s<=0)return;tap=new Visualizer(s);tap.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);tap.setDataCaptureListener(new Visualizer.OnDataCaptureListener(){public void onWaveFormDataCapture(Visualizer v,byte[] wave,int rate){if(wave!=null)ProjectMJNI.addWaveform(wave,wave.length);}public void onFftDataCapture(Visualizer v,byte[] f,int rate){}},Visualizer.getMaxCaptureRate(),true,false);tap.setEnabled(true);}catch(RuntimeException e){releaseTap();status.setText("Audio visualization unavailable");}}
 void releaseTap(){if(tap!=null){try{tap.setEnabled(false);}catch(Exception e){}tap.release();tap=null;}}
 void releasePlayer(){releaseTap();ready=false;if(player!=null){player.release();player=null;}if(play!=null)play.setText("Play");}
 void download(){EditText f=new EditText(this);f.setHint("https://artist.example/song.mp3");new AlertDialog.Builder(this).setTitle("Authorized audio download").setMessage("Enter a direct audio-file URL that you have permission to download.").setView(f).setNegativeButton("Cancel",null).setPositiveButton("Save",(d,w)->{try{Uri u=Uri.parse(f.getText().toString().trim());String h=u.getHost(),file=u.getLastPathSegment();if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getUserInfo()!=null||file==null||!file.matches("(?i)[a-z0-9 _.-]{1,120}\\.(mp3|flac|wav|m4a|aac|ogg|opus)"))throw new IllegalArgumentException();h=h.toLowerCase(Locale.ROOT);if(h.equals("spotify.com")||h.endsWith(".spotify.com")||h.equals("scdn.co")||h.endsWith(".scdn.co"))throw new IllegalArgumentException();DownloadManager.Request q=new DownloadManager.Request(u);q.setTitle(file);q.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);q.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"LiquidMusic/"+file);((DownloadManager)getSystemService(DOWNLOAD_SERVICE)).enqueue(q);status.setText("Download queued; open from Downloads");}catch(Exception e){status.setText("Invalid authorized audio URL");}}).show();}
 @Override protected void onResume(){super.onResume();active=true;visuals.onResume();attach();ui.removeCallbacks(tick);ui.post(tick);}
 @Override protected void onPause(){active=false;ui.removeCallbacks(tick);releaseTap();if(ready&&player!=null&&player.isPlaying()){player.pause();play.setText("Play");}visuals.onPause();super.onPause();}
 @Override protected void onDestroy(){ui.removeCallbacks(tick);releasePlayer();super.onDestroy();}
}
