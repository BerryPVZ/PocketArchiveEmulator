#!/usr/bin/env python3
"""Apply the complete source overlay to an extracted PomeArc 1.6.2 base."""
import argparse,pathlib,zipfile,shutil,stat
p=argparse.ArgumentParser(description=__doc__);p.add_argument('archive',type=pathlib.Path);p.add_argument('target',type=pathlib.Path);a=p.parse_args();target=a.target.resolve()
if not (target/'android/app/build.gradle').is_file():p.error('Target must be the extracted PomeArc project root')
with zipfile.ZipFile(a.archive) as z:
 names=set(z.namelist())
 for folder,lib in [('armflash','libfpcore.so'),('un1box','libun1box_jni.so')]:
  assert f'android/embedded-{folder}/src/main/jniLibs/arm64-v8a/{lib}' in names
 for entry in z.infolist():
  path=pathlib.PurePosixPath(entry.filename)
  if path.is_absolute() or '..' in path.parts or stat.S_ISLNK(entry.external_attr>>16):raise ValueError('Unsafe archive entry')
 for folder in ['armflash','un1box','pockethle','armbat']:shutil.rmtree(target/f'android/embedded-{folder}/src/main',ignore_errors=True)
 z.extractall(target)
print('ARMpple source update applied; replaced frontend trees contain no obsolete files.')
