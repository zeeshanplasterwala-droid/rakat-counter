# Rakat Counter (Android)

Counts rakats during salah using the **front camera + proximity sensor** and shows the count on a
**black, dim, always-on style screen**.

## How it works
- Phone lies flat, screen up, just in front of where your forehead goes (bottom edge towards you).
- In each sujood your face comes over the top of the phone:
  - **Front camera**: the picture of the ceiling goes dark. Auto-exposure is locked after 1.5 s so the
    camera can't brighten the shadow away. Only average brightness of tiny frames is used — nothing is saved.
  - **Proximity sensor** (next to the camera): reports "near". Works even in a dark room.
- A sujood counts after 0.6 s of "near"; the next one needs 0.6 s of "clear" first. 2 sujood = 1 rakat.
- Fajr 2 · Dhuhr 4 · Asr 4 · Maghrib 3 · Isha 4 · Witr 3 · Custom (sunnah/nafl/taraweeh).
- Shows: current rakat (big), "of N", a list of rakats with a ✓ per sujood done (e.g. "Rakat 2  ✓ ○"), "Tashahhud, then rise" after rakat 2 of 3/4-rakat
  prayers, ✓ at the end, and extra sujood (sahw).
- Tap the screen (ignored while your face is over the phone) for −/+ sajdah and Finish.

## Why not the real Always On Display?
Android gives third-party apps no API to draw on the system AOD (Samsung/Pixel/etc. keep it private).
Android 17 "Min Mode" has been reported but is not a confirmed public API. So the prayer screen
imitates AOD: pure black, 1–40 % brightness, screen kept on, shown over the lock screen, content
shifted every 30 s against burn-in. On an OLED phone black pixels are off, so battery use is low.

## Build the APK
**Option A – GitHub (works from a phone):** push this folder to a GitHub repo → Actions tab →
"Build APK" runs automatically → download the `RakatCounter-apk` artifact → unzip → install
(allow "Install unknown apps" for your browser/files app).

**Option B – Android Studio:** File → Open → this folder → Run ▶ with the phone connected (USB debugging on).

## Tuning (in `SujoodDetector.kt` / `CameraDarknessSource.kt`)
- `minNearMs` / `minFarMs` – how long a sujood / the sitting between must last.
- Camera sensitivity slider – higher = triggers on a lighter shadow (raise if sujood is missed,
  lower if ruku or bending triggers it).

## Files
- `RakatCounter.kt` – counting rules (unit-tested in `src/test`)
- `SujoodDetector.kt` – debounce + arming
- `CameraDarknessSource.kt` – front-camera brightness detection (CameraX)
- `ProximitySource.kt` – proximity sensor
- `PrayerActivity.kt` – AOD-style prayer screen
- `MainActivity.kt` – prayer choice and settings
