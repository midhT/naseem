//! Primitive-only entry points: a C ABI (`naseem_*`) and the JNI exports for `app.naseem.core.Native`.
//! No JNI crate is needed because only ints and doubles cross the boundary.

use crate::{prayer, qibla};
use std::ffi::c_void;

fn run(y: i32, m: i32, d: i32, lat: f64, lng: f64, tz: f64, method: i32, standard_asr: i32, high_lat: i32, elev: f64, index: i32) -> i32 {
    if !(1..=12).contains(&m) || !(1..=31).contains(&d) || !(0..6).contains(&index) || !qibla::valid_point(lat, lng)
        || !tz.is_finite() || !(-14.0..=14.0).contains(&tz) || !elev.is_finite() {
        return -1;
    }
    let method = if method < 0 { prayer::auto_method(lat, lng) } else { method };
    let high = if high_lat < 0 { prayer::HighLat::auto(lat) } else { prayer::HighLat::from_index(high_lat) };
    let h = prayer::compute(y, m, d, &prayer::Params {
        lat, lng, tz_hours: tz, method: prayer::method_by_index(method), standard_asr: standard_asr != 0, high_lat: high, elevation_m: elev,
    });
    prayer::minute_of_day(h[index as usize]).map_or(-1, |v| v as i32)
}

/// Minute of day (0..1439) of prayer `index` (0 fajr, 1 sunrise, 2 dhuhr, 3 asr, 4 maghrib, 5 isha), or -1.
/// `method` < 0 = choose by location; `high_lat` < 0 = choose by latitude, else 0 none, 1 middle, 2 seventh, 3 angle.
#[no_mangle]
pub extern "C" fn naseem_prayer_minute(y: i32, m: i32, d: i32, lat: f64, lng: f64, tz_hours: f64, method: i32, standard_asr: i32, high_lat: i32, elevation_m: f64, index: i32) -> i32 {
    run(y, m, d, lat, lng, tz_hours, method, standard_asr, high_lat, elevation_m, index)
}

#[no_mangle]
pub extern "C" fn naseem_auto_method(lat: f64, lng: f64) -> i32 { prayer::auto_method(lat, lng) }

#[no_mangle]
pub extern "C" fn naseem_qibla_bearing(lat: f64, lng: f64) -> f64 { qibla::bearing(lat, lng).unwrap_or(-1.0) }

#[no_mangle]
pub extern "C" fn naseem_qibla_distance_km(lat: f64, lng: f64) -> f64 { qibla::distance_km(lat, lng).unwrap_or(-1.0) }

// ---- JNI: package app.naseem.core, object/class Native (static-style `external fun`s on an `object` get a jclass/jobject receiver) ----

#[no_mangle]
pub extern "system" fn Java_app_naseem_core_Native_prayerMinute(_env: *mut c_void, _this: *mut c_void, y: i32, m: i32, d: i32, lat: f64, lng: f64, tz: f64, method: i32, standard_asr: i32, high_lat: i32, elev: f64, index: i32) -> i32 {
    run(y, m, d, lat, lng, tz, method, standard_asr, high_lat, elev, index)
}

#[no_mangle]
pub extern "system" fn Java_app_naseem_core_Native_autoMethod(_env: *mut c_void, _this: *mut c_void, lat: f64, lng: f64) -> i32 { prayer::auto_method(lat, lng) }

#[no_mangle]
pub extern "system" fn Java_app_naseem_core_Native_qiblaBearing(_env: *mut c_void, _this: *mut c_void, lat: f64, lng: f64) -> f64 { qibla::bearing(lat, lng).unwrap_or(-1.0) }

#[no_mangle]
pub extern "system" fn Java_app_naseem_core_Native_qiblaDistanceKm(_env: *mut c_void, _this: *mut c_void, lat: f64, lng: f64) -> f64 { qibla::distance_km(lat, lng).unwrap_or(-1.0) }
