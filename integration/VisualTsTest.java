package com.liquidmusic.player;
import java.nio.file.*;
public final class VisualTsTest {
 public static void main(String[] args)throws Exception{
 byte[] input=Files.readAllBytes(Paths.get(args[0]));VisualTs mux=new VisualTs();mux.begin();mux.video(input,0,true);byte[] out=mux.finish();if(out.length%188!=0||out.length<564)throw new AssertionError("TS length");for(int i=0;i<out.length;i+=188)if(out[i]!=0x47)throw new AssertionError("TS sync");Files.write(Paths.get(args[1]),out);
 }
}