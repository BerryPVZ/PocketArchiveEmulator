/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;
import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.io.File;
import java.util.*;

public final class PocketDownloadsActivity extends Activity {
    private PocketDownloads downloads;private LinearLayout rows;private TextView summary;private String structure="";
    private Spinner filter;private EditText search;private final Set<String> seen=new HashSet<>();
    private final Map<String,TextView> statuses=new HashMap<>();private final Map<String,ProgressBar> bars=new HashMap<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){public void run(){refresh();handler.postDelayed(this,500);}};
    @Override public void onCreate(Bundle state){super.onCreate(state);downloads=PocketDownloads.get(this);PocketUi.screen(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(1);int pad=PocketUi.dp(this,16);root.setPadding(pad,pad,pad,pad);root.setBackgroundColor(PocketUi.BG);setContentView(root);
        if(Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(pad+b.left,pad+b.top,pad+b.right,pad+b.bottom);return i;});
        TextView title=text("Downloads",28);title.setTypeface(null,android.graphics.Typeface.BOLD);root.addView(title);PocketUi.appear(title,0);summary=text("",14);summary.setTextColor(PocketUi.ACCENT);root.addView(summary);
        LinearLayout controls=new LinearLayout(this);Spinner workers=new Spinner(this);PocketUi.spinner(workers,new String[]{"1 worker","2 workers","3 workers","4 workers","5 workers","6 workers"});workers.setSelection(downloads.queue.limit()-1);controls.addView(workers,new LinearLayout.LayoutParams(0,-2,1));
        filter=new Spinner(this);PocketUi.spinner(filter,new String[]{"All downloads","Active","Completed","Needs attention"});if(state!=null)filter.setSelection(state.getInt("filter",0));controls.addView(filter,new LinearLayout.LayoutParams(0,-2,1));root.addView(controls);
        workers.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int n,long id){downloads.queue.setLimit(n+1);}public void onNothingSelected(AdapterView<?> p){}});
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(PocketUi.INK);search.setHintTextColor(PocketUi.MUTED);search.setHint("Find a download…");search.setTextSize(15);if(state!=null)search.setText(state.getString("search",""));root.addView(search);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){structure="";refresh();}public void afterTextChanged(Editable e){}});
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int n,long id){structure="";refresh();}public void onNothingSelected(AdapterView<?> p){}});
        HorizontalScrollView actionScroll=new HorizontalScrollView(this);actionScroll.setHorizontalScrollBarEnabled(false);LinearLayout actions=new LinearLayout(this);actionScroll.addView(actions);
        actions.addView(button("Retry failed",this::retryFailed),PocketUi.spaced(this,-2,-2));actions.addView(button("Cancel all",()->new AlertDialog.Builder(this).setMessage("Cancel all active downloads?").setPositiveButton("Cancel downloads",(d,w)->downloads.queue.cancelAll()).setNegativeButton("Keep downloading",null).show()),PocketUi.spaced(this,-2,-2));actions.addView(button("Clear history",()->downloads.queue.clearFinished()),PocketUi.spaced(this,-2,-2));root.addView(actionScroll);
        ScrollView scroll=new ScrollView(this);rows=new LinearLayout(this);rows.setOrientation(1);scroll.addView(rows);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));root.addView(button("Back to archive",this::finish));
    }
    private void retryFailed(){int n=0;for(PocketTransferQueue.Job j:downloads.queue.snapshot())if(j.state==PocketTransferQueue.State.FAILED||j.state==PocketTransferQueue.State.INTERRUPTED){downloads.retry(j);n++;}Toast.makeText(this,n==0?"No failed or interrupted downloads":n+" downloads queued again from the beginning",Toast.LENGTH_LONG).show();}
    private TextView text(String s,int size){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(PocketUi.INK);v.setPadding(0,8,0,8);return v;}
    private Button button(String s,Runnable run){Button b=new Button(this);b.setText(s);PocketUi.button(b,false);b.setOnClickListener(v->run.run());return b;}
    @Override protected void onResume(){super.onResume();handler.post(poll);}
    @Override protected void onPause(){handler.removeCallbacks(poll);super.onPause();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("filter",filter.getSelectedItemPosition());b.putString("search",search.getText().toString());}
    private boolean matches(PocketTransferQueue.Job j,int f){return f==0||f==1&&j.active()||f==2&&j.state==PocketTransferQueue.State.COMPLETED||f==3&&!j.active()&&j.state!=PocketTransferQueue.State.COMPLETED;}
    private void refresh(){if(rows==null||isDestroyed())return;
        List<PocketTransferQueue.Job> all=downloads.queue.snapshot();List<PocketTransferQueue.Job> jobs=new ArrayList<>();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);int selected=filter.getSelectedItemPosition();for(PocketTransferQueue.Job j:all)if(matches(j,selected)&&j.title.toLowerCase(Locale.ROOT).contains(q))jobs.add(j);Collections.reverse(jobs);
        summary.setText(downloads.queue.runningCount()+" running  ·  "+downloads.queue.activeCount()+" active  ·  "+jobs.size()+" shown");
        StringBuilder key=new StringBuilder(selected+"/"+q);for(PocketTransferQueue.Job j:jobs)key.append(j.id).append(j.state).append(j.cancelled);
        if(!key.toString().equals(structure)||rows.getChildCount()==0){structure=key.toString();rows.removeAllViews();statuses.clear();bars.clear();if(jobs.isEmpty()){TextView empty=text(all.isEmpty()?"Your download queue is empty.\nAdd an app from Discover to get started.":"No downloads match this filter.",17);empty.setTextColor(PocketUi.MUTED);rows.addView(empty);}
            for(PocketTransferQueue.Job j:jobs){LinearLayout row=new LinearLayout(this);row.setOrientation(1);int pad=PocketUi.dp(this,14);row.setPadding(pad,pad,pad,pad);row.setBackground(PocketUi.card(this));rows.addView(row,PocketUi.spaced(this,-1,-2));TextView title=text(j.title,17);title.setTypeface(null,android.graphics.Typeface.BOLD);row.addView(title);TextView status=text("",13);status.setTextColor(PocketUi.MUTED);row.addView(status);statuses.put(j.id,status);ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setProgressTintList(android.content.res.ColorStateList.valueOf(PocketUi.ACCENT));bar.setMax(1000);row.addView(bar);bars.put(j.id,bar);
                if(j.active())row.addView(button(j.cancelled?"Cancelling…":"Cancel",()->downloads.queue.cancel(j)));
                else if(j.state==PocketTransferQueue.State.COMPLETED)row.addView(button("Make APK",()->{if(!new File(j.path).isFile()){Toast.makeText(this,"IPA was removed from the library",Toast.LENGTH_LONG).show();return;}startActivity(new Intent(this,CosmaExportActivity.class).putExtra("cosma.ipa",j.path));}));
                else row.addView(button("Retry from beginning",()->downloads.retry(j)));
                if(seen.add(j.id))PocketUi.appear(row,0);
            }
        }
        for(PocketTransferQueue.Job j:jobs){TextView t=statuses.get(j.id);if(t==null)continue;t.setText(j.status()+" · "+PocketLibrary.size(j.done)+(j.total>0?" / "+PocketLibrary.size(j.total):"")+(j.error.isEmpty()?"":"\n"+j.error));ProgressBar b=bars.get(j.id);b.setIndeterminate(j.active()&&j.total<=0);int value=j.state==PocketTransferQueue.State.COMPLETED?1000:j.total>0?(int)Math.min(1000,j.done*1000/j.total):0;if(Build.VERSION.SDK_INT>=24)b.setProgress(value,PocketUi.motion(this));else b.setProgress(value);}
    }
}
