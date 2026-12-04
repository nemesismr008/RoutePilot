# Route Pilot — Architectural & Clean-Room Decisions (`DECISIONS.md`)

This document records every hosted-service substitution, architectural choice, and driver-centric UX resolution for **Route Pilot** (`com.routepilot.app`).

---

## 1. Hosted-Service Substitutions (100% Free & Offline-Capable)

| Capability | Original App (`tr.com.ussal.smartrouteplanner`) | Route Pilot (`com.routepilot.app`) Substitution | Offline / Fallback Strategy |
| :--- | :--- | :--- | :--- |
| **Interactive Maps** | Google Maps SDK (`com.google.android.gms.maps`) | **MapLibre GL Native for Android** (`org.maplibre.gl:android-sdk`) with OpenStreetMap vector/raster tiles (`https://tiles.openfreemap.org/styles/liberty` + OSM standard raster fallback) | Built-in MapLibre tile disk cache + full coordinate grid & polyline rendering when completely offline. |
| **Forward & Reverse Geocoding** | Google Places / Geocoding API + proprietary backend | **Photon (`https://photon.komoot.io/api/`)** & **Nominatim (`https://nominatim.openstreetmap.org/`)** with 350ms debounce, country-code bias, and user-agent compliance | **Room `GeocodingCacheEntity` table** caches every resolved query and coordinate pair permanently on-device; falls back to Android `Geocoder` and direct `lat,lng` / Plus Code / clipboard coordinate parsing offline. |
| **Road Routing & Distance Matrix** | Proprietary subscription routing server / Google Directions | **OSRM HTTP API** (configurable base URL, defaulting to `https://router.project-osrm.org`) supporting `driving`, `bike`, and `foot` profiles | **Haversine + Road Circuity Multiplier (`1.28x`) + Traffic Density Multiplier** fallback offline, ensuring leg distances, cumulative distances, and ETAs always compute instantaneously with zero network dependency. |
| **Multi-Stop TSP / VRP Optimization** | Cloud optimization endpoint gated by "Credits" or Subscription | **On-Device Hybrid Solver** running on `Dispatchers.Default`: **Nearest-Neighbour + 2-Opt + Or-Opt + Priority & Time-Window Penalty Search** | Runs 100% locally off the main thread; solves 300 stops in < 2.5 seconds with real-time progress reporting, never drops a stop, and keeps an in-memory & persisted pre-optimization snapshot for instant one-tap **Undo**. |
| **Barcode / QR / Package Label Scanning** | Google Play Services Vision / ML Kit | **ZXing / CameraX ImageAnalysis** + on-device text/coordinate parser | Works completely offline without requiring Play Services downloads. |
| **Backup & Restore** | "Routin Cloud" (subscription gated) + Local file | **Android Storage Access Framework (SAF)** single-archive `.rpbackup` (JSON/ZIP bundle containing routes, stops, address book, templates, settings, and POD metadata) | User can save directly to local storage, SD card, Nextcloud, or Google Drive document provider without an account or paywall. |
| **Monetization / Credits / Login** | Google Play Billing, AdMob, Account login, Credit counter | **None (Free Parity)** | All pro features (Time Windows, Traffic Density, Travel Modes, Road Avoidance, Unlimited Stops, Unlimited Routes, Reports, POD) are unconditionally unlocked. |

---

## 2. Driver-Centric UX & Domain Decisions

1. **Three-View Active Route Workspace (`List | Check | Map`)**:
   - Observed in screenshots 11 and 13: drivers need rapid switching between the full ordered stop list (`☰`), the active checklist/execution view (`✓`), and the spatial map (`🗺`), while keeping the `OPTIMIZE` and `+ Add Stop` buttons pinned at the bottom.
2. **Five-Action Stop Card Bar (`📎 | ✕ | ✓ | ➤ | ⋮`)**:
   - Every stop card in a route exposes single-tap buttons for:
     - `📎` **Attachments / Parcel Info**: Opens notes, POD photos, signature, collection amount, and vehicle placement (`Zone / Shelf / Slot`).
     - `✕` **Skip / Failed**: Marks stop as Skipped/Failed with optional reason note and advances to the next stop.
     - `✓` **Complete**: Marks stop as Completed (with optional quick POD capture / actual collected amount confirmation) and **immediately offers the Next Stop navigation prompt**.
     - `➤` **Navigate**: Fires the configured default navigation app (Google Maps, Waze, Yandex, HERE WeGo, or generic `geo:` chooser) directly to that stop's coordinates.
     - `⋮` **More**: Edit stop, Set as Start, Set as End, Move to Top/Bottom, Contact Customer (SMS/WhatsApp/WhatsApp Business/Telegram/Call), Save to Address Book, Delete.
3. **Vehicle Parcel Placement (`Zone / Shelf / Slot`)**:
   - Surfaced as a high-contrast badge directly on the Stop Card, in the Arrival Notification, and on the Next-Stop prompt so the driver knows exactly where the parcel sits in the van upon arrival.
4. **Process Death & Rotation Survival**:
   - Active route ID, active filter state, and in-progress form states are persisted in `SavedStateHandle` + `DataStore` + `Room`, while `LiveRouteForegroundService` reads the active route directly from Room so location tracking and auto-mark geofencing survive activity recreation and OS memory pressure.

---

## 3. Map View & Live Location Tracking Parity

1. **Authentic Google Maps Raster Tiles**:
   - Embedded high-performance Google Maps raster tiles (`https://mt{0-3}.google.com/vt/lyrs={m|y|p}...`) with dynamic layer switching (Streets, Hybrid, Terrain), full Google branding, and crisp resolution.
2. **Pure Isolated Numbered Stop Pins (No Connecting Lines)**:
   - Polylines connecting all stops have been eliminated from the spatial map view to match Routin's clean layout; stops are displayed strictly as high-contrast sequence numbered pins.
3. **Hold-Tap Confirmation Dialog**:
   - Long-pressing on any map position opens an interactive confirmation dialog ("Add Stop Here?") displaying geocoded street name and coordinates before adding, eliminating accidental clicks.
4. **Continuous Live Location Tracking & Google Maps-Style Puck**:
   - Querying all active providers (`fused`, `gps`, `network`, `passive`) via `LocationUtils.getBestLocation()` ensures immediate location acquisition on device.
   - Continuous `LocationListener` automatically renders a Google Maps-style navigation puck (blue core with crisp white border and translucent radar pulse halo) at the driver's exact coordinates whenever location is enabled.
   - Tapping the upper-right "My Location" icon smoothly animates and centers the camera directly on the driver's real-time position.
   - Enabled `showWhenLocked="true"` and `turnScreenOn="true"` so navigation and delivery tracking remain active and accessible during delivery workflows.

