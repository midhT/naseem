# Web app → Kotlin app: what is ported

Source of this list: the old web app's own changelog and docs (`CHANGELOG.md`, `QURAN-UPDATE-4.1.0.md`, `ONBOARDING-4.1.0-IMPLEMENTATION.md`).
"Done" means written and wired in; nothing here has been run on a phone by me, CI only proves it compiles.

## Done in the Kotlin app
- Prayer times (Rust core), live sky, compact next-prayer line, five prayers on one row, Qibla, Hijri calendar, Suhoor & Iftar
- Tasbeeh and Adhkar with real vibration (switchable)
- Quran: surah list and search, reader with translation, per-ayah recitation with 6 reciters, resume, Juz index, Madani Mushaf pages (604),
  bookmarks (ayahs and pages), flat solid cards
- Onboarding (welcome, name and photo, notifications, location, Asr school and theme), Profile tab with picture, name and greeting
- Settings: theme, AMOLED black, accent presets plus a custom hue, 24-hour clock, reminders, method, fine-tuning
- Home-screen widgets, LastWave-style liquid-glass navigation, mini-player and collapse

## Not ported yet
- Quran memory / hifz (add ayahs, hide-text mode, 1/3/7/14/30/60-day review)
- Word-by-word recitation highlighting (needs the paired recording and word-timing data)
- Indo-Pak / 15-line / 16-line Mushaf editions (the web app needs a Quran Foundation worker with credentials)
- Hadith Library, Zakat calculator, Salah habit tracker (daily completion, 7-day summary, Tahajjud window)
- Widget Studio (custom widgets), glance/dua feed updates from the public JSON feeds, backup and restore, ambient sounds, adhan audio
- Wavy waveform seek bar in the full player (the Kotlin player seeks by ayah)
