# Contributing

Bug reports and ideas go in an [issue](https://github.com/forenick/Surveyor/issues/new/choose). For code, open an issue first if it's more than a small fix, so you don't build something that can't go in.

One rule comes before all others: the mod only reads what the game already received. Read [Safety](ARCHITECTURE.md#safety) before you add anything that sends, clicks or draws in the world.

## Build

You need Java 25. The rest is downloaded by Gradle.

- `./gradlew spotlessApply build` formats the code, compiles it and runs the tests. The jar is in `build/libs/`.
- Every command builds for Minecraft 26.2. Add `-Pmc=26.3` for 26.3. GitHub builds both.
- `./gradlew runClient` starts a test game. It has no real account, so it can't join Hypixel.
- `./gradlew runClientGameTest` opens the mod's screens and saves screenshots to `build/run/clientGameTest/screenshots/`. Add `-Pshots=settings,hud -Pscales=2` to shoot only some of them.

## Tests

Tests that need real game logs skip without them, because the logs hold chat and player names and aren't in this repo. So a build with skipped tests is normal. To run part of them on your own logs, point Gradle at your log folder:

```
./gradlew test -PsurveyorGameLogs=<your .minecraft>/skysurveyor/logs
```

`./gradlew replay --args="<log file>"` prints one log as a timeline and checks it against what the mod saw in game.

- Test game text with real lines from a log, not made-up ones.
- Every line in `patterns.txt` needs an example in `src/test/resources/pattern-examples.txt`. Change player names to made-up ones.
- `src/test/resources/old-saves/` holds files that older versions wrote. If one of those tests fails, the change would lose someone's data: fix the code, never the files.
- Rates, prices and chances need a source. Mark a value nobody has confirmed as `unconfirmed` in its data file.

## Code

- Comment the why, not the what: traps, Hypixel quirks, where a formula or number comes from. One or two plain lines, no javadoc.
- Every call from the game into the mod runs inside `Guard`, so an error gets logged and doesn't crash the game.
- Parsing and maths stay in classes without Minecraft imports, so the tests can reach them.
- File and network work stays off the render thread.
- Checkstyle runs with the build: a method is at most 80 lines, with a complexity of at most 25. Methods that were longer before are listed in `config/checkstyle/suppressions.xml`, and their numbers only go down.
- Code that differs per Minecraft version goes in `McCompat`. Each version has its own in `versions/<version>/`, next to its library versions.

## AI

Most of Surveyor is written with AI, so you can use it too. Tick the box in the pull request, read every line before you send it, and be ready to explain it.

## Commits

One line, no body, under 80 characters: `<area>: <what changed>`, for example `leap: landing ring follows the slide`. Lowercase after the colon, no full stop. Two other shapes, `0.30.0-alpha.12: <what changed>` and `Release 0.30.0`, are for version commits, so leave the version number and `CHANGELOG.md` alone.

Contributions are under the mod's license, [LGPL-3.0-only](LICENSE).
