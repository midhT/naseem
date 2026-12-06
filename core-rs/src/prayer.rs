//! Solar-position prayer times (the PrayTimes.org formulation used by the app).

const D2R: f64 = std::f64::consts::PI / 180.0;
const R2D: f64 = 180.0 / std::f64::consts::PI;

fn sin(d: f64) -> f64 { (d * D2R).sin() }
fn cos(d: f64) -> f64 { (d * D2R).cos() }
fn tan(d: f64) -> f64 { (d * D2R).tan() }
fn asin(x: f64) -> f64 { x.asin() * R2D }
fn acos(x: f64) -> f64 { x.acos() * R2D }
fn atan2(y: f64, x: f64) -> f64 { y.atan2(x) * R2D }
fn arccot(x: f64) -> f64 { (1.0 / x).atan() * R2D }
/// Wrap `a` into `[0, b)`, like the JS `fix`.
fn fix(a: f64, b: f64) -> f64 {
    let a = a - b * (a / b).floor();
    if a < 0.0 { a + b } else { a }
}

/// A calculation method. `isha_minutes` > 0 means Isha is that many minutes after sunset (Umm al-Qura).
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Method {
    pub fajr: f64,
    pub isha: f64,
    pub isha_minutes: f64,
    /// Maghrib sun angle below the horizon; 0 = at sunset.
    pub maghrib: f64,
}

/// Methods by the same ids as `METHODS` in salah.js.
pub fn method(id: &str) -> Method {
    match id {
        "mwl" => Method { fajr: 18.0, isha: 17.0, isha_minutes: 0.0, maghrib: 0.0 },
        "isna" => Method { fajr: 15.0, isha: 15.0, isha_minutes: 0.0, maghrib: 0.0 },
        "egypt" => Method { fajr: 19.5, isha: 17.5, isha_minutes: 0.0, maghrib: 0.0 },
        "makkah" => Method { fajr: 18.5, isha: 0.0, isha_minutes: 90.0, maghrib: 0.0 },
        "jafari" => Method { fajr: 16.0, isha: 14.0, isha_minutes: 0.0, maghrib: 4.0 },
        _ => Method { fajr: 18.0, isha: 18.0, isha_minutes: 0.0, maghrib: 0.0 }, // karachi (default)
    }
}

/// Indexed methods (same numbering is used by the Kotlin app).
/// 0 Muslim World League, 1 ISNA, 2 Egyptian, 3 Umm al-Qura (Makkah), 4 Karachi, 5 Tehran (Jafari),
/// 6 Jafari (Leva, Qom), 7 Gulf, 8 Kuwait, 9 Qatar, 10 Singapore/MUIS, 11 Turkey (Diyanet), 12 Russia.
pub const METHOD_COUNT: i32 = 13;

pub fn method_by_index(i: i32) -> Method {
    let (fajr, isha, isha_minutes, maghrib) = match i {
        1 => (15.0, 15.0, 0.0, 0.0),
        2 => (19.5, 17.5, 0.0, 0.0),
        3 => (18.5, 0.0, 90.0, 0.0),
        4 => (18.0, 18.0, 0.0, 0.0),
        5 => (17.7, 14.0, 0.0, 4.5),
        6 => (16.0, 14.0, 0.0, 4.0),
        7 => (19.5, 0.0, 90.0, 0.0),
        8 => (18.0, 17.5, 0.0, 0.0),
        9 => (18.0, 0.0, 90.0, 0.0),
        10 => (20.0, 18.0, 0.0, 0.0),
        11 => (18.0, 17.0, 0.0, 0.0),
        12 => (16.0, 15.0, 0.0, 0.0),
        _ => (18.0, 17.0, 0.0, 0.0),
    };
    Method { fajr, isha, isha_minutes, maghrib }
}

/// A sensible default method for where you are. This is a heuristic based on regional conventions; any method can be
/// chosen by hand, and local mosque timetables remain the authority.
pub fn auto_method(lat: f64, lng: f64) -> i32 {
    let within = |la: (f64, f64), ln: (f64, f64)| lat >= la.0 && lat <= la.1 && lng >= ln.0 && lng <= ln.1;
    if within((28.4, 30.2), (46.4, 48.7)) { return 8; }            // Kuwait
    if within((24.3, 26.3), (50.6, 51.8)) { return 9; }            // Qatar
    if within((21.5, 26.6), (51.8, 59.9)) { return 7; }            // UAE, Oman, Bahrain
    if within((12.0, 32.5), (34.0, 60.0)) { return 3; }            // Arabian Peninsula
    if within((25.0, 39.8), (44.0, 63.6)) { return 5; }            // Iran
    if within((35.8, 42.3), (26.0, 44.9)) { return 11; }           // Turkey
    if within((22.0, 31.7), (24.7, 36.9)) || within((29.0, 37.4), (35.5, 42.4)) { return 2; } // Egypt, Levant
    if within((5.0, 37.2), (60.5, 93.0)) { return 4; }             // South Asia
    if within((-11.5, 8.0), (94.5, 141.5)) { return 10; }          // South-East Asia
    if within((50.0, 72.0), (40.0, 180.0)) { return 12; }          // Russia
    if within((15.0, 72.0), (-170.0, -50.0)) { return 1; }         // North America
    0                                                              // Europe, Africa, Far East, elsewhere: MWL
}

/// Prayer order used by every function here.
pub const NAMES: [&str; 6] = ["fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"];

pub fn julian(mut y: f64, mut m: f64, d: f64) -> f64 {
    if m <= 2.0 { y -= 1.0; m += 12.0; }
    let a = (y / 100.0).floor();
    let b = 2.0 - a + (a / 4.0).floor();
    (365.25 * (y + 4716.0)).floor() + (30.6001 * (m + 1.0)).floor() + d + b - 1524.5
}

/// Solar declination (degrees) and equation of time (hours).
pub fn sun_position(jd: f64) -> (f64, f64) {
    let dd = jd - 2451545.0;
    let g = fix(357.529 + 0.98560028 * dd, 360.0);
    let q = fix(280.459 + 0.98564736 * dd, 360.0);
    let l = fix(q + 1.915 * sin(g) + 0.020 * sin(2.0 * g), 360.0);
    let e = 23.439 - 0.00000036 * dd;
    let ra = fix(atan2(cos(e) * sin(l), cos(l)) / 15.0, 24.0);
    let x = q / 15.0 - ra;
    let eqt = if x < -12.0 { x + 24.0 } else if x > 12.0 { x - 24.0 } else { x };
    (asin(sin(e) * sin(l)), eqt)
}

/// How to handle places where twilight is too long (or never ends), i.e. high latitudes.
#[derive(Clone, Copy, Debug, PartialEq)]
pub enum HighLat {
    /// No adjustment: times that cannot be computed stay unavailable.
    None,
    /// Cap twilight at half of the night.
    MiddleOfNight,
    /// Cap twilight at one seventh of the night.
    SeventhOfNight,
    /// Cap twilight at (angle / 60) of the night.
    AngleBased,
}

impl HighLat {
    pub fn from_index(i: i32) -> HighLat {
        match i { 1 => HighLat::MiddleOfNight, 2 => HighLat::SeventhOfNight, 3 => HighLat::AngleBased, _ => HighLat::None }
    }
    /// Recommended default for a latitude: angle-based beyond 48 degrees, otherwise none needed.
    pub fn auto(lat: f64) -> HighLat {
        if lat.abs() > 48.0 { HighLat::AngleBased } else { HighLat::None }
    }
}

/// Everything the engine needs for one day at one place.
#[derive(Clone, Copy, Debug)]
pub struct Params {
    pub lat: f64,
    pub lng: f64,
    /// UTC offset in hours for that date (including daylight saving), from the device time-zone database.
    pub tz_hours: f64,
    pub method: Method,
    pub standard_asr: bool,
    pub high_lat: HighLat,
    /// Height above sea level in metres; lowers the horizon so sunrise comes earlier and sunset later.
    pub elevation_m: f64,
}

/// Raw times as decimal hours in local time (NaN where they cannot be computed):
/// `[fajr, sunrise, dhuhr, asr, maghrib, isha]`. `standard_asr` = shadow length 1 (Shafi'i/Maliki/Hanbali/Ja'fari),
/// otherwise 2 (Hanafi).
pub fn compute(y: i32, m: i32, d: i32, p_: &Params) -> [f64; 6] {
    compute_inner(y, m, d, p_, true)
}

fn compute_inner(y: i32, m: i32, d: i32, p_: &Params, polar_fallback: bool) -> [f64; 6] {
    let (lat, lng, m_) = (p_.lat, p_.lng, p_.method);
    let factor = if p_.standard_asr { 1.0 } else { 2.0 };
    // Sun's apparent rising/setting angle: 0.833 degrees (refraction + radius), plus the horizon dip at elevation.
    let rise_angle = 0.833 + 0.0347 * p_.elevation_m.max(0.0).sqrt();
    let jd = julian(y as f64, m as f64, d as f64) - lng / (15.0 * 24.0);
    let mid_day = |t: f64| fix(12.0 - sun_position(jd + t).1, 24.0);
    let angle_time = |angle: f64, t: f64, ccw: bool| {
        let decl = sun_position(jd + t).0;
        let v = acos((-sin(angle) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat))) / 15.0;
        mid_day(t) + if ccw { -v } else { v }
    };
    let asr_time = |t: f64| {
        let decl = sun_position(jd + t).0;
        mid_day(t) + acos((-sin(-arccot(factor + tan((lat - decl).abs()))) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat))) / 15.0
    };
    // [fajr, sunrise, dhuhr, asr, sunset, maghrib, isha]
    let mut t = [5.0, 6.0, 12.0, 13.0, 18.0, 18.0, 18.0];
    for _ in 0..2 {
        let p: Vec<f64> = t.iter().map(|v| v / 24.0).collect();
        t = [
            angle_time(m_.fajr, p[0], true),
            angle_time(rise_angle, p[1], true),
            mid_day(p[2]),
            asr_time(p[3]),
            angle_time(rise_angle, p[4], false),
            if m_.maghrib != 0.0 { angle_time(m_.maghrib, p[5], false) } else { angle_time(rise_angle, p[4], false) },
            if m_.isha_minutes != 0.0 { 18.0 } else { angle_time(m_.isha, p[6], false) },
        ];
    }
    let shift = p_.tz_hours - lng / 15.0;
    for v in t.iter_mut() { *v += shift; }
    let (mut fajr, sunrise, dhuhr, asr, sunset, mut maghrib, mut isha) = (t[0], t[1], t[2], t[3], t[4], t[5], t[6]);
    if maghrib.is_nan() { maghrib = sunset; }
    if m_.isha_minutes != 0.0 { isha = sunset + m_.isha_minutes / 60.0; }
    if p_.high_lat != HighLat::None {
        let night = fix(sunrise - sunset, 24.0);
        let portion = |angle: f64| match p_.high_lat {
            HighLat::MiddleOfNight => 0.5,
            HighLat::SeventhOfNight => 1.0 / 7.0,
            _ => angle / 60.0,
        };
        let fajr_cap = night * portion(m_.fajr);
        if fajr.is_nan() || fix(sunrise - fajr, 24.0) > fajr_cap { fajr = sunrise - fajr_cap; }
        if m_.isha_minutes == 0.0 {
            let isha_cap = night * portion(m_.isha);
            if isha.is_nan() || fix(isha - sunset, 24.0) > isha_cap { isha = sunset + isha_cap; }
        }
    }
    let out = [fajr, sunrise, dhuhr, asr, maghrib, isha];
    // Polar day or night: the sun does not rise or set at all. Fall back to the times of latitude 48.5 degrees
    // (the "nearest latitude" convention) at the same longitude, using angle-based limits.
    if polar_fallback && p_.high_lat != HighLat::None && (sunrise.is_nan() || sunset.is_nan()) && lat.abs() > 48.5 {
        let reference = Params { lat: 48.5f64.copysign(lat), high_lat: HighLat::AngleBased, ..*p_ };
        return compute(y, m, d, &reference);
    }
    out
}

/// Compatibility entry point with the original JavaScript behaviour (half-night cap, sea level).
pub fn compute_hours(y: i32, m: i32, d: i32, lat: f64, lng: f64, tz_hours: f64, m_: Method, standard_asr: bool) -> [f64; 6] {
    compute_inner(y, m, d, &Params { lat, lng, tz_hours, method: m_, standard_asr, high_lat: HighLat::MiddleOfNight, elevation_m: 0.0 }, false)
}

/// Nearest minute of the day (0..1439) for a decimal hour, as the app displays it; `None` for NaN.
pub fn minute_of_day(h: f64) -> Option<u32> {
    if h.is_nan() { return None; }
    let mins = (fix(h, 24.0) * 60.0 + 0.5).floor() as i64 % 1440;
    Some(mins as u32)
}

/// `"HH:MM"` for a decimal hour.
pub fn hhmm(h: f64) -> String {
    match minute_of_day(h) {
        Some(m) => format!("{:02}:{:02}", m / 60, m % 60),
        None => "--:--".to_string(),
    }
}
