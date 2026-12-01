/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** Bounded XML and binary Info.plist reader; no external entity/network access. */
final class CosmaPlist {
    static Map<String,Object> parse(byte[] bytes) throws Exception {
        if(bytes.length>4*1024*1024)throw new IOException("Info.plist exceeds 4 MB");
        Object root;
        if(bytes.length>=8 && new String(bytes,0,8,StandardCharsets.US_ASCII).equals("bplist00"))root=new Binary(bytes).root();
        else {
            // Android's parser does not implement desktop Xerces feature flags.
            // Remove the conventional Apple DOCTYPE and reject entity declarations
            // and internal subsets before any XML parser can process them.
            java.nio.charset.Charset encoding=StandardCharsets.UTF_8;
            if(bytes.length>=2&&((bytes[0]&255)==0xff&&(bytes[1]&255)==0xfe||bytes[0]==60&&bytes[1]==0))encoding=StandardCharsets.UTF_16LE;
            else if(bytes.length>=2&&((bytes[0]&255)==0xfe&&(bytes[1]&255)==0xff||bytes[0]==0&&bytes[1]==60))encoding=StandardCharsets.UTF_16BE;
            String source=new String(bytes,encoding);if(source.startsWith("\uFEFF"))source=source.substring(1);
            if(source.contains("<!ENTITY"))throw new IOException("Entity declarations are not permitted in Info.plist");
            java.util.regex.Matcher declaration=java.util.regex.Pattern.compile("(?s)<!DOCTYPE[^>]*>").matcher(source);
            while(declaration.find())if(declaration.group().contains("["))throw new IOException("Internal DTD subsets are not permitted");
            source=declaration.replaceAll("");
            DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setValidating(false);f.setExpandEntityReferences(false);
            javax.xml.parsers.DocumentBuilder builder=f.newDocumentBuilder();
            builder.setEntityResolver((publicId,systemId)->new InputSource(new StringReader("")));
            Element doc=builder.parse(new InputSource(new StringReader(source))).getDocumentElement();
            root=xml(doc.getTagName().equals("plist")?children(doc).get(0):doc,0);
        }
        if(!(root instanceof Map))throw new IOException("Info.plist is not a dictionary");
        @SuppressWarnings("unchecked") Map<String,Object> result=(Map<String,Object>)root;return result;
    }
    private static List<Element> children(Element e){List<Element> out=new ArrayList<>();NodeList nodes=e.getChildNodes();for(int i=0;i<nodes.getLength();i++)if(nodes.item(i) instanceof Element)out.add((Element)nodes.item(i));return out;}
    private static Object xml(Element e,int depth)throws IOException{
        if(depth>64)throw new IOException("Plist nesting limit exceeded");
        switch(e.getTagName()){
            case "dict":{List<Element> nodes=children(e);if(nodes.size()%2!=0)throw new IOException("Invalid plist dictionary");Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<nodes.size();i+=2){if(!nodes.get(i).getTagName().equals("key"))throw new IOException("Invalid plist key");map.put(nodes.get(i).getTextContent(),xml(nodes.get(i+1),depth+1));}return map;}
            case "array":{List<Object> out=new ArrayList<>();for(Element child:children(e))out.add(xml(child,depth+1));return out;}
            case "true":return true;
            case "false":return false;
            default:return e.getTextContent();
        }
    }
    private static final class Binary{
        final byte[] data;final int offsetSize,refSize,count,top,table;final Set<Integer> active=new HashSet<>();int visits;
        Binary(byte[] b)throws IOException{data=b;if(b.length<40)throw new IOException("Truncated binary plist");int t=b.length-32;offsetSize=b[t+6]&255;refSize=b[t+7]&255;count=number(t+8,8);top=number(t+16,8);table=number(t+24,8);if(offsetSize<1||offsetSize>8||refSize<1||refSize>8||count<1||count>100000||top>=count||(long)table+(long)count*offsetSize>t)throw new IOException("Invalid binary plist trailer");}
        int number(int p,int n)throws IOException{long value=unsigned(p,n);if(value>Integer.MAX_VALUE)throw new IOException("Plist integer/offset too large");return(int)value;}
        long unsigned(int p,int n)throws IOException{check(p,n);if(n>8)throw new IOException("Invalid integer width");long value=0;for(int i=0;i<n;i++){if(value>(Long.MAX_VALUE>>>8))throw new IOException("Integer overflow");value=(value<<8)|(data[p+i]&255);}return value;}
        void check(int p,int n)throws IOException{if(p<0||n<0||(long)p+n>data.length)throw new IOException("Truncated plist object");}
        Object root()throws IOException{return object(top,0);}
        Object object(int ref,int depth)throws IOException{
            if(ref<0||ref>=count||depth>64||++visits>200000||!active.add(ref))throw new IOException("Invalid or recursive plist object");
            try{
                int p=number(table+ref*offsetSize,offsetSize);check(p,1);int tag=data[p++]&255,type=tag>>>4,n=tag&15;
                if(type==0)return n==9?true:n==8?false:null;
                if(type==1){if(n>3)return "large integer";return Long.toString(unsigned(p,1<<n));}
                if(type==2||type==3||type==8)return ""; // unused Info.plist scalar types
                if(n==15){check(p,1);int sizeTag=data[p++]&255;if((sizeTag>>>4)!=1||(sizeTag&15)>3)throw new IOException("Invalid plist length");int width=1<<(sizeTag&15);n=number(p,width);p+=width;}
                if(n>1000000)throw new IOException("Plist object too large");
                if(type==4){check(p,n);return Arrays.copyOfRange(data,p,p+n);}
                if(type==5||type==6){int length=n*(type==6?2:1);check(p,length);return new String(data,p,length,type==6?StandardCharsets.UTF_16BE:StandardCharsets.US_ASCII);}
                if(type==10){check(p,n*refSize);List<Object> list=new ArrayList<>();for(int i=0;i<n;i++)list.add(object(number(p+i*refSize,refSize),depth+1));return list;}
                if(type==13){check(p,n*2*refSize);Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<n;i++){Object key=object(number(p+i*refSize,refSize),depth+1);map.put(String.valueOf(key),object(number(p+(n+i)*refSize,refSize),depth+1));}return map;}
                throw new IOException("Unsupported binary plist object "+type);
            }finally{active.remove(ref);}
        }
    }
}
