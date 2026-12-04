# Privacy Policy — RoutePilot

**Last updated:** December 4, 2026  
**Developer:** Nemesis (`nemesismr008`)

RoutePilot is a **100% free, ad-free, open-source** delivery route planner. Your data belongs solely to you.

## 1. Data Collection & Storage
- **No Analytics, No Ads, No Trackers:** RoutePilot does not include any advertising SDKs, telemetry, or analytics trackers.
- **Local-First Storage:** All routes, stops, customer names, phone numbers, addresses, proof-of-delivery photos, signatures, and settings are stored **locally on your device** in an offline SQLite/Room database.

## 2. Permissions Used
- **Location (`ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` / Foreground Service):** Used strictly to show your current position on the map, track live delivery progress, and calculate routes from your location. Location data is never sent to any developer server.
- **Camera (`CAMERA`):** Used only when you choose to scan a delivery sheet or capture a Proof of Delivery (POD) photo.
- **Notifications (`POST_NOTIFICATIONS`):** Used to show active live-route navigation controls in the notification bar.

## 3. Optional Online Services
RoutePilot works offline by default, and only connects to external services when you explicitly trigger them:
- **OSRM Public Routing (`https://router.project-osrm.org`):** Used when optimizing routes or recalculating street distances to fetch road geometry and travel durations. You can change this URL in Settings or rely on local offline distance estimation.
- **Online Public OCR (`api.ocr.space`):** Used *only* if you explicitly choose **Option 2: Online Public OCR** when scanning a delivery sheet image.
- **Personal Gemini AI (`generativelanguage.googleapis.com`):** Used *only* if you enter your own personal Gemini API key and choose **Option 3: Personal Gemini AI**. Your key is stored locally in encrypted/private app preferences and never shared with the developer.

## 4. Contact
For questions or issues, please open an issue on the [GitHub Repository](https://github.com/nemesismr008/RoutePilot/issues).
