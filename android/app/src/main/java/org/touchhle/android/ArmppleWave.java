/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.Context;
import android.widget.FrameLayout;
import android.view.View;
/** ARMFlash's spline-displaced mesh, with a GLES2/reduced-motion fallback. */
final class ArmppleWave extends FrameLayout {
    private final ArmppleWaveFallback fallback;
    private ArmppleXmbView primary;
    private boolean ready,resumed;
    ArmppleWave(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);fallback=new ArmppleWaveFallback(c);addView(fallback,new LayoutParams(-1,-1));
        if(PocketUi.motion(c)&&c.getSharedPreferences("cosma",0).getBoolean("wave_enabled",true)){
            primary=new ArmppleXmbView(c);addView(primary,new LayoutParams(-1,-1));
            primary.setOnGlStatus(ok->{if(isAttachedToWindow()&&ready!=ok){ready=ok;if(ok){if(resumed)fallback.onPause();fallback.setVisibility(View.GONE);}else{fallback.setVisibility(View.VISIBLE);if(resumed)fallback.onResume();}}return kotlin.Unit.INSTANCE;});
        }
    }
    void onResume(){resumed=true;if(primary!=null)primary.setRenderActive(true);if(!ready)fallback.onResume();}
    void onPause(){resumed=false;if(primary!=null)primary.setRenderActive(false);if(!ready)fallback.onPause();}
}
