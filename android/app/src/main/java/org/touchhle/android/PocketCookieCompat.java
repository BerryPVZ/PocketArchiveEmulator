/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

/** Verified BTC Free 1.0 guest fix, used only by the embedded Berry engine.
 * The source IPA is never modified. Unknown executables are never patched.
 */
final class PocketCookieCompat {
    static final String ORIGINAL="2516b8d5ac27f9230bae7da37b6fe10c856b84ff35939631a4301cac14472300";
    // FAT ARMv6 / ARMv7: GameManager isLaboratoryAllowed, isMaterialOwned:,
    // the menu-local Free check, and GameLayer's upgrade popup.
    // Preserve the global edition flag and stage-specific restrictions.
    private static final int[] OFFSETS={557800,563988,889296,546272,2444856,2449612,2692836,2436060};
    private static final String[] BEFORE={"80402de920209fe5","b0402de95c109fe5","423f03eb","f0402de9","80b547f2","b0b549f6","baf0feeb","f0b5"};
    private static final String[] AFTER={"0100a0e31eff2fe1","0100a0e31eff2fe1","0000a0e3","1eff2fe1","01207047","01207047","002000bf","7047"};
    static byte[] patch(byte[] executable)throws IOException {
        if(!hash(executable).equals(ORIGINAL))throw new IOException("No verified BTC Free patch for this executable");
        byte[] result=executable.clone();
        for(int i=0;i<OFFSETS.length;i++){
            byte[] before=hex(BEFORE[i]),after=hex(AFTER[i]);int offset=OFFSETS[i];
            if(!Arrays.equals(Arrays.copyOfRange(executable,offset,offset+before.length),before))throw new IOException("BTC Free patch byte check failed");
            System.arraycopy(after,0,result,offset,after.length);
        }
        return result;
    }
    static synchronized File prepare(File ipa,File cache,String engine)throws Exception {
        if(!"berry".equals(engine))return ipa;
        try(ZipFile zip=new ZipFile(ipa)){
            ZipEntry metadata=null;int apps=0;
            for(Enumeration<? extends ZipEntry> e=zip.entries();e.hasMoreElements();){ZipEntry entry=e.nextElement();if(entry.getName().matches("Payload/[^/]+\\.app/Info\\.plist")){metadata=entry;apps++;}}
            if(apps!=1)return ipa;
            Map<String,Object> info;
            try(InputStream in=zip.getInputStream(metadata)){info=CosmaPlist.parse(read(in,4*1024*1024));}
            if(!"hu.BV.BreakTheCookieFree".equals(info.get("CFBundleIdentifier")))return ipa;
            String executable=metadata.getName().substring(0,metadata.getName().length()-10)+"BreakTheCookieFree";
            if(!"BreakTheCookieFree".equals(info.get("CFBundleExecutable")))throw new IOException("Unknown BTC Free executable name");
            ZipEntry entry=zip.getEntry(executable);if(entry==null)throw new IOException("BTC Free executable missing");
            byte[] binary;try(InputStream in=zip.getInputStream(entry)){binary=read(in,8*1024*1024);}
            byte[] patched=patch(binary);
            if(!cache.isDirectory()&&!cache.mkdirs()&&!cache.isDirectory())throw new IOException("Cannot create compatibility cache");
            String key;try(InputStream in=new FileInputStream(ipa)){key=hash(in);}
            File target=new File(cache,"btc-free-v1-"+key+".ipa");
            if(target.isFile()){
                try(ZipFile existing=new ZipFile(target)){
                    ZipEntry exe=existing.getEntry(executable);
                    if(exe!=null)try(InputStream in=existing.getInputStream(exe)){if(hash(read(in,8*1024*1024)).equals(hash(patched)))return target;}
                }catch(IOException ignored){}
                if(!target.delete())throw new IOException("Cannot replace damaged compatibility cache");
            }
            File part=File.createTempFile("btc-free-",".part",cache);
            try{
                try(FileOutputStream output=new FileOutputStream(part);ZipOutputStream out=new ZipOutputStream(output)){
                    out.setLevel(0);Set<String> names=new HashSet<>();long expanded=0;int count=0;byte[] buffer=new byte[65536];
                    for(Enumeration<? extends ZipEntry> entries=zip.entries();entries.hasMoreElements();){
                        ZipEntry old=entries.nextElement();String name=old.getName();
                        if(++count>200000||!names.add(name)||name.startsWith("/")||name.contains("\\")||Arrays.asList(name.split("/")).contains(".."))throw new IOException("Unsafe IPA entry");
                        ZipEntry next=new ZipEntry(name);if(old.getTime()>=0)next.setTime(old.getTime());out.putNextEntry(next);
                        if(name.equals(executable)){out.write(patched);expanded+=patched.length;}
                        else if(!old.isDirectory())try(InputStream in=zip.getInputStream(old)){int n;while((n=in.read(buffer))!=-1){expanded+=n;if(expanded>8L*1024*1024*1024)throw new IOException("Expanded IPA exceeds compatibility limit");out.write(buffer,0,n);}}
                        out.closeEntry();
                    }
                    out.finish();output.getFD().sync();
                }
                if(!part.renameTo(target))throw new IOException("Cannot publish compatibility copy");
                // Only this named profile's old copies; do not touch other cache files.
                File[] old=cache.listFiles(f->f.getName().startsWith("btc-free-v1-")&&f.getName().endsWith(".ipa")&&!f.equals(target));
                if(old!=null)for(File f:old)f.delete();
                return target;
            }finally{part.delete();}
        }
    }
    private static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>max)throw new IOException("Entry too large");out.write(buffer,0,n);}return out.toByteArray();}
    static String hash(byte[] bytes)throws IOException{return hash(new ByteArrayInputStream(bytes));}
    private static String hash(InputStream in)throws IOException{try{MessageDigest d=MessageDigest.getInstance("SHA-256");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);StringBuilder s=new StringBuilder();for(byte v:d.digest())s.append(String.format(Locale.ROOT,"%02x",v&255));return s.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}}
    private static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
}
