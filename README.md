# ARMpple iOS · PocketArchiveEmulator

Android preservation launcher for legacy mobile apps. Formerly PocketArchive,
PomeArc and CheatMu. Current version: **2.5.1**.

## Downloads

The signed ARM64 APK and matching source/payload archive are published under
[Releases](https://github.com/BerryPVZ/PocketArchiveEmulator/releases).
The APK requires Android 10+. armbat requires Android 12+.

Install over the existing ARMpple/PocketArchive installation to retain its data.
The package remains `org.cosma.emulator.v2` and the original certificate is retained.

## Source layout and building

This Git tree contains the Android launcher, embedded frontends, native adapters,
engine patches, build scripts, compatibility defaults and license notices.
Large engine bundles, compiled libraries and resources are supplied in the
matching release's **ARMpple-iOS-2.5.1-source-update.zip**. GitHub's automatic
“Source code” archives contain the Git tree and need these additional payloads.

Restore them after cloning:

```sh
python3 tools/bootstrap_release.py
```

The script verifies SHA-256 hashes, fills missing payload files, and restores
omitted HLE libraries from the exact matching APK. It preserves existing source
launcher source files; packaged engine assets and libraries are restored to
their release versions. It downloads about 1 GB; allow several GB for extraction and builds.
Then build using JDK 17, Gradle 9.4.1, Android SDK 37 and build tools 36:

```sh
gradle -p android -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true :app:assembleRelease
```

The private release signing key is not distributed. Configure your own signing
key for custom builds. See [2.5.1 notes](ARMPPLE_251.md),
[build notes](ARMPPLE_UI.md), and [validation](release-validation.json).
AppleJuiceHLE's complete pinned native source/history is in
`cosma/engines/applejuice/source.bundle` after payload restoration; its
`build.sh` checks out branch `applejuicehle` at commit `1901d0d`.

## What's new in 2.5.1

AppleJuiceHLE gains Food Fight UIView animation, food-selection callback and
memory-lifetime fixes, plus Potato Story landscape rendering and touch alignment.
907 native unit tests passed. Device gameplay and Food Fight boss-crash resolution
remain unverified. TestApp was not run because its LLVM/iPhone SDK were unavailable.
The other 44 native libraries are unchanged from 2.5.0.

## Preservation and credits

Import apps you are entitled to preserve. No game IPAs or private signing keys
are included. This is emulation; IPA-to-APK wraps an emulator and does not convert
iOS code into native Android code. Universal IPAs can use a supported 32-bit slice;
64-bit-only apps do not run in the HLE cores. Compatibility depends on the engine.

The project includes work from touchHLE, HyperHLE derivatives, AppleJuiceHLE,
ARMFlash, Un1box, Brew2Droid, Badanaut, PocketHLE, armbat and LegStore, with
component-specific notices and pinned provenance retained in the source tree.

---

# ARMpple iOS 2.5.1

AppleJuiceHLE gains legacy UIView property animation, scroll completion and
memory lifetime fixes for Food Fight, and a consistent landscape render/touch
profile for Potato Story. These changes are covered by native unit tests;
boss-level and Potato Story device gameplay remain unverified.

See [2.5.1 details and validation limits](ARMPPLE_251.md). The original package,
signing identity and other embedded engines are retained.

---

# ARMpple iOS 2.5.0

Adds embedded **PocketHLE-Reborn 0.5.0** (Windows CE / Pocket PC / Windows Mobile / Gizmondo) and **armbat 0.1.5** (early Android apps). These are the matching upstream release cores and compiled frontends inside ARMpple, in isolated processes. armbat requires Android 12+; the rest of ARMpple retains Android 10+ support. The original package and signing identity are retained.

**Flashpoint Beyond** is a separate archive scope using ARMFlash's existing UI, official database sync, game-data server and embedded Wine/Box64 engine. It includes the 150 current Datahub platform names outside ARMFlash's five offered platforms (Flash, HTML5, Java, Shockwave and PopCap Plugin). Every launch in Beyond selects the curated Windows player; no Ruffle or Android browser fallback is used. Player support packs and their dependencies download on demand through ARMFlash's existing installer. Name aliases and dangling Netscape/ActiveX dependency IDs are corrected. A missing executable produces an actionable error before launch.

Beyond's home screen has **Windows runtime · HUD · compatibility audit**, with an optional performance HUD and CPU interpreter experiment. Its audit lists per-platform players and dependencies. This is experimental compatibility, not a claim that every plugin or game has run successfully. Silverlight retains a known intermittent Box64 freeze; Hyper-G has no dedicated component in the published support-pack index. Mac plugins use Flashpoint's Windows Basilisk II layer and depend on the curation's guest plugin. Per-entry application paths and arguments remain authoritative.

Existing iOS engines, IPA direct launch, exports, home shortcuts, catalog and archive features are retained. New emulator windows participate in the return control and centered portrait handling. No game files are bundled. PocketHLE/armbat source tags, APK digests and notices are recorded in `cosma/embedded/upstream`.

Build/validation details: [2.5.0 notes](ARMPPLE_250.md). The companion new-engine source ZIP contains complete pinned upstream source snapshots; Android frontends and native binaries are staged in this source update. Android-only rebuilds can restore omitted host payload from the exact matching signed APK using `cosma/embedded/restore-host-payload.py`.

---

# ARMpple iOS 2.4.2

The standard **HyperHLE-Reborn · KlugKlugTG** engine is updated to commit `44371af545ecbafc2976d9a539a9a353b6c1fd44` (merge PR #503). The direct IPA launch adapter, scoped resources and standalone IPA-to-APK support are retained. Reborn-Experimental, all other engines, the catalog, UI and home-screen shortcuts remain unchanged.

The Android package and original signing identity are retained for in-place updates. See ARMPPLE_UI.md and release-validation.json for build details and validation limits.

---

# ARMpple iOS 2.4.1

Installed IPAs now support **App actions → Add to home screen**. Android asks your launcher to pin a shortcut using the IPA's name and icon (ARMpple artwork is the fallback when the IPA has no usable icon).

Tapping it launches that IPA directly through the same route as the library. It resolves the app's current saved emulator and per-emulator options at launch time; apps using the global default follow future default-engine changes. A removed IPA shows a message and opens the library instead of an emulator picker. The existing running-session guard still applies when another guest is already open.

Pinned shortcuts need a launcher that supports Android's pinning API and its confirmation prompt. No standalone APK export or duplicate IPA is required. Package ID, signing identity, native cores, catalog and existing preferences are retained.

---

# ARMpple iOS 2.4

Two additional embedded iOS engines are selectable in Emulators, per-app settings and standalone IPA-to-APK exports:

- **HyperHLE-Reborn · KlugKlugTG**, pinned to `e0b76d097b200c7ac730b4786f67710e92a6fea1`.
- **Reborn-Experimental · Zanuaimi**, pinned to `a8c8078c118d9f7588d98dc2e498044b864b1e53`.

Each has its own ARM64 native library and scoped assets. Both receive the direct-launch adapter, so launching an imported IPA or its exported APK starts that app rather than the engine picker. Standard Reborn exposes its opt-in Core Text fixes; Experimental retains its newer Android WebView event bridge. These choices are additional to the existing seven iOS engines and other embedded platforms.

The supplied water-droplet sample provides short bubbly touch feedback in the archive UI. A soft original rising chord accompanies the boot logo. Both have independent enable/volume controls under Settings → Interface sounds. Guest touches remain silent. Optional home ambience moves up an octave with a fuller level, a 35% default volume and a two-second fade; existing volume and mute choices remain respected.

The package ID, release signing identity, existing engines, catalog, archive return control and centered portrait windows are retained. See [build and validation notes](ARMPPLE_UI.md). Apply this source-update ZIP to the full PomeArc 1.6.2 source base with the included `apply-source-update.py`.

---

# ARMpple iOS 2.3

The embedded engines are updated to ARMFlash 1.6 (`7580812`) and Un1box `9cafab8` / 0.0.15. Their native libraries and assets come from verified upstream release builds, while the Android frontends are compiled from the pinned current sources. Un1box's current head differs from native application revision `4f51981` only in README changes; its engine revision is `f3ffaa1`.

Fresh launches now open Explore, with a glossy vector-logo reveal that can be skipped by tapping. Reduced motion uses a short static reveal. The ambience is now an original 64-second sequence of warm synth pads and slow low notes, with long attacks, dark filtering, soft reverb and smooth entry/exit fades. It remains optional under Settings → Home ambience.

Portrait emulator frontends and portrait guest windows opened from landscape ARMpple stay centered without turning the host display. Native window sizing keeps touch coordinates aligned with the guest. Ordinary landscape-game rotation on a portrait phone is retained. The archive return control, per-app options, direct launch and standalone wrappers are retained.

The original package ID and release certificate allow updates over existing ARMpple installations. LegStore and the other engine binaries are retained. See [update/build notes](ARMPPLE_UI.md).

For source reconstruction, extract the complete PomeArc 1.6.2 base, then use `apply-source-update.py` from this archive to apply the update; it clears the two replaced frontend source trees so obsolete files cannot remain.

---

# ARMpple iOS 2.2

A nostalgic archive for legacy mobile apps on Android. This update keeps the artwork shelves, compact settings and contextual actions, and adds glossy blue chrome, embossed labels and iOS 6-inspired highlight bands.

- The background now uses the same spline-displaced 3D XMB wave algorithm as embedded ARMFlash, with theme hue, wave-speed, reduced-motion and GLES2 fallback support.
- A visible **‹ ARMpple** control lets you return from emulator menus and games to the archive. Hold it to move between the top and bottom edge. Returning ends the current session: save in the game before leaving. Guest Back inputs remain available separately.
- **Settings → Home ambience** enables an original, quiet soundscape and volume control. It is off by default, only plays on Explore, stops on backgrounding or emulator launch, and gives up audio focus when interrupted.
- LegStore remains pinned to `80472447ff01e446c759e9d444361425496fa064` (178,577 filtered entries). Native engine binaries are unchanged.

The original Android package and release certificate are retained for updates over prior installations. See [build and implementation notes](ARMPPLE_UI.md). The source-update ZIP overlays the complete PomeArc 1.6.2 source archive.

---

# ARMpple iOS 2.1

An archive-style Android frontend for legacy mobile emulation. The interface uses underlined top tabs, lightly squared translucent panels, app-artwork shelves, a library/catalog grid and compact configuration rows. It takes its archive layout cues from ARMFlash and its restrained dark background from console menus. Repeated action-button stacks have been replaced by text links, tappable entries and context menus.

- Explore: recently played and installed artwork shelves, catalog and saved entries, import, downloads and standalone APK export.
- Emulators: selectable core rows with context actions, plus the embedded ARMFlash, Un1box, BREW and bada frontends.
- Settings: theme hue, panel opacity, compact spacing, animated wave, speed, reduced motion, storage and help.
- Library: original IPA icons, an adaptive artwork grid, searchable catalog, saved entries and play history. App details retain engine options and APK export.
- LegStore snapshot: `80472447ff01e446c759e9d444361425496fa064`, containing 178,577 filtered entries, 466 more than the preceding build.

Android package, signing identity and local data remain compatible with the preceding release. Core binaries are unchanged. Catalog listings do not guarantee emulator compatibility.

See [UI/build notes](ARMPPLE_UI.md). The source-update ZIP overlays the complete PomeArc 1.6.2 source archive and includes the previous CheatMu/ARMpple additions.

---

# ARMpple iOS 2.0

A legacy mobile app archive and emulator frontend for Android, formerly CheatMu and PomeArc.

The redesigned interface has three sections: **Explore** for your library, catalog, downloads and APK exports; **Emulators** for the embedded cores; and **Settings** for appearance, motion and archive tools. Glossy glass cards sit over a lit, translucent 3D wave. Buttons stretch and jiggle, and section changes use spring motion. Choose any theme hue, change glass opacity, use compact cards, or reduce motion.

Existing imported apps, favorites, engine preferences, and wrapper signing keys stay in place. The application ID remains `org.cosma.emulator.v2`. The release APK targets ARM64 devices on Android 10 or later and uses the original release certificate.

Seven iOS HLE engines and the embedded ARMFlash, Un1box, BREW and bada modules are retained. Compatibility depends on the selected core and app; the catalog does not imply that every entry runs. Standalone IPA wrappers automatically open their packaged app.

See [UI and build notes](ARMPPLE_UI.md) and [embedded module instructions](cosma/embedded/README.md). The source-update archive overlays the complete PomeArc 1.6.2 source archive; it includes the preceding CheatMu engine and embedded-module additions.

---

# PomeArc 1.6.2

The embedded build includes Un1box, Brew2Droid, Badanaut, and BerryHLE in the PomeArc APK. BerryHLE is available in the HLE picker for direct IPA launch and APK export. Un1box replaces the old experimental QEMU screen and still uses qemu-ios internally. The old QEMU device data is preserved and can be accessed by a build with the legacy backend. See [embedded build instructions](cosma/embedded/README.md).

# PomeArc 1.6.1 fixes

- Large LightTouch NAND archives no longer fail at 100,000 entries; bounded indexes up to 32 MiB are accepted.
- Universal ARM32/ARM64 IPAs are allowed with a warning. 64-bit-only apps remain unsupported; encryption in unused 64-bit slices no longer blocks export.

# PomeArc 1.6.0

**Old apps. New pocket.** PomeArc is the new name for PocketArchive (originally Cosma), an Android preservation library and emulator for legacy mobile apps. Current emulation is for legacy 32-bit ARM iOS IPAs, using five bundled HLE engines. Requires ARM64 Android 6.0 or later.

## New in 1.6.0

- Rebranded to **PomeArc**, with a new fruit-and-P launcher icon and the same installation identity and signing key.
- Klug HyperHLE updated to `4872c65cfc027532dba20382969399b78d476927` (latest default-branch HEAD retrieved for this release).
- Added **titaniumHLE** at `0dbd72cd9296efad2597227548274e1813855631`, including direct IPA launch, per-app selection/options and standalone APK export. The exporter requires an unencrypted 32-bit ARM executable slice.
- Added a separate **QEMU device** experimental frontend on Android 10+ ARM64: import a LightTouch n72ap `.itbase`, its boot ROM and optional matching guest-tool `.itpack`; display, touch, Home/Power, audio, persistent overlays, background pause and serial logs.
- QEMU currently admits iPod touch 2G only, requires user-supplied prepared guest files, and does not install or auto-launch IPAs or export QEMU APK wrappers. Networking is disabled. **Guest boot and gameplay are not device-validated.** See [QEMU setup and limitations](cosma/qemu/README.md).
- Berry, official touchHLE and tapHLE retain their 1.5.2 revisions.
- LegStore updated to `3f7a0e020f0ad2cd67f2af68f698e8e5e4517e30`: **178,111 entries** (314 additions). Catalog icons use the same revision.

## Install/update

Install PomeArc-1.6.0-arm64.apk. It is signed with the **same release key as Cosma 0.2.0** and keeps `org.cosma.emulator.v2` as its Android application ID. Installing it over PomeArc 1.0 or Cosma 0.2.0 preserves imported IPAs, preferences, favorites, saves, and the device's existing wrapper signing key. The unchanged internal ID is intentional. Cosma 0.1.x remains a separate installation; there is no automatic migration from that older package.

## Berry update (1.5.2)

Berry is pinned to `1d98d5925e64641f3694761129c12b9ee0c9866e` (PR #16, Food Fight coin animations). Android auto-launch is retained. Other cores and LegStore are unchanged from 1.5.1. Re-export Berry wrappers to include this core update.

## Berry update (1.5.1)

Berry is updated to `4c56246a320d9171c44b916254157a6694e0aa98`, “Merge pull request #15 from BerryPVZ/fix/food-fight-streaming-freezes”. Android auto-launch is retained. Klug, official touchHLE, tapHLE and LegStore remain exactly as bundled in 1.5.0. Re-export Berry wrappers to include this core update.

## Updated cores and catalog (1.5.0)

- Berry HyperHLE: `64d5cf4c91c9a3ed076823e44a52f9ef004d0a5d`, the upstream Food Fight rendering/input merge.
- Klug HyperHLE: `c1865fd88f9ebe13504402eda861be4e16b0797d`.
- LegStore: `be2d89fb1a7c4e52329970f275cf1814103dc23b`, with **177,797 entries**. The new entry is **Food Fight 1.2** (`com.tomatoflix.foodfight`).

The earlier PomeArc-specific Food Fight patches and test fixtures have been removed. Berry uses its upstream fixes, including the Food Fight force-composition default. The only core integration changes are Android argument forwarding and, for Klug, namespaced packaged resources. Direct IPA launch and standalone wrappers continue to bypass the picker. Re-export existing wrappers to include the new engines. Full gameplay remains engine-dependent.

## New in 1.4

- Updated the bundled LegStore catalog to `00ab91f312f4260c2e719c31364c3c69c5a6b357` (latest HEAD checked 2026-10-10 UTC): **177,796 entries**, 38 more than 1.3. Coverage is minimum iOS 2–10 or unknown, not a compatibility guarantee. Catalog icons use the same pinned revision.
- Existing installations now replace stale catalog snapshots using a verified SHA-256 and staged installation. Catalog favorites remain separate and are preserved. This is a bundled snapshot; it updates with PomeArc releases.
- Refreshed dark interface with rounded cards, compact navigation, press feedback, animated lists and screen transitions. Reduced motion respects both the app preference and the system animator setting.
- Discover filters for device family and maximum download size, plus smallest/largest ordering. Unknown sizes are excluded when a maximum is selected. Reset filters clears the current filters.
- Personal compatibility status and notes through **App actions → My compatibility notes**, stored locally per IPA filename and engine. Search notes or filter the library by status. These are your observations, not shared compatibility ratings.
- **Last opened** launches your most recently opened library app using its current engine selection; it does not restore emulator execution state.
- Search downloads and filter by active/completed/needs attention. **Retry failed** restarts failed and interrupted jobs from the beginning, under the existing worker limit. Cancelled jobs remain available for individual retry.

## Engine options (1.2)

For a library IPA, open **App actions → Emulator options for this app**. Settings are saved separately for each app filename and selected engine, and apply the next time you launch through PomeArc. They are passed as individual native CLI arguments after the IPA path, overriding engine configuration only where explicitly selected. Engine default leaves that engine's built-in settings and per-game fixes intact.

The IPA → APK screen now has **Emulator options for this APK**. Export starts with the library app's saved settings when available. Changes in the exporter apply to that export; they do not silently change the library profile. The settings are embedded in `wrapper.properties` and forwarded on every standalone wrapper launch. Rebuild an existing wrapper to change its embedded options, retaining the same Android Keystore signing key.

| Option | BerryPVZ | Klug | Official touchHLE | tapHLE |
| --- | --- | --- | --- | --- |
| Cheat/memory trainer | Yes | Yes | No | No |
| Force composition | Yes | Yes | Yes | Yes |
| Flex runtime hooks | Yes | No | No | No |
| Presentation mode / VSync | Yes | Yes | No | No |
| FPS limit / 3D resolution scale | Yes | Yes | Yes | Yes |
| Orientation / device family | Yes | Yes | Yes | Yes |
| GLES2 compatibility | Yes | Yes | No | No |
| Guest networking / disable direct memory access / FPS logging | Yes | Yes | Yes | Yes |

Trainer is the forks' built-in memory editor overlay, not the Windows Cheat Engine application. Unsupported options are hidden and filtered again before export/launch. Force composition and some other switches only expose **Enabled** and **Engine default**, because not every bundled engine has a corresponding force-off CLI flag. FPS logging writes engine diagnostics; it does not add a separate FPS HUD.


## Break the Cookie Free compatibility (1.1.1)

Launching the inspected **Break the Cookie Free 1.0** with **HyperHLE · BerryPVZ** automatically prepares a compatibility copy in Android cache. It enables the menu's restricted weapons, reports existing weapon ownership and laboratory access, and suppresses the recurring upgrade popup. The original IPA and game resources are not modified. The global Free-edition flag, title art, save identity, and stage-specific weapon restrictions are retained. Cars and trucks still need the street background.

This is an integrated guest compatibility patch in PomeArc's Berry launch path, not an updated upstream native engine. Klug and official touchHLE launches use the original IPA. Berry standalone wrappers exported with this release inherit the same launch behavior. Launch through PomeArc's library or a newly exported Berry wrapper; selecting an app inside the native engine's own picker bypasses this preparation step.

Only executable SHA-256 `2516b8d5ac27f9230bae7da37b6fe10c856b84ff35939631a4301cac14472300` is supported. Different binaries are left unchanged with a compatibility warning. Cached copies can be deleted safely and are regenerated. Static analysis found all 42 menu material IDs, weapon classes/handlers, 24 texture atlases, and 26 embedded particle textures. This does not guarantee that every weapon plays correctly under HLE; no device gameplay test was performed.

The separately supplied `BreakTheCookieFree-1.0.ipa` repackages the uploaded `.app.zip` into IPA structure without changing any app file contents. Import it, select BerryPVZ, and launch from the library.

## Downloads and workers (1.1)

Open **↓** in the header or **Tools → Downloads / workers**. Catalog downloads and catalog-to-APK downloads share one queue. The default is **3 simultaneous workers**, adjustable from **1 to 6** and remembered across launches. Increasing the limit starts waiting downloads; lowering it lets current transfers finish before applying the lower limit.

Each job shows its state, transferred bytes, total size when known, and progress. Cancel or retry individual jobs, cancel all, or clear finished history without deleting library IPAs. Completed jobs offer **Make APK**. Duplicate active URLs reuse the same job; each new transfer has a unique filename so concurrent downloads cannot overwrite one another.

You can leave the export screen while downloading. A foreground data-sync service keeps transfers active while Android permits it. Android or device battery policies can still stop the process; restored unfinished jobs are marked **Interrupted** and need explicit Retry. Retries restart from byte zero, not from partial content. Up to 150 finished history entries are retained across launches. Incoming files are staged and validated before appearing in the library.

## First opening

The welcome screen explains current support and lets you select a default HLE engine and reduced motion. Continue to the library or import an IPA immediately. Tools → Welcome & quick guide reopens the introduction. Standalone exported wrappers bypass both onboarding and the app library.

## Make an APK from a catalog entry

1. Open Discover, find an app and tap it.
2. Select **Get / make APK → Make APK from this entry**.
3. Tap **Download catalog IPA**. PomeArc downloads the source over HTTPS, shows progress, then analyzes the actual IPA.
4. Review the downloaded app's name, version, icon and architecture. Choose an HLE engine.
5. Tap **Build standalone APK → Save APK**. Open the saved APK through your Android file manager to install it.

A catalog record is not itself an app binary. Its source may be unavailable, encrypted, or incompatible. Failed/cancelled downloads do not become ready IPAs; retry or use Choose IPA with a locally preserved file. Export remains blocked for 64-bit-only IPAs, simulator-only and encrypted executables. Metadata is taken from the downloaded file, not blindly copied from the catalog. Completed catalog downloads are automatically added to your library.

Imported apps can be exported without reselecting a file: tap the app → App actions → Export as standalone APK. Exports use that app's engine preference as the initial selection.

## Library improvements

- Original IPA icons and display names are decoded locally, including XML/binary plists and legacy CgBI PNG icons. No icon network is needed for imported apps. Missing/unreadable icons use a visible fallback. Icons stored only in Assets.car are not decoded.
- Sort by name, recent opening, recent import, or size. The first name search/sort may take longer while metadata is read in the background.
- Mark local favorites and use **★ Only** to filter them. **Saved catalog** remains the separate catalog favorites tab.
- Choose a per-app engine override, or inherit the global HLE choice. Long-press a library item to open it directly.
- Opening an app plays a brief icon zoom/fade before starting the emulator. Tools → Reduce interface animations skips this transition. Standalone wrappers use the transition but still launch directly into the embedded app.
- Tools → Storage overview shows imported IPA count, size, and available app storage. Removing an imported IPA preserves its existing save data.

## Current engines

- BerryPVZ/HyperHLE-Fork: `1d98d5925e64641f3694761129c12b9ee0c9866e`.
- KlugKlugTG/HyperHLE-Fork: `4872c65cfc027532dba20382969399b78d476927`.
- Gitsnup/titaniumHLE: `0dbd72cd9296efad2597227548274e1813855631`.
- ephun/tapHLE: `f76cbb537a2bb5d5a6e17c25fbfc62f1fc870944`.
- touchHLE/touchHLE: `d34530b52174e8a4f1fe43178cc4fb0c99506f9f`.

All cores run in the private `:emulator` process. Exit a running guest before starting another. No Apple firmware or guest app binaries are bundled. Catalog coverage of minimum iOS 2–10 is not a claim of full compatibility with those OS versions.


## Wrapper behavior/signing

An exported APK embeds the selected engine and the IPA. It automatically starts the guest without a picker; it is an emulator wrapper rather than a conversion to native Android code. The IPA's bundle ID and selected engine determine a stable Android package, with its own storage. Versions use CFBundleShortVersionString/CFBundleVersion; nonnumeric build values use Android versionCode 1. Android's update/signature/version rules still apply.

Wrapper keys stay in Android Keystore. Updating PomeArc preserves that key; uninstalling the app loses it. The separately saved Cosma 0.2.0 developer signing backup signs PomeArc itself and is not the device's wrapper key. No private key is included in this source archive.

## Build and tests

Use JDK 17, Gradle 8.11.1 and Android SDK/build-tools 35. Set ANDROID_HOME or android/local.properties, then:

```sh
cd android
gradle assembleRelease
```

Prebuilt ARM64 cores are included. Klug and tapHLE were rebuilt for 1.3; Berry and official touchHLE retain their previous binaries. Set COSMA_KEYSTORE and COSMA_STORE_PASSWORD (alias `cosma`) to use your private release key. Otherwise Gradle uses your local debug key, which cannot update the supplied release APK.

`cosma/tests/verify_wrappers.py` validates generated APKs with the production packager and SDK signing/alignment tools. `cosma/tests/DownloadTest.java` checks catalog download completion, cancellation and partial-file cleanup. See `cosma/VALIDATION.md` for results and limits. Engine source snapshots, pins and rebuild instructions are under `cosma/engines`.

Cosma/PomeArc changes and HLE core code retain MPL-2.0 notices. LegStore is MIT, apksig is Apache-2.0, and vendored libraries retain their own licenses. Packaging an IPA does not grant rights to distribute it.

## Engine update in 1.3

- Added ephun/tapHLE to the default picker, per-app settings and standalone APK export.
- Updated Klug HyperHLE to `f6b478d505d56ce16cad4cdcb9e36d193727a28f` (latest default-branch commit checked on 2026-10-10 UTC).
- tapHLE is pinned to `f76cbb537a2bb5d5a6e17c25fbfc62f1fc870944` with an Android direct-launch adapter; its desktop frontend is not bundled.
- tapHLE supports the common composition, FPS, scaling, orientation, device, networking and logging settings. Trainer, Flex, VSync and presentation-mode controls are filtered out because their PomeArc flags are not supported by this tapHLE revision.
- For tapHLE, select an app in PomeArc's library. The Emulator menu button returns to that library because this core has no standalone mobile picker. Exported APKs launch the embedded IPA directly.
- tapHLE uses its own `sandbox` save directory; saves from another engine are not automatically migrated.

These are custom PomeArc engine builds, not official upstream Android releases. Device gameplay compatibility remains unverified. Exact pins and integration patches are in `cosma/engines`.
