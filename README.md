# NextStop — Karachi Public Transit Tracker (100% Free Stack)

**NextStop** is a native Kotlin + Jetpack Compose + Material 3 Android application localized exclusively for **Karachi, Sindh, Pakistan** (Sindh Peoples Bus Service, EV Bus Service, and Pink Bus corridors), featuring **Route R9 (Gulshan-e-Hadeed ↔ Tower)** as its primary demonstration route.

This project uses **free technologies only** — **no Google Maps API key, no Google Places API, no Google Directions API, no Google Cloud billing account, no credit/debit card, and no fake GPS simulation**.

---

## Architecture & Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3, Navigation Compose (`@Serializable` routes), MVVM + `AppContainer` DI
- **Map Rendering**: **MapLibre Native for Android** (`org.maplibre.gl:android-sdk`)
- **Vector Map Tiles & Styles**: **OpenFreeMap** (`https://tiles.openfreemap.org/styles/liberty`)
- **Geographical Data & Attribution**: **OpenStreetMap** (`© OpenStreetMap contributors`, `© OpenMapTiles`, `OpenFreeMap`)
- **Route Geometry & Local Catalog**: RFC 7946 **GeoJSON** (`app/src/main/assets/karachi_routes.geojson`) & local JSON (`app/src/main/assets/karachi_routes.json`)
- **Real GPS Tracking**: **Android Fused Location Provider** (`play-services-location`) inside a `ForegroundService` (`LocationForegroundService`)
- **Backend & Real-Time Sync**: **Firebase Authentication** (Google Sign-In via Jetpack Credential Manager), **Cloud Firestore**, and **Firebase Realtime Database** (Spark Free Plan)
- **Offline Cache**: **Room** (`NextStopDatabase`)

---

## External Services, Free-Plan Limits & Setup Requirements

| Service | Cost / Billing | Free-Plan Limits & Terms | Setup Requirements |
|---|---|---|---|
| **MapLibre Native SDK** (`org.maplibre.gl:android-sdk`) | Free & Open Source (BSD-2-Clause) | Unlimited local rendering on device; no API keys or quotas | Bundled via Gradle (`Maven Central`); initialized in `NextStopApplication` |
| **OpenFreeMap** (`tiles.openfreemap.org`) | Free public vector tile hosting | Community-hosted fair-use public service; no API key, account, or billing required; requires visible OSM/OpenMapTiles attribution | Internet access (`INTERNET` permission); falls back cleanly if device is offline |
| **OpenStreetMap & Local GeoJSON/JSON** | Open Data (ODbL) | Bundled locally in `app/src/main/assets/`; zero network rate limits | Included in APK (`karachi_routes.geojson`, `karachi_routes.json`, `KarachiLocations.kt`) |
| **Android Fused Location Provider** (`play-services-location`) | Free on Google Play Services devices | No billing or API key required; rate-limited by OS battery/GPS policies | Requires Google Play Services on device/emulator + runtime `ACCESS_FINE_LOCATION` permission |
| **Firebase Authentication (Google Sign-In)** | Free (Spark Plan) | Unlimited Google Sign-In MAUs on Spark plan; phone SMS auth is NOT used (SMS incurs Spark limits/Blaze) | Configured via `app/google-services.json`; uses Jetpack Credential Manager |
| **Cloud Firestore** | Free Tier (Spark Plan) | 1 GiB storage, 50K reads/day, 20K writes/day, 20K deletes/day (no credit card required on Spark) | Provisioned with named database `R.string.firestore_database_id` (`app/src/main/res/values/firebase_applet_config.xml`) and secured by `firestore.rules` |
| **Firebase Realtime Database** | Free Tier (Spark Plan) | 1 GB storage, 10 GB/month downloads, 100 simultaneous connections (no credit card required on Spark) | Optional/complementary low-latency `live/{busId}` stream: enable **Realtime Database** once in the Firebase Console (`gen-lang-client-0456173494`) under Spark plan if you want RTDB active alongside Firestore `/live_locations` |

> **Important Note on Spark Plan Quotas**: Exceeding Firebase Spark free-tier daily quotas throttles requests until the next quota window unless upgraded by the project owner. No paid Google Cloud APIs are enabled or required.

---

## Karachi Localization & Verified Route R9

- All locations, searches, and live Firestore location writes are constrained to the **Karachi bounding box** (`24.50°–25.40° N`, `66.50°–67.60° E`).
- **Primary Route (R9)**: **Gulshan-e-Hadeed ↔ Merewether Tower**, including Steel Town, Port Qasim Chowrangi, Razzakabad, Bahan Colony, Manzil Pump, Quaidabad, Malir 15, Malir Halt, Colony Gate, Natha Khan, Drigh Road, Shahrah-e-Faisal, Karsaz, Nursery, FTC, Metropole, Press Club, and I.I. Chundrigar Road.
- Route schedules marked `(Sample)` indicate demonstration departure schedules where official fixed timetables vary.

---

## Testing & Role Access Guide

1. **Passenger Sign-In**: Tap **Sign in with Google** on the login screen. New Google accounts default to the **Passenger (`student`)** role, choose a Karachi boarding stop, view live bus ETAs, and receive proximity notifications within 500m.
2. **Fleet Administrator (`admin`)**: The bootstrapped administrator account (`sherazahmed5456@gmail.com`) automatically unlocks **Karachi Fleet Admin** to manage Karachi routes, buses, hub coordinates, and driver invitations/assignments.
3. **Driver Console (`driver`)**: An Admin adds a driver's Gmail address under **Manage → Drivers → Add & Authorize Driver** (`invited_drivers`) and assigns them to a route (e.g., Route R9) under **Assignments**. When that driver signs in with Google, their account automatically activates the **Karachi Driver Console** to stream real Fused Location Provider GPS coordinates (`Start Trip` / `Stop Trip`).
4. **Testing Driver GPS on an Emulator**: Because fake GPS simulation has been removed, set the Android Emulator Extended Controls location to Karachi coordinates — e.g., **Gulshan-e-Hadeed (`24.8709, 67.3580`)** or **Tower (`24.8486, 67.0085`)** — so Fused Location Provider broadcasts valid Karachi coordinates accepted by `firestore.rules`.
