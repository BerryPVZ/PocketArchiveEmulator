from pathlib import Path
import shutil,zipfile,xml.etree.ElementTree as ET,hashlib,json,re
A='{http://schemas.android.com/apk/res/android}';T='{http://schemas.android.com/tools}';ET.register_namespace('android',A[1:-1]);ET.register_namespace('tools',T[1:-1])
root=Path('PomeArc/android')
for name,repo,sha,apkpath,source in [
 ('armflash','jpolo1224/ARMFlash','75808128011fe8c57d4401b33abf175287eb9ce1','upstream/armflash-ARMFlash-1.6.apk',Path('upstream/armflash/android/app/src/main')),
 ('un1box','KlugKlugTG/Un1box','9cafab8c5c656b5f55e3b02500f54bdb2d405713','upstream/un1box-Un1box-f3ffaa1-arm64-release.apk',Path('upstream/un1box/Android/app/src/main'))]:
 dst=root/('embedded-'+name)/'src/main';shutil.rmtree(dst);shutil.copytree(source,dst)
 # Retain sources for rebuilding, but packaged natives/assets come from the verified upstream APK.
 with zipfile.ZipFile(apkpath) as apk:
  for member in apk.namelist():
   if member.endswith('/'):continue
   if member.startswith('lib/arm64-v8a/') and not Path(member).name.startswith('libandroidx.'):
    target=dst/'jniLibs'/member.removeprefix('lib/')
   elif member.startswith('assets/') and not member.startswith('assets/dexopt/'):target=dst/member
   else:continue
   target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(apk.read(member))
 tree=ET.parse(dst/'AndroidManifest.xml');manifest=tree.getroot();app=manifest.find('application');app.attrib.clear()
 for el in list(manifest):
  if el.get(T+'node')=='remove':manifest.remove(el)
 for el in list(app):
  if el.tag=='profileable' or el.get(T+'node')=='remove' or el.get(A+'name','').startswith('com.discord.socialsdk.'):
   app.remove(el);continue
  n=el.get(A+'name','')
  namespace='com.armsx.flashpoint' if name=='armflash' else 'org.un1box.android'
  if n.startswith('.'):el.set(A+'name',namespace+n)
  for f in list(el.findall('intent-filter')):el.remove(f)
  if el.tag in ['activity','provider','receiver','service']:el.set(A+'exported','false')
  process=el.get(A+'process','')
  if name=='armflash':el.set(A+'process',':armflash'+('_'+process[1:] if process else ''))
  elif process:el.set(A+'process',':un1box_'+process[1:])
  if name=='un1box' and el.tag=='activity':el.set(A+'theme','@style/PomeArcUn1boxTheme')
  if name=='armflash' and el.get(A+'name')=='com.armsx.flashpoint.MainActivity':el.set(A+'theme','@style/Theme.Fp')
 tree.write(dst/'AndroidManifest.xml',encoding='unicode')
 if name=='armflash':
  flavor=Path('upstream/armflash/android/app/src')
  for src in [(flavor/'play/java/com/armsx/flashpoint/update/UpdaterStubs.kt'),(flavor/'github/java/com/armsx/flashpoint/game/FrameGenUi.kt')]:
   target=dst/'java'/src.relative_to(flavor/('play' if 'play' in src.parts else 'github')/'java');target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(src,target)
  p=dst/'java/com/armsx/flashpoint/FpApp.kt';s=p.read_text().replace('getProcessName() == packageName','getProcessName().endsWith(":armflash")').replace('        super.onCreate()','''        super.onCreate()
        try { Class.forName("org.touchhle.android.ArmppleSession")
            .getMethod("install", Application::class.java).invoke(null, this)
        } catch (_: ReflectiveOperationException) { }
        if (!getProcessName().contains(":armflash")) return
''',1);p.write_text(s)
  p=root/'embedded-armflash/build.gradle';p.write_text(p.read_text().replace('1.5 · CheatMu module','1.6 · ARMpple module').replace("'VERSION_CODE','6'","'VERSION_CODE','7'"))
  license=dst/'assets/licenses/armflash';license.mkdir(parents=True,exist_ok=True)
  for src in ['LICENSE','THIRD_PARTY_NOTICES.md']:shutil.copy2(Path('upstream/armflash')/src,license/src)
 else:
  p=dst/'res/values/styles.xml';p.write_text(p.read_text().replace('name="AppTheme"','name="PomeArcUn1boxTheme"'))
  p=root/'embedded-un1box/build.gradle.kts';s=p.read_text().replace('"VERSION_CODE", "13"','"VERSION_CODE", "15"').replace('0.0.13','0.0.15').replace('        buildConfigField("boolean", "JAILBREAK", "false")','        buildConfigField("boolean", "JAILBREAK", "false")\n        buildConfigField("String", "GIT_COMMIT", "\\"9cafab8\\"")');p.write_text(s)
  license=dst/'assets/licenses/un1box';license.mkdir(parents=True,exist_ok=True)
  shutil.copy2('upstream/un1box-PROVENANCE.txt',license/'PROVENANCE.txt')
 for p in (dst/'java').rglob('*.kt'):
  s=p.read_text()
  for process in (['game','discord'] if name=='armflash' else ['engine','firmware']):
   s=s.replace(':'+process+'"',':'+name+'_'+process+'"')
  p.write_text(s)
 provenance={'repository':repo,'commit':sha,'apk_sha256':hashlib.sha256(Path(apkpath).read_bytes()).hexdigest(),'embedded':True}
 if name=='un1box':provenance.update(native_application_commit='4f51981a0aa0fdd3bdffb1fac387c3b1f65bb0e1',native_engine_commit='f3ffaa1d23d33a2dbc9bb976a0f6805889ede92e',documentation_only_difference=True)
 (root/('embedded-'+name)/'UPSTREAM.json').write_text(json.dumps(provenance,indent=2)+'\n')
 print(name,'staged',sha,'native libs',len(list((dst/'jniLibs/arm64-v8a').glob('*.so'))))
