/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import java.io.*;
import java.util.*;

/** Allowlisted options verified against the supported bundled engine revisions. */
final class PocketEngineOptions {
    static final class Option {
        final String key,label;final String[] values,labels;final int engines;
        Option(String key,String label,int engines,String[] values,String[] labels){this.key=key;this.label=label;this.engines=engines;this.values=values;this.labels=labels;}
        boolean supports(String engine){int bit="berry".equals(engine)?1:"klug".equals(engine)?2:"touchhle".equals(engine)?4:"taphle".equals(engine)?8:"titanium".equals(engine)?16:"berryhle".equals(engine)?32:"reborn".equals(engine)?128:"rebornexp".equals(engine)?256:0;return (engines&bit)!=0;}
    }
    static String[] a(String... v){return v;}
    static final Option[] ALL={
        new Option("fixtext","Core Text font/metric fixes",128,a("","on"),a("Engine default","Enabled")),
        new Option("trainer","Cheat / memory trainer",387,a("","on","off"),a("Engine default","Enabled","Disabled")),
        new Option("composition","Force composition",447,a("","on"),a("Engine default","Enabled")),
        new Option("flex","Flex runtime hooks",1,a("","on","off"),a("Engine default","Enabled","Disabled")),
        new Option("present","Presentation mode",419,a("","auto","direct","readback"),a("Engine default","Auto","Direct","Readback")),
        new Option("vsync","VSync",419,a("","auto","on","off"),a("Engine default","Auto","On","Off")),
        new Option("fps","Frame-rate limit",447,a("","30","60","120","off"),a("Engine default","30 FPS","60 FPS","120 FPS","Unlimited")),
        new Option("scale","3D resolution scale",447,a("","1","2","3","4"),a("Engine default","1×","2×","3×","4×")),
        new Option("orientation","Orientation",447,a("","left","right","upside"),a("Engine default","Landscape left","Landscape right","Upside down")),
        new Option("device","Emulated device family",447,a("","iphone","ipad"),a("Engine default","iPhone","iPad")),
        new Option("gles2","GLES2 compatibility",419,a("","on"),a("Engine default","Enabled")),
        new Option("network","Guest network access",447,a("","on"),a("Engine default","Allow")),
        new Option("dma","Direct memory access",447,a("","off"),a("Engine default","Disabled (compatibility)")),
        new Option("fpslog","FPS logging",447,a("","on"),a("Engine default","Enabled"))
    };
    final Map<String,String> values=new LinkedHashMap<>();
    static PocketEngineOptions parse(String encoded,String engine){PocketEngineOptions out=new PocketEngineOptions();if(encoded==null||encoded.length()>8192)return out;Properties p=new Properties();try{p.load(new StringReader(encoded));}catch(Exception e){return out;}for(Option o:ALL){String v=p.getProperty(o.key,"");if(o.supports(engine)&&Arrays.asList(o.values).contains(v)&&!v.isEmpty())out.values.put(o.key,v);}return out;}
    String encode(String engine){StringBuilder b=new StringBuilder();for(Option o:ALL){String v=values.get(o.key);if(o.supports(engine)&&v!=null&&!v.isEmpty()&&Arrays.asList(o.values).contains(v))b.append(o.key).append('=').append(v).append('\n');}return b.toString();}
    static String[] arguments(String path,String engine,String encoded){List<String> result=new ArrayList<>();if(path!=null)result.add(path);PocketEngineOptions p=parse(encoded,engine);for(Map.Entry<String,String> e:p.values.entrySet()){String k=e.getKey(),v=e.getValue();switch(k){
        case "fixtext":result.add("--fix-text");break;
        case "trainer":result.add(v.equals("on")?"--trainer":"--no-trainer");break;
        case "composition":result.add("--force-composition");break;
        case "flex":result.add(v.equals("on")?"--flex":"--no-flex");break;
        case "present":result.add("--present-mode="+v);break;
        case "vsync":result.add("--vsync="+v);break;
        case "fps":result.add("--fps-limit="+v);break;
        case "scale":result.add("--scale-hack="+v);break;
        case "orientation":result.add(v.equals("upside")?"--upside-down":"--landscape-"+v);break;
        case "device":result.add("--device-family="+v);break;
        case "gles2":result.add("--gles2-compat");break;
        case "network":result.add("--allow-network-access");break;
        case "dma":result.add("--disable-direct-memory-access");break;
        case "fpslog":result.add("--print-fps");break;
    }}return result.toArray(new String[0]);}
}
