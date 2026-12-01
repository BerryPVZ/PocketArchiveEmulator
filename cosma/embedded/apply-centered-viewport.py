from pathlib import Path
import re,xml.etree.ElementTree as ET
root=Path('PomeArc/android');host=root/'app/src/main/java/org/touchhle/android'
p=host/'ArmppleSession.java';s=p.read_text();s=s if 'ArmppleViewport.install(app)' in s else s.replace('app.registerActivityLifecycleCallbacks(new ArmppleSession());','ArmppleViewport.install(app);\n        app.registerActivityLifecycleCallbacks(new ArmppleSession());');p.write_text(s)
java_override='''
    @Override public void setRequestedOrientation(int requested){
        int actual=requested;
        try { actual=(Integer)Class.forName("org.touchhle.android.ArmppleViewport")
            .getMethod("orientation",android.app.Activity.class,int.class).invoke(null,this,requested);
        } catch (ReflectiveOperationException ignored) { }
        super.setRequestedOrientation(actual);
    }
'''
kt_override='''
    override fun setRequestedOrientation(requested: Int) {
        val actual = try { Class.forName("org.touchhle.android.ArmppleViewport")
            .getMethod("orientation", android.app.Activity::class.java, Int::class.javaPrimitiveType)
            .invoke(null, this, requested) as Int
        } catch (_: ReflectiveOperationException) { requested }
        super.setRequestedOrientation(actual)
    }
'''
java=[host/'MainActivity.java',root/'embedded-brew/src/main/java/io/github/brew/handset/GameActivity.java',root/'embedded-brew/src/main/java/io/github/brew/handset/ButtonLayoutActivity.java']
kts=[root/'embedded-armflash/src/main/java/com/armsx/flashpoint/game/GameActivity.kt',root/'embedded-armflash/src/main/java/com/armsx/flashpoint/game/RuffleActivity.kt',root/'embedded-armflash/src/main/java/com/armsx/flashpoint/win/WinActivity.kt',root/'embedded-un1box/src/main/java/org/un1box/android/MainActivity.kt',root/'embedded-bada/source/frontends/pocket-android/app/src/main/java/org/badanaut/emulator/BadaActivity.kt']
for p in java+kts:
 s=p.read_text();
 if 'org.touchhle.android.ArmppleViewport' in s:continue
 pattern=r'\bclass '+p.stem+r'\b[^\{]*\{';m=re.search(pattern,s);assert m,p
 s=s[:m.end()]+(java_override if p.suffix=='.java' else kt_override)+s[m.end():];p.write_text(s)
A='{http://schemas.android.com/apk/res/android}';ET.register_namespace('android',A[1:-1])
for p in [root/'app/src/main/AndroidManifest.xml',root/'embedded-brew/src/main/AndroidManifest.xml',root/'embedded-bada/source/frontends/pocket-android/app/src/main/AndroidManifest.xml',root/'embedded-un1box/src/main/AndroidManifest.xml',root/'embedded-armflash/src/main/AndroidManifest.xml']:
 tree=ET.parse(p);app=tree.getroot().find('application')
 for a in app.findall('activity'):
  name=a.get(A+'name','')
  if name in ['org.touchhle.android.ArmppleActivity','org.touchhle.android.CosmaActivity','org.touchhle.android.PocketPages','org.touchhle.android.PocketLaunchActivity','org.touchhle.android.CosmaExportActivity','org.touchhle.android.PocketDownloadsActivity']:continue
  if a.get(A+'screenOrientation') in ['portrait','sensorPortrait','reversePortrait','userPortrait']:
   ET.SubElement(a,'meta-data',{A+'name':'armpple.portrait_panel',A+'value':'true'})
  a.set(A+'screenOrientation','behind')
 tree.write(p,encoding='unicode')
print('Embedded portrait windows preserve host orientation; runtime requests adapted in',len(java+kts),'activity classes.')
