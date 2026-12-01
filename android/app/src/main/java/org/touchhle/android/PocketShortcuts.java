/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.Build;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
/** User-requested pinned IPA shortcuts, with original app metadata and artwork. */
final class PocketShortcuts {
    static void pin(Activity activity,File app){
        if(Build.VERSION.SDK_INT<26){Toast.makeText(activity,"Adding home-screen shortcuts requires Android 8 or newer.",Toast.LENGTH_LONG).show();return;}
        ShortcutManager manager=activity.getSystemService(ShortcutManager.class);
        if(manager==null||!manager.isRequestPinShortcutSupported()){
            Toast.makeText(activity,"Your home-screen launcher does not support adding shortcuts from this app.",Toast.LENGTH_LONG).show();return;
        }
        ProgressDialog loading=ProgressDialog.show(activity,"Add to home screen","Reading app name and icon…",true,true);
        new Thread(()->{
            try {
                File file=PocketShortcutTarget.resolve(CosmaFiles.directory(activity),app.getName());
                PocketLibrary.Entry entry=PocketLibrary.load(file);
                String name=entry.name==null||entry.name.trim().isEmpty()?file.getName():entry.name;
                StringBuilder id=new StringBuilder("ipa:");
                for(byte b:MessageDigest.getInstance("SHA-256").digest(file.getName().getBytes(StandardCharsets.UTF_8)))id.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                activity.runOnUiThread(()->{
                    if(activity.isFinishing()||activity.isDestroyed()||!loading.isShowing())return;loading.dismiss();
                    try {
                        PocketShortcutTarget.resolve(CosmaFiles.directory(activity),file.getName());
                        int size=Math.max(48,Math.min(192,manager.getIconMaxWidth()));
                        Bitmap bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(bitmap);
                        if(entry.icon!=null){Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);canvas.drawBitmap(entry.icon,null,new Rect(0,0,size,size),paint);}
                        else{Drawable fallback=activity.getDrawable(R.drawable.cosma_icon);fallback.setBounds(0,0,size,size);fallback.draw(canvas);}
                        Uri uri=new Uri.Builder().scheme("armpple").authority("installed").appendPath(file.getName()).build();
                        Intent launch=new Intent(activity,PocketShortcutActivity.class).setAction(Intent.ACTION_VIEW).setData(uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ShortcutInfo shortcut=new ShortcutInfo.Builder(activity,id.toString()).setShortLabel(name).setLongLabel(name)
                                .setIcon(Icon.createWithBitmap(bitmap)).setIntent(launch).build();
                        boolean requested=manager.requestPinShortcut(shortcut,null);
                        Toast.makeText(activity,requested?"Confirm with your launcher to add the shortcut.":"Your launcher could not add this shortcut.",Toast.LENGTH_LONG).show();
                    }catch(Exception e){Toast.makeText(activity,"Could not add shortcut: "+e.getMessage(),Toast.LENGTH_LONG).show();}
                });
            }catch(Exception e){activity.runOnUiThread(()->{if(activity.isFinishing()||activity.isDestroyed()||!loading.isShowing())return;loading.dismiss();Toast.makeText(activity,e.getMessage(),Toast.LENGTH_LONG).show();});}
        },"ipa-shortcut").start();
    }
}
