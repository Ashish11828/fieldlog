## Summary

<!-- Briefly describe what this pull request changes and why. -->

## Type of Change

- [ ] Bug fix
- [ ] New feature
- [ ] Refactor / cleanup
- [ ] Tests or CI
- [ ] Documentation

## Offline-First & Reliability Checklist

- [ ] Local persistence occurs before any network/sync attempt
- [ ] Edge cases under offline, flaky signal, and app restart are handled
- [ ] No secrets, keystores, or environment-specific config files included

## Verification

- [ ] `./gradlew :app:testDebugUnitTest` passes
- [ ] `./gradlew :app:assembleDebug` succeeds
- [ ] `./gradlew :app:lintDebug` has no new issues
