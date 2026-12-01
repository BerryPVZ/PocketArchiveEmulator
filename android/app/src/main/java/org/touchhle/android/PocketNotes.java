/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.text.InputFilter;
import android.widget.*;
import java.io.File;

/** Personal observations, scoped to the selected engine; never a compatibility claim. */
final class PocketNotes {
    static final String[] LABELS={"Not tested","Playable for me","Has issues","Won’t launch"};
    private static String key(Context c,File f){return PocketLibrary.engine(c,f)+":"+f.getName();}
    static int status(Context c,File f){return Math.max(0,Math.min(3,c.getSharedPreferences("pocket-notes",0).getInt("status:"+key(c,f),0)));}
    static String note(Context c,File f){return c.getSharedPreferences("pocket-notes",0).getString("note:"+key(c,f),"");}
    static String label(Context c,File f){return LABELS[status(c,f)];}
    static void edit(Activity a,File f,Runnable saved){String key=key(a,f);LinearLayout box=new LinearLayout(a);box.setOrientation(1);box.setPadding(24,12,24,12);
        TextView hint=new TextView(a);hint.setText("Your observations for "+CosmaEngines.NAMES[CosmaEngines.index(PocketLibrary.engine(a,f))]+". Stored on this device only.");box.addView(hint);
        Spinner status=new Spinner(a);PocketUi.spinner(status,LABELS);status.setSelection(status(a,f));box.addView(status);
        EditText notes=new EditText(a);notes.setHint("What works? Which settings helped?");notes.setText(note(a,f));notes.setMinLines(3);notes.setMaxLines(6);notes.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});box.addView(notes);
        new AlertDialog.Builder(a).setTitle("My compatibility notes").setView(box).setPositiveButton("Save",(d,w)->{a.getSharedPreferences("pocket-notes",0).edit().putInt("status:"+key,status.getSelectedItemPosition()).putString("note:"+key,notes.getText().toString().trim()).apply();saved.run();}).setNegativeButton("Cancel",null).show();
    }
}
