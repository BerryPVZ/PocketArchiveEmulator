/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.graphics.Rect;
import android.media.*;
import android.os.*;
import android.view.*;
import java.lang.ref.WeakReference;
/** Short UI-only feedback: does not add sounds to guest-game touches. */
public final class ArmppleSounds implements Application.ActivityLifecycleCallbacks {
    private static ArmppleSounds instance;
    private final Application app;private final SoundPool pool;private int touch,boot;
    private boolean touchReady,bootReady;private long pendingBoot,lastTouch;private int bootStream;
    private WeakReference<Activity> foreground=new WeakReference<>(null);
    private ArmppleSounds(Application a){app=a;pool=new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();pool.setOnLoadCompleteListener((p,id,status)->{if(status!=0)return;if(id==touch)touchReady=true;if(id==boot){bootReady=true;if(pendingBoot>SystemClock.uptimeMillis()&&foreground.get()!=null)playBoot();}});touch=load("touch-bubble.wav");boot=load("archive-boot.wav");}
    private int load(String file){try(android.content.res.AssetFileDescriptor fd=app.getAssets().openFd("cosma/audio/"+file)){return pool.load(fd,1);}catch(java.io.IOException e){android.util.Log.w("ARMpple","Sound unavailable: "+file,e);return 0;}}
    public static void install(Application app){if(instance!=null||!Application.getProcessName().equals(app.getPackageName()))return;instance=new ArmppleSounds(app);app.registerActivityLifecycleCallbacks(instance);}
    static void boot(Context c){if(instance==null)return;instance.pendingBoot=SystemClock.uptimeMillis()+700;if(instance.bootReady)instance.playBoot();}
    static void stopBoot(){if(instance==null)return;instance.pendingBoot=0;if(instance.bootStream!=0){instance.pool.stop(instance.bootStream);instance.bootStream=0;}}
    private void playBoot(){pendingBoot=0;SharedPreferences p=app.getSharedPreferences("cosma",0);if(!p.getBoolean("boot_sound",true))return;float v=p.getInt("boot_volume",45)/100f;bootStream=pool.play(boot,v,v,1,0,1);}
    private void tap(){SharedPreferences p=app.getSharedPreferences("cosma",0);if(!touchReady||!p.getBoolean("touch_sounds",true)||SystemClock.uptimeMillis()-lastTouch<65)return;lastTouch=SystemClock.uptimeMillis();float v=p.getInt("touch_volume",45)/100f;pool.play(touch,v,v,1,0,1);}
    private static boolean ui(Activity a){String n=a.getClass().getName();return n.startsWith("org.touchhle.android.")&&!n.equals("org.touchhle.android.MainActivity")&&!n.equals("org.touchhle.android.PocketLaunchActivity")&&!n.equals("org.touchhle.android.PocketQemuActivity");}
    private static View target(View v,int x,int y){if(v.getVisibility()!=View.VISIBLE||!v.isEnabled())return null;Rect r=new Rect();if(!v.getGlobalVisibleRect(r)||!r.contains(x,y))return null;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=g.getChildCount()-1;i>=0;i--){View found=target(g.getChildAt(i),x,y);if(found!=null)return found;}}return v.isClickable()?v:null;}
    public void onActivityResumed(Activity a){if(!ui(a))return;foreground=new WeakReference<>(a);Window w=a.getWindow();if(w.getCallback() instanceof TouchCallback)return;w.setCallback(new TouchCallback(w.getCallback(),a));}
    private final class TouchCallback extends androidx.appcompat.view.WindowCallbackWrapper {
        final Activity activity;View down;float x,y;long time;
        TouchCallback(Window.Callback cb,Activity a){super(cb);activity=a;}
        @Override public boolean dispatchTouchEvent(MotionEvent e){int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){x=e.getRawX();y=e.getRawY();time=e.getEventTime();down=target(activity.getWindow().getDecorView(),(int)x,(int)y);}else if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){down=null;}else if(action==MotionEvent.ACTION_UP){View up=target(activity.getWindow().getDecorView(),(int)e.getRawX(),(int)e.getRawY());float slop=PocketUi.dp(activity,12);if(down!=null&&up==down&&e.getEventTime()-time<600&&Math.hypot(e.getRawX()-x,e.getRawY()-y)<slop)tap();down=null;}return super.dispatchTouchEvent(e);}
    }
    public void onActivityPaused(Activity a){if(foreground.get()==a){foreground.clear();stopBoot();}}
    public void onActivityCreated(Activity a,Bundle b){}public void onActivityStarted(Activity a){}public void onActivityStopped(Activity a){}public void onActivitySaveInstanceState(Activity a,Bundle b){}public void onActivityDestroyed(Activity a){}
}
