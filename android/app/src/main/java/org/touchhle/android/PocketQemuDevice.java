/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.touchhle.android;
import java.io.*;
import java.util.*;
import org.json.*;

final class PocketQemuDevice {
    static JSONObject validate(File base)throws Exception {
        JSONObject lock=PocketItArchive.json(new File(base,"device.lock.json"));
        if(!"n72ap".equals(lock.optString("board")))throw new IOException("This experimental port currently supports n72ap (iPod touch 2G) only");
        String strategy=lock.optString("boot_strategy","iboot");if(!strategy.equals("iboot")&&!strategy.equals("bootrom"))throw new IOException("Unsupported boot strategy: "+strategy);
        required(base,"nor.bin");if(new File(base,"nor.bin").length()!=1048576)throw new IOException("Invalid 2G NOR image");
        if(strategy.equals("iboot"))required(base,"iBoot.bin");
        if(!new File(base,"nand").isDirectory())throw new IOException("Prepared image has no NAND directory");
        return lock;
    }
    static File required(File root,String name)throws IOException {File f=PocketItArchive.child(root,name);if(!f.isFile()||f.length()==0)throw new IOException("Missing "+name);return f;}
    static void copy(File from,File to)throws IOException {try(InputStream in=new FileInputStream(from);OutputStream out=new FileOutputStream(to)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}
    static String esc(String s){return s.replace(",",",,");}
    static String[] arguments(File device)throws Exception {
        File base=new File(device,"base"),state=new File(device,"state");JSONObject lock=validate(base);
        File rom=required(device,"bootrom.bin");if(!state.isDirectory()&&!state.mkdirs())throw new IOException("Cannot create writable device state");
        File nor=new File(state,"nor.bin");if(!nor.exists()){File staged=new File(state,"nor.tmp");copy(required(base,"nor.bin"),staged);if(!staged.renameTo(nor))throw new IOException("Cannot prepare NOR");}
        String machine="iPod-Touch,boot-args="+esc("amfi_allow_any_signature=1 cs_enforcement_disable=1 -v serial=3 debug=0x8")+",direct-iboot="+(lock.optString("boot_strategy","iboot").equals("bootrom")?"":esc(required(base,"iBoot.bin").getPath()))+",direct-llb=,bootrom="+esc(rom.getPath())+",nand="+esc(new File(base,"nand").getPath())+",nor="+esc(required(base,"nor.bin").getPath())+",nor-rw="+esc(nor.getPath())+",nandrw="+esc(state.getPath())+",wifi=off";
        File gid=new File(base,"gid-blobs.bin");if(gid.isFile())machine+=",gid-blobs="+esc(gid.getPath());
        JSONObject opts=lock.optJSONObject("machine");
        Set<String> allowed=new HashSet<>(Arrays.asList("ecid","wifi-mac","bt-mac","rtc-epoch","aes-uid","nand-epoch","serial-number"));
        if(opts!=null)for(String key:allowed)if(opts.has(key)){Object v=opts.get(key);if(v instanceof String||v instanceof Number)machine+=","+key+"="+esc(String.valueOf(v));}
        File offer=new File(device,"offer");if(new File(offer,"offer").isFile())machine+=",guest-package="+esc(offer.getPath());
        return new String[]{"ARMpple iOS-QEMU","-M",machine,"-m","128M","-display","none","-audio","driver=none","-serial","file:"+new File(device,"serial.log").getPath(),"-no-shutdown"};
    }
    static boolean contains(JSONArray a,String value){if(a!=null)for(int i=0;i<a.length();i++)if(value.equals(a.optString(i)))return true;return false;}
    static boolean buildMatches(JSONArray builds,String build){String major=build.replaceFirst("[^0-9].*$","");return contains(builds,build)||contains(builds,major+"*");}
    static String token(String s)throws IOException {if(s.isEmpty()||s.matches(".*\\s.*")||s.indexOf('\0')>=0)throw new IOException("Invalid guest-tool manifest token");return s;}
    static void composeOffer(File tools,File device)throws Exception {
        JSONObject lock=validate(new File(device,"base"));String build=lock.getString("build");
        List<File> manifests=new ArrayList<>();scan(tools,manifests);
        for(File file:manifests){JSONObject m=PocketItArchive.json(file),req=m.getJSONObject("requires");
            if(m.optBoolean("stub")||!contains(req.optJSONArray("boards"),"n72ap")||!buildMatches(req.optJSONArray("builds"),build))continue;
            JSONObject host=req.optJSONObject("host");JSONArray range=host==null?null:host.optJSONArray("guest-package");if(range!=null&&(range.length()!=2||range.getInt(0)>1||range.getInt(1)<1))throw new IOException("Incompatible guest-package protocol");
            File staging=new File(device,"offer.new");PocketItArchive.remove(staging);staging.mkdirs();
            StringBuilder offer=new StringBuilder("ltpkg 1\nbuild "+token(build)+"\nserial "+m.getLong("serial")+" "+token(m.getString("version"))+"\n");
            JSONArray files=m.getJSONArray("files"),hooks=m.optJSONArray("hooks"),jobs=m.optJSONArray("jobs");JSONObject seeded=lock.optJSONObject("guest_package");JSONArray seededHooks=seeded==null?null:seeded.optJSONArray("hooks");int index=0;
            for(int i=0;i<files.length();i++){JSONObject f=files.getJSONObject(i);String name=token(f.getString("name"));JSONObject hook=null;if(hooks!=null)for(int k=0;k<hooks.length();k++)if(name.equals(hooks.getJSONObject(k).getString("file")))hook=hooks.getJSONObject(k);
                if(hook!=null){String target=hook.getString("target");if(seeded==null||seededHooks==null||!contains(seededHooks,target))continue;if(target.contains("OpenGLES.framework")&&!seeded.optBoolean("gles"))continue;}
                File source=required(file.getParentFile(),name);String hash=CosmaApkPackager.sha256(source,message->{});if(source.length()!=f.getLong("size")||!hash.equals(f.getString("sha256")))throw new IOException("Guest-tool hash mismatch: "+name);
                File dest=PocketItArchive.child(staging,name);dest.getParentFile().mkdirs();copy(source,dest);
                offer.append(hook!=null?"hook":contains(jobs,name)?"job":"file").append(' ').append(index++).append(' ').append(name).append(' ').append(token(f.getString("mode"))).append(' ').append(source.length()).append(' ').append(hash);
                if(hook!=null)offer.append(' ').append(token(hook.getString("target"))).append(hook.optBoolean("respring")?" respring":"");offer.append('\n');
            }
            try(Writer w=new OutputStreamWriter(new FileOutputStream(new File(staging,"offer")),"UTF-8")){w.write(offer.toString());}
            File dest=new File(device,"offer"),backup=new File(device,"offer.old");PocketItArchive.remove(backup);if(dest.exists()&&!dest.renameTo(backup))throw new IOException("Cannot stage guest tools");if(!staging.renameTo(dest)){backup.renameTo(dest);throw new IOException("Cannot commit guest tools");}PocketItArchive.remove(backup);return;
        }
        throw new IOException("No guest tools match n72ap / "+build);
    }
    static void scan(File dir,List<File> out)throws IOException {File[] entries=dir.listFiles();if(entries==null)throw new IOException("Cannot read tools");for(File f:entries){if(f.isDirectory())scan(f,out);else if(f.getName().equals("manifest.json"))out.add(f);}}
}
