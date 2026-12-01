# Bundled ARM64 ANGLE

* Source: https://chromium.googlesource.com/angle/angle at `4a5ccd7b61e6ea3bf8bb1c486ac5f92ee7bf4f67` (BSD-3-Clause).
* Built by: https://github.com/KlugKlugTG/angle-android, workflow `ANGLE Android Build` (run 41197401211, artifact
  `Android.arm64`, 2026-10-31), which builds the `libGLESv2`/`libEGL`/
  `libGLESv1_CM` targets for `arm64-v8a` with the Vulkan backend primary and
  the OpenGL ES backend as its fallback.
* Prepared for this app: the three stripped libraries were renamed to the fixed
  provider names below and `patchelf` rewrote each SONAME and the GLESv1
  library's `DT_NEEDED` to match, leaving 16 KiB LOAD alignment in place:

  | Built | Packaged |
  | --- | --- |
  | `libEGL_angle.so` | `libEGL_lighttouch_angle.so` |
  | `libGLESv1_CM_angle.so` | `libGLESv1_CM_lighttouch_angle.so` |
  | `libGLESv2_angle.so` | `libGLESv2_lighttouch_angle.so` |

* `libGLESv2` links the platform's `libandroid.so` (AssetManager access for its
  shader cache), which the packaging allowlists accept as a platform DSO.
* The `libfeature_support_angle.so` the build also produces is not referenced
  by any of the three (no `DT_NEEDED`, no loader string) and is not packaged.
