# Security Policy

## Scope & Data Handling

FieldLog is an offline-first Android application designed with minimal permissions:

- **Permissions**: Requests only `ACCESS_NETWORK_STATE` to observe connectivity changes. Photo attachment uses Android's `PickVisualMedia` Photo Picker and `FileProvider` (`TakePicture`), requiring zero broad storage permissions.
- **Local storage**: Visit records are stored in app-private SQLite via Room (`fieldlog.db`), and attached shopfront photos are copied into app-private storage (`filesDir/visit_photos/`).
- **No hardcoded secrets**: The repository contains no API keys, signing keystores, or credentials. Release signing is configured strictly via environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).

## Reporting a Vulnerability

If you discover a security issue in FieldLog, please do **not** open a public issue with exploit details. Instead, use GitHub's private vulnerability reporting (Security Advisories) on this repository or reach out directly to the repository maintainer with:

- A clear description of the issue and affected files
- Steps to reproduce
- Any suggested mitigation or patch
