/* SPDX-License-Identifier: GPL-2.0-or-later
 * LightTouch ITPACK01 interoperability; see cosma/qemu/README.md. */
package org.touchhle.android;
import java.io.*;
import java.util.*;
import java.util.zip.InflaterInputStream;
import org.json.*;

final class PocketItArchive {
    interface Progress { void update(long done,long total) throws IOException; }
    static File child(File root,String name)throws IOException {
        if(name.isEmpty()||name.startsWith("/")||name.contains("\\")||name.indexOf('\0')>=0)throw new IOException("Invalid archive path");
        for(String part:name.split("/",-1))if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Invalid archive path");
        File f=new File(root,name);if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("Path escapes import");return f;
    }
    static void unpack(InputStream raw,File destination,long limit,Progress progress)throws Exception {
        if(destination.exists())throw new IOException("Import destination already exists");
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(raw))){
            byte[] magic=new byte[8];in.readFully(magic);if(!Arrays.equals(magic,"ITPACK01".getBytes("US-ASCII")))throw new IOException("Expected a LightTouch .itbase or .itpack");
            long n=Integer.toUnsignedLong(Integer.reverseBytes(in.readInt()));if(n<2||n>32*1024*1024)throw new IOException("Invalid archive index size");
            byte[] index=new byte[(int)n];in.readFully(index);JSONArray entries=new JSONObject(new String(index,"UTF-8")).getJSONArray("entries");
            // Large NAND bases contain over 100,000 files. The bounded index and
            // total expanded size constrain imports without an arbitrary file count.
            Set<String> names=new HashSet<>();long total=0;
            for(int i=0;i<entries.length();i++){JSONObject e=entries.getJSONObject(i);String name=e.getString("name");child(destination,name);long size=e.getLong("size");if(size<0||size>limit-total||!names.add(name))throw new IOException("Invalid archive size or duplicate entry");total+=size;}
            if(total>destination.getParentFile().getUsableSpace()-64L*1024*1024)throw new IOException("Not enough free storage for this device");
            if(!destination.mkdirs())throw new IOException("Cannot create import directory");
            try(InflaterInputStream data=new InflaterInputStream(in)){byte[] buffer=new byte[65536];long done=0;
                for(int i=0;i<entries.length();i++){JSONObject e=entries.getJSONObject(i);File f=child(destination,e.getString("name"));File parent=f.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create archive folder");long left=e.getLong("size");
                    try(OutputStream out=new FileOutputStream(f)){while(left>0){int count=data.read(buffer,0,(int)Math.min(left,buffer.length));if(count<0)throw new EOFException("Truncated archive");out.write(buffer,0,count);left-=count;done+=count;progress.update(done,total);}}
                }
                if(data.read()!=-1)throw new IOException("Archive has unindexed data");
            }
        }catch(Exception e){remove(destination);throw e;}
    }
    static void remove(File file){File[] children=file.listFiles();if(children!=null)for(File child:children)remove(child);file.delete();}
    static JSONObject json(File file)throws Exception {if(file.length()>8*1024*1024)throw new IOException("JSON too large");try(InputStream in=new FileInputStream(file)){return new JSONObject(new String(CosmaIpa.read(in,8*1024*1024),"UTF-8"));}}
}
