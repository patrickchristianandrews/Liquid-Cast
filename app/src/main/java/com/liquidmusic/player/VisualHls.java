package com.liquidmusic.player;
import android.graphics.*;
import android.media.*;
import android.opengl.*;
import android.os.*;
import android.view.*;
import java.nio.*;
import java.util.*;

/** Widescreen, video-only H264/HLS relay. PixelCopy captures the actual MilkDrop surface.
 * A GPU-backed encoder input surface avoids per-pixel Java RGB to YUV conversion. */
final class VisualHls {
 static final class Profile {
  final String name;final int w,h,fps,bitrate;
  Profile(String n,int w,int h,int f,int b){name=n;this.w=w;this.h=h;fps=f;bitrate=b;}
 }
 static final Profile[] PROFILES={
  new Profile("Crisp, best for most TVs",1920,1080,30,14000000),
  new Profile("Extra crisp, needs strong Wi-Fi",1920,1080,30,22000000),
  new Profile("Lighter, for weak Wi-Fi",1280,720,30,7000000),
  new Profile("For older TVs",854,480,30,3000000)
 };
 static Profile profile(int index){return PROFILES[Math.max(0,Math.min(PROFILES.length-1,index))];}
 final MainActivity activity;final Profile quality;final Object frameLock=new Object();
 final TreeMap<Integer,Segment> segments=new TreeMap<>();
 volatile boolean running=true;volatile String error;volatile long capturedFrames,lastCapture;volatile byte[] jpeg;long lastFlowCopy;long lastPixelChange,lastPixelHash;boolean busy,streaming;final boolean browserOnly;
 /** the built-in styles are handed over as drawing steps, so the TV gets its own full-size picture */
 static final int DRAW_W=1920,DRAW_H=1080;Picture drawing;
 int sequence;Thread worker;Bitmap front,back;
 static final class Segment{final byte[] data;final double duration;Segment(byte[] b,double d){data=b;duration=d;}}
 VisualHls(MainActivity a){this(a,false);}
 VisualHls(MainActivity a,boolean browserOnly){
  activity=a;this.browserOnly=browserOnly;quality=profile(a.castQuality());lastCapture=SystemClock.elapsedRealtime();
  worker=new Thread(browserOnly?this::encodeJpeg:this::encode,"LM-visual-encoder");worker.start();streaming=!browserOnly;MainActivity.UI.post(capture);
 }
 /** the same video for a player app that opens live.m3u8 itself */
 synchronized void stream(){if(streaming||!running)return;streaming=true;new Thread(this::encode,"LM-visual-stream").start();}
 // Copy the actual render surface, not a separate ProjectM instance or spectrum approximation.
 final Runnable capture=new Runnable(){public void run(){
  if(!running)return;if(activity.isFinishing()){stop();return;}
  if(activity.visible&&activity.stage.getVisibility()==View.VISIBLE&&!busy&&!activity.flowMode){
   try{
    if(activity.gl!=null&&!activity.visualFailed&&activity.gl.getHolder().getSurface().isValid()){
     Rect size=activity.gl.getHolder().getSurfaceFrame();
     if(size.width()>0&&size.height()>0){
      prepareBack(size.width(),size.height());busy=true;
      PixelCopy.request(activity.gl.getHolder().getSurface(),back,result->{busy=false;if(running&&!activity.flowMode&&result==PixelCopy.SUCCESS)publishNative();},MainActivity.UI);
     }
    }
   }catch(RuntimeException e){busy=false;}
  }
  MainActivity.UI.postDelayed(this,Math.max(16,1000/quality.fps));
 }};
 void prepareBack(int w,int h){float ratio=Math.min(1f,Math.min(quality.w/(float)w,quality.h/(float)h));w=Math.max(1,Math.round(w*ratio));h=Math.max(1,Math.round(h*ratio));synchronized(frameLock){if(back==null||back.getWidth()!=w||back.getHeight()!=h){if(back!=null)back.recycle();back=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);}}}
 boolean wantsFlowFrame(){return running&&!busy&&SystemClock.elapsedRealtime()-lastFlowCopy>=1000/quality.fps;}
 void flowFrame(Picture steps){if(!running||busy)return;lastFlowCopy=SystemClock.elapsedRealtime();lastPixelChange=0;synchronized(frameLock){drawing=steps;capturedFrames++;lastCapture=SystemClock.elapsedRealtime();}}
 static Bitmap raster(Picture steps,int w,int h){
  if(Build.VERSION.SDK_INT>=28)try{Bitmap fast=Bitmap.createBitmap(steps,w,h,Bitmap.Config.HARDWARE);Bitmap b=fast.copy(Bitmap.Config.ARGB_8888,false);fast.recycle();if(b!=null)return b;}catch(RuntimeException ignored){}
  Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);new Canvas(b).drawPicture(steps,new Rect(0,0,w,h));return b;}
 void publishNative(){long now=SystemClock.elapsedRealtime(),hash=1469598103934665603L;int w=back.getWidth(),h=back.getHeight();for(int y=0;y<12;y++)for(int x=0;x<16;x++){hash^=back.getPixel(x*(w-1)/15,y*(h-1)/11);hash*=1099511628211L;}
  if(hash!=lastPixelHash||lastPixelChange==0||(!activity.p.playing&&!activity.micOn)){lastPixelHash=hash;lastPixelChange=now;}
  if(now-lastPixelChange>5000){error="MilkDrop capture is repeating the same image. Use Mirror phone screen for the live view.";running=false;return;}
  publish();}
 void publish(){synchronized(frameLock){drawing=null;Bitmap swap=front;front=back;back=swap;capturedFrames++;lastCapture=SystemClock.elapsedRealtime();}}
 void stop(){running=false;MainActivity.UI.removeCallbacks(capture);}
 void encodeJpeg(){long sent=0;try{while(running){if(capturedFrames!=sent){java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();Picture steps;synchronized(frameLock){steps=drawing;sent=capturedFrames;if(steps==null)front.compress(Bitmap.CompressFormat.JPEG,92,out);}if(steps!=null){Bitmap b=raster(steps,quality.w,quality.h);b.compress(Bitmap.CompressFormat.JPEG,92,out);b.recycle();}jpeg=out.toByteArray();}checkCapture();Thread.sleep(12);}}catch(Exception e){error=e.getMessage();running=false;}}
 void checkCapture(){if(SystemClock.elapsedRealtime()-lastCapture>6000)throw new IllegalStateException("Visualizer frame capture stopped. Keep the visualizer open, then reconnect or use Mirror phone screen.");}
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
  int drawn,drawnPosition,drawnUv;SurfaceTexture sheet;Surface canvas;HandlerThread notices;final java.util.concurrent.Semaphore arrived=new java.util.concurrent.Semaphore(0);boolean canvasBroken;
  int program,texture,position,uv,texel,strength,width,height,pictureW,pictureH;boolean allocated;long uploaded=-1;
  final FloatBuffer quad=floats(-1,-1,1,-1,-1,1,1,1),tex=floats(0,1,1,1,0,0,1,0),up=floats(0,0,1,0,0,1,1,1);
  void init(Surface input,int w,int h){
   display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);int[] version=new int[2];
   if(display==EGL14.EGL_NO_DISPLAY||!EGL14.eglInitialize(display,version,0,version,1))throw new IllegalStateException("Encoder EGL unavailable");
   int[] attrs={EGL14.EGL_RED_SIZE,8,EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_RENDERABLE_TYPE,EGL14.EGL_OPENGL_ES2_BIT,EGL14.EGL_SURFACE_TYPE,EGL14.EGL_WINDOW_BIT,0x3142,1,EGL14.EGL_NONE};
   EGLConfig[] configs=new EGLConfig[1];int[] count=new int[1];
   if(!EGL14.eglChooseConfig(display,attrs,0,configs,0,1,count,0)||count[0]==0)throw new IllegalStateException("Recordable EGL configuration unavailable");
   context=EGL14.eglCreateContext(display,configs[0],EGL14.EGL_NO_CONTEXT,new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE},0);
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
  /** full size, no stretching: false when this phone cannot do it */
  boolean draw(Picture steps,long ns){
   if(canvasBroken)return false;
   try{
    if(canvas==null){
     int[] id=new int[1];GLES20.glGenTextures(1,id,0);GLES20.glBindTexture(OES,id[0]);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);GLES20.glTexParameteri(OES,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
     int vs=shader(GLES20.GL_VERTEX_SHADER,"attribute vec2 p;attribute vec2 u;uniform mat4 m;varying vec2 v;void main(){gl_Position=vec4(p,0.,1.);v=(m*vec4(u,0.,1.)).xy;}"),fs=shader(GLES20.GL_FRAGMENT_SHADER,"#extension GL_OES_EGL_image_external : require\n"+PRECISE+"varying vec2 v;uniform samplerExternalOES image;void main(){gl_FragColor=vec4(texture2D(image,v).rgb,1.);}");
     drawn=GLES20.glCreateProgram();GLES20.glAttachShader(drawn,vs);GLES20.glAttachShader(drawn,fs);GLES20.glLinkProgram(drawn);int[] ok=new int[1];GLES20.glGetProgramiv(drawn,GLES20.GL_LINK_STATUS,ok,0);GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);if(ok[0]==0)throw new IllegalStateException(GLES20.glGetProgramInfoLog(drawn));drawnPosition=GLES20.glGetAttribLocation(drawn,"p");drawnUv=GLES20.glGetAttribLocation(drawn,"u");
     sheet=new SurfaceTexture(id[0]);sheet.setDefaultBufferSize(width,height);notices=new HandlerThread("LM-tv-frames");notices.start();sheet.setOnFrameAvailableListener(t->arrived.release(),new Handler(notices.getLooper()));canvas=new Surface(sheet);
    }
    arrived.drainPermits();Canvas c=canvas.lockHardwareCanvas();try{c.scale(width/(float)DRAW_W,height/(float)DRAW_H);c.drawPicture(steps);}finally{canvas.unlockCanvasAndPost(c);}
    if(!arrived.tryAcquire(600,java.util.concurrent.TimeUnit.MILLISECONDS))throw new IllegalStateException("no picture");
    sheet.updateTexImage();float[] m=new float[16];sheet.getTransformMatrix(m);GLES20.glUseProgram(drawn);GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(drawn,"m"),1,false,m,0);GLES20.glViewport(0,0,width,height);up.position(0);quad(drawnPosition,drawnUv,up);show(ns);return true;
   }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}catch(RuntimeException e){canvasBroken=true;return false;}
  }
  void quad(int at,int by,FloatBuffer map){quad.position(0);GLES20.glEnableVertexAttribArray(at);GLES20.glEnableVertexAttribArray(by);GLES20.glVertexAttribPointer(at,2,GLES20.GL_FLOAT,false,0,quad);GLES20.glVertexAttribPointer(by,2,GLES20.GL_FLOAT,false,0,map);GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4);}
  void show(long ns){EGLExt.eglPresentationTimeANDROID(display,surface,ns);if(!EGL14.eglSwapBuffers(display,surface))throw new IllegalStateException("Video encoder surface stopped");}
  void render(long ns){GLES20.glUseProgram(program);GLES20.glBindTexture(GLES20.GL_TEXTURE_2D,texture);GLES20.glViewport(0,0,width,height);GLES20.glClearColor(0,0,0,1);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);float fit=Math.min(width/(float)pictureW,height/(float)pictureH);int w=Math.round(pictureW*fit),h=Math.round(pictureH*fit);GLES20.glViewport((width-w)/2,(height-h)/2,w,h);GLES20.glUniform2f(texel,1f/pictureW,1f/pictureH);GLES20.glUniform1f(strength,sharpen(fit));tex.position(0);quad(position,uv,tex);show(ns);}
  void close(){if(canvas!=null)canvas.release();if(sheet!=null)sheet.release();if(notices!=null)notices.quit();if(display!=EGL14.EGL_NO_DISPLAY){EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT);if(surface!=EGL14.EGL_NO_SURFACE)EGL14.eglDestroySurface(display,surface);if(context!=EGL14.EGL_NO_CONTEXT)EGL14.eglDestroyContext(display,context);EGL14.eglReleaseThread();EGL14.eglTerminate(display);}}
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
   VisualTs mux=new VisualTs();byte[] config=new byte[0];long first=-1,origin=0,sent=0,previousPts=-1,asked=SystemClock.elapsedRealtime();MediaCodec.BufferInfo bi=new MediaCodec.BufferInfo();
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
    if(capturedFrames!=sent){long timestamp;Picture steps;synchronized(frameLock){sent=capturedFrames;timestamp=lastCapture*1000000L;steps=drawing;if(steps==null)gpu.upload(front,sent);}if(origin==0)origin=timestamp;if(steps==null)gpu.render(timestamp-origin);else if(!gpu.draw(steps,timestamp-origin)&&running){Bitmap b=raster(steps,gpu.width,gpu.height);gpu.upload(b,-2-sent);b.recycle();gpu.render(timestamp-origin);}}
    else if(out<0)Thread.sleep(2);
   }
  }catch(Exception|LinkageError e){android.util.Log.w("LM-TV","video stopped",e);if(!browserOnly){error=e.getClass().getSimpleName()+": "+e.getMessage();running=false;}}
  finally{if(!browserOnly)MainActivity.UI.removeCallbacks(capture);try{gpu.close();}catch(Exception ignored){}if(codec!=null){try{codec.stop();}catch(Exception ignored){}codec.release();}if(input!=null)input.release();}
 }
}
