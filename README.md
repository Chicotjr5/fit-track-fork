# Fit-Track_Fork

**Fit-Track_Fork** (`io.github.chicotjr5.fittrack.fork`) is a privacy-respecting, 100% open-source Android fitness tracker for logging, mapping, and analyzing your outdoor and indoor workouts — completely offline-capable, ad-free, and tracker-free.

> **Upstream Attribution (GPLv3):** Fit-Track_Fork is an independent community fork of [**FitoTrack**](https://codeberg.org/jannis/FitoTrack), originally created and maintained by **Jannis Scheibe** (`jannis@tadris.de`). It is not affiliated with or endorsed by the original author.

## What's New in Fit-Track_Fork

In addition to all core FitoTrack capabilities, Fit-Track_Fork introduces:

- **Bottom Navigation Bar:** Instant one-tap switching between **Workouts**, **Global Map**, **Calendar**, and **Statistics**.
- **Global Multi-Route Map:** Visualize, filter (by sport and month), and inspect all your GPS routes simultaneously on a single interactive Mapsforge/OpenStreetMap canvas with Ramer–Douglas–Peucker track simplification.
- **Monthly Workout Calendar:** Color-coded monthly calendar with configurable Short / Medium / Long duration thresholds, monthly session totals, and direct one-tap jump to the map or workout details.
- **Renovated Statistics & History Charts:** Enhanced summary cards, Sum/Average and Speed/Pace toggles, and streamlined sport filtering.

## Core Features

- **Track workouts:** Record running, cycling, hiking, and dozens of indoor/outdoor activities with voice announcements, interval training, Bluetooth LE heart-rate sensors, and offline Mapsforge maps.
- **100% local & private:** Zero ads, zero analytics, zero cloud accounts. Automatic local backups and GPX/backup import & export.
- **Free & Open Source:** Licensed under the GNU General Public License v3.0 (GPLv3), using pure FOSS dependencies (no Google Play Services).

## Building from Source

```bash
./gradlew testDebugUnitTest assembleRelease
```

*(Optional)* To enable direct GPX trace uploads to OpenStreetMap in your own build, register a free OAuth 2.0 application at `https://www.openstreetmap.org/oauth2/applications/new` with Redirect URI `fittrackfork://callback` (`read_gpx` and `write_gpx` scopes) and set `OSM_CLIENT_ID` and `OSM_CLIENT_SECRET` in `gradle.properties`.

## Contact & Issues

- **Fork Repository & Issue Tracker:** [https://github.com/Chicotjr5/fit-track-fork](https://github.com/Chicotjr5/fit-track-fork)
- **Fork Maintainer:** Chicotjr5 (`marchm3@proton.me`)
- **Upstream Project:** [https://codeberg.org/jannis/FitoTrack](https://codeberg.org/jannis/FitoTrack)

## License

- Original FitoTrack code: Copyright (C) 2019–2026 Jannis Scheibe `<jannis@tadris.de>` and contributors.
- Fit-Track_Fork additions & modifications: Copyright (C) 2026 Chicotjr5 `<marchm3@proton.me>`.

This program is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License** as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE) for full details.
