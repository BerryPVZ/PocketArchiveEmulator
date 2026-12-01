/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import java.io.*;
import java.util.*;
/** Separate APK launcher: never constructs Cosma's catalog or app picker. */
final class CosmaWrapperRuntime {
    private static final Object LOCK=new Object();
    static boolean startIfEmbedded(Activity activity){
        Properties config=new Properties();try(InputStream in=activity.getAssets().open("cosma/wrapper.properties")){config.load(in);}catch(FileNotFoundException e){return false;}catch(IOException e){error(activity,"Cannot read wrapper configuration: "+e.getMessage());return true;}
        LinearLayout box=new LinearLayout(activity);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER);box.setPadding(24,24,24,24);box.setBackgroundColor(0xff0b1020);TextView label=new TextView(activity);label.setTextColor(0xffedf1ff);label.setTextSize(20);label.setText("Starting "+config.getProperty("name","app")+"…");box.addView(label);box.addView(new ProgressBar(activity));activity.setContentView(box);
        new Thread(()->{
            try{
                String hash=config.getProperty("ipa.sha256","");if(!hash.matches("[0-9a-f]{64}"))throw new IOException("Invalid embedded app identity");
                File target=new File(CosmaFiles.directory(activity),"wrapped-"+hash+".ipa");
                synchronized(LOCK){if(!target.isFile()){
                    File part=new File(target.getPath()+".part");try{try(InputStream in=activity.getAssets().open("cosma/embedded.ipa");FileOutputStream out=new FileOutputStream(part)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.getFD().sync();}if(!CosmaApkPackager.sha256(part,s->{}).equals(hash))throw new IOException("Embedded IPA integrity check failed");CosmaIpa.Info info=CosmaIpa.analyze(part);if(info.rejection()!=null)throw new IOException(info.rejection());if(!part.renameTo(target))throw new IOException("Cannot install embedded IPA");}finally{part.delete();}
                }
                }
                activity.runOnUiThread(()->{if(activity.isFinishing()||activity.isDestroyed())return;Intent launch=new Intent(activity,PocketLaunchActivity.class);launch.putExtra("cosma.ipa",target.getAbsolutePath());launch.putExtra("cosma.engine",CosmaEngines.valid(config.getProperty("engine")));launch.putExtra("cosma.wrapper",true);launch.putExtra("cosma.options",config.getProperty("options",""));activity.startActivity(launch);activity.finish();});
            }catch(Exception e){activity.runOnUiThread(()->error(activity,e.getMessage()));}
        },"cosma-wrapper-launch").start();return true;
    }
    private static void error(Activity a,String text){new AlertDialog.Builder(a).setTitle("Cannot launch wrapped app").setMessage(text).setPositiveButton("Close",(d,w)->a.finish()).setCancelable(false).show();}
}
