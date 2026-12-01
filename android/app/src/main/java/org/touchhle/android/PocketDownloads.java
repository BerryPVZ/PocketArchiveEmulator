/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.*;
import android.os.Build;
import org.json.*;
import java.io.*;
import java.util.*;

/** Application-owned queue. History is retained; interrupted jobs require retry. */
final class PocketDownloads {
    private static PocketDownloads instance;
    final PocketTransferQueue queue;
    private final Context app;
    static synchronized PocketDownloads get(Context c){if(instance==null)instance=new PocketDownloads(c.getApplicationContext());return instance;}
    private PocketDownloads(Context context){app=context;List<PocketTransferQueue.Job> restored=new ArrayList<>();
        try{JSONArray data=new JSONArray(app.getSharedPreferences("pocket-downloads",0).getString("history","[]"));for(int i=0;i<data.length();i++){JSONObject o=data.getJSONObject(i);PocketTransferQueue.Job j=new PocketTransferQueue.Job(o.getString("id"),o.getString("title"),o.getString("url"));j.state=PocketTransferQueue.State.valueOf(o.getString("state"));j.done=o.optLong("done");j.total=o.optLong("total",-1);j.path=o.optString("path");j.error=o.optString("error");restored.add(j);}}catch(Exception ignored){}
        queue=new PocketTransferQueue(app.getSharedPreferences("pocket-downloads",0).getInt("workers",3),restored,this::run,this::persist);persist();
    }
    PocketTransferQueue.Job enqueue(String title,String url){PocketTransferQueue.Job j=queue.enqueue(title,url);startService();return j;}
    void retry(PocketTransferQueue.Job j){queue.retry(j);startService();}
    private void startService(){if(queue.activeCount()==0)return;try{Intent i=new Intent(app,PocketDownloadService.class);if(Build.VERSION.SDK_INT>=26)app.startForegroundService(i);else app.startService(i);}catch(RuntimeException e){/* Foreground screen can still monitor jobs if Android disallows service start. */}}
    private String run(PocketTransferQueue.Job job)throws Exception{
        File dir=CosmaFiles.directory(app);File staging=new File(dir,".download-parts");if(!staging.isDirectory()&&!staging.mkdirs()&&!staging.isDirectory())throw new IOException("Cannot create download staging directory");File file=new File(staging,job.id+".ipa");
        try{
            PocketDownload.fetch(job.url,file,new PocketDownload.Progress(){
                public void update(long bytes,long total)throws IOException{if(job.cancelled)throw new IOException("Cancelled");job.done=bytes;job.total=total;}
                public void connection(java.net.HttpURLConnection connection)throws IOException{job.abort=connection::disconnect;if(job.cancelled)throw new IOException("Cancelled");}
            });
            if(job.cancelled)throw new IOException("Cancelled");job.state=PocketTransferQueue.State.CHECKING;CosmaFiles.validate(file);if(job.cancelled)throw new IOException("Cancelled");
            File target=new File(dir,CosmaFiles.safeName(job.id+" - "+job.title));
            if(!file.renameTo(target))throw new IOException("Cannot publish completed IPA");return target.getAbsolutePath();
        }finally{file.delete();new File(file.getPath()+".part").delete();job.abort=null;}
    }
    private void persist(){
        JSONArray data=new JSONArray();List<PocketTransferQueue.Job> jobs=queue.snapshot();int inactive=0;
        for(int i=jobs.size()-1;i>=0;i--){PocketTransferQueue.Job j=jobs.get(i);if(!j.active()&&inactive++>=150)continue;try{JSONObject o=new JSONObject();o.put("id",j.id);o.put("title",j.title);o.put("url",j.url);o.put("state",j.state.name());o.put("done",j.done);o.put("total",j.total);o.put("path",j.path);o.put("error",j.error);data.put(o);}catch(JSONException ignored){}}
        // Restore insertion order so the oldest queued job still starts first.
        JSONArray ordered=new JSONArray();for(int i=data.length()-1;i>=0;i--)ordered.put(data.opt(i));
        app.getSharedPreferences("pocket-downloads",0).edit().putString("history",ordered.toString()).putInt("workers",queue.limit()).apply();
    }
}
