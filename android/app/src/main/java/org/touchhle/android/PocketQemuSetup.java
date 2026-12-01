/* SPDX-License-Identifier: GPL-2.0-or-later */
package org.touchhle.android;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
import java.io.*;
import java.nio.channels.*;
import java.util.*;

public final class PocketQemuSetup extends Activity {
    private TextView status;private LinearLayout body;private File selected;private boolean busy;
    File root(){File f=new File(getFilesDir(),"qemu-devices");f.mkdirs();return f;}
    @Override public void onCreate(Bundle state){super.onCreate(state);PocketUi.screen(this);show();}
    void button(String title,Runnable action){Button b=new Button(this);b.setText(title);b.setAllCaps(false);PocketUi.button(b,false);body.addView(b);b.setOnClickListener(v->{if(!busy)action.run();});}
    void show(){ScrollView scroll=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(24,24,24,24);scroll.addView(body);setContentView(scroll);
        status=new TextView(this);status.setTextColor(PocketUi.INK);status.setTextSize(17);body.addView(status);
        if(Build.VERSION.SDK_INT<29){status.setText("Experimental QEMU requires Android 10 or newer. HLE engines remain available.");return;}
        button("Import LightTouch .itbase",()->pick(81));
        File[] dirs=root().listFiles(f->f.isDirectory()&&new File(f,"base/device.lock.json").isFile());if(dirs==null)dirs=new File[0];Arrays.sort(dirs,Comparator.comparing(File::getName));
        final File[] devices=dirs;String[] labels=new String[dirs.length];for(int i=0;i<dirs.length;i++){try{org.json.JSONObject lock=PocketQemuDevice.validate(new File(dirs[i],"base"));labels[i]="iPod touch 2G · "+lock.optString("product_version",lock.optString("build"))+" · "+dirs[i].getName().substring(0,8);}catch(Exception e){labels[i]=dirs[i].getName();}}
        Spinner list=new Spinner(this);list.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));body.addView(list);
        list.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> v){}public void onItemSelected(AdapterView<?> v,android.view.View w,int pos,long id){selected=devices[pos];update();}});
        if(dirs.length>0){int chosen=0;for(int i=0;i<dirs.length;i++)if(dirs[i].equals(selected))chosen=i;selected=dirs[chosen];list.setSelection(chosen);}
        button("Import bootrom_240_4 for selected device",()->{if(selected!=null)pick(82);else Toast.makeText(this,"Import an .itbase first",Toast.LENGTH_LONG).show();});
        button("Import LightTouch armv6.itpack guest tools",()->{if(selected!=null)pick(83);else Toast.makeText(this,"Import an .itbase first",Toast.LENGTH_LONG).show();});
        button("Start experimental device",()->{if(selected==null)return;try{PocketQemuDevice.validate(new File(selected,"base"));PocketQemuDevice.required(selected,"bootrom.bin");startActivity(new Intent(this,PocketQemuActivity.class).putExtra("device",selected.getName()));}catch(Exception e){error(e);}});
        button("View last boot log",()->{if(selected==null)return;try{File f=new File(selected,"serial.log");try(RandomAccessFile in=new RandomAccessFile(f,"r")){in.seek(Math.max(0,in.length()-16000));byte[] b=new byte[(int)(in.length()-in.getFilePointer())];in.readFully(b);new AlertDialog.Builder(this).setTitle("QEMU boot log").setMessage(new String(b,"UTF-8")).setPositiveButton("Close",null).show();}}catch(Exception e){error(e);}});
        button("QEMU credits and licenses",()->{try{java.util.List<String> files=new java.util.ArrayList<>();licenses("cosma/qemu/notices",files);new AlertDialog.Builder(this).setTitle("QEMU licenses").setItems(files.toArray(new String[0]),(dialog,index)->{try(InputStream in=getAssets().open(files.get(index))){new AlertDialog.Builder(this).setTitle("License / notice").setMessage(new String(CosmaIpa.read(in,4*1024*1024),"UTF-8")).setPositiveButton("Close",null).show();}catch(Exception e){error(e);}}).setNegativeButton("Close",null).show();}catch(Exception e){error(e);}});
        TextView help=new TextView(this);help.setTextColor(PocketUi.MUTED);help.setText("Experimental full-system emulator, separate from the HLE picker and IPA-to-APK exporter.\n\nImport a prepared n72ap .itbase from LightTouch, its bootrom_240_4, and optionally a matching armv6.itpack. Guest tools already installed in the base remain usable. Imports create private device storage; the original file is never modified.\n\nThis first port supports iPod touch 2G only. Network and IPA installation/auto-launch inside QEMU are not yet integrated. Start with apps already installed in your prepared image. No firmware is bundled. On-device boot and graphics still need validation.");body.addView(help);update();
    }
    void licenses(String path,java.util.List<String> files)throws IOException {String[] names=getAssets().list(path);if(names==null)return;for(String name:names){String next=path+"/"+name;String[] children=getAssets().list(next);if(children!=null&&children.length>0)licenses(next,files);else if(!name.endsWith(".json"))files.add(next);}}
    void update(){if(status!=null)status.setText("QEMU iOS · Experimental\n"+(selected==null?"Import a prepared device to begin.":selected.getName()+"\nBoot ROM: "+(new File(selected,"bootrom.bin").isFile()?"imported":"needed")+" · Guest tools: "+(new File(selected,"offer/offer").isFile()?"update imported":"from base")));}
    void pick(int code){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,code);}catch(ActivityNotFoundException e){error(e);}}
    void error(Exception e){new AlertDialog.Builder(this).setTitle("Device setup").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null||request<81||request>83)return;
        final File device=request==81?new File(root(),UUID.randomUUID().toString()):selected;if(device==null)return;busy=true;ProgressDialog dialog=new ProgressDialog(this);dialog.setTitle("Importing device data");dialog.setMessage("Reading archive…");dialog.setCancelable(false);dialog.show();
        new Thread(()->{Exception failure=null;device.mkdirs();try(RandomAccessFile guard=new RandomAccessFile(new File(device,"session.lock"),"rw");FileChannel channel=guard.getChannel();FileLock lock=channel.tryLock()){
            if(lock==null)throw new IOException("Stop the device before importing files");
            try(InputStream in=getContentResolver().openInputStream(data.getData())){if(in==null)throw new IOException("Cannot open selected file");
                if(request==81){PocketItArchive.unpack(in,new File(device,"base"),32L*1024*1024*1024,(done,total)->{});PocketQemuDevice.validate(new File(device,"base"));}
                else if(request==82){byte[] b=CosmaIpa.read(in,2*1024*1024);if(b.length!=65536&&b.length!=131072)throw new IOException("Expected the 64/128 KiB iPod touch 2G bootrom_240_4");File temp=new File(device,"bootrom.tmp");try(OutputStream out=new FileOutputStream(temp)){out.write(b);}if(!temp.renameTo(new File(device,"bootrom.bin")))throw new IOException("Cannot save boot ROM");}
                else{File tools=new File(device,"tools.new");PocketItArchive.remove(tools);try{PocketItArchive.unpack(in,tools,512L*1024*1024,(done,total)->{});PocketQemuDevice.composeOffer(tools,device);}finally{PocketItArchive.remove(tools);}}
            }
        }catch(Exception e){failure=e;if(request==81)PocketItArchive.remove(device);}final Exception error=failure;runOnUiThread(()->{busy=false;dialog.dismiss();if(isDestroyed())return;if(error!=null)error(error);else{selected=device;show();}});},"qemu-import").start();
    }
}
