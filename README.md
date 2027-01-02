# Naseem

A free, open-source Islamic app for Android: prayer times, Qibla, Quran, adhkar, tasbeeh, calendar, Suhoor & Iftar, daily quotes and home-screen widgets.
Not for sale, no ads, no accounts, no tracking.

> **Status: written but not yet compiled.** The Rust core is tested. The Kotlin/Compose/Gradle code was written
> without an Android SDK and has never been built or run. Expect to fix compile errors on the first build — the CI
> workflow is there to surface them.

## Look and feel
- **Live sky** on Home: a painted sky that follows the local prayer schedule (night, first light, morning, midday, afternoon, sunset), ported from the web app.
- **Liquid glass**: floating pill navigation with a lens that follows your finger, plus glass cards with rim light. No backdrop blur (by design, for low-end phones).
- **Player**: mini bar and full-screen player (wavy seek, ayah skip, reciter, sleep timer). Recitation continues while you browse the app.
- Launcher icon: the mosque mark from the web app (adaptive, with a themed monochrome version).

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
- No background adhan audio yet; reminders are notifications. The Quran player has no lock-screen controls or foreground service, so Android may stop it when the app is in the background.
- Widgets refresh on schedule, after prayer alarms and on settings change, not every minute.
- Adhkar, duas and quotes show sources and grades but have **not had scholarly review**.
- Release builds are debug-signed until you add your own key. Never commit keystores.

## Licence
GPL-3.0 (see `LICENSE`). The navigation bar, its lens/highlight, the scroll-collapse logic and the glass recipe in
`app/src/main/java/app/naseem/ui/shell/` are adapted from [LastWave](https://github.com/Clash-Projects/lastwave-native)
(GPL-3.0, Clash Projects); each of those files says so in its header. The glass shader itself comes from the
[liquid](https://github.com/FletchMcKee/liquid) library (Apache-2.0). The sky, the player and everything else are Naseem's own.

See `PARITY.md` for what has and has not been ported from the web app.

## Credits

- **Built with love by Mir Midhat ul Ahad**

- [LastWave](https://github.com/Clash-Projects/lastwave-native) (Clash Projects, GPL-3.0): player, wavy seek bar, app chrome
- [liquid](https://github.com/FletchMcKee/liquid) (FletchMcKee, Apache-2.0): liquid glass
- [backdrop and shapes](https://github.com/Kyant0/AndroidLiquidGlass) (Kyant0, Apache-2.0): Liquid Tabs bar in iOS style
- iOS-style icons (res/drawable/ic_cupertino_*): copied from LastWave, which adapted them from Rapleify (GPL-3.0)
- [MaterialGlass](https://github.com/Rahkeen/MaterialGlass) (Rikin Marfatia, MIT): AGSL glass engine and media controls in the full player (Android 13+)
- [Quran.com](https://quran.com) and [alquran.cloud](https://alquran.cloud): Quran text, translations, tafsir, search, recitations
- [HadeethEnc](https://hadeethenc.com): hadith
- The original Naseem web app, which this app grew out of
