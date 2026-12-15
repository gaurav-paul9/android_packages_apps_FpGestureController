# FP Gesture Controller (Realme 5 Pro / RMX1971)

Customizable fingerprint sensor gesture controller written in **Kotlin + Jetpack Compose**, tailored for the Realme 5 Pro (`RMX1971`) FPC1511 capacitive sensor running PixelOS.

## Hardware & HAL Discovery Summary

- **Sensor & Kernel Driver:** FPC1511 (`soc:fpc_fpc1020`, kernel driver `drivers/input/oplus_fp_drivers/fpc/fpc1020_tee.c`). The kernel driver handles IRQ, regulators, and wakelocks; image capture and touch detection run in TEE via `vendor.oplus.hardware.biometrics.fingerprint@2.1-service`.
- **Virtual Input Node:** `/dev/input/event6` (`"uinput-fpc"`).
- **Navigation / Keymode Support:**
  - `vendor.oplus.hardware.biometrics.fingerprint@2.1-service` implements `sendFingerprintCmd(1001, {1})` (`fpc_keymode_enable(1)`), which runs `nav_loop()` to emit `EV_KEY` scancode `212` (`KEY_CAMERA`) DOWN/UP on finger touch/release, and automatically pauses/resumes around `authenticate()` (`fpc_navigation_pause` / `fpc_navigation_resume`).
  - `nav_loop()` only emits touch DOWN/UP for scancode `212`; directional swipes (`KEY_UP/DOWN/LEFT/RIGHT`) are not emitted by the FPC1511 TEE nav loop.
  - Because `device/realme/RMX1971/fingerprint/BiometricsFingerprint.cpp` does not enable cmd `1001` by default, `uinput-fpc` is dormant in stock AOSP builds.

## ROM / Device Tree Integration (Zero PixelOS Core Source Edits)

Only `device/realme/RMX1971` needs updating (no `frameworks/base` or kernel changes required):

1. Apply `rom-integration/device_tree_patch/rmx1971_fp_gesture.patch` in `device/realme/RMX1971` (or copy `uinput-fpc.kl` and apply the 7-line `setNotify` addition in `fingerprint/BiometricsFingerprint.cpp`).
2. Rebuild `android.hardware.biometrics.fingerprint@2.1-service.RMX1971` and vendor image (or full ROM).
3. *(Optional)* To pre-bundle the signed APK into `system_ext/priv-app`, place the built `FpGestureController.apk` alongside `rom-integration/privapp/Android.bp` and `privapp-permissions-com.rmx1971.fpgesture.xml`, and add `FpGestureController` to `PRODUCT_PACKAGES`.

## App Capabilities

- **Gestures:** Single Tap (optional), Double Tap, Triple Tap, Long Press with configurable debounce, tap-window timeout, hold threshold, and post-unlock cooldown.
- **Actions:** Notifications expand/collapse, Quick Settings, Back, Home, Recents, Lock Screen, Screenshot, Flashlight toggle, Media Play/Pause/Next/Prev, Volume Up/Down, Ringer cycle, App Launcher shortcut, Custom Broadcast Intent, Root Shell command.
- **Contexts:** Separate profiles for **Screen Unlocked**, **Lock Screen**, and **Screen Off** (via optional `su` / privileged evdev reader on `/dev/input/event6`), plus **Per-App Overrides** and automatic pause during biometric prompts.
