/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.util.LruCache;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Local IPA metadata and icons; no artwork network needed for imported apps. */
final class PocketLibrary {
    static final class Entry {
        String name,version,bundle,architectures,problem,iconNote; Bitmap icon;
    }
    private static final LruCache<String,Entry> cache=new LruCache<String,Entry>(12*1024*1024){protected int sizeOf(String k,Entry e){return 1024+(e.icon==null?0:e.icon.getByteCount());}};
    private static final ThreadPoolExecutor WORK=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(100),new ThreadPoolExecutor.DiscardOldestPolicy());
    static String key(File f){return f.getAbsolutePath()+":"+f.length()+":"+f.lastModified();}
    static Entry peek(File f){return cache.get(key(f));}
    static Entry load(File f){
        String key=key(f);Entry e=cache.get(key);if(e!=null)return e;e=new Entry();e.name=f.getName().replaceFirst("(?i)\\.ipa$","");e.version="Unknown";e.bundle="";e.architectures="Unknown";
        try{CosmaIpa.Info i=CosmaIpa.analyze(f);e.name=i.name;e.version=i.version;e.bundle=i.bundle;e.architectures=android.text.TextUtils.join(", ",i.architectures)+(i.warning()==null?"":"\n"+i.warning());e.problem=i.rejection();e.iconNote=i.iconNote;
            if(i.icon!=null){BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(i.icon,0,i.icon.length,o);o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>192)o.inSampleSize*=2;o.inJustDecodeBounds=false;e.icon=BitmapFactory.decodeByteArray(i.icon,0,i.icon.length,o);}
        }catch(Exception ex){e.problem="Inspection failed: "+ex.getMessage();}cache.put(key,e);return e;
    }
    static String name(File f){Entry e=peek(f);return e==null?f.getName().replaceFirst("(?i)\\.ipa$",""):e.name;}
    static void bind(File file,TextView icon,TextView title,TextView detail,boolean favorite){
        String key=key(file);icon.setTag(key);Entry cached=peek(file);
        if(cached!=null){apply(key,cached,icon,title,detail,favorite,file.length());return;}
        WORK.execute(()->{Entry e=load(file);icon.post(()->apply(key,e,icon,title,detail,favorite,file.length()));});
    }
    private static void apply(String key,Entry e,TextView icon,TextView title,TextView detail,boolean favorite,long bytes){
        if(!key.equals(icon.getTag()))return;
        if(e.icon!=null){icon.setText("");icon.setBackground(new BitmapDrawable(icon.getResources(),e.icon));icon.setClipToOutline(true);}
        if(title!=null)title.setText((favorite?"★ ":"")+e.name);
        if(detail!=null)detail.setText("v"+e.version+" · "+size(bytes)+(e.problem==null?"\n"+e.architectures:"\n"+e.problem));
    }
    static String size(long n){return n>=1024L*1024*1024?String.format(Locale.US,"%.1f GB",n/(1024.0*1024*1024)):String.format(Locale.US,"%.1f MB",n/(1024.0*1024));}
    static String engine(Context c,File f){SharedPreferences p=c.getSharedPreferences("cosma",0);return CosmaEngines.valid(p.getString("engine:"+f.getName(),p.getString("engine","berry")));}
    static void launched(Context c,File f){c.getSharedPreferences("cosma",0).edit().putLong("played:"+f.getName(),System.currentTimeMillis()).apply();}
}
