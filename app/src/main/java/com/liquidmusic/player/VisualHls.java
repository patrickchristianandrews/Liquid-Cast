package com.liquidmusic.player;
import android.graphics.*;
import android.media.*;
import android.opengl.*;
import android.os.*;
import android.view.*;
import java.nio.*;
import java.util.*;

/** The TV's own full-screen picture, as widescreen video. It is drawn here and not copied from the phone's screen,
 * so it keeps going in the library, in other apps and with the phone's screen off. */
final class VisualHls {
 static final class Profile {
  final String name;final int w,h,fps,bitrate;
  Profile(String n,int w,int h,int f,int b){name=n;this.w=w;this.h=h;fps=f;bitrate=b;}
 }
 static final Profile[] PROFILES={
  new Profile("Crisp, best for most TVs",1920,1080,30,14000000),
  new Profile("Extra crisp, needs strong Wi-Fi",1920,1080,30,22000000),
  new Profile("Lighter, for weak Wi-Fi",1280,720,30,7000000),
  new Profile("For older TVs",1024,576,30,4000000)
 };
 static Profile profile(int index){return PROFILES[Math.max(0,Math.min(PROFILES.length-1,index))];}
 final MainActivity.Playback p;final Profile quality;final Object frameLock=new Object();
 final TreeMap<Integer,Segment> segments=new TreeMap<>();
 volatile boolean running=true,milkOn;volatile String error;volatile long capturedFrames,lastCapture;volatile byte[] jpeg;boolean streaming,shot;final boolean browserOnly;Milk milk;final Object milkLock=new Object(),screenLock=new Object();Surface screen;long screenId;
 /** the built-in styles are handed over as drawing steps, so the TV gets its own full-size picture */
 static final int DRAW_W=1920,DRAW_H=1080;Picture drawing;
 int sequence;Thread worker;Bitmap front;
 static final class Segment{final byte[] data;final double duration;Segment(byte[] b,double d){data=b;duration=d;}}
 VisualHls(MainActivity.Playback p,int level,boolean browserOnly){
  this.p=p;this.browserOnly=browserOnly;quality=profile(level);lastCapture=SystemClock.elapsedRealtime();
  worker=new Thread(browserOnly?this::encodeJpeg:this::encode,"LM-visual-encoder");worker.start();streaming=!browserOnly;new Thread(this::draw,"LM-tv-drawing").start();
 }
 /** the same video for a player app that opens live.m3u8 itself */
 synchronized void stream(){if(streaming||!running)return;streaming=true;new Thread(this::encode,"LM-visual-stream").start();}
 /** the built-in styles, drawn for the TV at a steady pace */
 void draw(){Scene scene=new Scene(p);long step=1000/quality.fps,next=SystemClock.uptimeMillis();while(running)try{if(!milkOn){Picture steps=new Picture();scene.step();scene.drawVisual(steps.beginRecording(DRAW_W,DRAW_H),1,DRAW_W,DRAW_H,DRAW_H/360f);steps.endRecording();synchronized(frameLock){if(!milkOn){drawing=steps;capturedFrames++;lastCapture=SystemClock.elapsedRealtime();}}}
  next=Math.max(next+step,SystemClock.uptimeMillis()-step);long wait=next-SystemClock.uptimeMillis();if(wait>0)Thread.sleep(wait);}catch(InterruptedException e){return;}}
 /** MilkDrop on or off. Returns once it has really stopped, because it can only run in one place at a time */
 void milk(boolean on){Milk old;synchronized(milkLock){if(on==milkOn)return;synchronized(frameLock){milkOn=on;if(on)drawing=null;lastCapture=SystemClock.elapsedRealtime();}old=on?null:milk;if(!on)milk=null;}if(on){if(browserOnly)stream();}else if(old!=null)old.finish();}
 /** where this phone shows the same picture, or null */
 void preview(Surface s){synchronized(screenLock){screen=s!=null&&s.isValid()?s:null;screenId++;}}
 /** runs MilkDrop with no screen: it paints into a picture buffer that the video is made from */
 final class Milk extends Thread{
  final SurfaceTexture sheet;final Surface out;volatile boolean go=true;int step,slow,w,h;long since;final float[] STEPS={1,5/6f,2/3f,.5f};
  Milk(SurfaceTexture t,Surface s){super("LM-tv-milkdrop");sheet=t;out=s;}
  void finish(){go=false;if(Thread.currentThread()!=this)try{join(2500);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
  void fps(float f){if(SystemClock.elapsedRealtime()-since<3500)return;slow=f<24?slow+1:0;if(slow>=3&&step<STEPS.length-1){step++;slow=0;}}
  @Override public void run(){EGLDisplay d=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);EGLContext c=EGL14.EGL_NO_CONTEXT;EGLSurface s=EGL14.EGL_NO_SURFACE;
   try{int[] v=new int[2];if(!EGL14.eglInitialize(d,v,0,v,1))throw new IllegalStateException("no display");EGLConfig[] g=new EGLConfig[1];int[] n=new int[1];
    if(!EGL14.eglChooseConfig(d,new int[]{EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,0x40,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,EGL14.EGL_NONE},0,g,0,1,n,0)||n[0]==0)throw new IllegalStateException("no picture format");
    c=EGL14.eglCreateContext(d,g[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,3,EGL14.EGL_NONE},0);if(c==EGL14.EGL_NO_CONTEXT)throw new IllegalStateException("no graphics context");
    nl.neerdael.projectm.core.VisualizerRenderer r=null;int made=-1;long pace=1000/quality.fps,next=SystemClock.uptimeMillis();
    while(running&&go){
     if(made!=step){made=step;if(s!=EGL14.EGL_NO_SURFACE){EGL14.eglMakeCurrent(d,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);EGL14.eglDestroySurface(d,s);}
      w=Math.round(quality.w*STEPS[step]/2)*2;h=Math.round(quality.h*STEPS[step]/2)*2;sheet.setDefaultBufferSize(w,h);s=EGL14.eglCreateWindowSurface(d,g[0],out,new int[]{EGL14.EGL_NONE},0);
      if(s==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(d,s,s,c))throw new IllegalStateException("no picture buffer");EGL14.eglSwapInterval(d,0);
      if(r==null){r=new nl.neerdael.projectm.core.VisualizerRenderer(new nl.neerdael.projectm.core.VisualizerRenderer.StatsListener(){public void onFpsSample(float f){fps(f);}public void onPresetChanged(){since=SystemClock.elapsedRealtime();}});r.onSurfaceCreated(null,null);TvOutput.feeding=true;}
      r.onSurfaceChanged(null,w,h);since=SystemClock.elapsedRealtime();}
     r.onDrawFrame(null);if(!EGL14.eglSwapBuffers(d,s))throw new IllegalStateException("picture buffer closed");
     next=Math.max(next+pace,SystemClock.uptimeMillis()-pace);long wait=next-SystemClock.uptimeMillis();if(wait>0)Thread.sleep(wait);
    }
   }catch(InterruptedException ignored){}catch(RuntimeException|LinkageError e){if(running&&go){android.util.Log.w("LM-TV","MilkDrop stopped",e);MainActivity.UI.post(()->{if(!running)return;MainActivity a=TvOutput.owner;if(a!=null)a.milkFailed();else milk(false);});}}
   finally{TvOutput.feeding=false;EGL14.eglMakeCurrent(d,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(s!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(d,s);if(c!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(d,c);EGL14.eglReleaseThread();}
  }
 }
 static Bitmap raster(Picture steps,int w,int h){
  if(Build.VERSION.SDK_INT>=28)try{Bitmap fast=Bitmap.createBitmap(steps,w,h,Bitmap.Config.HARDWARE);Bitmap b=fast.copy(Bitmap.Config.ARGB_8888,false);fast.recycle();if(b!=null)return b;}catch(RuntimeException ignored){}
  Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);new Canvas(b).drawPicture(steps,new Rect(0,0,w,h));return b;}
 void stop(){running=false;Milk m;synchronized(milkLock){m=milk;milk=null;milkOn=false;}if(m!=null)m.finish();}
 void encodeJpeg(){long sent=0;android.graphics.Matrix over=new android.graphics.Matrix();over.setScale(1,-1);try{while(running){Picture steps;Bitmap b=null;synchronized(frameLock){steps=drawing;if(milkOn){if(shot){b=Bitmap.createBitmap(front,0,0,front.getWidth(),front.getHeight(),over,false);shot=false;}}else if(steps==null||capturedFrames==sent)steps=null;sent=capturedFrames;}
  if(b==null&&!milkOn&&steps!=null)b=raster(steps,quality.w,quality.h);if(b!=null){java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,92,out);b.recycle();jpeg=out.toByteArray();}checkCapture();Thread.sleep(12);}}catch(Exception e){error=e.getMessage();running=false;}}
 void checkCapture(){if(SystemClock.elapsedRealtime()-lastCapture>(milkOn?30000:8000)/* a MilkDrop pattern can take a while to get ready */)throw new IllegalStateException("The pictures stopped. Connect to your TV again.");}
 synchronized boolean ready(){return segments.size()>=3;}
 synchronized byte[] segment(int n){Segment s=segments.get(n);return s==null?null:s.data;}
 synchronized byte[] playlist(){
  int first=segments.isEmpty()?0:Math.max(segments.firstKey(),segments.lastKey()-4),target=2;
  for(Segment s:segments.values())target=Math.max(target,(int)Math.ceil(s.duration));
  StringBuilder b=new StringBuilder("#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:"+target+"\n#EXT-X-MEDIA-SEQUENCE:"+first+"\n#EXT-X-INDEPENDENT-SEGMENTS\n");
  for(Map.Entry<Integer,Segment> e:segments.tailMap(first,true).entrySet())b.append(String.format(Locale.US,"#EXTINF:%.3f,\nseg%d.ts\n",e.getValue().duration,e.getKey()));
  return b.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
 }
 synchronized void add(byte[] data,double sec){segments.put(sequence++,new Segment(data,Math.max(.1,sec)));while(segments.size()>14)segments.pollFirstEntry();}
 static byte[] bytes(ByteBuffer b){if(b==null)return new byte[0];ByteBuffer d=b.duplicate();byte[] a=new byte[d.remaining()];d.get(a);return a;}
 static FloatBuffer floats(float... values){FloatBuffer b=ByteBuffer.allocateDirect(values.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(values).position(0);return b;}
 static int shader(int type,String src){int shader=GLES20.glCreateShader(type);GLES20.glShaderSource(shader,src);GLES20.glCompileShader(shader);int[] ok=new int[1];GLES20.glGetShaderiv(shader,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetShaderInfoLog(shader));return shader;}
 static final int OES=0x8D65;static final String PRECISE="#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n";
 /** a light touch when the picture is full size, more when it had to be enlarged */
 static float sharpen(float enlarged){return Math.max(.3f,Math.min(1.2f,.3f+(enlarged-1)*1.2f));}
 static final class EncoderGl {
  EGLDisplay display=EGL14.EGL_NO_DISPLAY;EGLContext context=EGL14.EGL_NO_CONTEXT;EGLSurface surface=EGL14.EGL_NO_SURFACE;
  // canvas: the phone's graphics chip draws the built-in styles straight into a texture the size of the video
  int drawn,drawnPosition,drawnUv,drawnPx,drawnK;SurfaceTexture sheet,milkSheet;Surface canvas,milkCanvas;EGLConfig config;EGLSurface shown=EGL14.EGL_NO_SURFACE;long shownId=-1;HandlerThread notices;final java.util.concurrent.Semaphore arrived=new java.util.concurrent.Semaphore(0);boolean canvasBroken;
  int program,texture,position,uv,texel,strength,width,height,pictureW,pictureH;boolean allocated;long uploaded=-1;
  final FloatBuffer quad=floats(-1,-1,1,-1,-1,1,1,1),tex=floats(0,1,1,1,0,0,1,0),up=floats(0,0,1,0,0,1,1,1);
  void init(Surface input,int w,int h){
   display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] version=new int[2];
   if(display==EGL14.EGL_NO_DISPLAY||!EGL14.eglInitialize(display,version,0,version,1))throw new IllegalStateException("Encoder EGL unavailable");
   int[] attrs={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,0x3142,1,EGL14.EGL_NONE};
   EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];
   if(!EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)||count[0]==0)throw new IllegalStateException("Recordable EGL configuration unavailable");
   config=configs[0];context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);
   surface=EGL14.eglCreateWindowSurface(display,configs[0],input,new int[]{EGL14.EGL_NONE},0);
   if(context==EGL14.EGL_NO_CONTEXT||surface==EGL14.EGL_NO_SURFACE||!EGL14.eglMakeCurrent(display,surface,surface,context))throw new IllegalStateException("Cannot initialize video encoder surface");
   int vs=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p;attribute vec2 u;varying vec2 v;void main(){gl_Position=vec4(p,0.,1.);v=u;}");
   int fs=shader(GLES20.GL_FRAGMENT_SHADER,PRECISE+"varying vec2 v;uniform sampler2D image;uniform vec2 px;uniform float k;void main(){vec3 c=texture2D(image,v).rgb,n=texture2D(image,v-vec2(0.,px.y)).rgb,s=texture2D(image,v+vec2(0.,px.y)).rgb,e=texture2D(image,v+vec2(px.x,0.)).rgb,w=texture2D(image,v-vec2(px.x,0.)).rgb;vec3 lo=min(c,min(min(n,s),min(e,w))),hi=max(c,max(max(n,s),max(e,w)));gl_FragColor=vec4(clamp(c+(c-(n+s+e+w)*.25)*k,lo,hi),1.);}");
   program=GLES20.glCreateProgram();GLES20.glAttachShader(program,vs);GLES20.glAttachShader(program,fs);GLES20.glLinkProgram(program);int[] linked=new int[1];GLES20.glGetProgramiv(program,GLES20.GL_LINK_STATUS,linked,0);GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);if(linked[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(program));
   GLES20.glUseProgram(program);position=GLES20.glGetAttribLocation(program,"p");uv=GLES20.glGetAttribLocation(program,"u");GLES20.glUniform1i(GLES20.glGetUniformLocation(program,"image"),0);texel=GLES20.glGetUniformLocation(program,"px");strength=GLES20.glGetUniformLocation(program,"k");
   int[] texId=new int[1];GLES20.glGenTextures(1,texId,0);texture=texId[0];GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);
   GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
   width=w;height=h;GLES20.glViewport(0,0,w,h);
  }
  void upload(Bitmap b,long serial){if(serial==uploaded)return;GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);if(!allocated||pictureW!=b.getWidth()||pictureH!=b.getHeight()){pictureW=b.getWidth();pictureH=b.getHeight();GLUtils.texImage2D(GLES20.GL_TEXTURE_2D,0,b,0);allocated=true;}else GLUtils.texSubImage2D(GLES20.GL_TEXTURE_2D,0,0,0,b);uploaded=serial;}
  SurfaceTexture buffer(java.util.function.Consumer<SurfaceTexture> onPicture){
   int[] id=new int[1];GLES20.glGenTextures(1,id,0);GLES20.glBindTexture(OES,id[0]);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
   if(drawn==0){
    int vs=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p;attribute vec2 u;uniform mat4 m;varying vec2 v;void main(){gl_Position=vec4(p,0.,1.);v=(m*vec4(u,0.,1.)).xy;}"),fs=shader(GLES20.GL_FRAGMENT_SHADER,"#extension GL_OES_EGL_image_external : require\n"+PRECISE+"varying vec2 v;uniform samplerExternalOES image;uniform vec2 px;uniform float k;void main(){vec3 c=texture2D(image,v).rgb;if(k>0.){vec3 n=texture2D(image,v-vec2(0.,px.y)).rgb,s=texture2D(image,v+vec2(0.,px.y)).rgb,e=texture2D(image,v+vec2(px.x,0.)).rgb,w=texture2D(image,v-vec2(px.x,0.)).rgb;c=clamp(c+(c-(n+s+e+w)*.25)*k,min(c,min(min(n,s),min(e,w))),max(c,max(max(n,s),max(e,w))));}gl_FragColor=vec4(c,1.);}");
    int made=GLES20.glCreateProgram();GLES20.glAttachShader(made,vs);GLES20.glAttachShader(made,fs);GLES20.glLinkProgram(made);int[] ok=new int[1];GLES20.glGetProgramiv(made,GLES20.GL_LINK_STATUS,ok,0);GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(made));drawn=made;drawnPosition=GLES20.glGetAttribLocation(drawn,"p");drawnUv=GLES20.glGetAttribLocation(drawn,"u");drawnPx=GLES20.glGetUniformLocation(drawn,"px");drawnK=GLES20.glGetUniformLocation(drawn,"k");
   }
   if(notices==null){notices=new HandlerThread("LM-tv-frames");notices.start();}
   SurfaceTexture t=new SurfaceTexture(id[0]);t.setDefaultBufferSize(width,height);t.setOnFrameAvailableListener(onPicture::accept,new Handler(notices.getLooper()));return t;
  }
  void paint(SurfaceTexture from,int pw,int ph,float k,int w,int h){float[] m=new float[16];from.getTransformMatrix(m);GLES20.glUseProgram(drawn);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(drawn,"m"),1,false,m,0);GLES20.glUniform2f(drawnPx,1f/pw,1f/ph);GLES20.glUniform1f(drawnK,k);GLES20.glViewport(0,0,w,h);up.position(0);quad(drawnPosition,drawnUv,up);}
  /** full size, no stretching: false when this phone cannot do it */
  boolean draw(Picture steps,long ns){
   if(canvasBroken)return false;
   try{
    if(canvas==null){sheet=buffer(t->arrived.release());canvas=new Surface(sheet);}
    arrived.drainPermits();Canvas c=canvas.lockHardwareCanvas();try{c.scale(width/(float)DRAW_W,height/(float)DRAW_H);c.drawPicture(steps);}finally{canvas.unlockCanvasAndPost(c);}
    if(!arrived.tryAcquire(900,java.util.concurrent.TimeUnit.MILLISECONDS))throw new IllegalStateException("no picture");
    sheet.updateTexImage();paint(sheet,width,height,0,width,height);show(ns);return true;
   }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}catch(RuntimeException e){android.util.Log.w("LM-TV","drawing the slower way",e);canvasBroken=true;return false;}
  }
  /** the newest MilkDrop picture, filling the whole TV */
  void milk(int w,int h,long ns,ByteBuffer copy){milkSheet.updateTexImage();float k=sharpen(width/(float)Math.max(1,w));paint(milkSheet,w,h,k,width,height);if(copy!=null){copy.position(0);GLES20.glReadPixels(0,0,width,height,GLES20.GL_RGBA,GLES20.GL_UNSIGNED_BYTE,copy);copy.position(0);}show(ns);}
  /** the same picture on the phone's own screen */
  void mirror(Surface to,long id,int pw,int ph){
   if(id!=shownId){shownId=id;if(shown!=EGL14.EGL_NO_SURFACE){EGL14.eglDestroySurface(display,shown);shown=EGL14.EGL_NO_SURFACE;}if(to!=null)try{shown=EGL14.eglCreateWindowSurface(display,config,to,new int[]{EGL14.EGL_NONE},0);}catch(RuntimeException e){shown=EGL14.EGL_NO_SURFACE;}}
   if(shown==null||shown==EGL14.EGL_NO_SURFACE)return;int[] a=new int[2];EGL14.eglQuerySurface(display,shown,EGL14.EGL_WIDTH,a,0);EGL14.eglQuerySurface(display,shown,EGL14.EGL_HEIGHT,a,1);
   if(a[0]>0&&a[1]>0&&EGL14.eglMakeCurrent(display,shown,shown,context)){EGL14.eglSwapInterval(display,0);paint(milkSheet,pw,ph,0,a[0],a[1]);EGL14.eglSwapBuffers(display,shown);}
   if(!EGL14.eglMakeCurrent(display,surface,surface,context))throw new IllegalStateException("Video encoder surface lost");
  }
  void quad(int at,int by,FloatBuffer map){quad.position(0);GLES20.glEnableVertexAttribArray(at);GLES20.glEnableVertexAttribArray(by);GLES20.glVertexAttribPointer(at,2,GLES20.GL_FLOAT,false,0,quad);GLES20.glVertexAttribPointer(by,2,GLES20.GL_FLOAT,false,0,map);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);}
  void show(long ns){EGLExt.eglPresentationTimeANDROID(display,surface,ns);if(!EGL14.eglSwapBuffers(display,surface))throw new IllegalStateException("Video encoder surface stopped");}
  void render(long ns){GLES20.glUseProgram(program);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLES20.glViewport(0,0,width,height);GLES20.glClearColor(0,0,0,1);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);float fit=Math.min(width/(float)pictureW,height/(float)pictureH);int w=Math.round(pictureW*fit),h=Math.round(pictureH*fit);GLES20.glViewport((width-w)/2,(height-h)/2,w,h);GLES20.glUniform2f(texel,1f/pictureW,1f/pictureH);GLES20.glUniform1f(strength,sharpen(fit));tex.position(0);quad(position,uv,tex);show(ns);}
  void close(){if(canvas!=null)canvas.release();if(sheet!=null)sheet.release();if(milkCanvas!=null)milkCanvas.release();if(milkSheet!=null)milkSheet.release();if(shown!=null&&shown!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,shown);if(notices!=null)notices.quit();if(display!=EGL14.EGL_NO_DISPLAY){EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglReleaseThread();EGL14.eglTerminate(display);}}
 }
 void encode(){
  MediaCodec codec=null;Surface input=null;EncoderGl gpu=new EncoderGl();
  try{
   // some phones cannot make full HD video while they draw, so step down instead of giving up
   int[][] sizes=quality.w>1280?new int[][]{{quality.w,quality.h,quality.bitrate},{quality.w,quality.h,10000000},{1280,720,8000000}}:new int[][]{{quality.w,quality.h,quality.bitrate}};int[] size=null;
   for(int i=0;i<sizes.length&&size==null;i++)try{size=sizes[i];
   MediaFormat f=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,size[0],size[1]);
   f.setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
   f.setInteger(MediaFormat.KEY_BIT_RATE,size[2]);f.setInteger(MediaFormat.KEY_FRAME_RATE,quality.fps);
   f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);f.setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline);
   if(Build.VERSION.SDK_INT>=24){f.setInteger(MediaFormat.KEY_COLOR_STANDARD,MediaFormat.COLOR_STANDARD_BT709);f.setInteger(MediaFormat.KEY_COLOR_RANGE,MediaFormat.COLOR_RANGE_LIMITED);f.setInteger(MediaFormat.KEY_COLOR_TRANSFER,MediaFormat.COLOR_TRANSFER_SDR_VIDEO);}
   codec=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);codec.configure(f,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);input=codec.createInputSurface();codec.start();
   }catch(Exception e){if(input!=null){input.release();input=null;}if(codec!=null){codec.release();codec=null;}if(i==sizes.length-1)throw e;size=null;}
   gpu.init(input,size[0],size[1]);
   VisualTs mux=new VisualTs();byte[] config=new byte[0];ByteBuffer pixels=null;long first=-1,origin=0,sent=0,previousPts=-1,asked=SystemClock.elapsedRealtime();MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();
   while(running){
    int out=codec.dequeueOutputBuffer(bi,1000);
    if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){MediaFormat fmt=codec.getOutputFormat();config=VisualTs.join(VisualTs.annex(bytes(fmt.getByteBuffer("csd-0"))),VisualTs.annex(bytes(fmt.getByteBuffer("csd-1"))));}
    else if(out>=0){
     ByteBuffer buf=codec.getOutputBuffer(out);byte[] data=new byte[bi.size];if(buf!=null&&bi.size>0){buf.position(bi.offset);buf.limit(bi.offset+bi.size);buf.get(data);}codec.releaseOutputBuffer(out,false);
     if(data.length==0)continue;if((bi.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)!=0){config=VisualTs.annex(data);continue;}
     boolean key=(bi.flags&MediaCodec.BUFFER_FLAG_KEY_FRAME)!=0;long pts=Math.max(previousPts+1,bi.presentationTimeUs);previousPts=pts;
     if(key){if(first>=0&&pts>first)add(mux.finish(),(pts-first)/1000000.0);mux.begin();first=pts;data=VisualTs.join(config,VisualTs.annex(data));}else data=VisualTs.annex(data);if(first>=0)mux.video(data,pts,key);
    }
    checkCapture();
    // one-second pieces by the clock, even when a phone cannot keep up with 30 pictures a second
    long clock=SystemClock.elapsedRealtime();if(clock-asked>=1000){asked=clock;Bundle b=new Bundle();b.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME,0);codec.setParameters(b);}
    // Submit only newly captured phone frames. Never manufacture 30fps from a stale image.
    if(milkOn)synchronized(milkLock){if(milkOn&&milk==null){/* a new buffer each time: a picture left over from before would hold up the new ones */if(gpu.milkCanvas!=null)gpu.milkCanvas.release();if(gpu.milkSheet!=null)gpu.milkSheet.release();{gpu.milkSheet=gpu.buffer(t->{synchronized(frameLock){if(milkOn){capturedFrames++;lastCapture=SystemClock.elapsedRealtime();}}});gpu.milkCanvas=new Surface(gpu.milkSheet);}milk=new Milk(gpu.milkSheet,gpu.milkCanvas);milk.start();}}
    if(capturedFrames!=sent){long timestamp;Picture steps;boolean on;synchronized(frameLock){sent=capturedFrames;timestamp=lastCapture*1000000L;steps=drawing;on=milkOn;}if(origin==0)origin=timestamp;Milk m=milk;
     if(on){if(m!=null&&m.w>0&&gpu.milkSheet!=null){boolean want=browserOnly&&!shot;if(want&&pixels==null)pixels=ByteBuffer.allocateDirect(gpu.width*gpu.height*4);gpu.milk(m.w,m.h,timestamp-origin,want?pixels:null);if(want)synchronized(frameLock){if(front==null)front=Bitmap.createBitmap(gpu.width,gpu.height,Bitmap.Config.ARGB_8888);front.copyPixelsFromBuffer(pixels);shot=true;}synchronized(screenLock){gpu.mirror(screen,screenId,m.w,m.h);}}}
     else if(steps!=null&&!gpu.draw(steps,timestamp-origin)&&running){Bitmap b=raster(steps,gpu.width,gpu.height);gpu.upload(b,-2-sent);b.recycle();gpu.render(timestamp-origin);}}
    else if(out<0)Thread.sleep(2);
   }
  }catch(Exception|LinkageError e){android.util.Log.w("LM-TV","video stopped",e);if(!browserOnly||milkOn){error=e.getClass().getSimpleName()+": "+e.getMessage();running=false;}}
  finally{Milk last;synchronized(milkLock){last=milk;}if(last!=null)last.finish();try{gpu.close();}catch(Exception ignored){}if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}if(input!=null)input.release();}
 }
}
