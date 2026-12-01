#!/usr/bin/env python3
"""Rebuild either additional embedded Reborn core from its pinned Git bundle.
Requires Rust 1.99.1, cargo-ndk, NDK 25.2.9519653, CMake 3.31.6 and Boost 1.81.
Submodule initialization needs network access to the pinned upstream sources.
"""
import argparse, json, os, pathlib, shutil, subprocess
p=argparse.ArgumentParser(description=__doc__)
p.add_argument('engine',choices=['reborn','rebornexp'])
p.add_argument('--work',type=pathlib.Path,required=True)
p.add_argument('--boost',type=pathlib.Path,required=True)
a=p.parse_args();engines=pathlib.Path(__file__).resolve().parent;project=engines.parent.parent
pin=json.loads((engines/'pins.json').read_text())[a.engine];source=engines/a.engine;work=a.work.resolve()
if work.exists():p.error('Use a new work directory to avoid overwriting local changes')
if not (a.boost/'boost/version.hpp').exists():p.error('--boost must point to the extracted Boost 1.81 root')
def run(args,**kw):subprocess.run(args,check=True,**kw)
run(['git','clone',str(source/'upstream.bundle'),str(work)])
run(['git','remote','set-url','origin',pin['repository']],cwd=work)
run(['git','submodule','update','--init','--recursive'],cwd=work)
run(['git','apply',str(source/'integration.patch')],cwd=work)
shutil.copyfile(source/'android_launch.rs',work/'src/android_launch.rs')
(work/'vendor/boost').symlink_to(a.boost.resolve(),target_is_directory=True)
env=os.environ.copy();env.update(CARGO_PROFILE_RELEASE_LTO='false',CARGO_PROFILE_RELEASE_CODEGEN_UNITS='16',CARGO_BUILD_JOBS='1')
# The upstream Android build script also stages libc++ in this local path,
# even when CARGO_TARGET_DIR points at a shared cache.
(work/'target/aarch64-linux-android/release').mkdir(parents=True,exist_ok=True)
run(['cargo','ndk','-t','arm64-v8a','-p','23','build','--locked','--release','--lib','--no-default-features','--features','touchHLE_openal_soft_wrapper/static,touchHLE_libxml2_wrapper/static,sdl2/bundled'],cwd=work,env=env)
target=pathlib.Path(env.get('CARGO_TARGET_DIR',str(work/'target')))
output=project/'android/app/jniLibs/arm64-v8a'/pin['library']
shutil.copyfile(target/'aarch64-linux-android/release/libtouchHLE.so',output)
print('Staged',output)
