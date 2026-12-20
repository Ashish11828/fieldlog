<div align="center">

<img src="app/src/main/res/drawable/ic_fieldlog_launcher.jpg" alt="FieldLog app icon" width="96" />

# FieldLog

**Works Without Signal — An offline-first Android shop-visit logger built with Kotlin, Jetpack Compose, and Room.**

[![Android CI](https://github.com/Ashish11828/fieldlog/actions/workflows/ci.yml/badge.svg)](https://github.com/Ashish11828/fieldlog/actions/workflows/ci.yml)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Android Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

<br />

### Product Demo

<img src="docs/demo/fieldlog-demo.gif" alt="FieldLog offline-first workflow demo" width="760" />

<sub>Watch or download the full 1280×720 30fps HD video: <a href="docs/demo/fieldlog-demo.mp4"><code>docs/demo/fieldlog-demo.mp4</code></a></sub>

</div>

---

## Overview

**FieldLog** is built for field agents visiting small neighborhood shops where mobile connectivity drops in and out. Every visit is persisted to local SQLite (**Room**) *before* any network call is attempted, assigned a client-generated UUID for idempotent delivery, and drained automatically through a single-flight sync engine with exponential backoff and crash recovery.

No API keys, cloud accounts, or external backend setup are required — clone and run tests or install on a device with a single command.

---

## Key Features

| Area | Capabilities |
| :--- | :--- |
| **Today's Visits (`TodayVisitsScreen`)** | Live daily route counter (`synced/total`), real-time connectivity & **Field Signal** simulator bar, filter chips (`All`, `Queued`, `Synced`, `Failed`), unmistakable color-coded sync status badges, and a modal detail sheet with sync attempt history, retry, and delete actions. |
| **Log Shop Visit (`LogVisitScreen`)** | Validated shop name field, tactile 5-option outcome grid (`Order Placed`, `Restock Needed`, `Follow-Up`, `Owner Absent`, `Shop Closed`), optional field note, and optional shopfront photo capture. |
| **Local-First Durability (Room)** | Writes every visit to Room (`FieldLogDatabase` / `VisitDao`) first using a client UUID (`Visit.id`). Persists across restarts and process kills; on startup, `recoverStrandedSyncs()` resets any row interrupted in `SYNCING` state back to `PENDING`. |
| **Single-Flight Sync Engine (`VisitSyncEngine`)** | Guarded by a `Mutex` to prevent concurrent duplicate uploads. Drains `PENDING` and `FAILED` visits in FIFO order (`visitedAtMillis ASC`), retries transient errors with configurable exponential backoff (`RetryPolicy`), short-circuits immediately on offline errors, and auto-flushes when connectivity returns. |
| **Field Signal Simulator + Real Connectivity** | Observes real Android connectivity via `AndroidConnectivityMonitor` (`ConnectivityManager`) while offering an in-app **Field Signal** toggle (`Online`, `Flaky (50%)`, `No Signal`) backed by an idempotent local stub (`SimulatedVisitSyncEndpoint`). |
| **Zero-Permission Shopfront Photos** | Supports camera capture (`TakePicture` via `FileProvider`) and system Photo Picker (`PickVisualMedia`) with zero broad storage permissions. Images are copied into app-private storage (`filesDir/visit_photos/`) so previews survive restarts and temporary URI expiry. |
| **Daylight & Night-Shift Material 3 Theme** | High-contrast warm field-paper light palette and crisp night-shift dark palette using bundled `Space Grotesk`, `Plus Jakarta Sans`, and `JetBrains Mono` typography. |

---

## Architecture

FieldLog follows a unidirectional data-flow (UDF) architecture with clean interfaces at every I/O boundary so sync behavior, Room persistence, and Compose UI can all be verified deterministically on the JVM.

```mermaid
flowchart LR
    subgraph UI["UI Layer (Jetpack Compose + Material 3)"]
        TV["TodayVisitsScreen"]
        LV["LogVisitScreen"]
        VM["FieldLogViewModel\n(StateFlow&lt;FieldLogUiState&gt;)"]
        TV <--> VM
        LV <--> VM
    end

    subgraph Data["Repository & Sync Layer"]
        Repo["VisitRepository"]
        Engine["VisitSyncEngine\n(Mutex · FIFO · Exponential Backoff)"]
        Conn["AndroidConnectivityMonitor\n(ConnectivityManager)"]
        Photo["VisitPhotoStorage\n(FileProvider · App-Private Files)"]
    end

    subgraph Persistence["Storage & Transport Boundaries"]
        Store["RoomVisitStore\n(FieldLogDatabase / VisitDao)"]
        Endpoint["SimulatedVisitSyncEndpoint\n(Idempotent Receipt Ledger)"]
    end

    VM --> Repo
    Repo --> Store
    Repo --> Engine
    Repo --> Conn
    Repo --> Photo
    Engine --> Store
    Engine --> Endpoint
```

### Sync Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING : Visit saved locally to Room
    PENDING --> SYNCING : Sync pass acquires Mutex (FIFO)
    SYNCING --> SYNCED : Endpoint returns Success
    SYNCING --> SYNCING : TransientFailure (retry with exponential backoff)
    SYNCING --> FAILED : Retries exhausted or OfflineFailure (no backoff)
    FAILED --> SYNCING : Reconnect auto-flush / Sync Now / Retry Visit
    SYNCING --> PENDING : App restart crash recovery (recoverStrandedSyncs)
    SYNCED --> [*]
```

---

## Tech Stack

- **Language**: Kotlin 2.4 (`kotlin-compose` compiler plugin)
- **UI**: Jetpack Compose, Material 3, Edge-to-Edge, Coil Compose
- **Local Storage**: AndroidX Room (`room-runtime`, `room-ktx`, KSP)
- **Concurrency & State**: Kotlin Coroutines, `StateFlow`, `Mutex`
- **Testing**: JUnit 4, `kotlinx-coroutines-test`, Robolectric 4.16, Compose UI Test (`createComposeRule`), Room in-memory DB
- **Build & CI**: Gradle 9.3 (Kotlin DSL + Version Catalog), AGP 9.1, GitHub Actions

---

## Quick Start

### Prerequisites

- **JDK 21**
- **Android SDK (API 36)**
- No API keys, Firebase config, or backend server required

### One-Command Verification

Run the full unit, sync/retry, Room persistence, and Compose UI test suite:

```bash
./gradlew :app:testDebugUnitTest
```

Build the debug APK:

```bash
./gradlew :app:assembleDebug
```

Install onto a connected Android device or emulator:

```bash
./gradlew :app:installDebug
```

Run Android Lint checks:

```bash
./gradlew :app:lintDebug
```

### Optional Release Signing

Release builds remain unsigned by default unless signing credentials are supplied via environment variables (no keystore files are committed to the repository):

```bash
KEYSTORE_PATH=/path/to/upload-key.jks \
STORE_PASSWORD=... \
KEY_ALIAS=upload \
KEY_PASSWORD=... \
./gradlew :app:assembleRelease
```

---

## Project Structure

```text
fieldlog/
├── .github/
│   ├── ISSUE_TEMPLATE/             # Bug report & feature request forms
│   ├── workflows/ci.yml            # GitHub Actions: tests, debug APK build, Lint
│   └── pull_request_template.md
├── docs/
│   └── demo/                       # HD MP4 product demo video & README preview GIF
├── app/
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/fieldlog/
│       │   │   ├── FieldLogApplication.kt      # AppContainer dependency graph
│       │   │   ├── MainActivity.kt             # Edge-to-edge host & screen routing
│       │   │   ├── data/
│       │   │   │   ├── local/                  # FieldLogDatabase, VisitDao, VisitEntity, VisitPhotoStorage
│       │   │   │   ├── model/                  # Visit, VisitOutcome, SyncStatus, SignalMode, DayBoundsCalculator
│       │   │   │   ├── repository/             # VisitRepository (local writes, reconnect auto-sync)
│       │   │   │   └── sync/                   # VisitStore, VisitSyncEngine, VisitSyncEndpoint, ConnectivityMonitor
│       │   │   └── ui/
│       │   │       ├── FieldLogViewModel.kt    # UDF state holder & actions
│       │   │       ├── components/             # SyncStatusBadge, SignalControlPanel, formatters
│       │   │       ├── screens/                # TodayVisitsScreen, LogVisitScreen
│       │   │       └── theme/                  # Color, Type, Theme (Light/Dark + semantic tokens)
│       │   └── res/                            # Fonts, illustrations, adaptive icons, strings, FileProvider XML
│       ├── test/java/com/fieldlog/
│       │   ├── VisitSyncEngineTest.kt          # 6 unit tests for sync, backoff, FIFO, & crash recovery
│       │   └── FieldLogPersistenceAndUiTest.kt # 4 Robolectric tests for Room + Compose E2E flow
│       └── androidTest/java/com/fieldlog/
│           └── FieldLogInstrumentedTest.kt
├── gradle/libs.versions.toml
├── CONTRIBUTING.md
├── SECURITY.md
└── LICENSE
```

---

## Automated Test Suite

| Test Suite | Coverage |
| :--- | :--- |
| **`VisitSyncEngineTest`** (JVM Unit Tests) | - Marks visit `SYNCED` on endpoint success with timestamp & attempt count<br>- Retries transient errors with verified exponential backoff schedule (`500ms`, `1000ms`) and succeeds on 3rd attempt<br>- Marks visit `FAILED` after exhausting retries and recovers cleanly on manual retry<br>- Short-circuits immediately on `OfflineFailure` without sleeping for backoff delays<br>- Resets stranded `SYNCING` rows back to `PENDING` on startup crash recovery<br>- Drains queued visits in strict FIFO order (`visitedAtMillis ASC`) while skipping already-synced visits |
| **`FieldLogPersistenceAndUiTest`** (Robolectric + Room + Compose UI) | - Persists today's visits in Room, filters out prior-day records via `DayBoundsCalculator`, and resets stuck `SYNCING` rows<br>- End-to-end Compose flow: validates empty shop name → logs visit while offline → verifies `Queued locally` badge → switches signal to `Online` → verifies automatic sync (`1/1 synced`)<br>- Simulates cold app restart while offline, confirming persisted signal mode, queued visit status, and photo path survive without spurious failures<br>- Verifies switching from `Flaky` to `Online` automatically retries failed visits |

---

## Engineering Trade-offs & Roadmap

### First Architectural Upgrade
Move sync orchestration out of the in-process `CoroutineScope` into **Android `WorkManager`** (`OneTimeWorkRequest` with `NetworkType.CONNECTED` constraints and `ExistingWorkPolicy.APPEND_OR_REPLACE`). Today, if an agent logs visits offline and closes FieldLog before walking back into signal range, syncing waits until the app is reopened. `WorkManager` lets the OS flush queued visits reliably in the background as soon as signal returns.

### Planned Next Steps
1. **Decoupled Media Upload Pipeline**: Compress shopfront JPEGs (e.g., max 1280px, ~75% quality) and track photo upload state independently from the lightweight visit JSON payload so 2G connections sync structured visit records immediately while deferring photo uploads.
2. **Production Backend Adapter**: Implement `VisitSyncEndpoint` with Retrofit/Ktor sending `Idempotency-Key: <visit.id>` and distinguishing permanent `4xx` validation errors from transient `5xx`/network failures.
3. **History, Editing & Location**: Add prior-day history browsing, editing of unsynced visits prior to upload, and optional GPS coordinates for each shop visit.
4. **Tombstone Deletion**: Record a local `pendingDelete` tombstone when deleting a synced visit offline so remote state stays consistent upon reconnect.

---

## Contributing & Security

- Contributions are welcome! See [CONTRIBUTING.md](CONTRIBUTING.md) for setup instructions, architecture invariants, and pull request guidelines.
- For security and privacy details, see [SECURITY.md](SECURITY.md).

## License

FieldLog is released under the [MIT License](LICENSE).
