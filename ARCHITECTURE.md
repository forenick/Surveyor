# Architecture

## Safety

The same promises as [Is it safe?](README.md#is-it-safe) in the README, with the code behind each one.

Surveyor reads what the game already received and draws its own screens, HUD and waypoints. By itself it never sends chat, commands, clicks or packets to the server. It doesn't press keys for the player or click inside menus, and it registers no network channels. It has no ESP or x-ray. Mixins only read, except where this page says otherwise.

| Goes further than reading | What it does | Code |
|---|---|---|
| Menu buttons | A button on the Upgrades page opens a game menu: `/stats`, `/pets`, `/accessories`, `/hotm`, `/loadouts`, `/attributemenu` or `/levels`. One click sends one command, never within 1.5 s of the last one and never while a container is open. This is the only place that sends anything to the server. | [MenuCommands](src/main/java/dev/skysurveyor/progression/MenuCommands.java), [MenuGate](src/main/java/dev/skysurveyor/progression/MenuGate.java), [Menu](src/main/java/dev/skysurveyor/progression/Menu.java) |
| Block early entry | Stops the player's click on `Enter Mineshaft` while the shaft cooldown runs, so the portal isn't wasted. Off by default. No other click is stopped, and on an error the click goes through. | [EntryClickMixin](src/main/java/dev/skysurveyor/mixin/EntryClickMixin.java), [LiveEntryCooldown](src/main/java/dev/skysurveyor/mining/LiveEntryCooldown.java) |
| Fossil waypoint | A box around the fossil, seen through walls. Its place comes from the mod's own list of shaft layouts. | [FossilWaypointRenderer](src/main/java/dev/skysurveyor/hud/FossilWaypointRenderer.java), [fossil_spots.txt](src/main/resources/skysurveyor/fossil_spots.txt) |
| Corpse waypoints | Seen through walls. Small cubes mark the listed spots where a corpse can be. A listed spot gets a box once Organ Donor pings, or the number of corpses left, prove there is one. Any other box is for a corpse that was on the player's screen with no solid block in the way, and it stays until the corpse is looted. What a corpse wears isn't read before that sight check. | [LiveCorpses](src/main/java/dev/skysurveyor/corpse/LiveCorpses.java), [CorpseMap](src/main/java/dev/skysurveyor/corpse/CorpseMap.java), [PingFinder](src/main/java/dev/skysurveyor/corpse/PingFinder.java), [corpse_spots.txt](src/main/resources/skysurveyor/corpse_spots.txt) |
| Smooth cracks | Redraws the crack on the block the player mines, timed by their own last blocks. Off by default. Only the crack: the block goes when the server says so, and on an error the game draws its own. | [LevelExtractorMixin](src/main/java/dev/skysurveyor/mixin/LevelExtractorMixin.java), [BlockCracks](src/main/java/dev/skysurveyor/mining/BlockCracks.java) |

Everything else drawn in the world, like the portal waypoint and the leap landing, is hidden behind blocks.

In the game's own text the mod only adds a badge next to some names. The Christmas look can replace the background of the scoreboard. Neither hides or changes text, and on an error the game draws its own.

Every download goes through [Net](src/main/java/dev/skysurveyor/util/Net.java), which refuses any host that isn't on its list.
