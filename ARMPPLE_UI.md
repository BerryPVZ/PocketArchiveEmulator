# ARMpple iOS 2.4.2 update notes

Version 2.4.2, code 242. Standard Reborn is updated from e0b76d097b200c7ac730b4786f67710e92a6fea1 to 44371af545ecbafc2976d9a539a9a353b6c1fd44, the latest trunk HEAD observed on November 30, 2026. It is the merge of PR #503. The existing Android SDL argument adapter and resource namespace patch apply cleanly. Four standalone adapter tests pass, including explicit menu launch and selected IPA paths/options with spaces and Unicode.

Only libtouchHLE_reborn.so is rebuilt; Reborn-Experimental and all other native engines retain their previous bytes. The Android JNI interface is unchanged across the update. The root crate retains the previous memory-bounded release configuration (optimization 2, 256 codegen units, no LTO); dependencies remain optimized. The new upstream source bundle, local integration patch and pin metadata are retained under cosma/engines/reborn.

TestApp not run: the required LLVM 12 compiler and common-3.0 SDK are unavailable. Full upstream tests and device/guest testing were not run; the Android compile, standalone launch-adapter tests, native ABI checks and release artifact checks are recorded in release-validation.json.

For an Android-only rebuild, the restore-host-payload.py helper below works with the matching 2.4.2 APK; its checksum comes from this release's validation file. Original signing credentials remain private and are not part of the source update.

```sh
python cosma/embedded/restore-host-payload.py ARMpple-iOS-2.4.2-arm64.apk
gradle -p android --max-workers=1 -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease
```

---

# ARMpple iOS 2.4.1 update notes

Version 2.4.1, code 241. Installed IPA App actions now include Add to home screen. PocketShortcuts requests a launcher-pinned shortcut with original IPA metadata and a bounded bitmap icon, with the ARMpple icon as fallback. IDs are stable hashes of the installed filename and do not encode an emulator choice.

PocketShortcutActivity is a short-lived exported NoDisplay bridge. Its only input is an explicit armpple://installed/<encoded filename> URI. It rejects unexpected hosts, multiple path segments, queries and fragments. PocketShortcutTarget rejects path traversal, non-IPA targets, missing files and symlinks outside the installed library. No external engine or command-line extras are accepted.

PocketIpaLaunch is shared by library launches and shortcuts. It reads current per-app/global emulator preferences, reads that engine's app options, records play history and uses the existing launch transition (or direct SDL entry under reduced motion). Shortcut taps bypass the archive boot logo and emulator picker. An already-running guest keeps the existing session-switch guard. Missing files return to the library with a clear message.

The request's return value is presented as a request, not a claim that the launcher actually pinned it: the user can decline Android's confirmation. Cancelled metadata inspection never creates a shortcut. No new permission is needed. Reference: https://developer.android.com/reference/android/content/pm/ShortcutManager#requestPinShortcut(android.content.pm.ShortcutInfo,%20android.content.IntentSender)

The file-target regression check covers Unicode/uppercase IPA names, deletion, null and malformed names, traversal, non-IPA extensions and escaping symlinks. Launcher confirmation and device runtime behavior require an Android device; those were not exercised here. All native core and existing asset bytes are retained from 2.4.0.

## Android-only rebuild without the older source base

Extract this source-update ZIP into an empty project directory, then restore the host payload from the matching APK:

```sh
python cosma/embedded/restore-host-payload.py ARMpple-iOS-2.4.1-arm64.apk
gradle -p android --max-workers=1 -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease
```

The helper checks the APK SHA-256 in release-validation.json before restoring its host libraries and assets. The ZIP already supplies the Android frontend/module source and the wrapper icon. Use JDK 17, Gradle 9.4.1 and Android API 37. The private release key is excluded; provide your own signing configuration when rebuilding. This reconstructs the Android project, not the complete older Rust source base.

---

# ARMpple iOS 2.4 update notes

Version 2.4.0, code 240; package `org.cosma.emulator.v2`. Release builds require the existing private Cosma signing key, which is never distributed in the source archive.

## Additional native iOS cores

| Engine | Upstream revision | Library / resource namespace |
| --- | --- | --- |
| KlugKlugTG/HyperHLE-Reborn | e0b76d097b200c7ac730b4786f67710e92a6fea1 | libtouchHLE_reborn.so / cosma/engines/reborn/ |
| Zanuaimi/HyperHLE-Reborn-Experimental | a8c8078c118d9f7588d98dc2e498044b864b1e53 | libtouchHLE_rebornexp.so / cosma/engines/rebornexp/ |

Both engines are built from pinned source for AArch64 Android API 23, with static OpenAL/libxml2 and the archive's shared SDL2. The local integration patch forwards SDL argv into the upstream launcher and scopes APK asset reads. It does not change guest APIs or game behavior. Root-crate optimization uses level 2 and 256 codegen units, with LTO disabled, to keep the build within the available memory; dependency optimization remains level 3. Rust 1.99.1, cargo-ndk 3.5.4, NDK 25.2.9519653, CMake 3.31.6 and Boost 1.81 were used.

`cosma/engines/pins.json` records both revisions. Each core directory contains an upstream Git bundle, integration.patch, android_launch.rs and rebuild instructions. Submodules remain pinned by the bundle's gitlinks; Boost is supplied separately. The existing seven iOS binaries and ARMFlash, Un1box, BREW and bada binaries are retained.

Engine selection works through the same enum for app launch, per-app options, catalog export and IPA-to-APK export. Common options are allowlisted against the pinned sources; `--fix-text` is available only for standard Reborn. Experimental's changed JNI WebView signatures use a separate helper with overloads on MainActivity; older cores keep the original signatures and implementation.

## Sounds

Archive touch feedback derives from the user's water-droplet-drip.mp3. SoundPool feedback fires only for completed short taps on clickable archive controls, not scrolling, long presses or guest input. Boot uses an original 1.05-second chord, played with the 1.1-second logo and stopped on skip/detach. Both sounds have independent toggles and volume controls, defaulting to 45%. WAV files are stored uncompressed for AssetFileDescriptor loading.

The original 64-second ambience loop now uses the same slow progression one octave higher, at peak 0.40 / RMS approximately 0.094. Default playback volume is 35%, with a two-second entry fade. Existing saved volume settings, including zero, are retained. It remains optional, Explore-only, and stops on backgrounding, focus loss or engine launch. Reproduction scripts and the supplied source sample are under `cosma/embedded/`.

## Validation and limits

Both Android argument adapters pass four isolated Rust tests covering empty/no-argument launch, a selected IPA with options, invalid pointers and invalid UTF-8. Android Java compilation succeeds. Final artifact checks are recorded in release-validation.json alongside this document.

No Android device or guest-runtime test was available. The upstream TestApp was not run: its required LLVM 12 compiler and common-3.0.sdk were not present. Standalone adapter checks are not a substitute for the upstream full test suite or compatibility testing of a particular IPA.

## Reconstruct and build

Apply `apply-source-update.py` to the extracted complete PomeArc 1.6.2 source, then build with JDK 17, Gradle 9.4.1 and API 37:

```sh
gradle -p android --max-workers=1 -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease
```

The source ZIP includes the staged new native binaries. To rebuild them, follow `cosma/engines/rebuild-reborn.py`. The earlier source/UI notes below remain for context.

---

# ARMpple iOS 2.3 update notes

Version 2.3.0, code 230; Android package org.cosma.emulator.v2. Sign release builds with the existing private Cosma key. Never include the key or password in source archives.

## Updated embedded engines

- ARMFlash: jpolo1224/ARMFlash commit 75808128011fe8c57d4401b33abf175287eb9ce1, matching release 1.6. Native libraries/assets are extracted from the official APK with SHA-256 79d035b5a0d01be95a465680fa40ad3307336ff408a52c856e48790ba183a193.
- Un1box: KlugKlugTG/Un1box commit 9cafab8c5c656b5f55e3b02500f54bdb2d405713. Its latest native application build is 4f51981a0aa0fdd3bdffb1fac387c3b1f65bb0e1, engine f3ffaa1d23d33a2dbc9bb976a0f6805889ede92e. GitHub's comparison shows only README changes from that application revision to head. The stock ARM64 APK SHA-256 is 2d0f3206c435ecbda2ab0390cc8a90ed496ceacede343b13f7e1ec8bc22ae316.

The libraries remain embedded, with private component/process names. The ARMpple return hook and process-aware ARMFlash application initialization are reapplied. ARMFlash's standalone self-updater remains disabled. Fresh upstream native assets replace the older ones; upstream APK optimization profiles are excluded because ARMpple generates its own combined profiles.

## Portrait windows

ArmppleViewport records whether an emulator was entered from landscape. It preserves that orientation, intercepts later portrait requests, and uses a centered native window with a dark surround. Portrait phones retain normal landscape-game rotation. Manifest-only portrait requests are converted to behind/metadata so Android does not rotate before the activity starts. Adapters cover iOS HLE SDL, Un1box, ARMFlash web/native runners, BREW and bada. Native-window sizing lets Android keep native input coordinates relative to the correct window.

Standalone IPA wrappers keep their ordinary orientation behavior; the archive viewport hook is not registered in wrapper mode. Guest Back remains separate from the archive return control.

## Home and sound

Fresh launches ignore the old persisted home-section preference and start on Explore; recreation preserves the current screen. The logo reveal lasts about 1.1 seconds, can be tapped away, and becomes a short still under reduced motion.

The original 64-second stereo PCM pad loop uses low chords, eight-second attacks, twelve-second releases, a dark rolloff and diffuse circular reverb. Playback fades in over 3.5 seconds and out over 180 ms on navigation. Audio-focus loss stops it immediately. It remains off by default, home-only, with the existing volume control.

## Source/build

`cosma/embedded/upstream/engine-pins.json` records verified release digests and links; source snapshots and the Un1box native provenance are alongside it. The staging and orientation-adapter scripts are in `cosma/embedded/`. They are intended to run from the parent directory of a PomeArc checkout, with the upstream source folders and release APKs under `upstream/`.

Use apply-source-update.py to apply this ZIP to the extracted PomeArc 1.6.2 base. Do not merely overlay the replaced engine folders: obsolete frontend files must be removed.

Build with JDK 17, Gradle 9.4.1, API 37 and staged module natives:

```sh
gradle -p android --max-workers=1 -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease
```

The other seven iOS HLE native binaries, BREW/bada binaries, LegStore snapshot 80472447ff01e446c759e9d444361425496fa064, imported apps and existing signing identities remain unchanged. Runtime device testing is still needed for the updated guests and viewport behavior.
