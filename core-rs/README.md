# naseem-core (Rust)
Prayer times and Qibla, ported from `www/salah.js` and `www/qibla-core.js`, with no dependencies.
`cargo test --release` compares ~770 cases (9 places incl. high latitudes, 7 dates, 6 methods, both Asr rules) against the
JavaScript originals; `node gen_golden.js <repo-root> > tests/golden.txt` regenerates them.
`src/ffi.rs` is a primitives-only C ABI for a Kotlin/JNI shim. Not yet wired into the app build.
