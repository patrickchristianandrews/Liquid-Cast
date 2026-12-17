package com.liquidmusic.player;
import java.nio.file.*;
import java.util.*;
public final class VisualTsTest {
 public static void main(String[] args)throws Exception{
  byte[] input=Files.readAllBytes(Paths.get(args[0]));VisualTs mux=new VisualTs();mux.begin();
  if(args.length<3){mux.video(input,0,true);byte[] out=mux.finish();verify(out);Files.write(Paths.get(args[1]),out);return;}
  // ffmpeg test stream uses AUD NALs and repeat headers at every IDR.
  ArrayList<Integer> starts=new ArrayList<>();ArrayList<Boolean> keys=new ArrayList<>();boolean key=false;int previous=-1;
  for(int i=0;i+4<input.length;i++){
   int n=input[i]==0&&input[i+1]==0?(input[i+2]==1?3:input[i+2]==0&&input[i+3]==1?4:0):0;if(n==0)continue;
   int type=input[i+n]&31;if(type==9){if(previous>=0){starts.add(previous);keys.add(key);}previous=i;key=false;}if(type==5)key=true;i+=n-1;
  }
  if(previous>=0){starts.add(previous);keys.add(key);}starts.add(input.length);
  if(keys.size()<60||!keys.get(0))throw new AssertionError("expected animated IDR stream");
  int segment=0;for(int i=0;i<keys.size();i++){if(i>0&&keys.get(i)){write(mux,Paths.get(args[1]+segment++ +".ts"));mux.begin();}mux.video(Arrays.copyOfRange(input,starts.get(i),starts.get(i+1)),i*1000000L/30,keys.get(i));}
  write(mux,Paths.get(args[1]+segment++ +".ts"));if(segment<3)throw new AssertionError("expected rotating segments");System.out.println("Animated stream: "+keys.size()+" frames, "+segment+" segments");
 }
 static void write(VisualTs mux,Path path)throws Exception{byte[] out=mux.finish();verify(out);Files.write(path,out);}
 static void verify(byte[] out){if(out.length%188!=0||out.length<564)throw new AssertionError("TS length");for(int i=0;i<out.length;i+=188)if(out[i]!=0x47)throw new AssertionError("TS sync");}
}
