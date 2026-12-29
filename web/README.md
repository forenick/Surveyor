# The calculator for the website

Turns the mod's own calculator code into JavaScript for [surveyormod.com](https://surveyormod.com), so the site has no formulas of its own. Nothing here is in the mod's jar.

From the repo's root:

```
./gradlew webCases --args="build/web/cases.json"
./gradlew -p web site -Psite=<the website's folder>
```

This writes `src/calculator/` in the website: `model.js` (the script), `upgrades.json` and `sets.json` (its data), and `cases.json`, a few hundred setups with the mod's answers. The website's build runs those cases through the script and stops when one differs.

- `../src/web`: what the page calls and the gear sets. `./gradlew webSets --args="<data folder>"` measures the numbers behind the sets again
- `src/main/java`: the few functions the script exports

A change that uses a piece of Java TeaVM doesn't have, or reaches into Minecraft, stops this build and names the class.
