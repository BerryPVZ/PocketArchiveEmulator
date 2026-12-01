/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.util.*;
import java.util.zip.*;
/** Convert Apple's raw-deflate, premultiplied BGRA CgBI icons to standard PNG. */
final class CosmaPng {
    static int int32(byte[] b,int p){return((b[p]&255)<<24)|((b[p+1]&255)<<16)|((b[p+2]&255)<<8)|(b[p+3]&255);}
    static byte[] normalize(byte[] png)throws IOException{
        if(png.length<33||!Arrays.equals(Arrays.copyOf(png,8),new byte[]{(byte)137,80,78,71,13,10,26,10}))throw new IOException("Not PNG");
        boolean cgbi=false;byte[] header=null;ByteArrayOutputStream idat=new ByteArrayOutputStream();
        for(int p=8;p+12<=png.length;){int n=int32(png,p);if(n<0||(long)p+12+n>png.length)throw new IOException("Truncated PNG");String type=new String(png,p+4,4,"US-ASCII");if(type.equals("CgBI"))cgbi=true;if(type.equals("IHDR")){if(n!=13)throw new IOException("Invalid PNG header");header=Arrays.copyOfRange(png,p+8,p+21);}if(type.equals("IDAT"))idat.write(png,p+8,n);p+=n+12;}
        if(header==null)throw new IOException("Missing PNG header");int w=int32(header,0),h=int32(header,4);if(w<1||h<1||w>2048||h>2048)throw new IOException("Icon dimensions exceed limit");
        if(!cgbi)return png;
        if(header[8]!=8||header[9]!=6||header[12]!=0)throw new IOException("Unsupported CgBI pixel format");
        int stride=w*4;byte[] filtered=new byte[(stride+1)*h];Inflater inflater=new Inflater(true);
        try{inflater.setInput(idat.toByteArray());int p=0;while(p<filtered.length){int n=inflater.inflate(filtered,p,filtered.length-p);if(n==0)break;p+=n;}if(p!=filtered.length)throw new IOException("Truncated CgBI pixels");}catch(DataFormatException e){throw new IOException("Invalid CgBI data",e);}finally{inflater.end();}
        byte[] rows=new byte[filtered.length],previous=new byte[stride];
        for(int y=0;y<h;y++){int base=y*(stride+1),filter=filtered[base]&255;byte[] current=new byte[stride];for(int x=0;x<stride;x++){int left=x>=4?current[x-4]&255:0,up=previous[x]&255,ul=x>=4?previous[x-4]&255:0,predict;
            switch(filter){case 0:predict=0;break;case 1:predict=left;break;case 2:predict=up;break;case 3:predict=(left+up)/2;break;case 4:int v=left+up-ul,a=Math.abs(v-left),b=Math.abs(v-up),c=Math.abs(v-ul);predict=a<=b&&a<=c?left:b<=c?up:ul;break;default:throw new IOException("Invalid PNG filter");}current[x]=(byte)((filtered[base+1+x]&255)+predict);}
            rows[base]=0;for(int x=0;x<stride;x+=4){int alpha=current[x+3]&255;rows[base+1+x]=(byte)unpremultiply(current[x+2]&255,alpha);rows[base+2+x]=(byte)unpremultiply(current[x+1]&255,alpha);rows[base+3+x]=(byte)unpremultiply(current[x]&255,alpha);rows[base+4+x]=(byte)alpha;}previous=current;
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();out.write(png,0,8);chunk(out,"IHDR",header);ByteArrayOutputStream packed=new ByteArrayOutputStream();try(DeflaterOutputStream def=new DeflaterOutputStream(packed)){def.write(rows);}chunk(out,"IDAT",packed.toByteArray());chunk(out,"IEND",new byte[0]);return out.toByteArray();
    }
    private static int unpremultiply(int v,int a){return a==0?0:Math.min(255,(v*255+a/2)/a);}
    private static void chunk(OutputStream out,String type,byte[] bytes)throws IOException{DataOutputStream d=new DataOutputStream(out);byte[] name=type.getBytes("US-ASCII");d.writeInt(bytes.length);d.write(name);d.write(bytes);CRC32 crc=new CRC32();crc.update(name);crc.update(bytes);d.writeInt((int)crc.getValue());}
}
