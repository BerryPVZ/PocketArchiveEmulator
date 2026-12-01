/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Process-local navigation overlay. No system overlay permission or native input hook. */
public final class ArmppleSession implements Application.ActivityLifecycleCallbacks {
    private static final String TAG="armpple.return.control";
    private static boolean installed;
    private final Set<Activity> activities=Collections.newSetFromMap(new WeakHashMap<>());
    private static boolean emulator(Activity a){String n=a.getClass().getName();return n.equals("org.touchhle.android.MainActivity")||n.equals("org.touchhle.android.PocketQemuActivity")||n.startsWith("com.armsx.flashpoint.")||n.startsWith("com.pockethle.app.")||n.startsWith("dev.armbat.")||n.startsWith("io.github.brew.handset.")||n.startsWith("org.badanaut.emulator.")||n.startsWith("org.un1box.android.");}
    public static synchronized void install(Application app){
        if(installed)return;installed=true;
        // A standalone IPA wrapper has no archive to return to.
        try(java.io.InputStream in=app.getAssets().open("cosma/wrapper.properties")){return;}catch(java.io.IOException expected){}
        ArmppleSounds.install(app);
        ArmppleViewport.install(app);
        app.registerActivityLifecycleCallbacks(new ArmppleSession());
    }
    private void attach(Activity a){
        if(!emulator(a)||a.isFinishing()||a.isDestroyed())return;
        View decor=a.getWindow().getDecorView();if(!(decor instanceof FrameLayout)||decor.findViewWithTag(TAG)!=null)return;
        FrameLayout root=(FrameLayout)decor;TextView back=new TextView(a);back.setTag(TAG);back.setText("‹ ARMpple");back.setTextSize(13);back.setTextColor(PocketUi.INK);back.setGravity(Gravity.CENTER);back.setPadding(PocketUi.dp(a,12),0,PocketUi.dp(a,12),0);back.setMinHeight(PocketUi.dp(a,44));back.setBackground(PocketUi.panel(a,0xff10213b));back.setElevation(PocketUi.dp(a,24));back.setFocusable(true);back.setClickable(true);back.setContentDescription("Return to ARMpple archive. Hold to move this control.");
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,PocketUi.dp(a,44),Gravity.TOP|Gravity.RIGHT);lp.topMargin=PocketUi.dp(a,8);lp.rightMargin=PocketUi.dp(a,8);root.addView(back,lp);
        back.setOnApplyWindowInsetsListener((v,insets)->{WindowInsets full=root.getRootWindowInsets();if(full==null)full=insets;FrameLayout.LayoutParams pos=(FrameLayout.LayoutParams)v.getLayoutParams();if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=full.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());pos.topMargin=PocketUi.dp(a,8)+bars.top;pos.bottomMargin=PocketUi.dp(a,8)+bars.bottom;pos.rightMargin=PocketUi.dp(a,8)+bars.right;}else{pos.topMargin=PocketUi.dp(a,8)+full.getSystemWindowInsetTop();pos.bottomMargin=PocketUi.dp(a,8)+full.getSystemWindowInsetBottom();}v.setLayoutParams(pos);return insets;});back.requestApplyInsets();
        back.setOnLongClickListener(v->{FrameLayout.LayoutParams pos=(FrameLayout.LayoutParams)back.getLayoutParams();pos.gravity=((pos.gravity&Gravity.VERTICAL_GRAVITY_MASK)==Gravity.TOP?Gravity.BOTTOM:Gravity.TOP)|Gravity.RIGHT;back.setLayoutParams(pos);return true;});
        back.setOnClickListener(v->new AlertDialog.Builder(a).setTitle("Return to ARMpple?").setMessage("End this emulator session and return to the archive. Use the game’s own save controls before leaving.").setPositiveButton("Return",(d,w)->leave(a)).setNegativeButton("Stay",null).show());
    }
    private void leave(Activity current){
        // Un1box's public stop requests orderly worker shutdown, preserving writable state.
        if(current.getClass().getName().equals("org.un1box.android.MainActivity")){try{current.getClass().getMethod("stop").invoke(current);}catch(ReflectiveOperationException e){Toast.makeText(current,"Use Un1box’s Stop control before returning",Toast.LENGTH_LONG).show();return;}}
        current.startActivity(new Intent(current,ArmppleActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("armpple.return",true));
        List<Activity> closing=new ArrayList<>(activities);Collections.reverse(closing);for(Activity a:closing)if(emulator(a)&&!a.isFinishing())a.finish();
    }
    public void onActivityCreated(Activity a,Bundle b){activities.add(a);}
    public void onActivityResumed(Activity a){if(emulator(a))a.getWindow().getDecorView().post(()->attach(a));}
    public void onActivityStarted(Activity a){}public void onActivityPaused(Activity a){}public void onActivityStopped(Activity a){}public void onActivitySaveInstanceState(Activity a,Bundle b){}public void onActivityDestroyed(Activity a){activities.remove(a);}
}
