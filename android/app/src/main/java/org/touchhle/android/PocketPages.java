/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import android.view.*;

/** First-run introduction and quick guide. */
public final class PocketPages extends Activity {
    private LinearLayout box;
    @Override public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(28,32,28,28);box.setBackgroundColor(PocketUi.BG);sc.addView(box);setContentView(sc);getWindow().setStatusBarColor(PocketUi.BG);getWindow().setNavigationBarColor(PocketUi.BG);
        if(Build.VERSION.SDK_INT>=35)box.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(28+bars.left,32+bars.top,28+bars.right,28+bars.bottom);return i;});
        PocketUi.screen(this);PocketUi.appear(box,0);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.cosma_icon);box.addView(logo,new LinearLayout.LayoutParams(144,144));
        text("Welcome to\nARMpple iOS",32,PocketUi.INK);text("OLD APPS. NEW POCKET.",13,PocketUi.ACCENT);
        text("Your legacy mobile collection, ready to revisit. Explore your archive, choose an emulator, and make the interface yours. Version 2.4.0.",17,0xffedf5f5);
        text("01  Bring your collection",21,PocketUi.INK);text("Import an IPA, see its original icon, and open it directly. Long-press an app for quick launch.",16,0xffc2d1d8);
        text("02  Make a standalone APK",21,PocketUi.INK);text("Choose a catalog entry → Make APK, or export an imported IPA. ARMpple iOS checks the downloaded executable before building a signed emulator wrapper.",16,0xffc2d1d8);
        text("03  Pick your engine",21,PocketUi.INK);text("Nine bundled HLE engines, with a default below and optional per-app choices. Current support is legacy 32-bit ARM iOS; compatibility varies. 64-bit-only and encrypted IPAs cannot be exported. Universal IPAs may use their 32-bit ARM slice.",16,0xffc2d1d8);
        Spinner engine=new Spinner(this);PocketUi.spinner(engine,CosmaEngines.NAMES);engine.setSelection(CosmaEngines.index(getSharedPreferences("cosma",0).getString("engine","berry")));box.addView(engine);
        CheckBox reduced=new CheckBox(this);reduced.setText("Reduce interface animations");reduced.setTextColor(0xffedf5f5);reduced.setChecked(getSharedPreferences("cosma",0).getBoolean("reduced_motion",false));box.addView(reduced);
        text("Your imported apps, catalog favorites, and existing wrapper signing key are kept when updating from Cosma 0.2.0.",14,0xffc2d1d8);
        button("Explore my archive",()->complete(engine,reduced,false));button("Import my first IPA",()->complete(engine,reduced,true));
    }
    private void complete(Spinner s,CheckBox c,boolean pick){getSharedPreferences("cosma",0).edit().putBoolean("welcome_complete",true).putString("engine",CosmaEngines.IDS[s.getSelectedItemPosition()]).putBoolean("reduced_motion",c.isChecked()).apply();startActivity(new Intent(this,ArmppleActivity.class).putExtra("pocket.import",pick).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));finish();}
    private void text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,12,0,12);box.addView(t);}
    private void button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);PocketUi.button(b,false);b.setOnClickListener(v->action.run());box.addView(b,PocketUi.spaced(this,-1,-2));}
}
