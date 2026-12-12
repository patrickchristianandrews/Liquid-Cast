package com.liquidmusic.player;
import android.content.Context;
import com.google.android.gms.cast.framework.*;
import java.util.*;
public final class PastelCastOptions implements OptionsProvider {
 public CastOptions getCastOptions(Context c){String id=c.getSharedPreferences("liquid_music",0).getString("cast_id","");return new CastOptions.Builder().setReceiverApplicationId(id.isEmpty()?"CC1AD845":id).setStopReceiverApplicationWhenEndingSession(true).build();}
 public List<SessionProvider> getAdditionalSessionProviders(Context c){return Collections.emptyList();}
}