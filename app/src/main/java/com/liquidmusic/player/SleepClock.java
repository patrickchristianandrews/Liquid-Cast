package com.liquidmusic.player;
/** The sleep timer. Asked by the sound thread, so it still works with the screen off. No Android dependencies. */
final class SleepClock {
 static final long FADE=12000;
 volatile long until;volatile boolean afterSong;
 void minutes(int m,long now){afterSong=false;until=m<=0?0:now+m*60000L;}
 void song(){until=0;afterSong=true;}
 void off(){until=0;afterSong=false;}
 boolean on(){return until>0||afterSong;}
 boolean due(long now){return until>0&&now>=until;}
 /** 1 most of the time, then down to 0 over the last seconds */
 float volume(long now){long u=until;if(u<=0)return 1f;long left=u-now;return left>=FADE?1f:left<=0?0f:left/(float)FADE;}
 String label(long now){if(afterSong)return "After this song";long u=until;if(u<=0)return "Off";long s=Math.max(0,(u-now+999)/1000);return s>=3600?String.format(java.util.Locale.US,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(java.util.Locale.US,"%d:%02d",s/60,s%60);}
}
