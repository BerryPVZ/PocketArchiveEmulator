/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.Context;
import android.graphics.*;
import android.view.View;
/** Translucent waves; animation stops when detached or hidden. */
final class CheatWave extends View {
    final Paint paint=new Paint(3);final Path path=new Path();
    CheatWave(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==VISIBLE)invalidate();}
    @Override protected void onDraw(Canvas c){
        float t=PocketUi.motion(getContext())?android.os.SystemClock.uptimeMillis()/1300f:0;
        int hue=getContext().getSharedPreferences("cosma",0).getInt("theme_hue",205);
        for(int layer=0;layer<3;layer++){
            paint.setColor(Color.HSVToColor(60+layer*18,new float[]{hue,.65f,1}));
            path.reset();path.moveTo(0,getHeight());
            for(int x=0;x<=getWidth();x+=4)path.lineTo(x,getHeight()*.5f+(float)Math.sin(x/100f+t+layer)*getHeight()*.22f);
            path.lineTo(getWidth(),getHeight());path.close();c.drawPath(path,paint);
        }
        if(isAttachedToWindow()&&getWindowVisibility()==VISIBLE&&PocketUi.motion(getContext()))postInvalidateOnAnimation();
    }
}
