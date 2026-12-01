# ARMpple iOS 2.5.1 — AppleJuiceHLE game compatibility fixes

This update changes the embedded **AppleJuiceHLE** core. Select AppleJuiceHLE
for Food Fight and Potato Story. Installed IPAs, saves, shortcuts, other cores
and the Android package/signing identity are retained.

## Potato Story

The uploaded iOS 9 build (at.source.potato3D, version 127) was given a portrait
320×480 drawable, a forced 480×320 renderbuffer and viewport, and an extra
rotated/flipped touch mapping. These disagree once UIKit composes the scene.
Its default profile now uses landscape UIScreen bounds and zero additional
presentation rotation. The old geometry overrides are disabled for this
interface-oriented profile, leaving allocation derived from the actual
CAEAGLLayer bounds and scale. UITouch keeps the view's converted coordinates.

Regression coverage checks landscape screen/layer bounds and matching touch
coordinates at the top-left, center and bottom-right. Physical-device display
and gameplay have not been verified here. Existing explicit user overrides can
supersede bundled defaults; reset Potato Story's custom geometry settings if
an older override was saved.

## Food Fight

- Legacy UIView begin/commit blocks now animate layer bounds, position,
  opacity and affine transforms instead of only changing final model values.
  Duration, delay, timing curve, repeats and autoreverse reach the compositor.
  Infinite arrow animations no longer schedule an infinite completion timer.
- UIScrollView animated content offsets deliver scrolling-animation completion;
  drag completion reports no deceleration when none occurs. This addresses the
  food selector's animation state. View hit tests reject off-parent children.
- UIImageView animation registration no longer permanently retains the view.
  Per-frame iteration retains views temporarily to keep callback removal safe.
- Main-loop autorelease pools drain each iteration. Animation setters release
  replaced values and CABasicAnimation releases its byValue on deallocation.

These changes target the APIs used by recharge indicators, tutorial arrows,
coins and toaster effects, and memory growth before the first-world boss.
The supplied old wrapper crash report records Android low-memory termination,
not a current AppleJuiceHLE boss stack trace. The supplied Food Fight IPA has
its first-world boss atlas and animation data. **Boss-crash resolution is not
confirmed by a device playthrough.** Null-page handling is not broadened.

## Validation

- Rust library suite: see release-validation.json for final count and result.
- TestApp not run: LLVM 12 and the common-3.0 iPhone SDK are unavailable.
- No connected Android device: boss level, food selection, effects and Potato
  Story render/touch behavior still require device gameplay verification.
- Signed arm64 release APK uses the original certificate and package ID.
- Android lint is not run for this native-core/version-only update; Rust tests
  and APK payload/signature checks are recorded separately.
- Other embedded native libraries are compared byte-for-byte with 2.5.0.

## Rebuilding

The source update contains the updated AppleJuiceHLE source.bundle, an engine
fix patch, bundled default profile and matching native core. Its build script
checks out the bundle's applejuicehle branch and uses cargo-ndk's --platform.
Restore omitted host payload from the matching 2.5.1 APK with
cosma/embedded/restore-host-payload.py before an Android-only rebuild.

API references:
- https://developer.apple.com/documentation/uikit/uiview/beginanimations(_:context:)
- https://developer.apple.com/documentation/uikit/uiview/setanimationdelay(_:)
- https://developer.apple.com/documentation/uikit/uiscrollviewdelegate/scrollviewdidendscrollinganimation(_:)
- https://developer.apple.com/documentation/uikit/uitouch/location(in:)
- https://developer.apple.com/library/archive/documentation/Cocoa/Conceptual/MemoryMgmt/Articles/mmAutoreleasePools.html
- https://developer.apple.com/documentation/opengles/eaglcontext/renderbufferstorage(_:from:)
