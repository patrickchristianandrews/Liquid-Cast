package com.liquidmusic.player;
import android.content.Context;
import android.net.*;
import android.os.*;
import com.google.android.gms.cast.framework.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Explicit, token-scoped visual-data transport. Never captures the screen or sends raw audio. */
final class TvOutput{
 static final String NS="urn:x-cast:com.lmpastel.visuals";
 static final Handler UI=new Handler(Looper.getMainLooper());static volatile ServerSocket server;static ExecutorService workers;static volatile String token="";static volatile MainActivity.Playback source;static CastContext cast;static boolean sending,waiting;static volatile byte[] page;
 static boolean active(){return server!=null||sending;}
 static String frame(){MainActivity.Playback p=source;try{boolean live=p!=null&&(p.playing||p.externalInput)&&SystemClock.elapsedRealtime()-p.lastPcmAt<250;LiquidSignal.Frame f=live?p.frame:LiquidSignal.Frame.EMPTY;JSONArray bands=new JSONArray();for(float x:f.bands)bands.put(Math.round(x*1000)/1000.0);return new JSONObject().put("level",f.level).put("bands",bands).put("style",p==null?0:p.style).toString();}catch(Exception e){return "{}";}}
 static final Runnable tick=new Runnable(){public void run(){if(!sending)return;try{CastSession session=cast.getSessionManager().getCurrentCastSession();if(session!=null&&session.isConnected()&&!waiting){waiting=true;session.sendMessage(NS,frame()).setResultCallback(status->waiting=false);}}catch(Exception e){waiting=false;}UI.postDelayed(this,50);}};
 static void google(CastContext c,MainActivity.Playback p){source=p;cast=c;sending=true;waiting=false;UI.removeCallbacks(tick);UI.post(tick);}
 static synchronized String local(Context context,MainActivity.Playback p)throws IOException{source=p;if(server!=null)return "http://"+server.getInetAddress().getHostAddress()+":"+server.getLocalPort()+"/"+token+"/";InetAddress address=null;ConnectivityManager cm=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);for(Network n:cm.getAllNetworks()){NetworkCapabilities cap=cm.getNetworkCapabilities(n);if(cap==null||!(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))continue;LinkProperties lp=cm.getLinkProperties(n);if(lp!=null)for(LinkAddress l:lp.getLinkAddresses())if(l.getAddress() instanceof Inet4Address)address=l.getAddress();}if(address==null)throw new IOException("Join a Wi-Fi network first");
  try(InputStream in=context.getAssets().open("lm_receiver.html");ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);page=out.toByteArray();}
  token=UUID.randomUUID().toString().replace("-","");final ServerSocket ss=new ServerSocket();ss.bind(new InetSocketAddress(address,0));server=ss;workers=new ThreadPoolExecutor(2,4,20,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(8),new ThreadPoolExecutor.AbortPolicy());
  final ExecutorService pool=workers;final String secret=token;new Thread(()->{while(server==ss)try{Socket socket=ss.accept();try{pool.execute(()->request(socket,secret));}catch(RejectedExecutionException e){socket.close();}}catch(IOException e){break;}},"LM-Pastel-TV").start();
  return "http://"+address.getHostAddress()+":"+ss.getLocalPort()+"/"+secret+"/";
 }
 static void request(Socket s,String secret){try(Socket peer=s){peer.setSoTimeout(3000);BufferedReader in=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));String first=in.readLine();if(first==null||first.length()>2048)return;String[] parts=first.split(" ");if(parts.length<2||!parts[0].equals("GET"))return;String prefix="/"+secret+"/";String path=parts[1];byte[] data;String mime,status="200 OK";if(path.equals(prefix)){data=page;mime="text/html; charset=utf-8";}else if(path.equals(prefix+"state")){data=frame().getBytes(StandardCharsets.UTF_8);mime="application/json";}else{data=new byte[0];mime="text/plain";status="404 Not Found";}OutputStream o=peer.getOutputStream();o.write(("HTTP/1.1 "+status+"\r\nContent-Type: "+mime+"\r\nContent-Length: "+data.length+"\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));o.write(data);o.flush();}catch(Exception ignored){}}
 static synchronized void stop(){sending=false;waiting=false;UI.removeCallbacks(tick);if(cast!=null)try{cast.getSessionManager().endCurrentSession(true);}catch(Exception ignored){}cast=null;ServerSocket ss=server;server=null;try{if(ss!=null)ss.close();}catch(Exception ignored){}if(workers!=null)workers.shutdownNow();workers=null;source=null;token="";}
}