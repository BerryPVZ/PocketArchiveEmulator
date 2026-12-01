/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.provider.Settings;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.widget.*;

/** Shared native styling and short, optional motion. No animation blocks an action. */
final class PocketUi {
    static final int BG=0xff050914, SURFACE=0xff152133, INK=0xfff2f5ff,
        MUTED=0xffa6b5cc, ACCENT=0xff55bfff, LILAC=0xffc5b7ff;
    static int blend(int a,int b,float f){return android.graphics.Color.rgb((int)(android.graphics.Color.red(a)*(1-f)+android.graphics.Color.red(b)*f),(int)(android.graphics.Color.green(a)*(1-f)+android.graphics.Color.green(b)*f),(int)(android.graphics.Color.blue(a)*(1-f)+android.graphics.Color.blue(b)*f));}
    static int dp(Context c,int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    static boolean motion(Context c){return !c.getSharedPreferences("cosma",0).getBoolean("reduced_motion",false)
        && Settings.Global.getFloat(c.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0;}
    static GradientDrawable panel(Context c,int color){
        android.content.SharedPreferences prefs=c.getSharedPreferences("cosma",0);
        int tint=android.graphics.Color.HSVToColor(new float[]{prefs.getInt("theme_hue",205),.66f,.55f});
        int alpha=prefs.getInt("glass_strength",74)*255/100;
        int base=blend(color,tint,.35f)&0xffffff;
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{
            (Math.min(255,alpha+25)<<24)|(blend(base,0xffffff,.29f)&0xffffff),
            (Math.min(255,alpha+12)<<24)|(blend(base,0xffffff,.12f)&0xffffff),
            (alpha<<24)|base,
            (Math.min(255,alpha+20)<<24)|(blend(base,0x000818,.32f)&0xffffff)});
        d.setColors(d.getColors(),new float[]{0,.48f,.50f,1});
        d.setCornerRadius(dp(c,5));d.setStroke(dp(c,1),0x747bafd1);return d;
    }
    static GradientDrawable card(Context c){return panel(c,SURFACE);}
    static void button(Button b,boolean primary){Context c=b.getContext();b.setAllCaps(false);b.setTextSize(13);b.setTypeface(null,Typeface.BOLD);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(dp(c,44));b.setMinimumHeight(dp(c,44));b.setPadding(dp(c,14),dp(c,8),dp(c,14),dp(c,8));
        b.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{MUTED,INK}));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x446fffff),panel(c,primary?blend(SURFACE,ACCENT,.3f):SURFACE),null));
        b.setElevation(0);b.setStateListAnimator(null);b.setOnTouchListener((v,e)->{if(motion(c)&&v.isEnabled()){if(e.getActionMasked()==MotionEvent.ACTION_DOWN)v.animate().scaleX(.975f).scaleY(.95f).setDuration(90).start();else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)v.animate().scaleX(1).scaleY(1).setDuration(340).setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();}return false;});
    }
    static void tab(Button b,boolean selected){
        button(b,false);b.setElevation(0);b.setTextColor(selected?INK:MUTED);
        GradientDrawable fill=new GradientDrawable();fill.setColor(0x00000000);
        GradientDrawable line=new GradientDrawable();line.setColor(selected?ACCENT:0x00000000);
        LayerDrawable layers=new LayerDrawable(new android.graphics.drawable.Drawable[]{fill,line});layers.setLayerHeight(1,dp(b.getContext(),2));layers.setLayerGravity(1,Gravity.BOTTOM);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2255bfff),layers,null));
    }
    static void appear(View v,int delay){v.animate().cancel();v.setAlpha(1);v.setTranslationY(0);v.setScaleX(1);v.setScaleY(1);if(!motion(v.getContext()))return;v.setAlpha(0);v.setTranslationY(dp(v.getContext(),10));v.animate().alpha(1).scaleX(1).scaleY(1).translationY(0).setStartDelay(Math.min(delay,150)).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(1.15f)).start();}
    static void screen(Activity a){a.getWindow().setStatusBarColor(BG);a.getWindow().setNavigationBarColor(BG);if(motion(a))a.overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out);}
    static void spinner(Spinner s,String[] labels){Context c=s.getContext();s.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_dropdown_item,labels){
        @Override public View getView(int p,View old,ViewGroup parent){TextView t=(TextView)super.getView(p,old,parent);t.setTextColor(INK);t.setTextSize(13);t.setSingleLine(true);return t;}
        @Override public View getDropDownView(int p,View old,ViewGroup parent){TextView t=(TextView)super.getDropDownView(p,old,parent);t.setTextColor(INK);t.setBackgroundColor(SURFACE);t.setTextSize(14);t.setPadding(dp(c,16),dp(c,14),dp(c,16),dp(c,14));return t;}
    });s.setBackground(panel(c,SURFACE));s.setMinimumHeight(dp(c,44));}
    static LinearLayout.LayoutParams spaced(Context c,int w,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h);p.setMargins(dp(c,3),dp(c,4),dp(c,3),dp(c,4));return p;}
}
