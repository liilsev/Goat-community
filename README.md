# Goat Community

Goat Community is the Android community hub for sharing posts, discussing Goat apps, discovering tips, and messaging other members.

## Android build

The project uses Gradle, Jetpack Compose, and the stable Android 16 (API 36) SDK. A debug APK can be built with:

```bash
./gradlew assembleDebug
```

GitHub Actions builds the debug APK on pushes to the `goat-community-fixes` branch and uploads it as the `goat-community-debug` artifact. The wrapper is invoked with Bash so the build does not depend on the executable bit being set in Git.

## Firebase setup

Configure the Firebase Android app for the application ID in `app/build.gradle.kts`. Add the generated `google-services.json` to the app module when using a configured Firebase project. Never commit private service credentials or API keys.
