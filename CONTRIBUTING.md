# Contributing

Fixes and ideas are welcome. Open an issue first for anything bigger than a small fix.

- Read [docs/INTENT.md](docs/INTENT.md): it says what the app is for and what it is not.
- Keep the look (`shared/kotlin/Theme.kt`): paper, ink, rules, square corners, serif.
- UI and data code goes in `shared/`, so Android and Linux stay the same app.
- Translations and texts must be public domain or openly licensed. Say where they come from.
- In a pull request, say what you changed and what you actually ran or saw. A screenshot helps for anything visible.

## Build

Java 21 and the Android SDK.

```sh
./gradlew :app:assembleRelease                   # Android (unsigned)
./gradlew :desktop:run                           # Linux
./gradlew :desktop:shots -Pout=$PWD/build/shots  # draw the screens to PNG
```

Contributions are under GPL-3.0, like the rest.
