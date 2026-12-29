package com.liquidmusic.player;
/** Five band equalizer that works on the decoded sound itself. No Android dependencies, so it can be tested on its own. */
final class LiquidEq {
 static final int BANDS=5;
 static final int[] HZ={60,230,910,3600,14000};
 static final String[] LABELS={"60","230","910","3.6k","14k"};
 static final int MAX_DB=12;
 static final String[] PRESETS={"Flat","Bass","Voice","Bright","Party","Soft"};
 static final float[][] SHAPES={{0,0,0,0,0},{7,4,0,0,1},{-3,0,4,4,0},{-1,0,1,4,6},{5,2,-1,3,5},{2,1,0,-2,-4}};
 /** the settings everybody shares; a new object is swapped in whenever something changes */
 static final class Setting{final boolean on;final float[] db;Setting(boolean o,float[] d){on=o;db=d.clone();for(int i=0;i<BANDS;i++)db[i]=clamp(db[i]);}
  boolean idle(){if(!on)return true;for(float v:db)if(Math.abs(v)>.05f)return false;return true;}
  String save(){StringBuilder b=new StringBuilder(on?"1":"0");for(float v:db)b.append(',').append(v);return b.toString();}
  static Setting load(String s){try{String[] x=s.split(",");float[] d=new float[BANDS];for(int i=0;i<BANDS;i++)d[i]=Float.parseFloat(x[i+1]);return new Setting("1".equals(x[0]),d);}catch(RuntimeException e){return new Setting(false,new float[BANDS]);}}
  int preset(){for(int i=0;i<SHAPES.length;i++){boolean same=true;for(int j=0;j<BANDS;j++)if(Math.abs(SHAPES[i][j]-db[j])>.05f)same=false;if(same)return i;}return -1;}}
 static float clamp(float v){return Float.isNaN(v)?0:Math.max(-MAX_DB,Math.min(MAX_DB,v));}
 /** one set of filters with its own memory */
 private static final class Filter{final Setting set;final int rate;double pre=1;final double[][] k=new double[BANDS][];final double[][][] z=new double[BANDS][2][2];
  Filter(Setting s,int r,Filter from){set=s;rate=r;if(s==null||s.idle())return;for(int i=0;i<BANDS;i++){double db=s.db[i];if(Math.abs(db)<.05||HZ[i]>r*.45)continue;
    double A=Math.pow(10,db/40),w=2*Math.PI*HZ[i]/r,al=Math.sin(w)/(2*.9),c=Math.cos(w),a0=1+al/A;k[i]=new double[]{(1+al*A)/a0,-2*c/a0,(1-al*A)/a0,-2*c/a0,(1-al/A)/a0};
    if(from!=null&&from.rate==r&&from.k[i]!=null)for(int ch=0;ch<2;ch++)z[i][ch]=from.z[i][ch].clone();}
   // turning a band up brings the whole song down by its highest combined lift first
   double top=1;for(int n=0;n<=160;n++){double w=2*Math.PI*Math.min(r*.499,20*Math.pow(1000,n/160.0))/r,c=Math.cos(w),c2=Math.cos(2*w),sn=Math.sin(w),s2=Math.sin(2*w),g=1;for(double[] q:k)if(q!=null){double a=q[0]+q[1]*c+q[2]*c2,b=q[1]*sn+q[2]*s2,d=1+q[3]*c+q[4]*c2,e=q[3]*sn+q[4]*s2;g*=Math.sqrt((a*a+b*b)/(d*d+e*e));}top=Math.max(top,g);}pre=1/top;}
  boolean idle(){return set==null||set.idle();}
  double run(double x,int ch){if(idle())return x;x*=pre;for(int b=0;b<BANDS;b++){double[] q=k[b];if(q==null)continue;double[] m=z[b][ch];double y=q[0]*x+m[0];m[0]=q[1]*x-q[3]*y+m[1];m[1]=q[2]*x-q[4]*y;x=y;}return soft(x);}}
 /** sudden peaks are rounded off instead of cut */
 static double soft(double x){double a=Math.abs(x);if(a<=29000)return x;double y=29000+3767*Math.tanh((a-29000)/3767);return x<0?-y:y;}
 private Filter now,old;private int done;
 /** changes the samples in place; left and right are handled separately. A new setting fades in over ten thousandths of a second, however the sound is cut up, so it never clicks. */
 void process(short[] pcm,int channels,int sampleRate,Setting s){if(now==null)now=new Filter(s,sampleRate,null);if(old==null&&(now.set!=s||now.rate!=sampleRate)){old=now;now=new Filter(s,sampleRate,old);done=0;if(old.idle()&&now.idle())old=null;}
  if(old==null&&now.idle())return;double len=sampleRate/100;for(int i=0;i<pcm.length;i++){int ch=channels==2?i&1:0;double x=pcm[i],y=now.run(x,ch);if(old!=null){double t=Math.min(1,(done+i/channels+1)/len);y=old.run(x,ch)*(1-t)+y*t;}pcm[i]=(short)Math.max(-32768,Math.min(32767,Math.round(y)));}if(old!=null&&(done+=pcm.length/channels)>=len)old=null;}
}
