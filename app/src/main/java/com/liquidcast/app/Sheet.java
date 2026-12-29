package com.liquidcast.app;
import android.app.Dialog;import android.graphics.drawable.*;import android.text.TextUtils;import android.view.*;import android.widget.*;
/** A panel that slides up from the bottom, in the same look as everything else. */
final class Sheet {
 final Dialog d;final LinearLayout body;
 Sheet(MainActivity a,Desk k,String title){d=new Dialog(a,android.R.style.Theme_Translucent_NoTitleBar);LinearLayout p=a.column();GradientDrawable g=new GradientDrawable();g.setColor(Skin.BG);float r=a.dp(28);g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});if(Skin.dark)g.setStroke(a.dp(1),Skin.LINE);p.setBackground(g);p.setClickable(true);p.setPadding(a.dp(18),a.dp(8),a.dp(18),a.dp(16));
  LinearLayout h=a.row();TextView t=k.text(title,20,true,Skin.INK);t.setMaxLines(2);t.setEllipsize(TextUtils.TruncateAt.END);t.setPadding(a.dp(4),0,0,0);h.addView(t,new LinearLayout.LayoutParams(0,-2,1));k.tap(h,"close",Skin.INK,24,48,"Close",this::close);p.addView(h);
  ScrollView s=new ScrollView(a);s.setVerticalScrollBarEnabled(false);body=a.column();s.addView(body);p.addView(s,new LinearLayout.LayoutParams(-1,-2,1));
  FrameLayout f=new FrameLayout(a);f.setOnClickListener(v->close());f.setOnApplyWindowInsetsListener((v,i)->{f.setPadding(0,i.getSystemWindowInsetTop()+a.dp(24),0,0);p.setPadding(a.dp(18),a.dp(8),a.dp(18),a.dp(16)+i.getSystemWindowInsetBottom());return i;});int w=Math.min(a.dp(560),a.getResources().getDisplayMetrics().widthPixels);f.addView(p,new FrameLayout.LayoutParams(w,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));d.setContentView(f);
  Window win=d.getWindow();if(win!=null){win.setLayout(-1,-1);win.setBackgroundDrawable(new ColorDrawable(0));win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND|WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);win.setDimAmount(.55f);win.setStatusBarColor(0);win.setNavigationBarColor(Skin.BG);win.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|(Skin.dark||android.os.Build.VERSION.SDK_INT<26?0:View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}
  a.sheet(d);d.setTitle(title);p.setTranslationY(a.dp(200));p.setAlpha(0);d.show();p.animate().translationY(0).alpha(1).setDuration(200).start();}
 void close(){try{d.dismiss();}catch(RuntimeException ignored){}}
}
