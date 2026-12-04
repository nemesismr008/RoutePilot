# RoutePilot — Free & Open-Source Delivery Route Planner

**RoutePilot** is a fast, privacy-first, **100% free and open-source** Android delivery route planner & multi-stop optimizer built with Kotlin and Jetpack Compose.

> **A Free, Safe Alternative to `tr.com.ussal.smartrouteplanner` (Smart Route Planner)**  
> Popular route planners like `tr.com.ussal.smartrouteplanner` lock essential multi-stop optimization, OCR sheet scanning, and daily delivery tools behind **expensive recurring subscriptions**.  
> **RoutePilot** gives couriers, delivery drivers, and field teams the full power—**completely free forever**, with **no subscriptions, no ads, no trackers, and open-source transparency**.

---

## Why Choose RoutePilot?

| Feature | Paid Route Planners (`tr.com.ussal.smartrouteplanner`, etc.) | **RoutePilot** |
| :--- | :--- | :--- |
| **Pricing** | Expensive monthly/yearly subscription | **100% Free Forever** |
| **Privacy & Safety** | Closed-source, account & cloud tracking | **Open-Source, Local-First Offline DB** |
| **Ads & Paywalls** | Paywalled stop limits / ads | **Zero Ads, Unlimited Stops & Routes** |
| **3-Mode Sheet Scanner** | Locked behind pro tier | **Offline OCR + Online Public OCR + Personal Gemini AI** |

---

## Screenshots

| Home | Routes | Create Route | Sheet Scanner (3 Modes) |
| :---: | :---: | :---: | :---: |
| ![Home](assets/screenshots/01_home.jpg) | ![Routes](assets/screenshots/02_routes.jpg) | ![Create Route](assets/screenshots/03_create_route.jpg) | ![Sheet Scanner](assets/screenshots/05_sheet_scanner.jpg) |

| Stops List | Interactive Map | Bulk Import | Create Stop |
| :---: | :---: | :---: | :---: |
| ![Stops List](assets/screenshots/06_stops_list.jpg) | ![Map View](assets/screenshots/07_map_view.jpg) | ![Import](assets/screenshots/04_import_file.jpg) | ![Create Stop](assets/screenshots/08_create_stop.jpg) |

---

## Key Features

### 1. Smart Multi-Stop Route Optimization
- Automatically reorders delivery stops for the shortest path and fastest completion.
- Supports **Car, Bike, and Walking** travel profiles, plus **Traffic Density %** & **Service Duration** per stop for accurate ETAs.
- Uses **OSRM (`router.project-osrm.org`)** for real street-level distances, durations, and road-following map polylines — with seamless **offline local fallback** when you have no internet.

### 2. 3-Mode Delivery Sheet & Paper Scanner
Scan printed company delivery sheets or manifest papers directly into stops (supports multi-page camera/gallery batches and automatic duplicate-customer merging):
1. **Option 1 — Offline Smart OCR (ML Kit):** Works 100% offline with zero API keys or internet. Uses dual-anchor (`Order No` + `Latitude/Longitude`) parsing.
2. **Option 2 — Online Public OCR:** Keyless online table-mode OCR (`OCREngine=2`) for clearer extraction on complex printed sheets — no API key required.
3. **Option 3 — Personal Gemini AI:** Bring your own free Google Gemini API key for AI Vision parsing with automatic model discovery and high-demand fallback.

### 3. Interactive Map & Live Delivery Mode
- **MapLibre GL** interactive route map with numbered stop markers, completed/failed color states, and street-following route lines.
- **Persistent Map Camera & HUD Progress Pill:** Resume right where you left off after completing a delivery, with live progress (`Completed / Total`) and quick-action stop modals.
- **Live Route Foreground Notification:** Track active stops, trigger quick navigation (Google Maps / Waze / external nav), or jump to Proof of Delivery from the notification shade.

### 4. Proof of Delivery (POD) & Customer Communication
- Capture delivery photos with runtime camera permission & persistent preview.
- Add quick status note chips, recipient notes, and digital signatures.
- One-tap **Call, SMS, or WhatsApp** customer directly from any stop.

### 5. Bulk Import, Export & Address Book
- Import and export routes/stops in **CSV, Excel (`.xlsx`), JSON, GPX, and KML** formats.
- Built-in **Address Book** to save frequent customers, coordinates, and delivery notes.
- Quick **Backup & Restore** of your local database.

---

## Tech Stack
- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Architecture:** MVVM + Clean Domain Engines, Hilt Dependency Injection
- **Local Storage:** Room (SQLite) + Jetpack DataStore
- **Maps & Routing:** MapLibre Android SDK + OSRM Routing Engine
- **OCR & Vision:** Google ML Kit Text Recognition (Offline), OCR.space Table Engine, Gemini API (BYOK)

---

## Privacy & Security
- **No developer servers, no analytics, no ads.**
- All your routes, customer contacts, and delivery photos stay **on your device**.
- See [PRIVACY_POLICY.md](PRIVACY_POLICY.md) for full details.

---

## Download & Install
Grab the latest signed release APK from the **[Releases](https://github.com/nemesismr008/RoutePilot/releases)** page.

---

## License
Released under the [MIT License](LICENSE) — Copyright (c) 2026 **Nemesis**.
