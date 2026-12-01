/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
/** Rewrites binary AXML attributes without changing existing resource IDs. */
final class CosmaManifest {
    static int u16(byte[] b,int p){return(b[p]&255)|((b[p+1]&255)<<8);}
    static int i32(byte[] b,int p){return u16(b,p)|(u16(b,p+2)<<16);}
    static void put32(byte[] b,int p,int value){for(int i=0;i<4;i++)b[p+i]=(byte)(value>>>(8*i));}
    static byte[] rewrite(byte[] xml,String oldPackage,String newPackage,String label,String version,int code,int iconId)throws IOException{
        if(xml.length<8||u16(xml,0)!=3)throw new IOException("Template manifest is not binary XML");
        List<String> strings=null;List<byte[]> chunks=new ArrayList<>();int labelIndex=-1,versionIndex=-1;
        for(int p=8;p<xml.length;){if(p+8>xml.length)throw new IOException("Truncated manifest");int type=u16(xml,p),size=i32(xml,p+4);if(size<8||(long)p+size>xml.length)throw new IOException("Invalid manifest chunk");byte[] chunk=Arrays.copyOfRange(xml,p,p+size);
            if(type==1){strings=readStrings(chunk);for(int i=0;i<strings.size();i++){String s=strings.get(i);if(s.equals(oldPackage)||s.startsWith(oldPackage+"."))strings.set(i,newPackage+s.substring(oldPackage.length()));}labelIndex=strings.size();strings.add(label);versionIndex=strings.size();strings.add(version);chunk=writeStrings(strings);}
            else if(type==0x102){if(strings==null)throw new IOException("Manifest has no string pool");int header=u16(chunk,2),tagIndex=i32(chunk,header+4);String tag=strings.get(tagIndex);int start=header+u16(chunk,header+8),width=u16(chunk,header+10),count=u16(chunk,header+12);if(width<20||(long)start+(long)width*count>chunk.length)throw new IOException("Invalid manifest attributes");
                for(int n=0;n<count;n++){int a=start+n*width;String name=strings.get(i32(chunk,a+4));if(tag.equals("manifest")&&name.equals("versionName"))stringAttribute(chunk,a,versionIndex);else if(tag.equals("manifest")&&name.equals("versionCode"))typedAttribute(chunk,a,0x10,code);else if(tag.equals("application")&&name.equals("label"))stringAttribute(chunk,a,labelIndex);else if(tag.equals("application")&&name.equals("icon"))typedAttribute(chunk,a,1,iconId);}
            }
            chunks.add(chunk);p+=size;
        }
        if(strings==null)throw new IOException("Manifest missing strings");int length=8;for(byte[] b:chunks)length+=b.length;ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] header=Arrays.copyOf(xml,8);put32(header,4,length);out.write(header);for(byte[] b:chunks)out.write(b);return out.toByteArray();
    }
    private static void stringAttribute(byte[] b,int a,int index){put32(b,a+8,index);b[a+15]=3;put32(b,a+16,index);}
    private static void typedAttribute(byte[] b,int a,int type,int value){put32(b,a+8,-1);b[a+15]=(byte)type;put32(b,a+16,value);}
    static List<String> readStrings(byte[] chunk)throws IOException{
        int header=u16(chunk,2),count=i32(chunk,8),styles=i32(chunk,12),flags=i32(chunk,16),start=i32(chunk,20);if(styles!=0)throw new IOException("Styled manifest string pools are unsupported");if(count<0||count>100000||header+4L*count>chunk.length)throw new IOException("Invalid manifest strings");boolean utf8=(flags&0x100)!=0;List<String> out=new ArrayList<>();
        for(int i=0;i<count;i++){int[] cursor={start+i32(chunk,header+i*4)};if(cursor[0]<0||cursor[0]>=chunk.length)throw new IOException("Invalid string offset");if(utf8){length8(chunk,cursor);int n=length8(chunk,cursor);if(n>chunk.length-cursor[0])throw new IOException("Truncated string");out.add(new String(chunk,cursor[0],n,StandardCharsets.UTF_8));}else{int n=length16(chunk,cursor);if(n>(chunk.length-cursor[0])/2)throw new IOException("Truncated string");out.add(new String(chunk,cursor[0],n*2,StandardCharsets.UTF_16LE));}}
        return out;
    }
    private static int length8(byte[] b,int[] p)throws IOException{if(p[0]>=b.length)throw new EOFException();int v=b[p[0]++]&255;if((v&128)!=0){if(p[0]>=b.length)throw new EOFException();v=((v&127)<<8)|(b[p[0]++]&255);}return v;}
    private static int length16(byte[] b,int[] p)throws IOException{if(p[0]+2>b.length)throw new EOFException();int v=u16(b,p[0]);p[0]+=2;if((v&0x8000)!=0){if(p[0]+2>b.length)throw new EOFException();v=((v&0x7fff)<<16)|u16(b,p[0]);p[0]+=2;}return v;}
    private static byte[] writeStrings(List<String> strings)throws IOException{
        ByteArrayOutputStream data=new ByteArrayOutputStream();int[] offsets=new int[strings.size()];for(int i=0;i<strings.size();i++){String s=strings.get(i);offsets[i]=data.size();int n=s.length();if(n>=0x8000){write16(data,(n>>>16)|0x8000);write16(data,n&0xffff);}else write16(data,n);data.write(s.getBytes(StandardCharsets.UTF_16LE));write16(data,0);}while(data.size()%4!=0)data.write(0);
        int start=28+4*strings.size();byte[] header=new byte[start];header[0]=1;header[2]=28;put32(header,4,start+data.size());put32(header,8,strings.size());put32(header,20,start);for(int i=0;i<offsets.length;i++)put32(header,28+4*i,offsets[i]);ByteArrayOutputStream result=new ByteArrayOutputStream();result.write(header);data.writeTo(result);return result.toByteArray();
    }
    private static void write16(OutputStream out,int v)throws IOException{out.write(v&255);out.write((v>>>8)&255);}
}
