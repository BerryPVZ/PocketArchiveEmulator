/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** Artwork shelves, understated top navigation and compact configuration rows. */
public final class ArmppleActivity extends Activity {
    private SharedPreferences prefs;
    private LinearLayout page,tabs;
    private ScrollView scroll;
    private ArmppleWave wave;
    private String section="Explore";
    private boolean active,resumed,foreground;
    private ArmppleAmbience ambience;
    private int generation,restoreY;
    private final ExecutorService work=Executors.newSingleThreadExecutor();
    private int dp(int n){return PocketUi.dp(this,n);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(CosmaWrapperRuntime.startIfEmbedded(this))return;
        prefs=getSharedPreferences("cosma",0);
        if(!prefs.getBoolean("welcome_complete",false)){startActivity(new Intent(this,PocketPages.class));finish();return;}
        active=true;ambience=new ArmppleAmbience(this);section=state==null?"Explore":state.getString("section","Explore");
        restoreY=state==null?0:state.getInt("scroll",0);
        PocketUi.screen(this);
        FrameLayout stage=new FrameLayout(this);wave=new ArmppleWave(this);stage.addView(wave,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(1);shell.setPadding(dp(20),dp(10),dp(20),0);stage.addView(shell,new FrameLayout.LayoutParams(-1,-1));setContentView(stage);
        shell.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(20)+b.left,dp(10)+b.top,dp(20)+b.right,b.bottom);}return i;});
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(12),dp(4),dp(4),dp(4));bar.setBackground(PocketUi.panel(this,0xff1a3454));
        TextView brand=text("ARMpple iOS",19,PocketUi.INK);brand.setTypeface(null,Typeface.BOLD);bar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=link("⋮",this::menu);more.setTextSize(26);more.setContentDescription("Archive tools");bar.addView(more);shell.addView(bar);
        tabs=new LinearLayout(this);tabs.setBackground(PocketUi.panel(this,0xff111f36));shell.addView(tabs,new LinearLayout.LayoutParams(-1,dp(52)));divider(shell);
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);
        page=new LinearLayout(this);page.setOrientation(1);page.setPadding(0,dp(24),0,dp(24));scroll.addView(page);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        render();
        if(state==null)stage.addView(new ArmppleBootLogo(this),new FrameLayout.LayoutParams(-1,-1));
        if(state==null&&getIntent().getBooleanExtra("pocket.import",false)){getIntent().removeExtra("pocket.import");page.post(()->library("library",true));}
    }
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setShadowLayer(dp(1),0,dp(1),0xa0000000);return t;}
    private void interactive(View v,Runnable action){v.setFocusable(true);v.setClickable(true);v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2869bbef),null,null));v.setOnClickListener(w->action.run());v.setOnTouchListener((w,e)->{if(PocketUi.motion(this)){if(e.getActionMasked()==MotionEvent.ACTION_DOWN)w.animate().scaleX(.97f).scaleY(.96f).setDuration(90).start();else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL)w.animate().scaleX(1).scaleY(1).setDuration(330).setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();}return false;});}
    private TextView link(String label,Runnable action){TextView t=text(label,14,PocketUi.ACCENT);t.setTypeface(null,Typeface.BOLD);t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(10),dp(12),dp(10),dp(12));t.setMinHeight(dp(48));interactive(t,action);return t;}
    private void divider(LinearLayout parent){View line=new View(this);line.setBackgroundColor(0x224f8db9);parent.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));}
    private LinearLayout panel(){LinearLayout p=new LinearLayout(this);p.setOrientation(1);int n=dp(prefs.getBoolean("compact_cards",false)?12:18);p.setPadding(n,n,n,n);p.setBackground(PocketUi.panel(this,0xff101a29));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(18));page.addView(p,lp);return p;}
    private void title(LinearLayout parent,String label){TextView t=text(label,23,PocketUi.INK);t.setTypeface(null,Typeface.BOLD);t.setPadding(0,0,0,dp(12));parent.addView(t);}
    private void description(LinearLayout parent,String label){TextView t=text(label,14,PocketUi.MUTED);t.setPadding(0,0,0,dp(14));parent.addView(t);}
    private void open(Class<?> type){startActivity(new Intent(this,type));}
    private void library(String tab,boolean pick){startActivity(new Intent(this,CosmaActivity.class).putExtra("armpple.tab",tab).putExtra("pocket.import",pick));}
    private void module(String component){try{startActivity(new Intent().setClassName(this,component));}catch(ActivityNotFoundException e){new AlertDialog.Builder(this).setTitle("Module unavailable").setMessage("This build does not include this module.").setPositiveButton("Close",null).show();}}
    private void menu(){new AlertDialog.Builder(this).setTitle("Archive tools").setItems(new String[]{"Import IPA","Make standalone APK","Downloads / workers","Storage overview","Welcome & help"},(d,n)->{if(n==0)library("library",true);else if(n==1)open(CosmaExportActivity.class);else if(n==2)open(PocketDownloadsActivity.class);else if(n==3)storage();else open(PocketPages.class);}).setNegativeButton("Close",null).show();}
    private void render(){if(!active)return;generation++;page.removeAllViews();tabs.removeAllViews();
        for(String name:new String[]{"Explore","Emulators","Settings"}){
            LinearLayout cell=new LinearLayout(this);cell.setOrientation(1);TextView label=text((name.equals("Explore")?"◈  ":name.equals("Emulators")?"▣  ":"⚙  ")+name,15,name.equals(section)?PocketUi.INK:PocketUi.MUTED);label.setGravity(Gravity.CENTER);label.setTypeface(null,Typeface.BOLD);cell.addView(label,new LinearLayout.LayoutParams(-1,0,1));View underline=new View(this);underline.setBackgroundColor(name.equals(section)?PocketUi.ACCENT:0x00000000);cell.addView(underline,new LinearLayout.LayoutParams(-1,dp(2)));tabs.addView(cell,new LinearLayout.LayoutParams(0,-1,1));interactive(cell,()->{if(section.equals(name))return;section=name;restoreY=0;render();scroll.scrollTo(0,0);PocketUi.appear(page,0);});
        }
        if(section.equals("Settings"))settings();else if(section.equals("Emulators"))engines();else explore();
        if(ambience!=null)ambience.update(foreground&&section.equals("Explore"));
        scroll.post(()->scroll.scrollTo(0,restoreY));
    }
    private void row(LinearLayout parent,String name,String detail,String value,Runnable action){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.setPadding(0,dp(12),0,dp(12));r.setMinimumHeight(dp(60));LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);TextView t=text(name,16,PocketUi.INK);t.setTypeface(null,Typeface.BOLD);labels.addView(t);if(!detail.isEmpty()){TextView sub=text(detail,13,PocketUi.MUTED);sub.setPadding(0,dp(4),dp(12),0);labels.addView(sub);}r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));if(!value.isEmpty()){TextView v=text(value,13,PocketUi.ACCENT);v.setPadding(dp(8),0,0,0);r.addView(v);}if(action!=null)interactive(r,action);parent.addView(r);divider(parent);}
    private void explore(){
        LinearLayout intro=new LinearLayout(this);intro.setGravity(Gravity.CENTER_VERTICAL);TextView symbol=text("◈",42,PocketUi.ACCENT);symbol.setPadding(0,0,dp(16),0);intro.addView(symbol);LinearLayout copy=new LinearLayout(this);copy.setOrientation(1);title(copy,"Your mobile archive");description(copy,"Preserved apps, ready to revisit.");intro.addView(copy,new LinearLayout.LayoutParams(0,-2,1));page.addView(intro);
        LinearLayout links=new LinearLayout(this);links.setOrientation(1);
        if(getResources().getConfiguration().screenWidthDp>=600)links.setOrientation(0);
        TextView catalog=link("Browse catalog  →",()->library("catalog",false));TextView saved=link("Saved entries  →",()->library("favorites",false));TextView add=link("＋ Import IPA",()->library("library",true));
        for(TextView t:new TextView[]{catalog,saved,add})links.addView(t,new LinearLayout.LayoutParams(links.getOrientation()==0?0:-1,-2,links.getOrientation()==0?1:0));page.addView(links);
        LinearLayout recent=shelf("Recently played",()->library("history",false));LinearLayout installed=shelf("Installed",()->library("library",false));final int token=generation;
        work.execute(()->{try{List<File> all=CosmaFiles.installed(this);List<File> played=new ArrayList<>(all);played.removeIf(f->prefs.getLong("played:"+f.getName(),0)==0);played.sort((a,b)->Long.compare(prefs.getLong("played:"+b.getName(),0),prefs.getLong("played:"+a.getName(),0)));runOnUiThread(()->{if(isDestroyed()||token!=generation)return;populate(recent,played,8,"Launch an app to start your play history.");populate(installed,all,12,"Your collection is empty. Import an IPA or browse the catalog.");});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token==generation){description(installed,"Open the library to check your collection.");}});}});
        LinearLayout quick=panel();title(quick,"Quick start");row(quick,"Downloads","Manage transfers and concurrent workers","→",()->open(PocketDownloadsActivity.class));row(quick,"Standalone APK","Wrap an IPA using your chosen core and app options","→",()->open(CosmaExportActivity.class));
    }
    private LinearLayout shelf(String name,Runnable viewAll){LinearLayout outer=panel();LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);TextView title=text(name,21,PocketUi.INK);title.setTypeface(null,Typeface.BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));header.addView(link("View all",viewAll));outer.addView(header);LinearLayout body=new LinearLayout(this);body.setOrientation(1);outer.addView(body);description(body,"Loading collection…");return body;}
    private void populate(LinearLayout body,List<File> apps,int limit,String empty){body.removeAllViews();if(apps.isEmpty()){TextView t=text(empty,14,PocketUi.MUTED);t.setPadding(0,dp(24),0,dp(24));body.addView(t);return;}HorizontalScrollView shelf=new HorizontalScrollView(this);shelf.setHorizontalScrollBarEnabled(false);LinearLayout strip=new LinearLayout(this);strip.setPadding(0,dp(12),0,dp(6));shelf.addView(strip);body.addView(shelf);
        for(File f:apps.subList(0,Math.min(limit,apps.size()))){LinearLayout tile=new LinearLayout(this);tile.setOrientation(1);tile.setPadding(dp(8),dp(8),dp(8),dp(8));int size=dp(prefs.getBoolean("compact_cards",false)?88:112);TextView icon=text("◈",36,PocketUi.ACCENT);icon.setGravity(Gravity.CENTER);icon.setBackground(PocketUi.card(this));tile.addView(icon,new LinearLayout.LayoutParams(size,size));TextView name=text(PocketLibrary.name(f),14,PocketUi.INK);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(0,dp(10),0,0);tile.addView(name,new LinearLayout.LayoutParams(size,dp(50)));PocketLibrary.bind(f,icon,name,null,false);interactive(tile,()->startActivity(new Intent(this,CosmaActivity.class).putExtra("armpple.open",f.getAbsolutePath())));tile.setOnLongClickListener(v->{startActivity(new Intent(this,CosmaActivity.class).putExtra("armpple.details",f.getAbsolutePath()));return true;});strip.addView(tile);}
    }
    private void engines(){LinearLayout h=panel();title(h,"Emulators");description(h,"Tap a core for its menu or default selection. App-specific options stay in the library’s app details.");for(int i=0;i<CosmaEngines.IDS.length;i++){final String id=CosmaEngines.IDS[i],name=CosmaEngines.NAMES[i];boolean selected=id.equals(prefs.getString("engine","berry"));row(h,name,"Legacy 32-bit iOS",selected?"Default  ⋮":"⋮",()->new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{id.equals("taphle")?"Choose an app":"Open engine menu","Use as default"},(d,n)->{if(n==1){prefs.edit().putString("engine",id).apply();restoreY=scroll.getScrollY();render();}else if(id.equals("taphle"))library("library",false);else startActivity(new Intent(this,MainActivity.class).putExtra("cosma.engine",id));}).setNegativeButton("Close",null).show());}
        LinearLayout other=panel();title(other,"Other platforms");row(other,"ARMFlash","Embedded Flash archive","→",()->open(CheatArmflash.class));row(other,"Flashpoint Beyond","Additional platforms · Windows runtime · experimental","→",()->module("com.armsx.flashpoint.BeyondActivity"));row(other,"PocketHLE","Pocket PC / Windows Mobile / Gizmondo","→",()->module("com.pockethle.app.MainActivity"));row(other,"armbat","Early Android apps · requires Android 12+","→",()->{if(android.os.Build.VERSION.SDK_INT>=31)module("dev.armbat.MainActivity");else new AlertDialog.Builder(this).setMessage("armbat requires Android 12 or newer.").setPositiveButton("OK",null).show();});if(BuildConfig.EMBEDDED_UN1BOX)row(other,"Un1box","iOS device emulation","→",()->module("org.un1box.android.MainActivity"));if(BuildConfig.EMBEDDED_BREW)row(other,"BREW / Zeebo","Embedded Brew2Droid","→",()->module("io.github.brew.handset.MainActivity"));if(BuildConfig.EMBEDDED_BADA)row(other,"Samsung bada","Embedded Badanaut","→",()->module("org.badanaut.emulator.MainActivity"));
    }
    private void toggle(LinearLayout parent,String label,String key,boolean def){Switch s=new Switch(this);s.setText(label);s.setTextColor(PocketUi.INK);s.setTextSize(15);s.setPadding(0,dp(14),0,dp(14));s.setMinHeight(dp(56));s.setChecked(prefs.getBoolean(key,def));parent.addView(s);divider(parent);s.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(key,on).apply();recreate();});}
    private void slider(LinearLayout parent,String label,String key,int min,int max,int def){TextView value=text(label+"  ·  "+prefs.getInt(key,def),14,PocketUi.INK);value.setPadding(0,dp(16),0,0);parent.addView(value);SeekBar s=new SeekBar(this);s.setMax(max-min);s.setProgress(prefs.getInt(key,def)-min);s.setContentDescription(label);parent.addView(s,new LinearLayout.LayoutParams(-1,dp(48)));s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int n,boolean user){value.setText(label+"  ·  "+(n+min));}public void onStopTrackingTouch(SeekBar b){prefs.edit().putInt(key,b.getProgress()+min).apply();recreate();}});divider(parent);}
    private void settings(){LinearLayout theme=panel();title(theme,"Appearance");row(theme,"Theme color","Choose any hue for the panels and wave","Choose  ›",()->CheatTheme.show(this));slider(theme,"Panel opacity","glass_strength",40,95,74);toggle(theme,"Compact artwork & spacing","compact_cards",false);
        LinearLayout motion=panel();title(motion,"Background & motion");toggle(motion,"Animated wave","wave_enabled",true);slider(motion,"Wave speed","wave_speed",10,100,45);toggle(motion,"Reduce motion","reduced_motion",false);row(motion,"Reset appearance","Keep your collection and emulator settings","Reset",()->{prefs.edit().remove("theme_hue").remove("glass_strength").remove("compact_cards").remove("wave_enabled").remove("wave_speed").remove("reduced_motion").apply();recreate();});
        LinearLayout sound=panel();title(sound,"Home ambience");description(sound,"Warm synth pads and slow low notes. Plays only on Explore and stops when you open a game or leave ARMpple.");toggle(sound,"Enable home ambience","home_ambience",false);slider(sound,"Ambience volume","ambience_volume",0,100,35);
        LinearLayout effects=panel();title(effects,"Interface sounds");toggle(effects,"Bubbly touch feedback","touch_sounds",true);slider(effects,"Touch volume","touch_volume",0,100,45);toggle(effects,"Boot-logo sound","boot_sound",true);slider(effects,"Boot volume","boot_volume",0,100,45);
        LinearLayout archive=panel();title(archive,"Archive & help");row(archive,"Downloads & workers","Manage concurrent transfers","→",()->open(PocketDownloadsActivity.class));row(archive,"Storage overview","Imported IPAs and available space","→",this::storage);row(archive,"Welcome & quick guide","Importing, engines and APK exports","→",()->open(PocketPages.class));row(archive,"About ARMpple iOS",BuildConfig.VERSION_NAME,"→",()->new AlertDialog.Builder(this).setTitle("ARMpple iOS "+BuildConfig.VERSION_NAME).setMessage("Legacy mobile app preservation for Android. Previously CheatMu, PomeArc, PocketArchive and Cosma.\n\nNine embedded iOS HLE engines, Un1box, BREW, Badanaut, ARMFlash, PocketHLE, armbat and Flashpoint Beyond. Compatibility varies by core and app.\n\nCatalog: BerryPVZ/LegStore (MIT). Engine credits and licenses remain in their menus and embedded source notices.\n\nNo Apple firmware or iOS app binaries are bundled.").setPositiveButton("Close",null).show());
    }
    private void storage(){work.execute(()->{try{List<File> all=CosmaFiles.installed(this);long bytes=0;for(File f:all)bytes+=f.length();String message=all.size()+" imported IPAs\n"+PocketLibrary.size(bytes)+" in your library\n"+PocketLibrary.size(CosmaFiles.directory(this).getUsableSpace())+" available\n\nRemoving an IPA through the library keeps its saved game data.";runOnUiThread(()->{if(!isDestroyed())new AlertDialog.Builder(this).setTitle("Storage").setMessage(message).setPositiveButton("Close",null).show();});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,"Storage information unavailable",Toast.LENGTH_SHORT).show();});}});}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(active&&(intent.getBooleanExtra("armpple.return",false)||Intent.ACTION_MAIN.equals(intent.getAction()))){section="Explore";restoreY=0;render();}}
    @Override protected void onResume(){super.onResume();foreground=true;if(ambience!=null)ambience.update(active&&section.equals("Explore"));if(wave!=null)wave.onResume();if(active&&resumed&&section.equals("Explore")){restoreY=scroll.getScrollY();render();}resumed=true;}
    @Override protected void onPause(){foreground=false;if(ambience!=null)ambience.stop();if(wave!=null)wave.onPause();super.onPause();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("section",section);b.putInt("scroll",scroll==null?0:scroll.getScrollY());}
    @Override protected void onDestroy(){if(ambience!=null)ambience.stop();generation++;work.shutdownNow();super.onDestroy();}
}
