# EVD — EV Connect (Native Android App)

A native Android app for diagnosing and monitoring BYD Yuan Plus (Atto 3) electric vehicles via OBD-II adapters.

## Features

- **Bluetooth BLE** connection to OBD-II adapters (vGate iCar Pro, generic ELM327)
- **WiFi** connection to OBD-II WiFi adapters via WebSocket
- **Interactive Demo Mode** with realistic driving and charging simulation
- **Real-time Dashboard** — Speed gauge, SOC, power, temperatures, range
- **Battery Monitoring** — SOC, voltage, current, temperature history, health diagnostics
- **Charging Monitor** — DC Fast / AC L2 / AC L1 with power curves and cell voltage balance
- **OBD-II Device Info** — Adapter details, VIN, protocol, signal strength
- **Diagnostic Trouble Codes** — Scan, display, and clear DTCs
- **Eco Driving Score** — Acceleration, braking, speed, efficiency scoring
- **Trip Computer** — Distance, efficiency, regen recovery, cost estimate
- **Session Data Logger** — Record and export CSV
- **Smart Alerts** — Battery, temperature, power, range warnings
- **Vehicle Controls Reference** — OBD-II limitations explained
- **Dark Theme** — Professional dark UI optimized for mobile

## Vehicle Profile

| Spec | Value |
|------|-------|
| Vehicle | BYD Yuan Plus (Atto 3) |
| Battery | 60.48 kWh BYD Blade (LiFePO4, 120S1P) |
| Motor | 150 kW Permanent Magnet, FWD |
| Architecture | Android 8.0+ (API 26+) |

## Build

### Prerequisites
- Android SDK with API 34
- JDK 17
- Gradle 8.5

### Commands
```bash
# Debug APK
./gradlew assembleDebug

# Release APK
./gradlew assembleRelease
```

Output APKs are in `app/build/outputs/apk/`

## Tech Stack

- **Kotlin** — Primary language
- **AndroidX** — Core, AppCompat, Lifecycle, Navigation
- **Material Design 3** — UI components
- **OkHttp** — WebSocket for WiFi OBD
- **Custom Views** — SVG gauges, sparkline charts (no external charting library)

## Author

Dr. Waleed Mandour

## License

MIT
