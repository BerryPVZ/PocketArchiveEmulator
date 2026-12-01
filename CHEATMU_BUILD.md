# CheatMu 1.7.0 Android build

The ARM64 APK embeds AppleJuiceHLE, the existing six iOS HLEs, Un1box,
Brew2Droid, Badanaut, and ARMFlash 1.5.

ARMFlash is an embedded library module. Its activity, game, and service components
are private and run in :armflash processes within CheatMu. Its FpApp initializes
only in these processes. No separate ARMFlash application is needed. Its upstream
self-updater and optional Discord SDK integration are disabled in the module.
The Flashpoint game database and game downloads are still handled by ARMFlash.

Application ID and original signing certificate remain unchanged for in-place
upgrades. Use JDK 17, Gradle 9.4.1, AGP 9.2.1, Kotlin 2.4.0, SDK Platform 37.0.
Build from android/ with:
  ./gradlew -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease

AppleJuiceHLE uses BerryHLE 11ad8b193a8802ef1c70e9fe448ca40cb05ec4b9 plus
the seven merged HyperHLE-Reborn commits. The merged source history and Android
launch adapter are in cosma/engines/applejuice/source.bundle.
Its native build uses Rust 1.97.1, NDK r25c and Boost 1.81.
This environment needed CARGO_PROFILE_RELEASE_LTO=false and
CARGO_PROFILE_RELEASE_CODEGEN_UNITS=16 to avoid a compiler memory kill.

ARMFlash source: jpolo1224/ARMFlash 81a01a115bdcb243f5ab7905678412a516f75a59.
Its native libraries and game assets are from the matching 1.5 release APK;
Kotlin frontend is compiled from that pinned source. Retain upstream GPL notices.

Verification: four direct-launch argument regression tests passed.
TestApp not run: the custom guest LLVM/SDK inputs are unavailable.
No Android device was connected for runtime, game or visual validation.

Release package and APK identity, signing certificate, alignment and required engine contents passed.
Use a 3 GiB Gradle heap and one worker when packaging the combined native libraries.
