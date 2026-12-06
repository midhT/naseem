//! Differential test: every number must match the JavaScript originals (salah.js / qibla-core.js).
use naseem_core::{prayer, qibla};

fn num(s: &str) -> f64 { s.parse::<f64>().unwrap_or_else(|_| panic!("bad number {s}")) }
fn same(a: f64, b: f64, tol: f64) -> bool { (a.is_nan() && b.is_nan()) || (a - b).abs() <= tol }

#[test]
fn matches_javascript_originals() {
    let data = include_str!("golden.txt");
    let (mut prayers, mut qiblas) = (0, 0);
    for line in data.lines().filter(|l| !l.trim().is_empty()) {
        let f: Vec<&str> = line.split_whitespace().collect();
        match f[0] {
            "P" => {
                let (y, m, d) = (f[1].parse().unwrap(), f[2].parse().unwrap(), f[3].parse().unwrap());
                let (lat, lng, tz) = (num(f[4]), num(f[5]), num(f[6]));
                let got = prayer::compute_hours(y, m, d, lat, lng, tz, prayer::method(f[7]), f[8] == "standard");
                for i in 0..6 {
                    let want = num(f[9 + i]);
                    assert!(same(got[i], want, 1e-9), "{line}\n{} got {} want {}", prayer::NAMES[i], got[i], want);
                    // the displayed minute must match too
                    let js_min = if want.is_nan() { None } else { Some((((want % 24.0) + 24.0) % 24.0 * 60.0 + 0.5).floor() as i64 % 1440) };
                    assert_eq!(prayer::minute_of_day(got[i]).map(|v| v as i64), js_min, "{line} minute {}", prayer::NAMES[i]);
                }
                prayers += 1;
            }
            "Q" => {
                let (lat, lng) = (num(f[1]), num(f[2]));
                // Within ~1 km of the Kaaba the bearing is ill-conditioned (tiny differences swing it by degrees), so only check it elsewhere.
                if num(f[4]) > 1.0 { assert!(same(qibla::bearing(lat, lng).unwrap(), num(f[3]), 1e-9), "{line} bearing"); }
                assert!(same(qibla::distance_km(lat, lng).unwrap(), num(f[4]), 1e-6), "{line} distance");
                qiblas += 1;
            }
            _ => panic!("unknown record {line}"),
        }
    }
    assert!(prayers > 700 && qiblas >= 13, "{prayers} {qiblas}");
}

#[test]
fn invalid_input_is_rejected() {
    assert!(qibla::bearing(91.0, 0.0).is_none());
    assert!(qibla::bearing(f64::NAN, 0.0).is_none());
    assert_eq!(naseem_core::ffi::naseem_prayer_minute(2026, 13, 1, 0.0, 0.0, 0.0, 0, 0, 0, 0.0, 0), -1);
    assert_eq!(naseem_core::ffi::naseem_prayer_minute(2026, 1, 1, 34.08, 74.79, 5.5, 0, 0, 0, 0.0, 9), -1);
    let fajr = naseem_core::ffi::naseem_prayer_minute(2026, 1, 15, 34.0837, 74.7973, 5.5, 4, 0, -1, 0.0, 0);
    assert!((0..1440).contains(&fajr));
}
