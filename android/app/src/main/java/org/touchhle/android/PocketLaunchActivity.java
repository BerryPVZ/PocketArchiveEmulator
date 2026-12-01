/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.view.*;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.*;
import java.io.File;

/** Brief icon zoom into a dark screen, then direct SDL launch. No picker. */
public final class PocketLaunchActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView icon;
    private boolean sent;
    private final Runnable open=()->{
        if(isFinishing()||isDestroyed()||sent)return;sent=true;
        Intent target=new Intent(this,MainActivity.class);target.putExtras(getIntent());
        startActivity(target);overridePendingTransition(android.R.anim.fade_in,android.R.anim.fade_out);finish();
    };
    @Override public void onCreate(Bundle state){super.onCreate(state);if(state!=null&&state.getBoolean("sent")){finish();return;}
        getWindow().setStatusBarColor(0xff061b48);getWindow().setNavigationBarColor(0xff061b48);
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER);box.setPadding(32,32,32,32);box.setBackgroundColor(0xff061b48);setContentView(box);
        icon=new TextView(this);icon.setBackgroundResource(R.drawable.cosma_icon);int n=Math.round(92*getResources().getDisplayMetrics().density);box.addView(icon,new LinearLayout.LayoutParams(n,n));
        String path=getIntent().getStringExtra("cosma.ipa");TextView title=new TextView(this);title.setTextColor(0xffedf5f5);title.setTextSize(23);title.setGravity(Gravity.CENTER);title.setPadding(0,32,0,12);title.setText(path==null?"Opening engine":PocketLibrary.name(new File(path)));box.addView(title);
        TextView engine=new TextView(this);engine.setTextColor(0xff70d5ff);engine.setGravity(Gravity.CENTER);engine.setText(CosmaEngines.NAMES[CosmaEngines.index(getIntent().getStringExtra("cosma.engine"))]);box.addView(engine);
        if(path!=null)PocketLibrary.bind(new File(path),icon,title,null,false);
    }
    @Override protected void onResume(){super.onResume();if(icon==null||sent)return;
        boolean reduced=getSharedPreferences("cosma",0).getBoolean("reduced_motion",false)||android.provider.Settings.Global.getFloat(getContentResolver(),android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f;
        icon.setScaleX(0.75f);icon.setScaleY(0.75f);icon.setAlpha(1);
        if(!reduced)icon.animate().scaleX(1.7f).scaleY(1.7f).alpha(0).setStartDelay(110).setDuration(390).setInterpolator(new android.view.animation.OvershootInterpolator(1.3f)).start();
        handler.postDelayed(open,reduced?0:520);
    }
    @Override protected void onPause(){handler.removeCallbacks(open);if(icon!=null)icon.animate().cancel();super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("sent",sent);super.onSaveInstanceState(b);}
}
