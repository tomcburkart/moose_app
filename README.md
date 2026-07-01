# Moose

Moose is an Android screen-time and app-blocking app built with Kotlin and Jetpack Compose.

It helps users reduce distraction with scheduled blocking windows, unlock tasks, and usage visibility.

## Features

- App management for installed launchable apps
- Time-window based blocking rules
- Unlock tasks before opening blocked apps
- Daily usage stats view (via UsageStats)
- Local-first persistence (Room + DataStore)

## Tech Stack

- Kotlin + Jetpack Compose (Material 3)
- Room (local relational data)
- DataStore Preferences (app-level settings)
- Accessibility Service + Foreground Service for blocking enforcement

## Requirements

- Android Studio (latest stable recommended)
- JDK 17 (required by current Android Gradle Plugin toolchain)
- Android SDK 35 installed
- Android device/emulator with API 24+

## Quick Start

1. Clone the repository.
2. Open in Android Studio.
3. Sync Gradle.
4. Run:

```bash
./gradlew assembleDebug
```

5. Install the debug APK from `app/build/outputs/apk/debug/`.

## Runtime Permissions and Access

Moose relies on Android platform capabilities that require user opt-in:

- Accessibility Service: needed to detect foreground app changes for blocking rules
- Usage Access (`PACKAGE_USAGE_STATS`): needed for usage statistics
- Notifications (Android 13+): needed for foreground-service notification visibility

The app should present onboarding guidance for these settings.

## Privacy

- Moose is designed to store user data locally on-device.
- No backend service is required for core functionality.

See [SECURITY.md](SECURITY.md) for responsible disclosure and [CHANGELOG.md](CHANGELOG.md) for release history.

## Development

Run checks locally:

```bash
./gradlew testDebug
./gradlew lintDebug
```

## License

Licensed under the MIT License. See [LICENSE](LICENSE).

## Project Status

Active development.
