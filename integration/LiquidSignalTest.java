package com.liquidmusic.player;
public final class LiquidSignalTest {
 static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static short[] tone(int rate,int freq,double amp){short[] p=new short[2048];for(int i=0;i<p.length;i++)p[i]=(short)(amp*32767*Math.sin(2*Math.PI*freq*i/rate));return p;}
 static int max(float[] b){int m=0;for(int i=1;i<b.length;i++)if(b[i]>b[m])m=i;return m;}
 public static void main(String[] args){LiquidSignal s=new LiquidSignal();for(int rate:new int[]{16000,44100,48000}){s.reset();LiquidSignal.Frame quiet=s.push(new short[2048],2048,rate,false);require(quiet.level==0,"silence");LiquidSignal.Frame bass=s.push(tone(rate,120,.5),2048,rate,false);int low=max(bass.bands);require(bass.level>.35,"bass level");LiquidSignal.Frame high=s.push(tone(rate,3000,.5),2048,rate,false);require(max(high.bands)>low+8,"frequency distinction");s.reset();LiquidSignal.Frame mic=s.push(tone(rate,440,.012),2048,rate,true);require(mic.level>.08,"quiet microphone gain");require(mic.waveform.length==576,"native waveform window");}
 s.reset();float low=s.push(tone(48000,120,.5),2048,48000,false).level;s.reset();float high=s.push(tone(48000,120,.9),2048,48000,false).level;require(high>low+.1f,"loudness separation");require(LiquidSignal.mix(24000,-24000)!=0,"opposite-phase stereo");require(LiquidSignal.mix(10000,10000)==10000,"in-phase stereo");
 System.out.println("PASS: silence, bass vs treble, quiet microphone, 16/44.1/48 kHz");}
}
