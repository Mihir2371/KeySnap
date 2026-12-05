# KeySnap (community fork)

This fork removes the paid entitlement tier from the functionality present in this repository.

- **No purchase or subscription is required.**
- **No active-shortcut limit:** create and enable as many shortcuts as you need.
- All widgets, Quick Settings tiles, actions, and other functionality included in this source tree are free.

## Important source-availability note

The upstream project keeps the AI builder, key capsule, and shortcut modes in a separate private Pro source repository. Those implementations are not present in this fork; the matching files here are no-op compatibility stubs. Removing a paywall cannot make source code that is not in this repository work, so those three features are still unavailable in this fork. They are not hidden paid features.

## Build

Pushes and pull requests run the Android build and unit tests through GitHub Actions. The debug APK is uploaded as a workflow artifact.

To build locally:

```bash
./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :bridge:test
```

Android Studio's bundled JDK is recommended. The project targets Android 11 and newer.
