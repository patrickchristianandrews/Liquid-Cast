package com.liquidmusic.player;
import android.graphics.*;
import android.os.SystemClock;

/** The built-in moving pictures. The phone screen has one and the TV has its own, so neither needs the other. */
final class Scene {
  final MainActivity.Playback p;Scene(MainActivity.Playback p){this.p=p;}
  final Paint paint=new Paint(3);final Path path=new Path();final float[] smooth=new float[40],bars=new float[LiquidSignal.BARS],caps=new float[LiquidSignal.BARS],fall=new float[LiquidSignal.BARS];float thump;long lastTick;float phase,energy;/* 0 is the phone, 1 is the TV */final float[] glowR=new float[2],backW=new float[2],backH=new float[2];final Shader[] background=new Shader[2],glow=new Shader[2],halo=new Shader[2];final int[] NEON={0xffc46bff,0xff4df0e0,0xffff62c4,0xff4fa4ff};final int[] soft=Look.dark?NEON:new int[]{0xffe5cef9,0xffbbf1df,0xffffd4ce,0xffb9dcff};final String[] names={"LIQUID DREAMS","HYPERSPACE","COSMIC DUST","PULSE","AMBIENT"};
  Shader back(float w,float h,boolean deep){return new LinearGradient(0,0,w,h,deep?new int[]{0xff1d0b45,0xff0b0924,0xff06283f}:new int[]{0xff3a2a6a,0xff4d4f8f,0xff2d6272},null,Shader.TileMode.CLAMP);}
  void step(){long now=SystemClock.elapsedRealtime();float dt=lastTick==0?.016f:Math.min(.05f,(now-lastTick)/1000f);lastTick=now;boolean live=(p.playing||p.externalInput)&&now-p.lastPcmAt<250;LiquidSignal.Frame signal=p.frame;float ease=(float)(1-Math.exp(-dt*36));energy+=((live?signal.level:0)-energy)*ease;phase+=dt*(.12f+energy*1.4f);
   float up=(float)(1-Math.exp(-dt*48)),down=(float)(1-Math.exp(-dt*11)),low=0;int n=bars.length;
   for(int i=0;i<n;i++){float dest=live?signal.bars[i]:0;bars[i]+=(dest-bars[i])*(dest>bars[i]?up:down);if(i<8)low+=bars[i]/8;
    // the cap is thrown up by its bar, hangs for a moment, then drops
    if(bars[i]>=caps[i]){caps[i]=bars[i];fall[i]=-.35f;}else{fall[i]+=dt*2.6f;if(fall[i]>0)caps[i]=Math.max(bars[i],caps[i]-fall[i]*dt);}}
   thump+=(low-thump)*(low>thump?up:down);
   for(int i=0;i<smooth.length;i++){float at=i*(n-1f)/(smooth.length-1);int k=Math.min(n-2,(int)at);smooth[i]=bars[k]+(bars[k+1]-bars[k])*(at-k);}}
  /** the strength between two notes, so the rings bend instead of making steps */
  float band(float at){int n=smooth.length,k=(int)at;float f=at-k;f=f*f*(3-2*f);return smooth[k%n]+(smooth[(k+1)%n]-smooth[k%n])*f;}
  void drawVisual(Canvas c,int on,float w,float h,float u){float cx=w*.5f,cy=h*.46f,base=Math.min(w,h)*.25f;/* a TV always gets the deep colors: lines stand out more across a room */boolean deep=on==1||Look.dark;int[] palette=deep?NEON:soft;if(background[on]==null||backW[on]!=w||backH[on]!=h){backW[on]=w;backH[on]=h;background[on]=back(w,h,deep);}
   paint.setStyle(Paint.Style.FILL);paint.setShader(background[on]);c.drawRect(0,0,w,h,paint);paint.setShader(null);
   if(p.style==5){float R=Math.min(w,h)*.5f,in=R*(.30f+energy*.06f);if(glow[on]==null||glowR[on]!=R){glowR[on]=R;glow[on]=new RadialGradient(0,0,R*1.25f,deep?new int[]{0xffff7ae0,0xffb35bff,0xff3f9bff,0x003f9bff}:new int[]{0xffffc2ea,0xffcdb2ff,0xff9fd4ff,0x009fd4ff},new float[]{.18f,.46f,.80f,1},Shader.TileMode.CLAMP);halo[on]=new RadialGradient(0,0,R,new int[]{0x00000000,0x78a45bff,0x303f9bff,0x00000000},new float[]{.18f,.34f,.62f,.95f},Shader.TileMode.CLAMP);}
    c.save();c.translate(cx,cy);paint.setStyle(Paint.Style.FILL);paint.setShader(halo[on]);paint.setAlpha((int)(120+135*energy));c.drawCircle(0,0,R*2,paint);paint.setShader(glow[on]);paint.setStyle(Paint.Style.STROKE);paint.setStrokeCap(Paint.Cap.ROUND);
    for(int i=0;i<144;i++){int k=i%72;k=k<36?k:71-k;float v=smooth[Math.min(39,k)],len=R*(.05f+.72f*v*((i&1)==0?1f:.55f));double an=i*Math.PI/72+phase*.12;float co=(float)Math.cos(an),si=(float)Math.sin(an);paint.setStrokeWidth(u*((i&1)==0?2.2f:1.1f));paint.setAlpha(120+(int)(135*v));c.drawLine(co*in,si*in,co*(in+len),si*(in+len),paint);}
    for(int j=0;j<3;j++){paint.setStrokeWidth(u*(3.2f-j));paint.setAlpha(255-j*70);path.reset();for(int i=0;i<=48;i++){double an=i*Math.PI/24;float r=in*(.97f-.14f*j)+(float)Math.sin(an*(5+j)+phase*(1.4f+j))*in*(.02f+.09f*energy);float x=(float)Math.cos(an)*r,y=(float)Math.sin(an)*r;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();c.drawPath(path,paint);}
    paint.setShader(null);paint.setStrokeCap(Paint.Cap.BUTT);paint.setStyle(Paint.Style.FILL);c.restore();}
   else if(p.style==1){for(int j=0;j<12;j++){float z=(j/12f+phase*.2f)%1f,r=base*(.15f+z*2.1f)*(1+energy*.2f);paint.setColor(palette[j%4]);paint.setAlpha((int)(180*(1-z)));paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(u*(1)+energy*u*(2));path.reset();for(int k=0;k<=6;k++){double angle=k*Math.PI/3+phase*.35;float x=cx+(float)Math.cos(angle)*r,y=cy+(float)Math.sin(angle)*r;if(k==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();c.drawPath(path,paint);}}
   else if(p.style==2){paint.setStyle(Paint.Style.FILL);for(int i=0;i<96;i++){double angle=i*2.399963+phase*.1;float r=base*(.2f+(i%17)/8f)*(1+smooth[i%40]*.24f);paint.setColor(palette[i%4]);paint.setAlpha((int)(80+150*smooth[i%40]));c.drawCircle(cx+(float)Math.cos(angle)*r,cy+(float)Math.sin(angle)*r,u*(1)+smooth[i%40]*u*(5),paint);}}
   else if(p.style==4){for(int j=0;j<5;j++){paint.setColor(palette[j%4]);paint.setAlpha(85+j*12);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(u*(3));path.reset();for(int i=0;i<=96;i++){float x=w*i/96f,y=h*(.25f+.12f*j)+(float)Math.sin(i*.065+phase*.7+j)*base*(.25f+energy*.55f);if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}c.drawPath(path,paint);}}
   else{for(int ring=0;ring<4;ring++){paint.setColor(palette[ring]);paint.setAlpha(100+ring*35);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(Math.max(1,u*(1)+energy*u*(2)));path.reset();for(int i=0;i<=160;i++){double angle=i*2*Math.PI/160;float v=band(i%160/4f);float radius=base*(.76f+ring*.15f)+base*(v*(p.style==3?.35f:.88f)+energy*(p.style==3?.7f:.38f))*(1+ring*.10f);radius+=(float)(base*(.018+.08*energy)*Math.sin(angle*3+phase*(ring+1)));float x=cx+(float)Math.cos(angle+phase*.25*ring)*radius,y=cy+(float)Math.sin(angle+phase*.25*ring)*radius;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}path.close();c.drawPath(path,paint);}}
   meter(c,on,w,h);
  }
  static final int[] RAINBOW={0xff2de2ff,0xff4f8dff,0xff9a5bff,0xffff4fd8,0xffff5f7e,0xffffb14a};
  final Shader[] heat=new Shader[2];final Shader[][] mirror=new Shader[2][];final float[] hueH=new float[2];static final int[] HUE=colors(RAINBOW,LiquidSignal.BARS);
  /** one plain color for each bar, blended along the row */
  static int[] colors(int[] from,int n){int[] out=new int[n];for(int i=0;i<n;i++){float at=i*(from.length-1f)/(n-1);int k=Math.min(from.length-2,(int)at);float f=at-k;int a=from[k],b=from[k+1],c=0xff;for(int shift=16;shift>=0;shift-=8){int x=(a>>shift)&255,y=(b>>shift)&255;c=c<<8|Math.round(x+(y-x)*f);}out[i]=c;}return out;}
 final RectF box=new RectF();
  /** the bars along the bottom: edge to edge, glowing, with a floating cap on each and a reflection under them */
  void meter(Canvas c,int on,float w,float h){int n=bars.length;float side=w*.035f,wide=(w-2*side)/n,bw=wide*.62f,floor=h*(on==1?.875f:.80f),tall=h*(on==1?.30f:.27f),least=bw*.5f,round=bw*.5f;
   if(heat[on]==null||hueH[on]!=h){hueH[on]=h;heat[on]=new LinearGradient(0,floor-tall,0,floor,new int[]{0xd9ffffff,0x40ffffff,0x00ffffff},new float[]{0,.45f,1},Shader.TileMode.CLAMP);
    mirror[on]=new Shader[n];for(int i=0;i<n;i++)mirror[on][i]=new LinearGradient(0,floor,0,floor+tall*.42f,HUE[i]&0x80ffffff,HUE[i]&0x00ffffff,Shader.TileMode.CLAMP);}
   paint.setStyle(Paint.Style.FILL);float gap=h*.006f;
   for(int pass=0;pass<5;pass++){paint.setShader(pass==3?heat[on]:null);float grow=pass==0?wide*.95f:pass==1?wide*.42f:0;
    for(int i=0;i<n;i++){float x=side+i*wide+(wide-bw)/2,v=bars[i],top=floor-Math.max(least,v*tall);
     if(pass<2){if(v<.05f)continue;paint.setColor(HUE[i]);paint.setAlpha((int)((pass==0?34:62)*Math.min(1,v*1.5f)*(.65f+.35f*thump)));box.set(x-grow,top-grow,x+bw+grow,floor+grow*.4f);c.drawRoundRect(box,round+grow,round+grow,paint);}
     else if(pass==4){paint.setShader(mirror[on][i]);paint.setAlpha(255);box.set(x,floor+gap,x+bw,floor+gap+Math.max(least,v*tall)*.42f);c.drawRoundRect(box,round,round,paint);}
     else{if(pass==2)paint.setColor(HUE[i]);paint.setAlpha(pass==3?255:150+(int)(105*Math.min(1,v*2)));box.set(x,top,x+bw,floor);c.drawRoundRect(box,round,round,paint);}}}
   paint.setShader(null);float thick=Math.max(2,bw*.30f);
   for(int i=0;i<n;i++){if(caps[i]<.04f)continue;float x=side+i*wide+(wide-bw)/2,y=floor-Math.max(least,caps[i]*tall)-thick*2.2f;paint.setColor(HUE[i]);paint.setAlpha(70);box.set(x-thick,y-thick,x+bw+thick,y+thick*2);c.drawRoundRect(box,thick*1.5f,thick*1.5f,paint);paint.setAlpha(255);box.set(x,y,x+bw,y+thick);c.drawRoundRect(box,thick/2,thick/2,paint);}
   paint.setShader(null);paint.setAlpha(255);}
}
