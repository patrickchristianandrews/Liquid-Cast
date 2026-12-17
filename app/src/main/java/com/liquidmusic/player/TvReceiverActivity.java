package com.liquidmusic.player;

import android.app.Activity;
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
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.concurrent.atomic.AtomicInteger;

/** Receives the exact image produced by the phone's token-scoped local visuals endpoint. */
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
    private static final int LIMIT=8*1024*1024;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);
        picture=new ImageView(this);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        root.addView(picture,new FrameLayout.LayoutParams(-1,-1));
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);panel.setPadding(dp(24),dp(24),dp(24),dp(24));panel.setBackgroundColor(0xfff9f5ff);
        int width=Math.min(dp(620),getResources().getDisplayMetrics().widthPixels-dp(64));FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(width,-2,Gravity.CENTER);root.addView(panel,pp);
        TextView title=new TextView(this);title.setText("Receive phone visuals");title.setTextSize(26);title.setTextColor(0xff34304b);panel.addView(title);
        TextView tip=new TextView(this);tip.setText("On your phone, open LM Pastel → Cast visuals → Compatible TV browser. Enter the private address shown there. Both devices must be on the same Wi-Fi.");tip.setTextColor(0xff34304b);tip.setTextSize(15);panel.addView(tip,new LinearLayout.LayoutParams(-1,-2));
        address=new EditText(this);address.setSingleLine(true);address.setHint("http://192.168…");address.setTextColor(0xff34304b);address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);panel.addView(address,new LinearLayout.LayoutParams(-1,dp(56)));
        Button connect=new Button(this);connect.setText("Connect to phone");connect.setOnClickListener(v->connect());panel.addView(connect,new LinearLayout.LayoutParams(-1,dp(52)));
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
    private void stopReceiver(){running=false;generation.incrementAndGet();HttpURLConnection c=live;if(c!=null)c.disconnect();live=null;}
    @Override protected void onPause(){stopReceiver();panel.setVisibility(View.VISIBLE);status.setText("Reconnect to resume visuals.");super.onPause();}
    @Override protected void onDestroy(){stopReceiver();super.onDestroy();}
    @Override public void onBackPressed(){if(panel.getVisibility()==View.GONE){stopReceiver();panel.setVisibility(View.VISIBLE);status.setText("Disconnected.");}else super.onBackPressed();}
}
