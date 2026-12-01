#!/usr/bin/env python3
"""Restore Android host libraries/assets from the matching signed release APK.
This lets the source-update archive rebuild Android without the old 1.6.2 base.
Embedded-module sources, libraries and assets already reside in the source ZIP.
"""
import argparse,hashlib,json,pathlib,zipfile
p=argparse.ArgumentParser(description=__doc__);p.add_argument('apk',type=pathlib.Path);a=p.parse_args()
project=pathlib.Path(__file__).resolve().parents[2]
expected=json.loads((project/'release-validation.json').read_text())['apk_sha256']
h=hashlib.sha256()
with a.apk.open('rb') as f:
 for data in iter(lambda:f.read(1024*1024),b''):h.update(data)
if h.hexdigest()!=expected:p.error('Use the exact APK matching release-validation.json')
allowed={'libSDL2.so','libc++_shared.so','libEGL_angle.so','libGLESv1_CM_angle.so','libGLESv2_angle.so','libfeature_support_angle.so'}
with zipfile.ZipFile(a.apk) as z:
 for name in z.namelist():
  path=pathlib.PurePosixPath(name)
  if path.is_absolute() or '..' in path.parts:raise ValueError('Unsafe APK path')
  if name.endswith('/'):continue
  if name.startswith('lib/arm64-v8a/') and (path.name in allowed or path.name.startswith('libtouchHLE')):
   output=project/'android/app/jniLibs/arm64-v8a'/path.name
  elif name.startswith(('assets/cosma/','assets/touchHLE_')):
   output=project/'android/app/src/main'/name
  else:continue
  output.parent.mkdir(parents=True,exist_ok=True);output.write_bytes(z.read(name))
print('Matching Android host payload restored. Embedded modules remain staged separately.')
