/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.net.*;
/** HTTPS transfer with atomic publication and per-job cancellation hooks. */
final class PocketDownload {
    interface Progress {void update(long bytes,long total)throws IOException;default void connection(HttpURLConnection connection)throws IOException{}}
    static void fetch(String source,File destination,Progress progress)throws IOException{
        URL url=new URL(source);
        for(int redirects=0;redirects<8;redirects++){
            if(!"https".equals(url.getProtocol()))throw new IOException("Catalog downloads require HTTPS. Use Choose IPA for a file saved by your browser.");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","ARMpple iOS/1.1 (legacy mobile preservation)");
            try{progress.connection(c);progress.update(0,-1);int code=c.getResponseCode();if(code>=300&&code<400){String next=c.getHeaderField("Location");if(next==null)throw new IOException("Missing source redirect");url=new URL(url,next);continue;}if(code!=200)throw new IOException("Source returned HTTP "+code+". You can choose a locally saved IPA instead.");
                long size=-1;try{size=Long.parseLong(c.getHeaderField("Content-Length"));}catch(Exception ignored){}if(size>4L*1024*1024*1024)throw new IOException("IPA exceeds the 4 GB limit");try(InputStream in=c.getInputStream()){copy(in,destination,size,progress);}return;
            }finally{c.disconnect();}
        }throw new IOException("Too many source redirects");
    }
    static void copy(InputStream in,File destination,long expected,Progress progress)throws IOException{
        File part=new File(destination.getPath()+".part");try{
            try(FileOutputStream out=new FileOutputStream(part)){byte[] buffer=new byte[65536];long bytes=0;int n;while((n=in.read(buffer))!=-1){bytes+=n;if(bytes>4L*1024*1024*1024)throw new IOException("IPA exceeds the 4 GB limit");progress.update(bytes,expected);out.write(buffer,0,n);}if(expected>=0&&bytes!=expected)throw new IOException("Download incomplete; please retry");out.getFD().sync();}
            progress.update(part.length(),expected);
            if(!part.renameTo(destination))throw new IOException("Cannot save downloaded IPA");
        }finally{part.delete();}
    }
}
