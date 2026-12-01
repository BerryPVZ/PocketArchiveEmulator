/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.pm.*;
import android.graphics.*;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.*;
/** Keeps the host orientation; portrait guests receive a centered native window. */
public final class ArmppleViewport implements Application.ActivityLifecycleCallbacks {
    private static boolean enabled;
    private static final String PORTRAIT="armpple.portrait_panel", ENTRY="armpple.entry_landscape";
    private static boolean managed(Activity a){String n=a.getClass().getName();return n.equals("org.touchhle.android.MainActivity")||n.startsWith("org.un1box.android.")||n.startsWith("org.badanaut.emulator.")||n.startsWith("io.github.brew.handset.")||n.startsWith("com.armsx.flashpoint.")||n.startsWith("com.pockethle.app.")||n.startsWith("dev.armbat.");}
    public static void install(Application app){if(enabled)return;enabled=true;app.registerActivityLifecycleCallbacks(new ArmppleViewport());}
    public static int orientation(Activity a,int requested){if(!enabled||!managed(a))return requested;
        switch(requested){case ActivityInfo.SCREEN_ORIENTATION_PORTRAIT:case ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT:case ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT:case ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT:a.getIntent().putExtra(PORTRAIT,true);break;
        case ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE:case ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE:case ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE:case ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE:a.getIntent().putExtra(PORTRAIT,false);break;}
        a.getWindow().getDecorView().post(()->center(a));return a.getIntent().getBooleanExtra(ENTRY,false)?ActivityInfo.SCREEN_ORIENTATION_LOCKED:requested;
    }
    private static void center(Activity a){if(a.isDestroyed()||a.isFinishing()||!managed(a))return;DisplayMetrics d=new DisplayMetrics();a.getWindowManager().getDefaultDisplay().getRealMetrics(d);
        boolean portrait=a.getIntent().getBooleanExtra(ENTRY,false)&&a.getIntent().getBooleanExtra(PORTRAIT,false)&&d.widthPixels>d.heightPixels;
        float ratio=a.getClass().getName().equals("org.touchhle.android.MainActivity")?2f/3f:a.getClass().getName().equals("org.badanaut.emulator.BadaActivity")?.6f:9f/16f;
        int width=portrait?Math.round(d.heightPixels*ratio):WindowManager.LayoutParams.MATCH_PARENT;
        Window w=a.getWindow();WindowManager.LayoutParams p=w.getAttributes();if(p.width==width&&p.height==WindowManager.LayoutParams.MATCH_PARENT)return;
        p.width=width;p.height=WindowManager.LayoutParams.MATCH_PARENT;p.gravity=Gravity.CENTER;
        if(portrait){p.flags|=WindowManager.LayoutParams.FLAG_DIM_BEHIND;p.dimAmount=1;}else{p.flags&=~WindowManager.LayoutParams.FLAG_DIM_BEHIND;p.dimAmount=0;}
        w.setAttributes(p);
    }
    @Override public void onActivityPreCreated(Activity a,Bundle b){if(!managed(a))return;String name=a.getClass().getName();if(name.endsWith("LinkActivity")||name.endsWith("GameRelaunch"))return;
        boolean portrait=name.startsWith("io.github.brew.handset.")||name.equals("org.un1box.android.MainActivity")||name.equals("org.badanaut.emulator.MainActivity");
        try{ActivityInfo info=a.getPackageManager().getActivityInfo(a.getComponentName(),PackageManager.GET_META_DATA);portrait|=info.metaData!=null&&info.metaData.getBoolean(PORTRAIT,false);}catch(PackageManager.NameNotFoundException ignored){}
        if(!a.getIntent().hasExtra(PORTRAIT))a.getIntent().putExtra(PORTRAIT,portrait);
        DisplayMetrics d=new DisplayMetrics();a.getWindowManager().getDefaultDisplay().getRealMetrics(d);
        if(!a.getIntent().hasExtra(ENTRY))a.getIntent().putExtra(ENTRY,d.widthPixels>d.heightPixels);
        if(a.getIntent().getBooleanExtra(ENTRY,false))a.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
    }
    public void onActivityCreated(Activity a,Bundle b){}public void onActivityStarted(Activity a){}
    public void onActivityResumed(Activity a){if(managed(a))a.getWindow().getDecorView().post(()->center(a));}
    public void onActivityPaused(Activity a){}public void onActivityStopped(Activity a){}public void onActivitySaveInstanceState(Activity a,Bundle b){}public void onActivityDestroyed(Activity a){}
}
