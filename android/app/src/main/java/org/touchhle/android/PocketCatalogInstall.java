/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.security.*;
import java.util.Locale;

/** Versioned, verified installation of replaceable catalog data. */
final class PocketCatalogInstall {
    interface Source {InputStream open() throws IOException;}
    static synchronized File install(File directory,String sha,Source source)throws IOException {
        if(!sha.matches("[0-9a-f]{64}"))throw new IOException("Invalid bundled catalog fingerprint");
        File file=new File(directory,"legstore-"+sha+".db");
        if(file.isFile()&&sha.equals(digest(file)))return file;
        File part=File.createTempFile("catalog-",".part",directory);
        try{
            try(InputStream in=source.open();OutputStream out=new FileOutputStream(part)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            if(!sha.equals(digest(part)))throw new IOException("Catalog fingerprint mismatch");
            if(!part.renameTo(file))throw new IOException("Cannot install updated catalog");
            File[] old=directory.listFiles();if(old!=null)for(File f:old)if(!f.equals(file)&&f.getName().matches("legstore-(v1|[0-9a-f]{64})\\.db"))f.delete();
            return file;
        }finally{part.delete();}
    }
    static String digest(File f)throws IOException{try{MessageDigest md=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)md.update(b,0,n);}StringBuilder out=new StringBuilder();for(byte b:md.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}catch(NoSuchAlgorithmException e){throw new IOException(e);}}
}
