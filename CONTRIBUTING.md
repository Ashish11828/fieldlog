# Contributing to FieldLog

Thank you for your interest in contributing to **FieldLog**! This guide covers how to set up your local environment, run the test suite, and submit clean pull requests.

## Prerequisites

- **JDK 21** (configured automatically if using Android Studio or Gradle toolchains)
- **Android SDK** with API 36 platform installed
- **Android Studio** (optional — everything builds and tests from the command line)

## Getting Started

```bash
git clone https://github.com/Ashish11828/fieldlog.git
cd fieldlog
./gradlew :app:testDebugUnitTest
```

No API keys, Firebase config files, or backend services are required to build, run, or test FieldLog.

## Architecture Principles

When making changes, please preserve these core design invariants:

1. **Local-first writes**: Every user action that mutates visit data must persist to Room (`VisitDao` / `VisitStore`) before any network call is attempted.
2. **Idempotent client IDs**: Visits use client-generated UUIDs (`Visit.id`) so retries never create duplicate records on a backend.
3. **Crash-safe sync state**: Any visit left in `SYNCING` state across an unexpected process kill must be recoverable via `VisitSyncEngine.recoverStrandedSyncs()`.
4. **Testable boundaries**: Keep sync engine logic (`VisitSyncEngine`) decoupled from Android framework types via `VisitStore`, `VisitSyncEndpoint`, and injectable clocks/delays.
5. **No secrets in git**: Never commit keystores (`*.jks`, `*.keystore`), `.env` files, or API credentials.

## Verification Checklist

Before opening a pull request, run:

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
```

## Pull Request Process

1. Fork the repository and create a feature branch from `main` (e.g. `feat/workmanager-sync` or `fix/empty-note-wrapping`).
2. Add or update unit / Robolectric tests for behavioral changes.
3. Follow the [Kotlin official code style](https://kotlinlang.org/docs/coding-conventions.html).
4. Open a pull request describing the motivation, changes, and verification steps.
