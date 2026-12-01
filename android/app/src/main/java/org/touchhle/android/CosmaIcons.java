/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.util.LruCache;
import android.widget.TextView;
import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** Optional artwork: catalog and launch never depend on the icon network. */
final class CosmaIcons {
    private static final LruCache<String,Bitmap> memory=new LruCache<String,Bitmap>(4*1024*1024){
        protected int sizeOf(String key,Bitmap b){return b.getByteCount();}
    };
    private static final ThreadPoolExecutor pool=new ThreadPoolExecutor(2,2,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(40),new ThreadPoolExecutor.DiscardOldestPolicy());
    static void show(Context context,long id,String revision,TextView view){
        final String key=revision+":"+id;view.setTag(key);Bitmap cached=memory.get(key);
        if(cached!=null){apply(view,key,cached);return;}
        Context app=context.getApplicationContext();
        pool.execute(()->{
            try{
                File dir=new File(app.getCacheDir(),"cosma-icons-"+revision);dir.mkdirs();File f=new File(dir,id+".jpg");
                byte[] data;
                if(f.exists()) {try(InputStream in=new FileInputStream(f)){data=read(in);}}
                else{
                    HttpURLConnection conn=(HttpURLConnection)new URL("https://raw.githubusercontent.com/BerryPVZ/LegStore/"+revision+"/data/"+(id/1000)+"/"+id+".jpg").openConnection();
                    conn.setConnectTimeout(7000);conn.setReadTimeout(7000);
                    try{if(conn.getResponseCode()!=200)return;try(InputStream in=conn.getInputStream()){data=read(in);}}finally{conn.disconnect();}
                    // Bounded cache. Deleting cached art never touches imported apps.
                    File[] old=dir.listFiles();if(old!=null&&old.length>300){java.util.Arrays.sort(old,(a,b)->Long.compare(a.lastModified(),b.lastModified()));for(int i=0;i<old.length-250;i++)old[i].delete();}
                    File part=File.createTempFile("icon-",".part",dir);try{try(OutputStream out=new FileOutputStream(part)){out.write(data);}part.renameTo(f);}finally{part.delete();}
                }
                BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(data,0,data.length,options);
                if(options.outWidth<1||options.outHeight<1)return;
                options.inJustDecodeBounds=false;options.inSampleSize=1;while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>256)options.inSampleSize*=2;
                Bitmap b=BitmapFactory.decodeByteArray(data,0,data.length,options);if(b==null)return;memory.put(key,b);view.post(()->apply(view,key,b));
            }catch(Exception ignored){/* Keep the visible initial fallback. */}
        });
    }
    private static byte[] read(InputStream in)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>2*1024*1024)throw new IOException("Icon too large");out.write(b,0,n);}return out.toByteArray();}
    private static void apply(TextView v,String key,Bitmap b){if(key.equals(v.getTag())){v.setText("");v.setBackground(new BitmapDrawable(v.getResources(),b));}}
}
