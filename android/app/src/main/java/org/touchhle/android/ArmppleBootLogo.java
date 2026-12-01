/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;

/** Brief local vector-logo reveal. Tap to skip; no network or persistent splash task. */
final class ArmppleBootLogo extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Runnable dismiss=this::close;
    private final Drawable logo;private ValueAnimator animator;private float progress;private boolean closing;
    ArmppleBootLogo(Context c){super(c);logo=c.getDrawable(R.drawable.cosma_icon);setBackgroundColor(PocketUi.BG);setContentDescription("ARMpple iOS opening logo. Tap to skip.");setClickable(true);setFocusable(true);setOnClickListener(v->close());}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();ArmppleSounds.boot(getContext());if(!PocketUi.motion(getContext())){postDelayed(dismiss,120);return;}animator=ValueAnimator.ofFloat(0,1);animator.setDuration(1100);animator.addUpdateListener(a->{progress=(float)a.getAnimatedValue();setAlpha(progress<.74f?1:Math.max(0,(1-progress)/.26f));invalidate();});animator.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){close();}});animator.start();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float d=getResources().getDisplayMetrics().density,cx=getWidth()/2f,cy=getHeight()/2f-30*d;float size=108*d;float enter=Math.min(1,progress/.4f);float scale=.90f+.1f*(1-(float)Math.pow(1-enter,3));
        paint.setShader(new RadialGradient(cx,cy,size*1.8f,new int[]{0x55377ad6,0x00050914},null,Shader.TileMode.CLAMP));c.drawCircle(cx,cy,size*1.8f,paint);paint.setShader(null);
        c.save();c.scale(scale,scale,cx,cy);RectF box=new RectF(cx-size/2,cy-size/2,cx+size/2,cy+size/2);logo.setBounds((int)box.left,(int)box.top,(int)box.right,(int)box.bottom);logo.draw(c);
        Path clip=new Path();clip.addRoundRect(box,8*d,8*d,Path.Direction.CW);c.save();c.clipPath(clip);float x=box.left-size+progress*size*3;paint.setShader(new LinearGradient(x-size*.2f,box.top,x+size*.35f,box.bottom,new int[]{0x00ffffff,0xaaffffff,0x00ffffff},null,Shader.TileMode.CLAMP));c.drawRect(box,paint);paint.setShader(null);c.restore();paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(d);paint.setColor(0x99c7ecff);c.drawRoundRect(box,8*d,8*d,paint);paint.setStyle(Paint.Style.FILL);c.restore();
        paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(27*d);paint.setColor(PocketUi.INK);paint.setShadowLayer(2*d,0,d,0xff000000);c.drawText("ARMpple iOS",cx,cy+size/2+48*d,paint);paint.clearShadowLayer();paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));paint.setTextSize(13*d);paint.setColor(PocketUi.MUTED);c.drawText("YOUR MOBILE ARCHIVE",cx,cy+size/2+74*d,paint);
    }
    private void close(){if(closing)return;closing=true;ArmppleSounds.stopBoot();if(animator!=null)animator.cancel();removeCallbacks(dismiss);if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(this);}
    @Override protected void onDetachedFromWindow(){removeCallbacks(dismiss);ArmppleSounds.stopBoot();closing=true;if(animator!=null)animator.cancel();super.onDetachedFromWindow();}
}
