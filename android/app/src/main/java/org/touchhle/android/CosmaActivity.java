/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Native Cosma home. The actual HyperHLE engine runs in :emulator. */
public final class CosmaActivity extends Activity {
    private final ExecutorService queries=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private CosmaCatalog catalog;
    private LinearLayout root, content, transferBox;
    private TextView subtitle, transferText, pageText;
    private EditText search;
    private Spinner osFilter,deviceFilter,catalogSort,sizeFilter;
    private LinearLayout catalogControls;
    private final Map<String,Button> navigation=new HashMap<>();
    private Button noteFilter;
    private String shownKey="";
    private LinearLayout libraryControls;
    private Spinner librarySort;
    private CheckBox onlyStarred;
    private Button previous, next, cancel;
    private GridView list;
    private final List<CosmaCatalog.App> apps=new ArrayList<>();
    private final List<File> files=new ArrayList<>();
    private SharedPreferences prefs;
    private ArmppleWave archiveWave;
    private boolean filtersExpanded=false;
    private String tab="library";
    private int page=0, seenRevision=-1;
    private volatile int generation=0;
    private int downloadCompleted=-1;
    private boolean wrapperMode=false;
    private boolean ready=false, more=false, displayedLocal=true;
    private static final int INK=PocketUi.INK, MUTED=PocketUi.MUTED, BLUE=PocketUi.ACCENT, BG=PocketUi.BG, CARD=PocketUi.SURFACE;
    private final Runnable delayedSearch=()->{page=0;refresh();};
    private final Runnable poll=new Runnable(){ public void run(){
        if(isFinishing() || isDestroyed()) return;
        transferBox.setVisibility(CosmaFiles.status.isEmpty()?View.GONE:View.VISIBLE);
        transferText.setText(CosmaFiles.status+(CosmaFiles.busy && CosmaFiles.done>0?"\n"+size(CosmaFiles.done)+(CosmaFiles.total>0?" / "+size(CosmaFiles.total):""):""));
        cancel.setVisibility(CosmaFiles.busy?View.VISIBLE:View.GONE);
        int completed=0;for(PocketTransferQueue.Job job:PocketDownloads.get(CosmaActivity.this).queue.snapshot())if(job.state==PocketTransferQueue.State.COMPLETED)completed++;if(completed!=downloadCompleted){downloadCompleted=completed;if(ready&&(tab.equals("library")||tab.equals("history")))refresh();}
        if(seenRevision!=CosmaFiles.revision) { seenRevision=CosmaFiles.revision; if(tab.equals("library")||tab.equals("history")) refresh(); }
        handler.postDelayed(this,500);
    }};
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if(CosmaWrapperRuntime.startIfEmbedded(this)){wrapperMode=true;return;}
        PocketUi.screen(this);
        prefs=getSharedPreferences("cosma",MODE_PRIVATE);
        if(!prefs.getBoolean("welcome_complete",false)){wrapperMode=true;startActivity(new Intent(this,PocketPages.class));finish();return;}
        tab=getIntent().getStringExtra("armpple.tab")==null?"library":getIntent().getStringExtra("armpple.tab");
        if(state!=null) {tab=state.getString("tab","library");page=state.getInt("page");}
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(16),dp(16),dp(16),dp(8));android.widget.FrameLayout glassStage=new android.widget.FrameLayout(this);archiveWave=new ArmppleWave(this);glassStage.addView(archiveWave,new android.widget.FrameLayout.LayoutParams(-1,-1));glassStage.addView(root,new android.widget.FrameLayout.LayoutParams(-1,-1));setContentView(glassStage);
        // Android 15 edge-to-edge keeps controls out of system bars.
        if(Build.VERSION.SDK_INT>=35) root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(dp(16)+bars.left,dp(16)+bars.top,dp(16)+bars.right,dp(8)+bars.bottom);return insets;
        });
        boolean wide=getResources().getConfiguration().screenWidthDp>600
                && getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        final LinearLayout controls, bodyRoot;
        if(wide){
            root.setOrientation(LinearLayout.HORIZONTAL);
            controls=new LinearLayout(this);controls.setOrientation(LinearLayout.VERTICAL);controls.setPadding(0,0,dp(14),0);
            bodyRoot=new LinearLayout(this);bodyRoot.setOrientation(LinearLayout.VERTICAL);
            root.addView(controls,new LinearLayout.LayoutParams(dp(250),-1));
            root.addView(bodyRoot,new LinearLayout.LayoutParams(0,-1,1));
        }else{controls=root;bodyRoot=root;}
        LinearLayout header=row();
        TextView title=text("Explore",wide?23:27,INK);title.setTypeface(null,Typeface.BOLD);title.setLetterSpacing(-.03f);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button downloads=button("↓",v->startActivity(new Intent(this,PocketDownloadsActivity.class)));downloads.setContentDescription("Downloads and workers");header.addView(downloads,PocketUi.spaced(this,dp(44),dp(44)));
        Button tools=button("‹",v->finish());tools.setContentDescription("Back to home");header.addView(tools,PocketUi.spaced(this,dp(44),dp(44)));controls.addView(header);
        subtitle=text("OLD APPS. NEW POCKET.   /   "+BuildConfig.VERSION_NAME,11,BLUE);subtitle.setPadding(0,dp(8),0,dp(12));subtitle.setLetterSpacing(.09f);controls.addView(subtitle);
        HorizontalScrollView quickScroll=new HorizontalScrollView(this);quickScroll.setHorizontalScrollBarEnabled(false);LinearLayout quick=row();quickScroll.addView(quick);
        Button add=button("＋ Import IPA",v->pick());PocketUi.tab(add,false);quick.addView(add,PocketUi.spaced(this,-2,dp(46)));
        Button export=button("Make APK",v->startActivity(new Intent(this,CosmaExportActivity.class)));PocketUi.tab(export,false);quick.addView(export,PocketUi.spaced(this,-2,dp(46)));
        controls.addView(quickScroll);
        LinearLayout searchRow=row();search=new EditText(this);search.setSingleLine(true);search.setTextColor(INK);search.setHintTextColor(MUTED);search.setHint("Search your archive…");search.setTextSize(15);search.setPadding(dp(14),dp(10),dp(14),dp(10));search.setBackground(PocketUi.panel(this,CARD));
        LinearLayout.LayoutParams searchLayout=PocketUi.spaced(this,0,dp(48));searchLayout.weight=1;searchRow.addView(search,searchLayout);Button clear=button("×",v->search.setText(""));clear.setContentDescription("Clear search");searchRow.addView(clear,PocketUi.spaced(this,dp(44),dp(44)));Button filterButton=button("☷",v->{filtersExpanded=!filtersExpanded;refresh();});filterButton.setContentDescription("Show or hide filters");searchRow.addView(filterButton,PocketUi.spaced(this,dp(44),dp(44)));bodyRoot.addView(searchRow);
        if(state!=null)search.setText(state.getString("query",""));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int before,int count){handler.removeCallbacks(delayedSearch);handler.postDelayed(delayedSearch,250);}public void afterTextChanged(Editable e){}});
        HorizontalScrollView filterScroll=new HorizontalScrollView(this);filterScroll.setHorizontalScrollBarEnabled(false);catalogControls=row();filterScroll.addView(catalogControls);bodyRoot.addView(filterScroll);filterScroll.setTag("catalogFilters");
        osFilter=new Spinner(this);PocketUi.spinner(osFilter,new String[]{"All iOS versions","iOS 2 minimum","iOS 3 minimum","iOS 4 minimum","iOS 5 minimum","iOS 6 minimum","iOS 7 minimum","iOS 8 minimum","iOS 9 minimum","iOS 10 minimum"});
        deviceFilter=new Spinner(this);PocketUi.spinner(deviceFilter,new String[]{"All devices","iPhone","iPad"});catalogSort=new Spinner(this);PocketUi.spinner(catalogSort,new String[]{"Name A–Z","Smallest first","Largest first"});sizeFilter=new Spinner(this);PocketUi.spinner(sizeFilter,new String[]{"Any size","Up to 100 MB","Up to 500 MB"});
        for(Spinner spinner:new Spinner[]{osFilter,deviceFilter,catalogSort,sizeFilter})catalogControls.addView(spinner,PocketUi.spaced(this,dp(158),dp(44)));
        if(state!=null){osFilter.setSelection(state.getInt("os",0));deviceFilter.setSelection(state.getInt("device",0));catalogSort.setSelection(state.getInt("catalogSort",0));sizeFilter.setSelection(state.getInt("size",0));}
        AdapterView.OnItemSelectedListener filterListener=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){page=0;refresh();}public void onNothingSelected(AdapterView<?> p){}};
        for(Spinner spinner:new Spinner[]{osFilter,deviceFilter,catalogSort,sizeFilter})spinner.setOnItemSelectedListener(filterListener);
        HorizontalScrollView libraryScroll=new HorizontalScrollView(this);libraryScroll.setHorizontalScrollBarEnabled(false);libraryControls=row();libraryScroll.addView(libraryControls);bodyRoot.addView(libraryScroll);
        librarySort=new Spinner(this);PocketUi.spinner(librarySort,new String[]{"Name A–Z","Recently opened","Recently added","Largest first"});librarySort.setSelection(prefs.getInt("library_sort",0));libraryControls.addView(librarySort,PocketUi.spaced(this,dp(165),dp(44)));
        onlyStarred=new CheckBox(this);onlyStarred.setText("★ Favorites");onlyStarred.setTextColor(BLUE);onlyStarred.setButtonTintList(android.content.res.ColorStateList.valueOf(BLUE));onlyStarred.setChecked(prefs.getBoolean("local_star_filter",false));libraryControls.addView(onlyStarred);
        noteFilter=button("My status ▾",v->{String[] labels={"All my apps","Not tested","Playable for me","Has issues","Won’t launch"};new AlertDialog.Builder(this).setTitle("My status · selected app engine").setSingleChoiceItems(labels,prefs.getInt("note_filter",0),(d,w)->{prefs.edit().putInt("note_filter",w).apply();d.dismiss();refresh();}).setNegativeButton("Cancel",null).show();});libraryControls.addView(noteFilter,PocketUi.spaced(this,-2,dp(44)));
        librarySort.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> a,View v,int position,long id){prefs.edit().putInt("library_sort",position).apply();refresh();}public void onNothingSelected(AdapterView<?> a){}});onlyStarred.setOnCheckedChangeListener((v,checked)->{prefs.edit().putBoolean("local_star_filter",checked).apply();refresh();});
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);bodyRoot.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        list=new GridView(this);list.setNumColumns(GridView.AUTO_FIT);list.setColumnWidth(dp(144));list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);list.setHorizontalSpacing(dp(10));list.setVerticalSpacing(dp(14));list.setGravity(Gravity.TOP);list.setCacheColorHint(BG);list.setSelector(new android.graphics.drawable.ColorDrawable(0x2455bfff));list.setClipToPadding(false);list.setPadding(0,dp(12),0,dp(12));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setOnItemLongClickListener((a,v,pos,id)->{if(displayedLocal&&pos<files.size()){launch(files.get(pos));return true;}return false;});
        list.setOnItemClickListener((p,v,pos,id)->{if(displayedLocal){if(pos<files.size())localDetails(files.get(pos));}else if(pos<apps.size())details(apps.get(pos));});
        TextView empty=text("Loading your archive…",17,MUTED);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(24),dp(16),dp(24),dp(16));content.addView(empty,new LinearLayout.LayoutParams(-1,-1));list.setEmptyView(empty);
        LinearLayout pages=row();previous=button("‹",v->{if(page>0){page--;refresh();}});previous.setContentDescription("Previous page");next=button("›",v->{if(more){page++;refresh();}});next.setContentDescription("Next page");pageText=text("",12,MUTED);pageText.setGravity(Gravity.CENTER);pages.addView(previous,PocketUi.spaced(this,dp(44),dp(44)));pages.addView(pageText,new LinearLayout.LayoutParams(0,-2,1));pages.addView(next,PocketUi.spaced(this,dp(44),dp(44)));bodyRoot.addView(pages);
        transferBox=row();transferBox.setPadding(dp(10),dp(8),dp(10),dp(8));transferBox.setBackground(bg(CARD));transferText=text("",13,INK);transferBox.addView(transferText,new LinearLayout.LayoutParams(0,-2,1));cancel=button("Cancel",v->CosmaFiles.cancel());transferBox.addView(cancel);bodyRoot.addView(transferBox);
        LinearLayout tabs=row();if(wide)tabs.setOrientation(LinearLayout.VERTICAL);
        for(String t:new String[]{"library","catalog","favorites","history"}){Button b=button(t.equals("favorites")?"Saved":t.equals("library")?"Library":t.equals("history")?"History":"Catalog",v->{tab=t;page=0;refresh();});navigation.put(t,b);LinearLayout.LayoutParams lp=PocketUi.spaced(this,wide?-1:0,dp(48));if(!wide)lp.weight=1;tabs.addView(b,lp);}
        (wide?controls:bodyRoot).addView(tabs);PocketUi.appear(header,0);
        if(getIntent().getBooleanExtra("pocket.import",false)){getIntent().removeExtra("pocket.import");handler.post(this::pick);}
        String openPath=getIntent().getStringExtra("armpple.open");if(state==null&&openPath!=null){File chosen=new File(openPath);if(chosen.isFile())handler.post(()->launch(chosen));}
        String detailsPath=getIntent().getStringExtra("armpple.details");if(state==null&&detailsPath!=null){File chosen=new File(detailsPath);if(chosen.isFile())handler.post(()->localDetails(chosen));}
        queries.execute(()->{try{catalog=new CosmaCatalog(getApplicationContext());int count=catalog.count();runOnUiThread(()->{if(isDestroyed())return;ready=true;subtitle.setText(String.format(Locale.US,"%,d catalog entries · 9 HLE engines",count));refresh();});}catch(Exception e){runOnUiThread(()->{ready=true;subtitle.setText("Catalog unavailable: "+e.getMessage());refresh();});}});
    }
    @Override protected void onResume(){super.onResume();if(wrapperMode)return;if(archiveWave!=null)archiveWave.onResume();handler.post(poll);if(ready)refresh();}
    @Override protected void onPause(){if(archiveWave!=null)archiveWave.onPause();handler.removeCallbacks(poll);super.onPause();}
    @Override protected void onDestroy(){generation++;handler.removeCallbacksAndMessages(null);queries.execute(()->{if(catalog!=null)catalog.close();});queries.shutdown();super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(wrapperMode)return;b.putString("tab",tab);b.putString("query",search.getText().toString());b.putInt("page",page);b.putInt("os",osFilter.getSelectedItemPosition());b.putInt("device",deviceFilter.getSelectedItemPosition());b.putInt("catalogSort",catalogSort.getSelectedItemPosition());b.putInt("size",sizeFilter.getSelectedItemPosition());}
    private Set<String> favorites(){return new HashSet<>(prefs.getStringSet("favorites",Collections.emptySet()));}
    private void refresh(){
        if(!ready || isDestroyed())return;
        list.setEnabled(false);
        final int token=++generation;final String q=search.getText().toString(); final boolean local=tab.equals("library")||tab.equals("history"), fav=tab.equals("favorites");final int offset=page*60;final int os=osFilter.getSelectedItemPosition()==0?0:osFilter.getSelectedItemPosition()+1;final Set<String> stars=favorites();
        ((View)catalogControls.getParent()).setVisibility(!local&&filtersExpanded?View.VISIBLE:View.GONE);((View)libraryControls.getParent()).setVisibility(local&&filtersExpanded?View.VISIBLE:View.GONE);
        for(Map.Entry<String,Button> n:navigation.entrySet())PocketUi.tab(n.getValue(),n.getKey().equals(tab));
        search.setHint(local?"Search apps or your notes…":"Search titles, bundle IDs, versions…");
        final int device=deviceFilter.getSelectedItemPosition()==1?2:deviceFilter.getSelectedItemPosition()==2?4:0;
        final int catalogOrder=catalogSort.getSelectedItemPosition(),maxMb=sizeFilter.getSelectedItemPosition()==1?100:sizeFilter.getSelectedItemPosition()==2?500:0;
        final int personalFilter=Math.max(0,Math.min(4,prefs.getInt("note_filter",0)));noteFilter.setText(personalFilter==0?"My status ▾":PocketNotes.LABELS[personalFilter-1]+" ▾");
        final String viewKey=tab+"|"+q+"|"+page+"|"+os+"|"+device+"|"+catalogOrder+"|"+maxMb+"|"+personalFilter;
        final boolean animate=!viewKey.equals(shownKey);
        final int sort=tab.equals("history")?1:librarySort.getSelectedItemPosition();final boolean starredOnly=onlyStarred.isChecked();final Set<String> localStars=new HashSet<>(prefs.getStringSet("local_favorites",Collections.emptySet()));
        queries.execute(()->{
            List<CosmaCatalog.App> found=new ArrayList<>();List<File> owned=new ArrayList<>();Map<String,String> names=new HashMap<>();String error=null;
            try{if(local){for(File f:CosmaFiles.installed(this)){if(token!=generation)return;PocketLibrary.Entry e=(sort==0||!q.isEmpty())?PocketLibrary.load(f):PocketLibrary.peek(f);names.put(f.getPath(),e==null?f.getName():e.name);String searchable=PocketNotes.note(this,f)+" "+f.getName()+" "+(e==null?"":e.name+" "+e.bundle+" "+e.version);if((!tab.equals("history")||prefs.getLong("played:"+f.getName(),0)>0)&&searchable.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))&&(!starredOnly||localStars.contains(f.getName()))&&(personalFilter==0||PocketNotes.status(this,f)==personalFilter-1))owned.add(f);}
                owned.sort((a,b)->{int c=sort==1?Long.compare(prefs.getLong("played:"+b.getName(),0),prefs.getLong("played:"+a.getName(),0)):sort==2?Long.compare(b.lastModified(),a.lastModified()):sort==3?Long.compare(b.length(),a.length()):0;return c!=0?c:names.get(a.getPath()).compareToIgnoreCase(names.get(b.getPath()));});}else if(catalog!=null)found=catalog.search(q,os,fav,stars,offset,device,catalogOrder,maxMb);else error="Catalog could not be opened.";}catch(Exception e){error=e.getMessage();}
            final List<CosmaCatalog.App> results=found;final String failure=error;
            runOnUiThread(()->{
                if(isDestroyed()||token!=generation)return;
                shownKey=viewKey;displayedLocal=local;list.setEnabled(true);
                apps.clear();files.clear();files.addAll(owned);more=results.size()>60;
                apps.addAll(results.subList(0,Math.min(60,results.size())));
                final boolean[] entered=new boolean[6];
                list.setAdapter(new BaseAdapter(){
                    public int getCount(){return local?files.size():apps.size();}public Object getItem(int p){return local?files.get(p):apps.get(p);}public long getItemId(int p){return p;}
                    public View getView(int p,View old,android.view.ViewGroup parent){
                        LinearLayout card=new LinearLayout(CosmaActivity.this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(10),dp(12),dp(10),dp(8));card.setMinimumHeight(dp(212));
                        String name=local?PocketLibrary.name(files.get(p)):apps.get(p).title;
                        TextView icon=text(name.isEmpty()?"◈":name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT),32,BLUE);icon.setGravity(Gravity.CENTER);icon.setBackground(PocketUi.card(CosmaActivity.this));icon.setOutlineProvider(new ViewOutlineProvider(){public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(5));}});icon.setClipToOutline(true);LinearLayout.LayoutParams art=new LinearLayout.LayoutParams(dp(104),dp(104));art.gravity=Gravity.CENTER_HORIZONTAL;card.addView(icon,art);if(!local)CosmaIcons.show(CosmaActivity.this,apps.get(p).icon,catalog.revision,icon);
                        TextView title=text((local?localStars.contains(files.get(p).getName()):stars.contains(""+apps.get(p).id))?"★ "+name:name,14,INK);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setTypeface(null,Typeface.BOLD);title.setGravity(Gravity.CENTER);title.setPadding(0,dp(10),0,0);card.addView(title,new LinearLayout.LayoutParams(-1,dp(50)));
                        String desc=local?size(files.get(p).length()):("v"+apps.get(p).version+" · iOS "+CosmaCatalog.os(apps.get(p).os)+"+");
                        TextView detail=text(desc,11,MUTED);detail.setMaxLines(2);detail.setGravity(Gravity.CENTER);card.addView(detail,new LinearLayout.LayoutParams(-1,dp(34)));if(local)PocketLibrary.bind(files.get(p),icon,title,null,localStars.contains(files.get(p).getName()));if(animate&&p<6&&!entered[p]){entered[p]=true;PocketUi.appear(card,p*25);}return card;
                    }
                });
                ((TextView)list.getEmptyView()).setText(failure!=null?failure:local?"No apps match this view.\nImport an IPA, or clear search and filters.":"No matching apps.\nTry another name or iOS filter.");
                previous.setVisibility(local?View.GONE:View.VISIBLE);next.setVisibility(local?View.GONE:View.VISIBLE);previous.setEnabled(!local&&page>0);next.setEnabled(!local&&more);pageText.setText(local?files.size()+" imported":"Page "+(page+1)+" · "+apps.size()+" entries");list.setSelection(0);
            });
        });
    }
    private void details(CosmaCatalog.App a){
        boolean starred=favorites().contains(""+a.id);
        String device=(a.platform&2)!=0?"iPhone":"";if((a.platform&4)!=0)device+=(device.isEmpty()?"":" / ")+"iPad";
        new AlertDialog.Builder(this).setTitle(a.title).setMessage("Version "+a.version+"\n"+a.bundle+"\nMinimum iOS: "+CosmaCatalog.os(a.os)+"\n"+device+" · "+size(a.size*1024)+"\n\nCatalog listing; emulator compatibility is unverified. Later iOS APIs and 64-bit-only apps may not run.")
            .setPositiveButton("Get / make APK",(d,w)->new AlertDialog.Builder(this).setTitle("App source").setItems(new String[]{"Make APK from this entry","Download into library","Open source in browser","Copy source URL"},(dd,which)->{if(which==0){startActivity(new Intent(this,CosmaExportActivity.class).putExtra("catalog.url",a.url).putExtra("catalog.title",a.title+" · "+a.version));}else if(which==1){PocketDownloads.get(this).enqueue(a.title+" - "+a.version+" - "+a.id,a.url);toast("Added to Downloads");}else if(which==2)open(a.url);else{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("App source",a.url));toast("Source copied");}}).show())
            .setNeutralButton(starred?"Unfavorite":"Favorite",(d,w)->{Set<String>s=favorites();if(starred)s.remove(""+a.id);else s.add(""+a.id);prefs.edit().putStringSet("favorites",s).apply();refresh();}).setNegativeButton("Close",null).show();
    }
    private void localDetails(File f){
        ProgressDialog loading=ProgressDialog.show(this,"Inspecting IPA","Reading original metadata…",true,true);
        new Thread(()->{PocketLibrary.Entry entry=PocketLibrary.load(f);runOnUiThread(()->{if(isDestroyed())return;if(!loading.isShowing())return;loading.dismiss();
            new AlertDialog.Builder(this).setTitle(entry.name).setMessage("Version "+entry.version+"\n"+entry.bundle+"\n"+entry.architectures+" · "+size(f.length())+"\n"+CosmaEngines.NAMES[CosmaEngines.index(PocketLibrary.engine(this,f))]+"\nMy status: "+PocketNotes.label(this,f)+(PocketNotes.note(this,f).isEmpty()?"":"\nNotes: "+PocketNotes.note(this,f))+"\n\n"+(entry.problem==null?"Ready to try. Engine compatibility varies.":entry.problem)+(entry.iconNote==null?"":"\n"+entry.iconNote))
                .setPositiveButton("Open app",(d,w)->launch(f)).setNeutralButton("App actions",(d,w)->localActions(f)).setNegativeButton("Close",null).show();
        });},"pocket-details").start();
    }
    private void localActions(File f){
        Set<String> stars=new HashSet<>(prefs.getStringSet("local_favorites",Collections.emptySet()));boolean starred=stars.contains(f.getName());
        new AlertDialog.Builder(this).setTitle(PocketLibrary.name(f)).setItems(new String[]{"Export as standalone APK","Choose engine for this app","Emulator options for this app",starred?"Remove favorite":"Add to favorites","Remove imported IPA","My compatibility notes","Add to home screen"},(d,w)->{
            if(w==0)startActivity(new Intent(this,CosmaExportActivity.class).putExtra("cosma.ipa",f.getAbsolutePath()).putExtra("cosma.engine",PocketLibrary.engine(this,f)));
            else if(w==1){String override=prefs.getString("engine:"+f.getName(),null);String[] options=new String[CosmaEngines.NAMES.length+1];options[0]="Use default engine";System.arraycopy(CosmaEngines.NAMES,0,options,1,CosmaEngines.NAMES.length);new AlertDialog.Builder(this).setTitle("Engine for "+PocketLibrary.name(f)).setSingleChoiceItems(options,override==null?0:CosmaEngines.index(override)+1,(dd,n)->{SharedPreferences.Editor edit=prefs.edit();if(n==0)edit.remove("engine:"+f.getName());else edit.putString("engine:"+f.getName(),CosmaEngines.IDS[n-1]);edit.apply();dd.dismiss();toast("App engine saved");refresh();}).setNegativeButton("Cancel",null).show();}
            else if(w==2)PocketOptionsUi.perApp(this,f,PocketLibrary.engine(this,f));
            else if(w==3){if(starred)stars.remove(f.getName());else stars.add(f.getName());prefs.edit().putStringSet("local_favorites",stars).apply();refresh();}
            else if(w==5)PocketNotes.edit(this,f,this::refresh);
            else if(w==6)PocketShortcuts.pin(this,f);
            else new AlertDialog.Builder(this).setTitle("Remove imported IPA?").setMessage("Saved game data is kept.").setPositiveButton("Remove",(dd,ww)->{if(!f.delete())toast("Could not remove file");refresh();}).setNegativeButton("Cancel",null).show();
        }).setNegativeButton("Close",null).show();
    }
    private void launch(File f){
        String engine=f==null?CosmaEngines.valid(prefs.getString("engine","berry")):PocketLibrary.engine(this,f);
        if(f==null&&engine.equals("taphle")){tab="library";page=0;search.setText("");refresh();toast("Choose an app in your library to launch with tapHLE. Use App actions for engine options.");return;}
        if(f!=null){try{PocketIpaLaunch.start(this,f);}catch(IOException e){toast(e.getMessage());}return;}
        startActivity(new Intent(this,MainActivity.class).putExtra("cosma.engine",engine));
    }
    private void tools(){
        new AlertDialog.Builder(this).setTitle("ARMpple iOS "+BuildConfig.VERSION_NAME).setItems(new String[]{"Downloads / workers","Storage overview",prefs.getBoolean("reduced_motion",false)?"Enable interface animations":"Reduce interface animations","Welcome & quick guide","About / licenses","Catalog snapshot"},(d,w)->{
            if(w==0)startActivity(new Intent(this,PocketDownloadsActivity.class));
            else if(w==1){queries.execute(()->{try{List<File> installed=CosmaFiles.installed(this);long bytes=0;for(File f:installed)bytes+=f.length();final String message=installed.size()+" imported IPAs\n"+size(bytes)+" in your library\n"+size(CosmaFiles.directory(this).getUsableSpace())+" available for apps\n\nAPK export needs temporary space for the IPA, unsigned APK and signed APK. Saved games are separate from imported IPAs.";runOnUiThread(()->{if(!isDestroyed())new AlertDialog.Builder(this).setTitle("Storage").setMessage(message).setPositiveButton("OK",null).show();});}catch(Exception e){runOnUiThread(()->toast(e.getMessage()));}});}
            else if(w==2){boolean reduced=!prefs.getBoolean("reduced_motion",false);prefs.edit().putBoolean("reduced_motion",reduced).apply();toast(reduced?"Interface animations reduced":"Interface animations enabled");}
            else if(w==3)startActivity(new Intent(this,PocketPages.class));else if(w==5)new AlertDialog.Builder(this).setTitle("Bundled LegStore catalog").setMessage(catalog==null?"Catalog unavailable":"Commit "+catalog.revision+"\n"+catalog.count()+" entries for iOS 2–10 / unknown.\nThe catalog refreshes automatically when you install a ARMpple iOS update. Source availability and emulator compatibility can vary.").setPositiveButton("Close",null).show();else about();
        }).setNegativeButton("Close",null).show();
    }
    private void lastOpened(){queries.execute(()->{try{File latest=null;long time=0;for(File f:CosmaFiles.installed(this)){long played=prefs.getLong("played:"+f.getName(),0);if(played>time){latest=f;time=played;}}final File chosen=latest;runOnUiThread(()->{if(isDestroyed())return;if(chosen==null)toast("Open a library app first to use this shortcut");else launch(chosen);});}catch(IOException e){runOnUiThread(()->toast(e.getMessage()));}});}
    private void pick(){if(CosmaFiles.busy){toast("Wait for the current import or cancel it.");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");try{startActivityForResult(i,71);}catch(ActivityNotFoundException e){toast("No Android file picker is installed");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=71||result!=RESULT_OK||data==null||data.getData()==null)return;Uri u=data.getData();String name="Imported app.ipa";try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}CosmaFiles.importUri(this,u,name);}
    private void openSystemEmulator(){
        if(!BuildConfig.EMBEDDED_UN1BOX){
            startActivity(new Intent(this,PocketQemuSetup.class));
            return;
        }
        startActivity(new Intent().setClassName(this,"org.un1box.android.MainActivity"));
    }
    private void about(){new AlertDialog.Builder(this).setTitle("ARMpple iOS "+BuildConfig.VERSION_NAME).setMessage("Legacy mobile app preservation for Android. Formerly PocketArchive and Cosma.\n\nEngines: BerryPVZ/HyperHLE-Fork, KlugKlugTG/HyperHLE-Fork, official touchHLE, ephun/tapHLE and Gitsnup/titaniumHLE (MPL-2.0).\nCatalog: BerryPVZ/LegStore (MIT).\n\nThe catalog covers minimum iOS versions 2–10, plus unknown versions. This is not a claim of full iOS 2–10 emulation.\n\nImport your preserved IPAs or use catalog source links. No Apple firmware or app binaries are bundled.\n\nIPA → APK exports a standalone emulator wrapper. 64-bit-only IPAs are unsupported. Universal IPAs can try their 32-bit ARM slice. Compatibility still depends on the selected engine.\n\nUse Emulator menu for engine settings, controls and licenses.").setPositiveButton("OK",null).setNeutralButton("Credits / licenses",(d,w)->{try{String license;try(InputStream in=getAssets().open("cosma/LegStore-LICENSE.txt")){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1)out.write(b,0,n);license=out.toString("UTF-8");}new AlertDialog.Builder(this).setTitle("LegStore · MIT License").setMessage(license).setPositiveButton("OK",null).show();}catch(IOException e){toast(e.getMessage());}}).show();}
    private void open(String url){try{Uri u=Uri.parse(url);if(!"https".equals(u.getScheme())&&!"http".equals(u.getScheme()))throw new IllegalArgumentException("Unsupported source URL");startActivity(new Intent(Intent.ACTION_VIEW,u));}catch(Exception e){toast("Cannot open source: "+e.getMessage());}}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);return v;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private Button button(String label,View.OnClickListener action){Button b=new Button(this);b.setText(label);b.setTextSize(12);b.setAllCaps(false);b.setTextColor(BLUE);PocketUi.tab(b,false);b.setOnClickListener(action);return b;}
    private GradientDrawable bg(int color){return PocketUi.panel(this,color);}
    private static String size(long n){return n>=1024L*1024*1024?String.format(Locale.US,"%.1f GB",n/(1024.0*1024*1024)):String.format(Locale.US,"%.1f MB",n/(1024.0*1024));}
}
