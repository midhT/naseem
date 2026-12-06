# Naseem

A free, open-source Islamic app for Android: prayer times, Qibla, Quran, adhkar, tasbeeh, calendar, Suhoor & Iftar, daily quotes and home-screen widgets.
Not for sale, no ads, no accounts, no tracking.

> **Status: written but not yet compiled.** The Rust core is tested. The Kotlin/Compose/Gradle code was written
> without an Android SDK and has never been built or run. Expect to fix compile errors on the first build — the CI
> workflow is there to surface them.

## Architecture

| Layer | Tech | Notes |
|---|---|---|
| Logic | Rust (`core-rs/`, std only) | Prayer times, Qibla, auto method. C ABI + JNI, ints/doubles only. |
| UI | Kotlin + Jetpack Compose | Monochrome graphite/paper design, one optional accent. |
| Widgets | Jetpack Glance | Next prayer, Suhoor & Iftar, Daily quote. |
| Storage | DataStore | Settings only. |

### Prayer engine
- Solar calculation (PrayTimes formulation), **13 methods** (MWL, ISNA, Egypt, Umm al-Qura, Karachi, Tehran, Jafari, Gulf, Kuwait, Qatar, MUIS, Diyanet, Russia).
- **Automatic method** from coordinates — a heuristic starting point, always overridable.
- Hanafi / standard Asr, high-latitude rules (none, middle of night, one seventh, angle-based, plus a polar fallback), elevation-adjusted horizon, per-prayer minute adjustment.
- Works worldwide with no internet: pass latitude, longitude, elevation and time zone.
- 769 parity vectors against the previous JavaScript engine plus behaviour tests: `cd core-rs && cargo test --release`.

### Online services (all optional)
- City search: Open-Meteo geocoding (coordinates, elevation, time zone).
- Quran text: alquran.cloud. Recitation audio: everyayah.com. The Quran text needs internet on first use.

## Build
```
cd core-rs && cargo install cargo-ndk
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../app/src/main/jniLibs build --release
cd .. && gradle :app:assembleDebug     # Gradle 8.10+, JDK 17, Android SDK 35
```
Or push to GitHub and let `.github/workflows/android.yml` build the APK. (Run `gradle wrapper` once to add `gradlew`.)

## Known limitations
- Glass look is a gradient and hairline border, **no real backdrop blur** — blur is what makes low-end phones lag.
- No background adhan audio yet; reminders are notifications.
- Widgets refresh on schedule, after prayer alarms and on settings change, not every minute.
- Adhkar, duas and quotes show sources and grades but have **not had scholarly review**.
- Release builds are debug-signed until you add your own key. Never commit keystores.

## Licence
Not chosen yet. Pick one (e.g. MIT or GPL-3.0) and add a `LICENSE` file before publishing.
