//! Qibla bearing and great-circle distance to the Kaaba.

pub const KAABA_LAT: f64 = 21.422487;
pub const KAABA_LNG: f64 = 39.826206;

pub fn valid_point(lat: f64, lng: f64) -> bool {
    lat.is_finite() && lng.is_finite() && lat.abs() <= 90.0 && lng.abs() <= 180.0
}

fn normalize(v: f64) -> f64 { ((v % 360.0) + 360.0) % 360.0 }

/// Initial bearing in degrees clockwise from true north; `None` for an invalid point.
pub fn bearing(lat: f64, lng: f64) -> Option<f64> {
    if !valid_point(lat, lng) { return None; }
    let (p1, p2, dl) = (lat.to_radians(), KAABA_LAT.to_radians(), (KAABA_LNG - lng).to_radians());
    let y = dl.sin() * p2.cos();
    let x = p1.cos() * p2.sin() - p1.sin() * p2.cos() * dl.cos();
    Some(normalize(y.atan2(x).to_degrees()))
}

/// Distance in kilometres (mean Earth radius 6371 km).
pub fn distance_km(lat: f64, lng: f64) -> Option<f64> {
    if !valid_point(lat, lng) { return None; }
    let dlat = (KAABA_LAT - lat).to_radians();
    let dlng = (KAABA_LNG - lng).to_radians();
    let a = (dlat / 2.0).sin().powi(2) + lat.to_radians().cos() * KAABA_LAT.to_radians().cos() * (dlng / 2.0).sin().powi(2);
    Some(6371.0 * 2.0 * a.sqrt().atan2((1.0 - a).sqrt()))
}

pub fn cardinal(angle: f64) -> &'static str {
    ["N", "NE", "E", "SE", "S", "SW", "W", "NW"][((normalize(angle) / 45.0).round() as usize) % 8]
}
