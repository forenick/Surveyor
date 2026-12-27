<p align="center">
  <a href="https://surveyormod.com"><img src="docs/banner.png" alt="Surveyor, an open source mining mod for Hypixel SkyBlock"></a>
</p>

<p align="center">
  Go into a Glacite Mineshaft and Surveyor tells you if it's worth mining.<br>
  It keeps a journal of every shaft you enter, and gets its numbers from them.
</p>

<p align="center">
  <a href="../../releases"><picture><source media="(prefers-color-scheme: light)" srcset="docs/buttons/download-light.png"><img src="docs/buttons/download-dark.png" alt="Download" width="120"></picture></a>&nbsp;
  <a href="https://discord.gg/5zt9YnW44d"><picture><source media="(prefers-color-scheme: light)" srcset="docs/buttons/discord-light.png"><img src="docs/buttons/discord-dark.png" alt="Join the Discord" width="197"></picture></a>&nbsp;
  <a href="https://surveyormod.com"><picture><source media="(prefers-color-scheme: light)" srcset="docs/buttons/website-light.png"><img src="docs/buttons/website-dark.png" alt="Website and docs" width="180"></picture></a>
</p>

<p align="center">
  <b>Surveyor</b>: <i>A person whose job is to measure and record the details of areas of land</i>
</p>

<p align="center">
  <img src="docs/showcase.gif" alt="Sessions, a session, Stats, Calculator, Upgrades and Edit HUD">
</p>

## The Cool Features

Type `/sv` and mess around, that's the easiest way to find out what it does. The big ones:

- Mine, Your call or Skip on your screen when you enter a shaft. After a few shafts it uses your own numbers for that.
- A journal of every shaft you enter: corpses, loot, mined gems and what it made. It saves by itself.
- Your coins / h per session, and if that was luck or just you.
- Upgrades: what to buy next, what it adds / h and how long until it pays itself back.
- A HUD you can customize however you want. Drag boxes, add lines, change colours, or type your own text.
- Alerts with your own sounds, f.e. when your pickaxe ability is ready or a potion runs out.
- A box around the fossil, and around corpses once it knows where they are.
- Personal bests, and a picture of your session to flex with on Discord.

There's a lot more in it. The [docs](https://surveyormod.com/docs/journal/) have all of it.

<details>
<summary><b>All screenshots</b> (click to open)</summary>
<br>

| | |
|:-:|:-:|
| <img src="docs/screenshots/sessions.png" alt="Sessions"><br>Sessions | <img src="docs/screenshots/session.png" alt="A session"><br>A session, with luck and your play |
| <img src="docs/screenshots/stats.png" alt="Stats, Coins"><br>Stats, Coins | <img src="docs/screenshots/stats-shafts.png" alt="Stats, Shafts"><br>Stats, Shafts |
| <img src="docs/screenshots/calculator.png" alt="Calculator"><br>Calculator | <img src="docs/screenshots/calculator-math.png" alt="Math screen"><br>Math |
| <img src="docs/screenshots/upgrades.png" alt="Upgrades"><br>Upgrades | <img src="docs/screenshots/stats-bests.png" alt="Personal bests"><br>Personal bests |
| <img src="docs/screenshots/hud-editor.png" alt="Edit HUD"><br>Edit HUD | <img src="docs/screenshots/settings.png" alt="Settings"><br>Settings |

</details>

## Install

1. Get Minecraft 26.2 or 26.3 with [Fabric Loader](https://fabricmc.net/use/) 0.20.1+
2. Put [Surveyor](../../releases) and [Fabric API](https://modrinth.com/mod/fabric-api) in your `mods` folder. On 26.2 you also need [owo-lib](https://modrinth.com/mod/owo-lib), on 26.3 take the Surveyor jar with `+26.3` in its name
3. Join Hypixel and type `/sv`

It's still a beta, so things can break. If they do, tell me!

## Is it safe?

Surveyor reads what your game already gets and draws its own screens. By itself it never sends chat, commands or clicks. Hypixel hasn't approved it, so like any mod there, you use it at your own risk.

Three things do a bit more than reading:

- Menu buttons: a button on the Upgrades page opens a game menu like `/pets`. Only when you click it.
- Boxes through walls: only for fossils and corpses, and it's not ESP. The spots come from my own list of shaft layouts, or it's a corpse you already saw. You can turn them off.
- Block early entry: stops your click on Enter Mineshaft while the cooldown runs, so you don't waste your portal. Off by default.

It sends nothing about you unless you pick a cosmetic, and your data stays on your PC unless you send it yourself. With a cosmetic on, Surveyor's own server keeps your Minecraft name, UUID and what you picked, and other players can see that. `Delete my data` takes it off again. What it downloads and saves exactly is in [Safety and your data](https://surveyormod.com/docs/safety/), and the code behind it in [ARCHITECTURE.md](ARCHITECTURE.md#safety).

## Bugs and ideas

Found a bug? Type `/sv bug` in game and send me the file, as a [bug report](../../issues/new/choose) or in a Discord DM to @forenick. You see everything that's in it before you save it.

Got an idea? Drop it on the [Discord](https://discord.gg/5zt9YnW44d) or [here on GitHub](../../issues/new/choose). A lot of what's in Surveyor came from players.

## Credits

Made by [forenick](https://github.com/forenick). Surveyor contains AI-generated code. I decide what goes in and test
every build in game. Contributors choose their own tools.

Glossy Gemstone chance fix by [NotWilcode](https://github.com/NotWilcode).

[LGPL-3.0](LICENSE). Item IDs come from [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)
(MIT), see [NOTICE.md](NOTICE.md). Build it with `./gradlew build` (Java 25).
