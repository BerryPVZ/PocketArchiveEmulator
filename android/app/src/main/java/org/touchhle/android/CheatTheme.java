/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;import android.content.*;import android.graphics.*;import android.view.*;import android.widget.*;
final class CheatTheme {
    static void show(Activity a){
        LinearLayout box=new LinearLayout(a);box.setOrientation(1);box.setPadding(30,20,30,20);
        TextView label=new TextView(a);label.setText("Choose any hue on the color wheel");box.addView(label);
        final int[] hue={a.getSharedPreferences("cosma",0).getInt("theme_hue",205)};
        View wheel=new View(a){
            final Paint p=new Paint(3);
            @Override protected void onDraw(Canvas c){
                float r=Math.min(getWidth(),getHeight())*.45f,cx=getWidth()/2f,cy=getHeight()/2f;
                int[] colors=new int[13];for(int i=0;i<13;i++)colors[i]=Color.HSVToColor(new float[]{i*30,.75f,1});
                p.setShader(new SweepGradient(cx,cy,colors,null));c.drawCircle(cx,cy,r,p);p.setShader(null);
                p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(4);
                double angle=Math.toRadians(hue[0]);c.drawCircle(cx+(float)Math.cos(angle)*r*.8f,cy+(float)Math.sin(angle)*r*.8f,10,p);p.setStyle(Paint.Style.FILL);
            }
            @Override public boolean onTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN||e.getActionMasked()==MotionEvent.ACTION_MOVE){
                    hue[0]=((int)Math.toDegrees(Math.atan2(e.getY()-getHeight()/2f,e.getX()-getWidth()/2f))+360)%360;invalidate();return true;
                }return true;
            }
        };wheel.setContentDescription("Theme hue wheel");box.addView(wheel,new LinearLayout.LayoutParams(-1,PocketUi.dp(a,230)));
        SeekBar slider=new SeekBar(a);slider.setMax(359);slider.setProgress(hue[0]);slider.setContentDescription("Theme hue");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int v,boolean user){if(user){hue[0]=v;wheel.invalidate();}}});box.addView(slider);
        new AlertDialog.Builder(a).setTitle("ARMpple iOS colors").setView(box).setPositiveButton("Apply",(d,w)->{a.getSharedPreferences("cosma",0).edit().putInt("theme_hue",hue[0]).apply();a.recreate();}).setNegativeButton("Cancel",null).show();
    }
}
