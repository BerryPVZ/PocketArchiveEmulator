/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import java.io.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;
import com.android.apksig.ApkSigner;

/** Android and host-JVM compatible packaging implementation, shared by tests. */
final class CosmaApkPackager {
    interface Progress {void update(String message) throws IOException;}
    static void build(File template,File ipa,File output,String oldPackage,int iconId,String iconPath,String engine,PrivateKey key,X509Certificate certificate,Progress progress)throws Exception{
        build(template,ipa,output,oldPackage,iconId,iconPath,engine,"",key,certificate,progress);
    }
    static void build(File template,File ipa,File output,String oldPackage,int iconId,String iconPath,String engine,String options,PrivateKey key,X509Certificate certificate,Progress progress)throws Exception{
        CosmaIpa.Info info=CosmaIpa.analyze(ipa);if(info.rejection()!=null)throw new IOException(info.rejection());
        engine=CosmaEngines.valid(engine);String packageName=info.packageName(engine);
        File unsigned=new File(output.getParentFile(),output.getName()+".unsigned");
        try{
            Properties metadata=new Properties();metadata.setProperty("engine",engine);metadata.setProperty("options",PocketEngineOptions.parse(options,engine).encode(engine));metadata.setProperty("name",info.name);metadata.setProperty("version",info.version);metadata.setProperty("package",packageName);metadata.setProperty("ipa.sha256",sha256(ipa,progress));
            ByteArrayOutputStream config=new ByteArrayOutputStream();metadata.store(config,"ARMpple iOS standalone HLE wrapper");
            try(ZipFile source=new ZipFile(template);CountedOutputStream counted=new CountedOutputStream(new FileOutputStream(unsigned));ZipOutputStream out=new ZipOutputStream(counted)){
                String selected="lib"+CosmaEngines.library(engine)+".so";
                if(source.getEntry("lib/arm64-v8a/"+selected)==null)throw new IOException("Selected engine is missing from this ARMpple iOS build");
                if(source.getEntry(iconPath)==null)throw new IOException("Wrapper icon template is missing");
                Enumeration<? extends ZipEntry> entries=source.entries();
                while(entries.hasMoreElements()){
                    ZipEntry entry=entries.nextElement();String name=entry.getName();if(entry.isDirectory()||name.startsWith("META-INF/")||name.equals("assets/cosma/catalog.db")||name.equals("assets/cosma/wrapper.properties")||name.equals("assets/cosma/embedded.ipa"))continue;
                    if(name.startsWith("lib/")&&name.substring(name.lastIndexOf('/')+1).startsWith("libtouchHLE")&&!name.endsWith('/'+selected))continue;
                    if(name.startsWith("lib/")&&!name.endsWith("/"+selected)&&
                        !java.util.Arrays.asList("libSDL2.so","libc++_shared.so","libEGL_angle.so","libGLESv1_CM_angle.so",
                            "libGLESv2_angle.so","libfeature_support_angle.so").contains(name.substring(name.lastIndexOf('/')+1)))continue;
                    if(name.startsWith("assets/guest-tools/")||name.startsWith("assets/providers/")||
                        name.startsWith("assets/bada_libs/")||name.startsWith("assets/notices/")||
                        name.equals("assets/firmware-catalog.json"))continue;
                    if(name.startsWith("assets/cosma/qemu/")||name.endsWith("/libqemu-arm.so")||name.endsWith("/libpocket_qemu.so")||name.endsWith("/libqemu_cxx.so"))continue;
                    if(name.startsWith("assets/cosma/engines/")&&!name.startsWith("assets/cosma/engines/"+engine+"/"))continue;
                    progress.update("Packaging "+info.name);
                    if(name.equals("AndroidManifest.xml")){byte[] xml;try(InputStream in=source.getInputStream(entry)){xml=CosmaIpa.read(in,4*1024*1024);}byte[] edited=CosmaManifest.rewrite(xml,oldPackage,packageName,info.name,info.version,info.androidVersionCode,iconId);bytes(out,counted,name,edited,true);}
                    else if(name.equals(iconPath)&&info.icon!=null)bytes(out,counted,name,info.icon,false);
                    else{boolean stored=name.equals("resources.arsc")||name.endsWith(".so");ZipEntry copy=new ZipEntry(name);copy.setTime(0);if(stored){copy.setMethod(ZipEntry.STORED);copy.setSize(entry.getSize());copy.setCrc(entry.getCrc());align(copy,counted.count);}out.putNextEntry(copy);try(InputStream in=source.getInputStream(entry)){copy(in,out,progress,"Copying runtime");}out.closeEntry();}
                }
                bytes(out,counted,"assets/cosma/wrapper.properties",config.toByteArray(),false);
                progress.update("Embedding IPA…");ZipEntry embedded=new ZipEntry("assets/cosma/embedded.ipa");out.putNextEntry(embedded);try(InputStream in=new FileInputStream(ipa)){copy(in,out,progress,"Embedding IPA…");}out.closeEntry();
            }
            progress.update("Signing APK…");ApkSigner.SignerConfig signer=new ApkSigner.SignerConfig.Builder("COSMA",key,Collections.singletonList(certificate)).build();
            new ApkSigner.Builder(Collections.singletonList(signer)).setInputApk(unsigned).setOutputApk(output).setMinSdkVersion(21).setV1SigningEnabled(true).setV2SigningEnabled(true).setV3SigningEnabled(false).setV4SigningEnabled(false).setOtherSignersSignaturesPreserved(false).build().sign();
            progress.update("APK ready");
        }catch(Exception e){output.delete();throw e;}finally{unsigned.delete();}
    }
    static String sha256(File file,Progress progress)throws Exception{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){md.update(b,0,n);progress.update("Checking IPA…");}}StringBuilder out=new StringBuilder();for(byte b:md.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    private static void copy(InputStream in,OutputStream out,Progress progress,String text)throws IOException{byte[] b=new byte[65536];int n;long at=0;while((n=in.read(b))!=-1){out.write(b,0,n);at+=n;if(at%(4*1024*1024)<65536)progress.update(text+" "+(at/(1024*1024))+" MB");}}
    private static void bytes(ZipOutputStream out,CountedOutputStream counted,String name,byte[] b,boolean stored)throws IOException{ZipEntry e=new ZipEntry(name);e.setTime(0);if(stored){CRC32 crc=new CRC32();crc.update(b);e.setMethod(ZipEntry.STORED);e.setSize(b.length);e.setCrc(crc.getValue());align(e,counted.count);}out.putNextEntry(e);out.write(b);out.closeEntry();}
    private static void align(ZipEntry e,long offset)throws IOException{
        // A fixed DOS-compatible timestamp avoids ZipOutputStream adding a UT
        // timestamp extra field after calculating this alignment padding.
        e.setTime(315532800000L);
        int padding=(int)((4-(offset+30+e.getName().getBytes("UTF-8").length)%4)%4);if(padding!=0){padding+=4;byte[] extra=new byte[padding];extra[0]=(byte)0xde;extra[1]=(byte)0xc0;extra[2]=(byte)(padding-4);e.setExtra(extra);}
    }
    private static final class CountedOutputStream extends FilterOutputStream{long count;CountedOutputStream(OutputStream out){super(out);}public void write(int b)throws IOException{out.write(b);count++;}public void write(byte[] b,int off,int len)throws IOException{out.write(b,off,len);count+=len;}}
}
