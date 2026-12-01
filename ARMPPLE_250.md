# ARMpple iOS 2.5.0

Version code 250. Package org.cosma.emulator.v2. ARM64 release.

- PocketHLE-Reborn v0.5.0 / 3319a9567e145740d779261c2cac62b704dfc1e8, published APK SHA256 3390b433aef4bc876122cf56f834a966bd3e7010811630068dd90e0780aac2b8.
- armbat v0.1.5 / cd8aa37bfc243ec54274f57b70b1607cfedc0193, published APK SHA256 3af479bf4e9a88ced76a4f0a5b7d4a3e99927fe7dd86232e16bc1c0300f32c43.
- Original JNI namespaces retained, release binaries reused without native modifications. Android resources prefixed pocket_/armbat_; frontends rebuilt from matching tags. Embedded standalone updater disabled. armbat initializes its Application services only in :armbat on API31+. Host minSDK29 is retained with a guarded module entry.
- Flashpoint Beyond is :armflash_extra, with its own image cache; the original :armflash scope stays at five platforms. Both use the existing :armflash_game Windows activity/runtime and support-pack installer. Optional HUD/interpreter preferences are copied into each launch Intent so they reach the game process without stale cross-process preferences.
- Datahub Platforms revision11482 was retrieved November30,2026. The rendered current table contains155 rows, 150 after exclusion, including zero-entry platforms. Unknown/default-ambiguous application paths require curated database metadata; explicit non-Windows metadata is never guessed away. All extra launches are forced through WINDOWS, including Silverlight and .swf URLs embedded in another platform.
- Runtime pack audit: cosma/embedded/upstream/flashpoint-beyond-runtime-audit.json. Each mapping has dependency closure checks and honest compatibility status. Wine/Box64 runtime and player data download on demand, using ARMFlash's existing mechanisms. No external emulator app is opened.

Known limits: no Android hardware/emulator was available for guest execution. JNI and dependency checks and Windows routing tests do not prove plugin execution. Silverlight has an existing Box64 timing issue; some Windows16, nested Mac, ActiveX and other plugins may still fail. Hyper-G lacks a dedicated published support pack. Do not advertise universal runtime compatibility.

Android-only rebuild: extract source update; run python cosma/embedded/restore-host-payload.py ARMpple-iOS-2.5.0-arm64.apk; then Gradle9.4.1/JDK17/API37 build :app:assembleRelease with -PembeddedUn1box=true -PembeddedBrew=true -PembeddedBada=true. Set your signing environment privately. The matching APK checksum is in release-validation.json. Android modules use pinned release prebuilt natives; full upstream native build instructions remain in companion source snapshots.

Validation: seven Flashpoint Beyond JVM tests passed (all150 platform scopes, published default launch paths, Silverlight/batch routing, exclusions, dependency closure and normal ARMFlash preservation). Run :embedded-armflash:testDebugUnitTest with the build flags above. The result is included in cosma/embedded/validation/BeyondLaunchTest.xml. No real guest execution was performed.
