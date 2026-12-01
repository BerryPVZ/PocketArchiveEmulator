/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.os.*;
/** Visible background transfers while Android permits a data-sync service. */
public final class PocketDownloadService extends Service {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){PocketTransferQueue q=PocketDownloads.get(PocketDownloadService.this).queue;if(q.activeCount()==0){stopForeground(true);stopSelf();return;}((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(41,notification(q));handler.postDelayed(this,1000);}};
    private Notification notification(PocketTransferQueue q){
        Intent i=new Intent(this,PocketDownloadsActivity.class);PendingIntent open=PendingIntent.getActivity(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"downloads"):new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("ARMpple iOS downloads").setContentText(q.runningCount()+" running · "+q.activeCount()+" active").setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).build();
    }
    @Override public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26)((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("downloads","Downloads",NotificationManager.IMPORTANCE_LOW));startForeground(41,notification(PocketDownloads.get(this).queue));}
    @Override public int onStartCommand(Intent i,int flags,int id){handler.removeCallbacks(tick);handler.post(tick);return START_NOT_STICKY;}
    @Override public void onTimeout(int startId,int fgsType){PocketDownloads.get(this).queue.cancelAll();stopSelf();}
    @Override public void onDestroy(){handler.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
