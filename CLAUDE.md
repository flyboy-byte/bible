# Bible

Principles and limits: `AGENTS.md`. What it is for: `docs/INTENT.md`. Each release gets an entry in `CHANGELOG.md`.

Reader, memory work and "thoughts" (confession of faith, constitution) linked to scripture. Android and Linux desktop, one UI.

- Build: `JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :app:assembleRelease :desktop:packageUberJarForCurrentOS`
- Run desktop: `./gradlew :desktop:run`. Look at the screens: `./gradlew :desktop:shots -Pout=<dir>`.
- Release: bump `versionName`/`versionCode` in `app/build.gradle.kts`, commit, push, `./release.sh notes.md` (`DRY=1` to check).
  CI builds unsigned; the script signs here with the Drag Tree key (`.release-props`, not in git). The key never goes to CI.
- `shared/` is all UI and data code, compiled into both `app/` and `desktop/`. No Android or desktop imports there.
- Look: the Cattle Records record book (`shared/kotlin/Theme.kt`): paper, ink, rules, square corners, serif.
- `./gradlew :desktop:test`: that a draft is never lost.
- Daily choices: `Picker.kt`; its data is rebuilt with `tools/themes.py <topic-scores.txt> <cross_references.txt>` (openbible.info).
- Release notes: "- " lines, the updater shows them.
- License GPL-3.0; code and data from GPL projects may be used, with credit.
- Open translations only (`Bible.kt`). Never copy NIV or other copyrighted text in (CrossLight's `sources/niv` stays there).
- Reason about changes and look at the screens; don't build up a test pile.
- `java -jar bible-desktop-<version>.jar --notify` shows today's verse on Linux (put it on a timer).
- README pictures: `docs/images/`, made from `:desktop:shots`. The README describes the app only, no build or run steps.
