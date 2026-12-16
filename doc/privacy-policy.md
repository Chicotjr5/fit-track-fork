# Privacy Policy — Fit-Track_Fork

## Introduction

This policy explains what data the Android application **Fit-Track_Fork** (`io.github.chicotjr5.fittrack.fork`) stores and how it is used. Fit-Track_Fork is an independent open-source fork of [FitoTrack](https://codeberg.org/jannis/FitoTrack) (originally created by Jannis Scheibe), distributed under the GNU General Public License v3.0 (GPLv3).

## Data Collection & Storage (100% Local)

As the maintainer of Fit-Track_Fork, **Chicotjr5 (`marchm3@proton.me`) DOES NOT COLLECT, TRANSMIT, OR SELL ANY PERSONAL DATA**. There are no analytics SDKs, no trackers, no advertisements, and no developer-operated servers.

Fit-Track_Fork stores all settings and workout-related data **exclusively locally on your device**:

- App preferences and workout calendar thresholds
- Precise and background GPS route samples recorded during active workouts
- Heart-rate / cadence samples from optional Bluetooth Low Energy (BLE) sensors paired by you
- Step counts and physical activity recognition data (when optional step tracking is enabled)
- Aggregated workout statistics and interval sets

## Permissions & Prominent Disclosure

- **Location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`) & Foreground Service (`location` / `health`):** Used solely while you actively record an outdoor workout so your GPS route continues to be logged accurately when your screen is off or another app is in front. Location data stays on your device unless you manually export a file or initiate an OpenStreetMap GPX upload.
- **Physical Activity (`ACTIVITY_RECOGNITION`):** Used optionally to count steps and detect automatic workout pauses locally on your device.
- **Bluetooth (`BLUETOOTH_SCAN` with `neverForLocation`, `BLUETOOTH_CONNECT`):** Used optionally to read heart-rate or cadence data from your own BLE fitness sensors.
- **Notifications (`POST_NOTIFICATIONS`):** Required by Android to display the active workout recording notification while the foreground service is running.

## Optional Third-Party Services Initiated by the User

Private information is **never** shared without your explicit action:

1. **Map Tiles (OpenStreetMap):** When viewing online maps (workout detail map or global multi-route map), map tiles are fetched directly from OpenStreetMap tile servers, which receive standard HTTP request metadata (such as your IP address). Offline Mapsforge `.map` files can also be used without network access. Refer to the [OpenStreetMap Foundation Privacy Policy](https://wiki.osmfoundation.org/wiki/Privacy_Policy).
2. **Optional GPX Trace Upload to OpenStreetMap:** Only if you explicitly choose to authenticate via OAuth 2.0 and upload a workout trace to OpenStreetMap will that GPX route be sent to OpenStreetMap. Fit-Track_Fork allows selecting `"private"` visibility and trimming the start/end of routes to protect home locations.
3. **Optional User-Configured Auto-Export (HTTP POST / Local Directory) & Pebble Smartwatch IPC:** If you manually configure an HTTP POST export URL in Backup/Export Settings (e.g., to your own self-hosted server), workout GPX or backup files will be sent exclusively to the URL you configured. If a Pebble companion app is installed on your device, live workout metrics may be shared locally on-device with your Pebble watch during active workouts.

## Data Retention and Deletion

Because Fit-Track_Fork operates without user accounts or external servers, all data remains exclusively on your device under your full control:

- You can delete individual workouts at any time inside the app.
- You can erase all data permanently by clearing storage in Android Settings or uninstalling Fit-Track_Fork.

## Source Code & Contact

- **Source code:** [https://github.com/Chicotjr5/fit-track-fork](https://github.com/Chicotjr5/fit-track-fork)
- **Maintainer contact:** Chicotjr5 — `marchm3@proton.me`
