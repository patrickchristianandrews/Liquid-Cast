package com.liquidmusic.player;
import java.util.Arrays;
/** Rolling PCM16 analysis shared by music and microphone; no Android dependencies. */
final class LiquidSignal {
 static final int N=2048,BANDS=40;
 static final class Frame {
  static final Frame EMPTY=new Frame(new float[BANDS],0,new byte[0]);
  final float[] bands;final float level;final byte[] waveform;
  Frame(float[] b,float l,byte[] w){bands=b;level=l;waveform=w;}
 }
 final float[] ring=new float[N],re=new float[N],im=new float[N],window=new float[N],realCos=new float[N/2],realSin=new float[N/2];
 int cursor,filled,rate;float micEnvelope=.01f,visualGain=1f;boolean micMode;
 LiquidSignal(){for(int i=0;i<N;i++)window[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/(N-1)));for(int i=0;i<N/2;i++){realCos[i]=(float)Math.cos(-2*Math.PI*i/N);realSin[i]=(float)Math.sin(-2*Math.PI*i/N);}}
 void reset(){Arrays.fill(ring,0);cursor=filled=rate=0;micEnvelope=.01f;visualGain=1f;}
 Frame push(short[] pcm,int count,int sampleRate,boolean mic){return push(pcm,count,sampleRate,mic,1f);}
 Frame push(short[] pcm,int count,int sampleRate,boolean mic,float sensitivity){if(rate!=sampleRate||mic!=micMode){reset();rate=sampleRate;micMode=mic;}count=Math.min(count,pcm.length);double sum=0;for(int i=0;i<count;i++){float x=pcm[i]/32768f;ring[cursor]=x;cursor=(cursor+1)%N;filled=Math.min(N,filled+1);sum+=x*x;}
  float rms=(float)Math.sqrt(sum/Math.max(1,count));float gain=1f;if(mic){micEnvelope=Math.max(.003f,Math.max(rms,micEnvelope*.995f));gain=Math.min(16f,Math.max(1f,.20f/micEnvelope));}
  gain*=sensitivity(sensitivity);visualGain=gain;float level=compress(rms*gain);
  for(int i=0;i<N;i++){re[i]=ring[(cursor+i)%N]*window[i];im[i]=0;}
  for(int i=1,j=0;i<N;i++){int bit=N>>1;for(; (j&bit)!=0;bit>>=1)j^=bit;j^=bit;if(i<j){float t=re[i];re[i]=re[j];re[j]=t;}}
  for(int len=2;len<=N;len<<=1){int half=len/2,step=N/len;for(int base=0;base<N;base+=len){for(int k=0;k<half;k++){int a=base+k,b=a+half,idx=k*step;float vr=re[b]*realCos[idx]-im[b]*realSin[idx],vi=re[b]*realSin[idx]+im[b]*realCos[idx];re[b]=re[a]-vr;im[b]=im[a]-vi;re[a]+=vr;im[a]+=vi;}}}
  float[] bands=new float[BANDS];double max=Math.min(12000,rate*.45),min=40;for(int i=0;i<BANDS;i++){double lo=min*Math.pow(max/min,i/(double)BANDS),hi=min*Math.pow(max/min,(i+1)/(double)BANDS);int l=Math.max(1,(int)Math.floor(lo*N/rate)),h=Math.min(N/2-1,Math.max(l,(int)Math.ceil(hi*N/rate)));float peak=0;for(int k=l;k<=h;k++)peak=Math.max(peak,(float)Math.hypot(re[k],im[k])*4/N);bands[i]=compress(peak*gain);}
  int size=Math.min(576,filled);byte[] wave=new byte[size];for(int i=0;i<size;i++){float x=ring[(cursor-size+i+N)%N]*gain;wave[i]=(byte)Math.max(0,Math.min(255,Math.round(x*127+128)));}
  return new Frame(bands,level,wave);
 }
 static float sensitivity(float n){return Float.isNaN(n)?1f:Math.max(.25f,Math.min(4f,n));}
 static short scalePcm(short value,float gain){return (short)Math.max(-32768,Math.min(32767,Math.round(value*gain)));}
 static short mix(int l,int r){int sum=(l+r)/2;return (short)(Math.abs(sum)<Math.max(Math.abs(l),Math.abs(r))/4?(Math.abs(l)>=Math.abs(r)?l:r):sum);}
 static float compress(float n){return clamp((float)(Math.log1p(8*Math.max(0,n-.001))/Math.log(9)));}
 static float clamp(float n){return Math.max(0,Math.min(1,n));}
}
