/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Process-owned transfer state survives launcher rotation; partial files never become apps. */
final class CosmaFiles {
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();
    static volatile boolean busy, cancelled;
    static volatile String status = "";
    static volatile long done, total;
    static volatile int revision;
    private static volatile InputStream active;
    static File directory(Context c) throws IOException {
        File base=c.getExternalFilesDir(null);
        if(base==null) throw new IOException("App storage is unavailable");
        File dir=new File(base,"touchHLE_apps");
        if(!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("Cannot create app library");
        return dir;
    }
    static List<File> installed(Context c) throws IOException {
        File[] files=directory(c).listFiles(f->f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".ipa"));
        List<File> list=new ArrayList<>(); if(files!=null) Collections.addAll(list,files);
        Collections.sort(list,(a,b)->a.getName().compareToIgnoreCase(b.getName())); return list;
    }
    static String safeName(String name) {
        String clean=(name==null?"Imported app":name).replaceAll("[\\\\/\\p{Cntrl}:*?\"<>|]","_").trim();
        if(clean.isEmpty() || clean.equals(".") || clean.equals("..")) clean="Imported app";
        if(clean.toLowerCase(Locale.ROOT).endsWith(".ipa")) clean=clean.substring(0,clean.length()-4);
        if(clean.length()>100) clean=clean.substring(0,100);
        return clean+".ipa";
    }
    interface Source { InputStream open() throws Exception; }
    static synchronized void transfer(Context context, String name, Source source) {
        if(busy) return;
        Context app=context.getApplicationContext();
        busy=true; cancelled=false; done=0; total=-1; status="Preparing "+name;
        WORK.execute(()->{
            File part=null;
            try {
                File dir=directory(app);
                // Delete only our interrupted temporary transfers.
                File[] old=dir.listFiles(f->f.getName().startsWith(".cosma-")&&f.getName().endsWith(".part"));
                if(old!=null) for(File f:old) f.delete();
                part=File.createTempFile(".cosma-", ".part", dir);
                try(InputStream in=source.open(); FileOutputStream out=new FileOutputStream(part)) {
                    active=in; byte[] buffer=new byte[65536]; int n;
                    while((n=in.read(buffer))!=-1) {
                        if(cancelled) throw new IOException("Cancelled");
                        out.write(buffer,0,n); done+=n;
                        if(done > 4L*1024*1024*1024) throw new IOException("File exceeds the 4 GB import limit");
                        status="Importing "+name;
                    }
                    out.getFD().sync();
                } finally { active=null; }
                if(cancelled) throw new IOException("Cancelled");
                status="Checking IPA…";
                validate(part);
                if(cancelled) throw new IOException("Cancelled");
                String safe=safeName(name); File dest=new File(dir,safe); int suffix=2;
                while(dest.exists()) dest=new File(dir,safe.substring(0,safe.length()-4)+" ("+(suffix++)+").ipa");
                if(!part.renameTo(dest)) throw new IOException("Could not save app");
                status="Added "+dest.getName();
            } catch(Exception e) { status=cancelled?"Import cancelled":"Import failed: "+e.getMessage(); }
            finally { if(part!=null) part.delete(); busy=false; revision++; }
        });
    }
    static void importUri(Context c, Uri uri, String name) {
        final Context app=c.getApplicationContext();
        transfer(app,name,()->{ InputStream in=app.getContentResolver().openInputStream(uri); if(in==null) throw new IOException("Cannot read selected file"); return in; });
    }
    static InputStream openNetwork(String value) throws IOException {
        URL url=new URL(value);
        for(int redirects=0;redirects<8;redirects++) {
            if(!url.getProtocol().equals("https")) throw new IOException("Only HTTPS downloads are supported. Open source to use your browser.");
            HttpURLConnection conn=(HttpURLConnection)url.openConnection();
            conn.setConnectTimeout(20000); conn.setReadTimeout(30000); conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent","ARMpple iOS/1.0 (legacy mobile preservation)");
            int code=conn.getResponseCode();
            if(code>=300 && code<400) { String next=conn.getHeaderField("Location"); conn.disconnect(); if(next==null) throw new IOException("Missing redirect"); url=new URL(url,next); continue; }
            if(code!=200) { conn.disconnect(); throw new IOException("Source returned HTTP "+code); }
            try { total=Long.parseLong(conn.getHeaderField("Content-Length")); } catch(Exception ignored) { total=-1; }
            return new FilterInputStream(conn.getInputStream()) { public void close() throws IOException { try { super.close(); } finally { conn.disconnect(); } } };
        }
        throw new IOException("Too many redirects");
    }
    static void cancel() {
        cancelled=true;
        // Closing a socket can block: never do it on the Android UI thread.
        InputStream in=active;
        if(in!=null) new Thread(()->{try{in.close();}catch(IOException ignored){}},"cosma-cancel").start();
    }
    static void validate(File f) throws IOException {
        boolean found=false; long expanded=0; int count=0; Set<String> names=new HashSet<>();
        try(ZipFile zip=new ZipFile(f)) {
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement(); String name=e.getName();
                if(!names.add(name)&&!e.isDirectory())throw new IOException("Duplicate archive entry");
                if(++count>200000) throw new IOException("Archive has too many entries");
                if(name.startsWith("/") || name.contains("\\") || Arrays.asList(name.split("/")).contains("..")) throw new IOException("Unsafe archive path");
                if(e.getSize()>0) expanded+=e.getSize();
                if(expanded>8L*1024*1024*1024) throw new IOException("Expanded archive exceeds 8 GB");
                if(name.matches("Payload/[^/]+\\.app/Info\\.plist")) {
                    if(e.getSize()>4*1024*1024) throw new IOException("Invalid app metadata size");
                    // Check the entry can be decompressed, without extracting paths.
                    try(InputStream in=zip.getInputStream(e)) { byte[] b=new byte[4096]; int n, bytes=0; while((n=in.read(b))!=-1) { bytes+=n; if(bytes>4*1024*1024) throw new IOException("Invalid app metadata"); } if(bytes==0) throw new IOException("Empty app metadata"); }
                    found=true;
                }
            }
        }
        if(!found) throw new IOException("Not an IPA: missing Payload/*.app/Info.plist");
    }
}
