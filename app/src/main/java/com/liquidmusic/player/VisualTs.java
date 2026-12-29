package com.liquidmusic.player;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
/** Single H.264 video program, MPEG-TS with PAT, PMT, PCR and PTS. */
final class VisualTs {
 final int[] cc=new int[8192]; ByteArrayOutputStream out;
 static final int PMT=0x100,VIDEO=0x101;
 void begin(){out=new ByteArrayOutputStream();section(0,new byte[]{0, (byte)0xb0,13,0,1,(byte)0xc1,0,0,0,1,(byte)0xe1,0});section(PMT,new byte[]{2,(byte)0xb0,18,0,1,(byte)0xc1,0,0,(byte)0xe1,1,(byte)0xf0,0,0x1b,(byte)0xe1,1,(byte)0xf0,0});}
 void section(int pid,byte[] s){int crc=-1;for(byte b:s){crc^=(b&255)<<24;for(int j=0;j<8;j++)crc=(crc<<1)^((crc<0)?0x04c11db7:0);}byte[] p=new byte[s.length+5];System.arraycopy(s,0,p,1,s.length);for(int i=0;i<4;i++)p[s.length+1+i]=(byte)(crc>>>(24-i*8));packet(pid,true,p,0,p.length,-1,false);}
 void packet(int pid,boolean start,byte[] p,int off,int len,long pcr,boolean key){byte[] b=new byte[188];Arrays.fill(b,(byte)0xff);b[0]=0x47;b[1]=(byte)((start?0x40:0)|(pid>>8));b[2]=(byte)pid;int adapt=184-len;b[3]=(byte)((adapt==0?0x10:0x30)|(cc[pid]++&15));int pos=4;if(adapt>0){b[pos++]=(byte)(adapt-1);if(adapt>1){b[pos++]=(byte)((pcr>=0?0x10:0)|(key?0x40:0));if(pcr>=0){long v=pcr&0x1ffffffffL;b[pos++]=(byte)(v>>25);b[pos++]=(byte)(v>>17);b[pos++]=(byte)(v>>9);b[pos++]=(byte)(v>>1);b[pos++]=(byte)(((v&1)<<7)|0x7e);b[pos++]=0;}}pos=4+adapt;}System.arraycopy(p,off,b,pos,len);out.write(b,0,188);}
 void video(byte[] annex,long us,boolean key){long pts=(us*90/1000+90000)&0x1ffffffffL;byte[] h={0,0,1,(byte)0xe0,0,0,(byte)0x80,(byte)0x80,5,(byte)(0x21|((pts>>29)&14)),(byte)(pts>>22),(byte)(1|((pts>>14)&254)),(byte)(pts>>7),(byte)(1|((pts<<1)&254))};byte[] p=new byte[h.length+annex.length];System.arraycopy(h,0,p,0,h.length);System.arraycopy(annex,0,p,h.length,annex.length);int off=0;while(off<p.length){boolean first=off==0;int n=Math.min(first?176:184,p.length-off);packet(VIDEO,first,p,off,n,first?pts:-1,first&&key);off+=n;}}
 byte[] finish(){return out.toByteArray();}
 static byte[] annex(byte[] b){if(b.length>=3&&b[0]==0&&b[1]==0&&(b[2]==1||(b.length>=4&&b[2]==0&&b[3]==1)))return b;ByteArrayOutputStream x=new ByteArrayOutputStream();int i=0;while(i+4<=b.length){long n=((b[i]&255L)<<24)|((b[i+1]&255L)<<16)|((b[i+2]&255L)<<8)|(b[i+3]&255L);i+=4;if(n<=0||n>b.length-i)return b;x.write(0);x.write(0);x.write(0);x.write(1);x.write(b,i,(int)n);i+=(int)n;}return i==b.length?x.toByteArray():b;}
 static byte[] join(byte[] a,byte[] b){byte[] c=Arrays.copyOf(a,a.length+b.length);System.arraycopy(b,0,c,a.length,b.length);return c;}
}