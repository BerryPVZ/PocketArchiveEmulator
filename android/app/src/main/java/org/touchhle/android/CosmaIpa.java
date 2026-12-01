/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** Reads the main app's actual Mach-O header, never guesses CPU from its name. */
final class CosmaIpa {
    static final class Info {
        String name,version,bundle,executable,minimumOS,iconNote="No standalone icon found; ARMpple iOS fallback will be used.";
        int androidVersionCode=1;byte[] icon;boolean has64,hasArm32,encrypted;
        final Set<String> architectures=new LinkedHashSet<>();
        String rejection(){if(!hasArm32)return "This IPA has no supported 32-bit ARM executable.";if(encrypted)return "The app executable is encrypted; this wrapper cannot run it.";return null;}
        String warning(){return has64&&hasArm32?"The 64-bit slice won’t run, but the 32-bit slice may work. Compatibility depends on the selected emulator.":null;}
        String packageName(String engine)throws Exception{byte[] digest=MessageDigest.getInstance("SHA-256").digest((bundle+"\n"+engine).getBytes("UTF-8"));StringBuilder s=new StringBuilder("org.cosma.wrapped.a");for(int i=0;i<10;i++)s.append(String.format(Locale.ROOT,"%02x",digest[i]&255));return s.toString();}
    }
    static byte[] read(InputStream in,int limit)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){if(out.size()+n>limit)throw new IOException("Entry exceeds inspection size limit");out.write(b,0,n);}return out.toByteArray();}
    static Info analyze(File ipa)throws Exception{
        CosmaFiles.validate(ipa);
        try(ZipFile zip=new ZipFile(ipa)){
            List<String> plists=new ArrayList<>();Enumeration<? extends ZipEntry> all=zip.entries();while(all.hasMoreElements()){String n=all.nextElement().getName();if(n.matches("Payload/[^/]+\\.app/Info\\.plist"))plists.add(n);}
            if(plists.size()!=1)throw new IOException("Choose an IPA with exactly one top-level app bundle.");
            String plist=plists.get(0),root=plist.substring(0,plist.length()-"Info.plist".length());Map<String,Object> dict;
            try(InputStream in=zip.getInputStream(zip.getEntry(plist))){dict=CosmaPlist.parse(read(in,4*1024*1024));}
            Info info=new Info();info.bundle=str(dict.get("CFBundleIdentifier"),"");if(info.bundle.isEmpty())throw new IOException("Missing CFBundleIdentifier");
            info.name=str(dict.get("CFBundleDisplayName"),str(dict.get("CFBundleName"),info.bundle));
            info.version=str(dict.get("CFBundleShortVersionString"),str(dict.get("CFBundleVersion"),"1.0"));
            info.minimumOS=str(dict.get("MinimumOSVersion"),"Unknown");
            info.executable=str(dict.get("CFBundleExecutable"),"");if(info.executable.isEmpty()||info.executable.contains("/")||info.executable.contains("\\")||info.executable.equals(".."))throw new IOException("Invalid CFBundleExecutable");
            String build=str(dict.get("CFBundleVersion"),"1");try{long v=Long.parseLong(build);info.androidVersionCode=(int)Math.max(1,Math.min(2100000000L,v));}catch(NumberFormatException ignored){}
            ZipEntry exe=zip.getEntry(root+info.executable);if(exe==null)throw new IOException("Main app executable is missing");
            inspectExecutable(zip,exe,info);
            List<String> declared=new ArrayList<>();collectIcons(dict,declared);
            List<ZipEntry> icons=new ArrayList<>();all=zip.entries();while(all.hasMoreElements()){ZipEntry e=all.nextElement();String n=e.getName();if(!n.startsWith(root)||n.substring(root.length()).contains("/")||!n.toLowerCase(Locale.ROOT).endsWith(".png"))continue;String file=n.substring(root.length());boolean match=declared.isEmpty()?file.toLowerCase(Locale.ROOT).startsWith("icon"):false;for(String key:declared){String stem=key.replaceFirst("(?i)\\.png$","");if(file.equalsIgnoreCase(key)||file.equalsIgnoreCase(stem+".png")||file.startsWith(stem+"@")||file.startsWith(stem+"~"))match=true;}if(match)icons.add(e);}
            long best=0;for(ZipEntry e:icons){try(InputStream in=zip.getInputStream(e)){byte[] raw=read(in,4*1024*1024);byte[] png=CosmaPng.normalize(raw);int w=CosmaPng.int32(png,16),h=CosmaPng.int32(png,20);long area=(long)w*h;if(w>0&&h>0&&w<=2048&&h<=2048&&area>best){best=area;info.icon=png;info.iconNote="Icon: "+e.getName().substring(root.length())+" ("+w+"×"+h+")";}}catch(IOException ignored){}}
            return info;
        }
    }
    private static String str(Object o,String fallback){return o==null||o.toString().trim().isEmpty()?fallback:o.toString();}
    private static void collectIcons(Object o,List<String> out){if(o instanceof Map){Map<?,?> m=(Map<?,?>)o;for(Map.Entry<?,?> e:m.entrySet()){String k=e.getKey().toString();if(k.equals("CFBundleIconFile")&&e.getValue() instanceof String)out.add(e.getValue().toString());else if(k.equals("CFBundleIconFiles")&&e.getValue() instanceof List)for(Object v:(List<?>)e.getValue())out.add(v.toString());else if(k.startsWith("CFBundleIcons")||k.equals("CFBundlePrimaryIcon"))collectIcons(e.getValue(),out);}}}
    private static byte[] at(ZipFile z,ZipEntry e,long offset,int length)throws IOException{if(offset<0||length<0||(e.getSize()>=0&&offset+length>e.getSize()))throw new IOException("Truncated Mach-O");try(InputStream in=z.getInputStream(e)){long left=offset;while(left>0){long n=in.skip(left);if(n==0){if(in.read()<0)throw new EOFException();n=1;}left-=n;}byte[] b=new byte[length];int p=0;while(p<length){int n=in.read(b,p,length-p);if(n<0)throw new EOFException();p+=n;}return b;}}
    static long u32(byte[] b,int p,boolean little){long v=0;for(int i=0;i<4;i++)v=(v<<8)|(b[p+(little?3-i:i)]&255);return v;}
    private static long u64(byte[] b,int p,boolean little)throws IOException{long high=u32(b,p+(little?4:0),little),low=u32(b,p+(little?0:4),little);if(high>0x7fffffffL)throw new IOException("Invalid fat slice offset");return(high<<32)|low;}
    private static void inspectExecutable(ZipFile z,ZipEntry e,Info info)throws IOException{
        byte[] b=at(z,e,0,8);long magic=u32(b,0,false);
        if(magic==0xcafebabeL||magic==0xbebafecaL||magic==0xcafebabfL||magic==0xbfbafecaL){boolean le=magic==0xbebafecaL||magic==0xbfbafecaL,fat64=magic==0xcafebabfL||magic==0xbfbafecaL;long n=u32(b,4,le);if(n<1||n>64)throw new IOException("Invalid universal executable");int record=fat64?32:20;byte[] table=at(z,e,8,(int)n*record);for(int i=0;i<n;i++){int p=i*record;long cpu=u32(table,p,le);if((cpu&0x01000000L)!=0)info.has64=true;long offset=fat64?u64(table,p+8,le):u32(table,p+8,le),size=fat64?u64(table,p+16,le):u32(table,p+12,le);if(offset<8+n*record||size<28||size>e.getSize()||offset>e.getSize()-size)throw new IOException("Invalid universal slice bounds");inspectSlice(z,e,offset,size,info);}}
        else inspectSlice(z,e,0,e.getSize(),info);
    }
    private static void inspectSlice(ZipFile z,ZipEntry e,long offset,long sliceSize,Info info)throws IOException{
        byte[] b=at(z,e,offset,28);long magic=u32(b,0,false);boolean le=magic==0xcefaedfeL||magic==0xcffaedfeL,is64=magic==0xfeedfacfL||magic==0xcffaedfeL;
        if(!(le||magic==0xfeedfaceL||magic==0xfeedfacfL))throw new IOException("App executable is not Mach-O");
        long cpu=u32(b,4,le),sub=u32(b,8,le)&0xffffffL;boolean bits64=is64||(cpu&0x01000000L)!=0;info.has64|=bits64;
        if(cpu==12&&!bits64){info.hasArm32=true;info.architectures.add(sub==6?"ARMv6":sub==9?"ARMv7":sub==11?"ARMv7s":"ARM32 ("+sub+")");}else info.architectures.add(cpu==0x0100000cL?"ARM64":cpu==7?"x86 simulator":cpu==0x01000007L?"x86_64 simulator":"CPU "+cpu+(bits64?" (64-bit)":""));
        long n=u32(b,16,le),bytes=u32(b,20,le);int header=is64?32:28;if(n>65536||bytes>16*1024*1024||bytes>sliceSize-header)throw new IOException("Invalid Mach-O load commands");
        byte[] commands=at(z,e,offset+header,(int)bytes);int p=0;for(int i=0;i<n;i++){if(p+8>commands.length)throw new IOException("Truncated load command");long cmd=u32(commands,p,le),len=u32(commands,p+4,le);if(len<8||len>commands.length-p)throw new IOException("Invalid load command size");if(cmd==0x21||cmd==0x2c){if(len<(cmd==0x2c?24:20))throw new IOException("Invalid encryption command");if(cpu==12&&!bits64&&u32(commands,p+16,le)!=0)info.encrypted=true;}p+=(int)len;}
    }
}
