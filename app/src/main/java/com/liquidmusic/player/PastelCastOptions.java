package com.liquidmusic.player;
import android.content.Context;
import com.google.android.gms.cast.framework.*;
import java.util.*;
public final class PastelCastOptions implements OptionsProvider {
 public CastOptions getCastOptions(Context c){return new CastOptions.Builder().setReceiverApplicationId(com.google.android.gms.cast.CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID).setStopReceiverApplicationWhenEndingSession(true).build();}
 public List<SessionProvider> getAdditionalSessionProviders(Context c){return Collections.emptyList();}
}