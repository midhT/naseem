//! Naseem core: the prayer-time and Qibla maths, ported from `www/salah.js` and `www/qibla-core.js`.
//! The port is checked number-for-number against the JavaScript originals (see `tests/golden.rs`).

pub mod prayer;
pub mod qibla;
pub mod ffi;
