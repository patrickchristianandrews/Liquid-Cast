package com.liquidmusic.player;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.concurrent.atomic.AtomicInteger;

/** Receives the exact image produced by the phone's token-scoped local visuals endpoint, and copies the phone's music to this TV. */
public final class TvReceiverActivity extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final AtomicInteger generation=new AtomicInteger();
    private FrameLayout root;
    private LinearLayout panel;
    private EditText address;
    private TextView status;
    private ImageView picture;
    private volatile HttpURLConnection live;
    private volatile boolean running;
    private volatile long lastFrame;
    private volatile boolean copying;
    private volatile long lastNote;
    static final String FOLDER="LM Pastel";
    private static final int LIMIT=8*1024*1024;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        picture=new ImageView(this);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(picture,new FrameLayout.LayoutParams(-1,-1));
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);panel.setPadding(dp(24),dp(24),dp(24),dp(24));panel.setBackgroundColor(0xfff9f5ff);
        int width=Math.min(dp(620),getResources().getDisplayMetrics().widthPixels-dp(64));FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(width,-2,Gravity.CENTER);root.addView(panel,pp);
        TextView title=new TextView(this);title.setText("Receive from your phone");title.setTextSize(26);title.setTextColor(0xff34304b);panel.addView(title);
        TextView tip=new TextView(this);tip.setText("Visuals: on your phone open LM Pastel, Cast visuals, Compatible TV browser. Music: on your phone open LM Pastel, Cast visuals, Send my music to the TV. Enter the private address shown there. Both devices must be on the same Wi-Fi.");tip.setTextColor(0xff34304b);tip.setTextSize(15);panel.addView(tip,new LinearLayout.LayoutParams(-1,-2));
        address=new EditText(this);address.setSingleLine(true);address.setHint("http://192.168…");address.setTextColor(0xff34304b);address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);panel.addView(address,new LinearLayout.LayoutParams(-1,dp(56)));
        Button connect=new Button(this);connect.setText("Connect to phone");connect.setOnClickListener(v->connect());panel.addView(connect,new LinearLayout.LayoutParams(-1,dp(52)));
        Button copy=new Button(this);copy.setText("Copy music from phone");copy.setOnClickListener(v->copyMusic());panel.addView(copy,new LinearLayout.LayoutParams(-1,dp(52)));
        status=new TextView(this);status.setTextColor(0xff34304b);status.setTextSize(14);panel.addView(status);
        setContentView(root);address.requestFocus();
    }
    static URL frameUrl(String raw)throws Exception{
        URI u=new URI(raw.trim());if(!"http".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||u.getPort()<1||u.getPort()>65535||u.getHost()==null||!u.getRawPath().matches("/[0-9a-f]{32}/"))throw new IllegalArgumentException("Enter the complete address from LM Pastel.");
        String[] octets=u.getHost().split("\\.");if(octets.length!=4)throw new IllegalArgumentException("Use the phone’s private IPv4 address.");int[] ip=new int[4];for(int i=0;i<4;i++){ip[i]=Integer.parseInt(octets[i]);if(ip[i]<0||ip[i]>255)throw new IllegalArgumentException("Invalid address.");}
        if(!(ip[0]==10||(ip[0]==192&&ip[1]==168)||(ip[0]==172&&ip[1]>=16&&ip[1]<=31)))throw new IllegalArgumentException("Only private, same-Wi-Fi phone addresses are accepted.");
        return new URL(u.toASCIIString()+"frame.jpg");
    }
    private void connect(){final URL url;try{url=frameUrl(address.getText().toString());}catch(Exception e){status.setText("Enter the complete private LM Pastel address, including the final slash.");return;}
        stopReceiver();final int token=generation.incrementAndGet();running=true;lastFrame=android.os.SystemClock.elapsedRealtime();status.setText("Connecting…");
        new Thread(()->receive(token,url),"LM-Pastel-TV-receiver").start();
    }
    private void receive(int token,URL url){
        while(running&&token==generation.get()){
            HttpURLConnection c=null;try{
                c=(HttpURLConnection)url.openConnection();live=c;c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setConnectTimeout(1800);c.setReadTimeout(1800);c.setRequestProperty("Accept","image/jpeg");
                if(c.getResponseCode()!=200||c.getContentType()==null||!c.getContentType().startsWith("image/jpeg"))throw new java.io.IOException("Waiting for a frame");
                ByteArrayOutputStream out=new ByteArrayOutputStream(65536);try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))>=0){if(n==0)continue;if(out.size()+n>LIMIT)throw new java.io.IOException("Frame too large");out.write(b,0,n);}}
                byte[] raw=out.toByteArray();BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(raw,0,raw.length,bounds);if(bounds.outWidth<1||bounds.outHeight<1||bounds.outWidth>3840||bounds.outHeight>2160)throw new java.io.IOException("Invalid dimensions");
                Bitmap bmp=BitmapFactory.decodeByteArray(raw,0,raw.length);if(bmp==null)throw new java.io.IOException("Invalid frame");lastFrame=android.os.SystemClock.elapsedRealtime();
                final java.util.concurrent.CountDownLatch displayed=new java.util.concurrent.CountDownLatch(1);ui.post(()->{try{if(running&&token==generation.get()){picture.setImageBitmap(bmp);panel.setVisibility(View.GONE);}else bmp.recycle();}finally{displayed.countDown();}});displayed.await(1000,java.util.concurrent.TimeUnit.MILLISECONDS);
                Thread.sleep(30);
            }catch(Exception e){if(android.os.SystemClock.elapsedRealtime()-lastFrame>4000&&token==generation.get()){ui.post(()->{if(token==generation.get()){panel.setVisibility(View.VISIBLE);status.setText("No live frames. Keep the visualizer open on your phone, check Wi-Fi, and reconnect.");}});}try{Thread.sleep(180);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();return;}}
            finally{if(c!=null)c.disconnect();if(live==c)live=null;}
        }
    }

    private void note(String text){ui.post(()->{panel.setVisibility(View.VISIBLE);status.setText(text);});}
    private void copyMusic(){
        if(copying){status.setText("Already copying. Press Back to stop.");return;}
        if(Build.VERSION.SDK_INT<29){status.setText("Copying music needs Android 10 or newer on this TV.");return;}
        final java.net.URL base;try{base=MusicShare.baseUrl(address.getText().toString());}catch(Exception e){status.setText("Enter the complete private LM Pastel address, including the final slash.");return;}
        stopReceiver();copying=true;status.setText("Asking your phone for its music…");
        new Thread(()->copyAll(base),"LM-Pastel-music-copy").start();
    }
    private HashSet<String> existing(ContentResolver r){HashSet<String> have=new HashSet<>();Uri files=MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
        try(Cursor c=r.query(files,new String[]{MediaStore.MediaColumns.DISPLAY_NAME},MediaStore.MediaColumns.RELATIVE_PATH+"=?",new String[]{Environment.DIRECTORY_MUSIC+"/"+FOLDER+"/"},null)){if(c!=null)while(c.moveToNext()){String n=c.getString(0);if(n!=null)have.add(n.toLowerCase(Locale.ROOT));}}catch(Exception ignored){}
        return have;}
    private boolean save(ContentResolver r,java.net.URL base,MusicShare.Song s,String name,String mime,String label,int number,int total){
        ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,mime);v.put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_MUSIC+"/"+FOLDER);v.put(MediaStore.MediaColumns.IS_PENDING,1);
        Uri item=null;try{item=r.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),v);if(item==null)return false;
            MusicShare.Progress p=new MusicShare.Progress(){public void bytes(long done,long all){long now=android.os.SystemClock.elapsedRealtime();if(now-lastNote<400)return;lastNote=now;String pct=all>0?" · "+(done*100/all)+"%":"";note("Copying "+number+" of "+total+pct+"\n"+label);}public boolean cancelled(){return !copying;}};
            try(OutputStream out=r.openOutputStream(item,"w")){if(out==null)throw new java.io.IOException("This TV would not save the file");MusicShare.download(base,s,out,p);}
            ContentValues done=new ContentValues();done.put(MediaStore.MediaColumns.IS_PENDING,0);r.update(item,done,null,null);return true;
        }catch(Exception e){if(item!=null)try{r.delete(item,null,null);}catch(Exception ignored){}return false;}}
    private void copyAll(java.net.URL base){
        int copied=0,already=0,skipped=0,failed=0;String problem=null;
        try{List<MusicShare.Song> songs=MusicShare.fetchListing(base);List<String> names=MusicShare.fileNames(songs);ContentResolver r=getContentResolver();HashSet<String> have=existing(r);
            if(songs.isEmpty())problem="Your phone shared an empty library.";
            for(int i=0;i<songs.size()&&copying;i++){MusicShare.Song s=songs.get(i);String name=names.get(i);String mime=MusicShare.audioMime(name,s.mime);
                if(mime==null){skipped++;continue;}if(have.contains(name.toLowerCase(Locale.ROOT))){already++;continue;}
                String label=s.title.isEmpty()?name:(s.artist.isEmpty()?s.title:s.title+" · "+s.artist);note("Copying "+(i+1)+" of "+songs.size()+"\n"+label);
                if(save(r,base,s,name,mime,label,i+1,songs.size())){copied++;have.add(name.toLowerCase(Locale.ROOT));}else if(copying)failed++;}
        }catch(Exception e){problem=e.getMessage()==null?"The phone stopped answering.":e.getMessage();}
        boolean stopped=!copying;copying=false;
        StringBuilder m=new StringBuilder();
        if(problem!=null&&copied==0&&already==0)m.append(problem);
        else{m.append(stopped?"Stopped. ":"Done. ").append(copied).append(copied==1?" song copied":" songs copied");if(already>0)m.append(", ").append(already).append(" already on this TV");if(failed>0)m.append(", ").append(failed).append(" could not be copied");if(skipped>0)m.append(", ").append(skipped).append(" were not music files");m.append(".\nThey are in Music/").append(FOLDER).append(" and show up in your LM Pastel library.");if(problem!=null)m.append("\n").append(problem);}
        final String done=m.toString();ui.post(()->{panel.setVisibility(View.VISIBLE);status.setText(done);askForMusicAccess();});
    }
    private void askForMusicAccess(){String perm=Build.VERSION.SDK_INT>=33?android.Manifest.permission.READ_MEDIA_AUDIO:android.Manifest.permission.READ_EXTERNAL_STORAGE;if(checkSelfPermission(perm)!=PackageManager.PERMISSION_GRANTED)try{requestPermissions(new String[]{perm},43);}catch(Exception ignored){}}
    private void stopReceiver(){running=false;generation.incrementAndGet();HttpURLConnection c=live;if(c!=null)c.disconnect();live=null;}
    @Override protected void onPause(){stopReceiver();panel.setVisibility(View.VISIBLE);status.setText("Reconnect to resume visuals.");super.onPause();}
    @Override protected void onDestroy(){copying=false;stopReceiver();super.onDestroy();}
    @Override public void onBackPressed(){if(copying){copying=false;status.setText("Stopping…");return;}if(panel.getVisibility()==View.GONE){stopReceiver();panel.setVisibility(View.VISIBLE);status.setText("Disconnected.");}else super.onBackPressed();}
}
