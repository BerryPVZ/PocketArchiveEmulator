/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.touchhle.android;
import android.app.*;
import android.os.*;
import android.graphics.*;
import android.media.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.channels.*;

/** One native VM per fresh :qemu process. Never shares SDL's process/globals. */
public final class PocketQemuActivity extends Activity {
    private static native int run(String[] argv);
    private static native long draw(Bitmap target);
    private static native int touch(int id,int phase,double x,double y,long nanos);
    private static native void control(int action,boolean down);
    private static native boolean ready();
    private static native long audioStart();
    private static native int audioRead(long generation,byte[] data);
    private volatile boolean ended,background;private boolean loaded,closing,started;
    private RandomAccessFile guard;private FileLock lease;private TextView status;private Panel panel;
    private final Handler handler=new Handler(Looper.getMainLooper());
    @Override public void onCreate(Bundle saved){super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);PocketUi.screen(this);
        LinearLayout body=new LinearLayout(this);body.setOrientation(1);body.setBackgroundColor(Color.BLACK);setContentView(body);status=new TextView(this);status.setTextColor(Color.WHITE);status.setText("Starting experimental iPod…");body.addView(status);panel=new Panel();body.addView(panel,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout buttons=new LinearLayout(this);body.addView(buttons);for(int i=0;i<2;i++){final int action=i;Button b=new Button(this);b.setText(i==0?"Home":"Power");buttons.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnTouchListener((v,event)->{if(!loaded)return true;int a=event.getActionMasked();if(a==MotionEvent.ACTION_DOWN)control(action,true);else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)control(action,false);return true;});}
        Button stop=new Button(this);stop.setText("Stop");buttons.addView(stop,new LinearLayout.LayoutParams(0,-2,1));stop.setOnClickListener(v->confirmStop());
        new Thread(()->{try{
            String id=getIntent().getStringExtra("device");if(id==null||!id.matches("[0-9a-f-]{36}"))throw new IOException("Invalid device");File device=new File(getFilesDir(),"qemu-devices/"+id);guard=new RandomAccessFile(new File(device,"session.lock"),"rw");lease=guard.getChannel().tryLock();if(lease==null)throw new IOException("This device is already running");String[] argv=PocketQemuDevice.arguments(device);
            File runtime=new File(getFilesDir(),"qemu-runtime");runtime.mkdirs();File cpp=new File(runtime,"libc++_shared.so");File temp=new File(runtime,"libc++.tmp");try(InputStream in=getAssets().open("cosma/qemu/libc++_shared.so");OutputStream out=new FileOutputStream(temp)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}if(!temp.renameTo(cpp))throw new IOException("Cannot prepare QEMU runtime");
            System.load(cpp.getAbsolutePath());System.loadLibrary("qemu-arm");System.loadLibrary("pocket_qemu");loaded=true;started=true;
            runOnUiThread(()->handler.post(tick));int code=run(argv);ended=true;runOnUiThread(()->{status.setText("Device stopped ("+code+"). See the last boot log in setup.");if(closing)finishWorker();});
        }catch(Throwable e){ended=true;runOnUiThread(()->{status.setText("QEMU could not start: "+e.getMessage());new AlertDialog.Builder(this).setTitle("Experimental device").setMessage(e.toString()).setPositiveButton("Close",(d,w)->finishWorker()).show();});}finally{try{if(lease!=null)lease.release();if(guard!=null)guard.close();}catch(IOException ignored){}}},"qemu-worker").start();
    }
    boolean audioStarted;
    private final Runnable tick=new Runnable(){public void run(){if(ended||isDestroyed())return;if(ready()){
        if(!audioStarted){audioStarted=true;startAudio();}
        if(background)control(2,false);
        status.setText(background?"Paused in background":"Experimental iPod touch 2G · Home / Power below");
        if(!background){long dimensions=draw(panel.bitmap);if(dimensions>0){int w=(int)(dimensions>>>32),h=(int)dimensions;if(w>0&&h>0&&(long)w*h<=16777216){panel.bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);}}if(dimensions!=0)panel.invalidate();}
    }handler.postDelayed(this,33);}};
    void startAudio(){new Thread(()->{AudioTrack track=null;try{int size=Math.max(32768,AudioTrack.getMinBufferSize(44100,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT));track=new AudioTrack(AudioManager.STREAM_MUSIC,44100,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT,size,AudioTrack.MODE_STREAM);long generation=audioStart();byte[] b=new byte[16384];track.play();while(!ended){int n=audioRead(generation,b);if(n>0&&!background)track.write(b,0,n);else Thread.sleep(10);}}catch(Exception ignored){}finally{if(track!=null){track.stop();track.release();}}},"qemu-audio").start();}
    @Override protected void onPause(){background=true;if(loaded)control(2,false);super.onPause();}
    @Override protected void onResume(){super.onResume();background=false;if(loaded)control(3,false);}
    @Override public void onBackPressed(){confirmStop();}
    void confirmStop(){if(ended){finishWorker();return;}new AlertDialog.Builder(this).setTitle("Stop device?").setMessage("Shut down iOS first using the Power button to preserve its filesystem, then stop the emulator.").setPositiveButton("Stop emulator",(d,w)->{closing=true;if(loaded)control(4,false);handler.postDelayed(()->{if(ended)finishWorker();else new AlertDialog.Builder(this).setTitle("Device is still stopping").setMessage("Force close can lose recent guest writes.").setPositiveButton("Force close",(dd,ww)->finishWorker()).setNegativeButton("Keep waiting",null).show();},5000);}).setNegativeButton("Keep running",null).show();}
    void finishWorker(){ended=true;handler.removeCallbacksAndMessages(null);finish();android.os.Process.killProcess(android.os.Process.myPid());}
    @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);if(loaded&&!ended)control(4,false);super.onDestroy();if(started)android.os.Process.killProcess(android.os.Process.myPid());}
    final class Panel extends View {
        Bitmap bitmap=Bitmap.createBitmap(320,480,Bitmap.Config.ARGB_8888);RectF area=new RectF();Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);boolean active;int pointer;
        Panel(){super(PocketQemuActivity.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=Math.min(getWidth()/(float)bitmap.getWidth(),getHeight()/(float)bitmap.getHeight());float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;area.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);c.drawBitmap(bitmap,null,area,paint);}
        @Override public boolean onTouchEvent(MotionEvent e){if(!loaded||!ready()||area.width()==0)return true;int action=e.getActionMasked();if(action==MotionEvent.ACTION_DOWN){if(!area.contains(e.getX(),e.getY()))return true;pointer=e.getPointerId(0);active=true;}if(action==MotionEvent.ACTION_CANCEL){control(5,false);active=false;return true;}if(!active)return true;int index=e.findPointerIndex(pointer);if(index<0)return true;int phase=action==MotionEvent.ACTION_DOWN?0:(action==MotionEvent.ACTION_UP||(action==MotionEvent.ACTION_POINTER_UP&&e.getPointerId(e.getActionIndex())==pointer))?2:1;
            int result=touch(pointer,phase,Math.max(0,Math.min(1,(e.getX(index)-area.left)/area.width())),Math.max(0,Math.min(1,(e.getY(index)-area.top)/area.height())),System.nanoTime());if(result<0){control(5,false);active=false;}if(phase==2)active=false;return true;}
    }
}
