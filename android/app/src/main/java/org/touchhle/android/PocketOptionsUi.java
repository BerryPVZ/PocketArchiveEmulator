/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.widget.*;
import java.io.File;
import java.util.*;
final class PocketOptionsUi {
    interface Saved {void accept(String encoded);}
    static String load(Context c,File app,String engine){return app==null?"":c.getSharedPreferences("cosma",0).getString("options:"+engine+":"+app.getName(),"");}
    static void perApp(Activity a,File file,String engine){show(a,engine,load(a,file,engine),value->a.getSharedPreferences("cosma",0).edit().putString("options:"+engine+":"+file.getName(),value).apply());}
    static void show(Activity a,String engine,String encoded,Saved saved){
        PocketEngineOptions options=PocketEngineOptions.parse(encoded,engine);ScrollView scroll=new ScrollView(a);LinearLayout box=new LinearLayout(a);box.setOrientation(1);box.setPadding(24,12,24,12);scroll.addView(box);
        TextView note=new TextView(a);note.setText("Applies on the next launch. Engine default preserves built-in app fixes. Only options supported by this bundled engine are shown.\n\nTrainer is the engine's memory editor overlay; it is not the Windows Cheat Engine program. Enabled-only options return to engine defaults when reset.");box.addView(note);
        Map<PocketEngineOptions.Option,Spinner> fields=new LinkedHashMap<>();
        for(PocketEngineOptions.Option o:PocketEngineOptions.ALL){if(!o.supports(engine))continue;TextView title=new TextView(a);title.setText(o.label);title.setPadding(0,18,0,2);box.addView(title);Spinner picker=new Spinner(a);picker.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,o.labels));picker.setSelection(Math.max(0,Arrays.asList(o.values).indexOf(options.values.getOrDefault(o.key,""))));box.addView(picker);fields.put(o,picker);}
        new AlertDialog.Builder(a).setTitle(CosmaEngines.NAMES[CosmaEngines.index(engine)]+" options").setView(scroll).setPositiveButton("Save",(d,w)->{PocketEngineOptions out=new PocketEngineOptions();for(Map.Entry<PocketEngineOptions.Option,Spinner> e:fields.entrySet())out.values.put(e.getKey().key,e.getKey().values[e.getValue().getSelectedItemPosition()]);saved.accept(out.encode(engine));}).setNeutralButton("Reset defaults",(d,w)->saved.accept("")).setNegativeButton("Cancel",null).show();
    }
}
