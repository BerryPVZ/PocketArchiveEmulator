"""CI verification of pinned cores and the embedded launch adapter."""
from pathlib import Path
import subprocess,sys,os,shutil,urllib.request,tarfile
engine,mode=sys.argv[1:];root=Path.cwd();core=root/'core'
pins={'reborn':('KlugKlugTG/HyperHLE-Reborn','9c533cfc68b9fc0d06726dc2710d834f1b1d140d'),
 'rebornexp':('Zanuaimi/HyperHLE-Reborn-Experimental','d48f4c293fafe766a2f6e1949bf7417925923b02')}
repo,commit=pins[engine]
def run(args,**kw):subprocess.run(args,check=True,**kw)
run(['git','clone','--filter=blob:none','https://github.com/'+repo+'.git',str(core)])
run(['git','checkout',commit],cwd=core)
run(['git','submodule','update','--init','--recursive'],cwd=core)
patch=root/f'cosma/engines/{engine}/integration.patch'
run(['git','apply','--check',str(patch)],cwd=core);run(['git','apply',str(patch)],cwd=core)
shutil.copy2(root/f'cosma/engines/{engine}/android_launch.rs',core/'src/android_launch.rs')
boost=root/'boost.tar.bz2'
urllib.request.urlretrieve('https://archives.boost.io/release/1.81.0/source/boost_1_81_0.tar.bz2',boost)
with tarfile.open(boost) as t:t.extractall(root,filter='data')
(core/'vendor/boost').symlink_to(root/'boost_1_81_0')
env=os.environ.copy();env.update(CMAKE_POLICY_VERSION_MINIMUM='3.5',CARGO_BUILD_JOBS='2',CMAKE_BUILD_PARALLEL_LEVEL='2',CARGO_PROFILE_DEV_DEBUG='0',CARGO_PROFILE_TEST_DEBUG='0',CARGO_PROFILE_RELEASE_LTO='false',CARGO_PROFILE_RELEASE_CODEGEN_UNITS='16')
run(['rustc','--edition','2021','--test','src/android_launch.rs','-o','launch-tests'],cwd=core,env=env)
run([str(core/'launch-tests')],cwd=core,env=env)
if mode=='android':
 host={**env,'RUSTFLAGS':'-C link-arg=-latomic'}
 run(['cargo','test','--lib','--locked','--no-default-features','--features','touchHLE_libxml2_wrapper/static','--','--test-threads=1'],cwd=core,env=host)
 ndk=Path(env['ANDROID_HOME'])/'ndk/25.2.9519653'
 env.update(ANDROID_NDK_HOME=str(ndk),ANDROID_NDK_ROOT=str(ndk),ANDROID_NDK=str(ndk))
 (core/'target/aarch64-linux-android/release').mkdir(parents=True,exist_ok=True)
 run(['cargo','ndk','-t','arm64-v8a','--platform','23','build','--locked','--release','--lib','--no-default-features','--features','touchHLE_openal_soft_wrapper/static,touchHLE_libxml2_wrapper/static,sdl2/bundled'],cwd=core,env=env)
 out=root/'artifact';out.mkdir()
 shutil.copy2(core/'target/aarch64-linux-android/release/libtouchHLE.so',out/f'libtouchHLE_{engine}.so')
else:
 llvm=root/'llvm.tar.xz'
 urllib.request.urlretrieve('https://github.com/llvm/llvm-project/releases/download/llvmorg-12.0.0/clang+llvm-12.0.0-x86_64-apple-darwin.tar.xz',llvm)
 with tarfile.open(llvm) as t:t.extractall(root/'llvm-unpack',filter='data')
 shutil.move(str(next((root/'llvm-unpack').iterdir())),core/'tests/llvm')
 sdk=root/'sdk.tar.gz';urllib.request.urlretrieve('https://github.com/touchHLE/common-3.0-sdk/releases/latest/download/common-3.0.sdk-macOS-universal.tar.gz',sdk)
 with tarfile.open(sdk) as t:t.extractall(core/'tests',filter='data')
 run(['cargo','test','--locked','--no-default-features','--features','touchHLE_openal_soft_wrapper/static,touchHLE_libxml2_wrapper/static,sdl2/bundled','--','--test-threads=1'],cwd=core,env=env)
