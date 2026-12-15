# FP Gesture Controller (Realme 5 Pro / RMX1971)

Customizable fingerprint sensor gesture controller written in **Kotlin + Jetpack Compose**, tailored for the Realme 5 Pro (`RMX1971`) FPC1511 capacitive sensor running PixelOS.

It exposes **no app drawer icon** and integrates directly into **Settings → System** (alongside RealmeParts) via `com.android.settings.action.EXTRA_SETTINGS` (`com.android.settings.category.ia.system`).

## Hardware & HAL Summary

- **Sensor & Kernel Driver:** FPC1511 (`soc:fpc_fpc1020`, `drivers/input/oplus_fp_drivers/fpc/fpc1020_tee.c`).
- **Vendor HAL (`vendor.oplus.hardware.biometrics.fingerprint@2.1-service`):**
  - `sendFingerprintCmd(1001, {1})` enables `fpc_keymode_enable(1)` → `nav_loop()`, emitting `EV_KEY` scancode `212` (`KEY_CAMERA`) DOWN/UP on `/dev/input/event6` (`uinput-fpc`).
  - Automatically pauses during `authenticate()` (`fpc_navigation_pause`) and resumes afterwards (`fpc_navigation_resume`).
  - Directional swipes (`KEY_UP/DOWN/LEFT/RIGHT`) are not emitted by the FPC1511 `nav_loop()` TEE loop.

## ROM & Device Tree Integration

1. Clone this repo at `packages/apps/FpGestureController` (tracked in `.repo/local_manifests/rmx1971.xml`).
2. In `device/realme/RMX1971`:
   - `keylayout/uinput-fpc.kl` maps scancode `212` → `F13` and `172` → `HOME`, installed to `$(TARGET_COPY_OUT_VENDOR)/usr/keylayout/uinput-fpc.kl`.
   - `fingerprint/BiometricsFingerprint.cpp` calls `sendFingerprintCmd(1001, {1})` in `setNotify()`.
   - `device.mk` inherits `packages/apps/FpGestureController/fpgesture.mk` (which adds `packages/apps/FpGestureController` to `PRODUCT_SOONG_NAMESPACES` and `FpGestureController` to `PRODUCT_PACKAGES`).
