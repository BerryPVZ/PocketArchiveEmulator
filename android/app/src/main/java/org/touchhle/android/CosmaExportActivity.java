/* SPDX-License-Identifier: MPL-2.0 */
package org.touchhle.android;

import android.app.*;
import android.os.*;
import android.content.*;
import android.net.Uri;
import android.security.keystore.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.math.BigInteger;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import javax.security.auth.x500.X500Principal;

/** Local IPA inspection and signed standalone APK export; no build server. */
public final class CosmaExportActivity extends Activity {
    private LinearLayout box;
    private TextView details,status;
    private ImageView icon;
    private ProgressBar activityProgress;
    private Spinner engines;
    private Button choose,build,save,cancel,download,keep,optionsButton;
    private final Map<String,String> engineOptions=new HashMap<>();
    private String sourceUrl,downloadJobId;
    private File ipa,apk;
    private CosmaIpa.Info info;
    private volatile boolean cancelled,busy;
    private volatile String progress="Choose an IPA to inspect.";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){public void run(){watchDownload();status.setText(progress);if(!isDestroyed())handler.postDelayed(this,400);}};
    @Override public void onCreate(Bundle state){
        super.onCreate(state);sourceUrl=getIntent().getStringExtra("catalog.url");PocketUi.screen(this);
        ScrollView scroll=new ScrollView(this);box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(24,24,24,24);box.setBackgroundColor(PocketUi.BG);scroll.addView(box);setContentView(scroll);PocketUi.appear(box,0);
        if(Build.VERSION.SDK_INT>=35)box.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(24+b.left,24+b.top,24+b.right,24+b.bottom);return i;});
        label("IPA → APK",28);label("A standalone Android wrapper: the selected HLE runs your app automatically, with no app picker. This does not convert iOS code to Android code.",16);
        label("01  /  CHOOSE YOUR APP",12);
        choose=button("Choose IPA",v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,1);}catch(ActivityNotFoundException e){fail(e);}});
        if(sourceUrl!=null){label("From catalog: "+getIntent().getStringExtra("catalog.title"),19);label("Download the source IPA, inspect its actual metadata, then build your APK. The catalog entry alone cannot create a runnable app. A source may be unavailable or incompatible.",14);download=button("Download catalog IPA",v->downloadCatalog());}
        icon=new ImageView(this);box.addView(icon,new LinearLayout.LayoutParams(160,160));icon.setVisibility(View.GONE);
        details=label("Requires a 32-bit ARM slice. Universal 32/64-bit IPAs are allowed with a warning. 64-bit-only and encrypted 32-bit executables are unsupported.",16);
        label("02  /  ENGINE & OPTIONS",12);engines=new Spinner(this);PocketUi.spinner(engines,CosmaEngines.NAMES);engines.setSelection(CosmaEngines.index(getSharedPreferences("cosma",MODE_PRIVATE).getString("engine","berry")));box.addView(engines);
        label("Compatibility varies by app and engine. The APK includes the selected engine and your IPA. It needs an ARM64 Android device running Android 6 or later. Keep ARMpple iOS open while building. Only package apps you are entitled to preserve.",14);
        optionsButton=button("Emulator options for this APK",v->{String engine=CosmaEngines.IDS[engines.getSelectedItemPosition()];PocketOptionsUi.show(this,engine,currentOptions(engine),value->engineOptions.put(engine,value));});
        label("03  /  BUILD & SAVE",12);
        activityProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);activityProgress.setIndeterminate(true);activityProgress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(PocketUi.ACCENT));activityProgress.setVisibility(View.GONE);box.addView(activityProgress);
        build=button("Build standalone APK",v->build());PocketUi.button(build,true);build.setEnabled(false);
        status=label(progress,16);cancel=button("Cancel build",v->{if(downloadJobId!=null){PocketTransferQueue.Job j=PocketDownloads.get(this).queue.find(downloadJobId);if(j!=null)PocketDownloads.get(this).queue.cancel(j);}else cancelled=true;progress="Cancelling…";});cancel.setVisibility(View.GONE);
        save=button("Save APK…",v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.android.package-archive").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,apk.getName());try{startActivityForResult(i,2);}catch(ActivityNotFoundException e){fail(e);}});save.setEnabled(false);
        label("Updates require the same signing key. ARMpple iOS keeps your wrapper signing key in this installation’s Android Keystore; uninstalling ARMpple iOS loses that key. Different engines create separate app packages and saves.",14);
        keep=button("Keep this IPA in my library",v->{if(ipa==null||CosmaFiles.busy)return;final File source=ipa;CosmaFiles.transfer(this,info.name+" - "+info.version,()->new FileInputStream(source));progress="Adding IPA to your library. You can check progress on the home screen.";});keep.setEnabled(false);
        button("Downloads / queue",v->startActivity(new Intent(this,PocketDownloadsActivity.class)));
        button("Back",v->onBackPressed());
        String initial=state!=null?state.getString("ipa"):getIntent().getStringExtra("cosma.ipa");
        downloadJobId=state==null?null:state.getString("downloadJobId");if(downloadJobId!=null)working(true);
        if(initial!=null&&downloadJobId==null){File restored=new File(initial);if(restored.isFile())inspect(restored);}
        if(state!=null){for(String e:CosmaEngines.IDS)if(state.containsKey("options:"+e))engineOptions.put(e,state.getString("options:"+e));engines.setSelection(state.getInt("selectedEngine",0));}
        String selected=getIntent().getStringExtra("cosma.engine");if(selected!=null&&state==null)engines.setSelection(CosmaEngines.index(selected));
    }
    private TextView label(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(size==12?PocketUi.ACCENT:size>=18?PocketUi.INK:PocketUi.MUTED);if(size>=18)t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,12,0,12);box.addView(t);return t;}
    private Button button(String s,View.OnClickListener click){Button b=new Button(this);b.setText(s);PocketUi.button(b,false);b.setOnClickListener(click);box.addView(b,PocketUi.spaced(this,-1,-2));return b;}
    @Override protected void onResume(){super.onResume();handler.post(poll);}
    @Override protected void onPause(){handler.removeCallbacks(poll);super.onPause();}
    @Override protected void onDestroy(){if(isFinishing())cancelled=true;handler.removeCallbacksAndMessages(null);super.onDestroy();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(ipa!=null)b.putString("ipa",ipa.getAbsolutePath());if(downloadJobId!=null)b.putString("downloadJobId",downloadJobId);for(String e:CosmaEngines.IDS){if(engineOptions.containsKey(e))b.putString("options:"+e,engineOptions.get(e));}b.putInt("selectedEngine",engines.getSelectedItemPosition());}
    @Override public void onBackPressed(){if(downloadJobId!=null){finish();return;}if(busy)new AlertDialog.Builder(this).setMessage("Cancel the current operation and leave?").setPositiveButton("Leave",(d,w)->{cancelled=true;finish();}).setNegativeButton("Stay",null).show();else super.onBackPressed();}
    private boolean inLibrary(File file){try{return file.getParentFile().equals(CosmaFiles.directory(this));}catch(IOException e){return false;}}
    private void working(boolean value){busy=value;if(activityProgress!=null)activityProgress.setVisibility(value?View.VISIBLE:View.GONE);if(optionsButton!=null)optionsButton.setEnabled(!value);choose.setEnabled(!value);if(download!=null)download.setEnabled(!value);if(keep!=null)keep.setEnabled(!value&&info!=null&&ipa!=null&&!inLibrary(ipa));engines.setEnabled(!value);build.setEnabled(!value&&info!=null&&info.rejection()==null);cancel.setVisibility(value?View.VISIBLE:View.GONE);save.setEnabled(!value&&apk!=null&&apk.isFile());}
    private void check(String message)throws IOException{if(cancelled||isDestroyed())throw new IOException("Operation cancelled");progress=message;}
    private void fail(Exception e){progress="Failed: "+(e.getMessage()==null?e.toString():e.getMessage());if(!isDestroyed())working(false);}
    private void inspect(File file){working(true);cancelled=false;info=null;apk=null;icon.setVisibility(View.GONE);details.setText("Inspecting IPA…");new Thread(()->{try{CosmaIpa.Info found=CosmaIpa.analyze(file);runOnUiThread(()->{if(isDestroyed())return;ipa=file;info=found;details.setText(found.name+"\nVersion "+found.version+" · build "+found.androidVersionCode+"\n"+found.bundle+"\n"+android.text.TextUtils.join(", ",found.architectures)+" · minimum iOS "+found.minimumOS+"\n"+found.iconNote+(found.warning()==null?"":"\n\n"+found.warning()));if(found.icon!=null){android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(found.icon,0,found.icon.length);icon.setImageBitmap(bitmap);icon.setVisibility(View.VISIBLE);PocketUi.appear(icon,0);}progress=found.rejection()==null?"Ready to build. Engine compatibility is not guaranteed.":found.rejection();working(false);});}catch(Exception e){runOnUiThread(()->fail(e));}},"cosma-ipa-inspect").start();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(request==1)engineOptions.clear();cancelled=false;working(true);
        new Thread(()->{try{if(request==1){info=null;ipa=null;apk=null;File stage=new File(getCacheDir(),"pocket-input-"+java.util.UUID.randomUUID()+".ipa");try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(stage)){if(in==null)throw new IOException("Cannot open IPA");transfer(in,out,"Reading IPA…");}runOnUiThread(()->{if(!isDestroyed())inspect(stage);});}else if(request==2){try(InputStream in=new FileInputStream(apk);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Cannot write selected document");transfer(in,out,"Saving APK…");}runOnUiThread(()->{progress="APK saved. Open it from your file manager to install.";working(false);});}}catch(Exception e){runOnUiThread(()->fail(e));}},"cosma-export-document").start();
    }
    private void transfer(InputStream in,OutputStream out,String message)throws IOException{byte[] bytes=new byte[65536];int n;long total=0;while((n=in.read(bytes))!=-1){check(message+" "+total/(1024*1024)+" MB");out.write(bytes,0,n);total+=n;}out.flush();}
    private void downloadCatalog(){
        if(sourceUrl==null)return;cancelled=false;info=null;ipa=null;apk=null;working(true);details.setText("Downloading source IPA…");icon.setVisibility(View.GONE);
        PocketTransferQueue.Job job=PocketDownloads.get(this).enqueue(getIntent().getStringExtra("catalog.title"),sourceUrl);downloadJobId=job.id;cancel.setText("Cancel download");progress="Queued. You can leave this screen and manage it in Downloads.";
    }
    private void watchDownload(){
        if(downloadJobId==null)return;
        PocketTransferQueue.Job job=PocketDownloads.get(this).queue.find(downloadJobId);
        if(job==null){downloadJobId=null;progress="Download history cleared. Find the IPA in your library.";working(false);return;}
        progress=job.status()+": "+PocketLibrary.size(job.done)+(job.total>0?" / "+PocketLibrary.size(job.total):"");
        if(job.active())return;
        downloadJobId=null;cancel.setText("Cancel build");working(false);
        if(job.state==PocketTransferQueue.State.COMPLETED)inspect(new File(job.path));
        else progress=job.status()+(job.error.isEmpty()?"":" — "+job.error)+". Open Downloads to retry.";
    }
    private String currentOptions(String engine){return engineOptions.containsKey(engine)?engineOptions.get(engine):PocketOptionsUi.load(this,ipa,engine);}
    private void build(){
        final String engine=CosmaEngines.IDS[engines.getSelectedItemPosition()];final String chosenOptions=currentOptions(engine);cancelled=false;apk=null;working(true);
        new Thread(()->{try{
            check("Preparing signing key…");KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);String alias="cosma-wrapper-v1";
            if(!store.containsAlias(alias)){KeyPairGenerator generator=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");Calendar expires=Calendar.getInstance();expires.add(Calendar.YEAR,30);generator.initialize(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_SIGN|KeyProperties.PURPOSE_VERIFY).setKeySize(2048).setDigests(KeyProperties.DIGEST_SHA256,KeyProperties.DIGEST_SHA512).setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1).setCertificateSubject(new X500Principal("CN=Cosma local IPA wrappers")).setCertificateSerialNumber(BigInteger.ONE).setCertificateNotBefore(new Date(0)).setCertificateNotAfter(expires.getTime()).build());generator.generateKeyPair();}
            PrivateKey key=(PrivateKey)store.getKey(alias,null);X509Certificate certificate=(X509Certificate)store.getCertificate(alias);
            String fileName=info.name.replaceAll("[^a-zA-Z0-9._-]","_");if(fileName.length()>80)fileName=fileName.substring(0,80);
            File result=new File(getCacheDir(),"ARMpple iOS-"+fileName+"-"+engine+".apk");
            TypedValue iconValue=new TypedValue();getResources().getValue(R.drawable.cosma_wrapper_icon,iconValue,true);
            CosmaApkPackager.build(new File(getApplicationInfo().sourceDir),ipa,result,getPackageName(),R.drawable.cosma_wrapper_icon,iconValue.string.toString(),engine,chosenOptions,key,certificate,this::check);
            runOnUiThread(()->{if(isDestroyed())return;apk=result;progress="APK ready: "+result.length()/(1024*1024)+" MB. Tap Save APK.";working(false);PocketUi.appear(save,0);});
        }catch(Exception e){runOnUiThread(()->fail(e));}},"cosma-apk-build").start();
    }
}
