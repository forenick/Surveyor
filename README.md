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
  Surveyor is in beta: free, for Fabric on Minecraft 26.2 and 26.3, and not finished yet.<br>
  New betas, updates and bug reports are on the Discord.
</p>

<p align="center">
  <b>Surveyor</b>: <i>A person whose job is to measure and record the details of areas of land</i>
</p>

<p align="center">
  <a href="#the-cool-features"><b>Features</b></a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="#install"><b>Install</b></a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="#commands-to-know"><b>Commands</b></a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="#is-it-safe"><b>Is it safe?</b></a>&nbsp;&nbsp;&nbsp;&nbsp;
  <a href="#bugs-and-ideas"><b>Bugs and ideas</b></a>
</p>

<p align="center">
  <img src="docs/showcase.gif" alt="Journal, stats, calculator, HUD editor and settings">
</p>

## The Cool Features

<table>
<tr>
<td width="50%" valign="top">

<h3><img src="docs/icons/session.png" height="16" alt=""> Shaft tracking</h3>

Saves every shaft automatically:
- shaft type and variant (type 1, type 2, crystal)
- corpses, looted or not, and their loot
- powder, Mayhem buff, cold, campfires and Suspicious Scrap
- mined gems, from your Sacks
- spawn time: mining time in the Dwarven Mines until "WOW!" (breaks count as 40 s max)
- mining efficiency per shaft, with blocks broken, ticks a block, boost and setup time
- title on entry: shaft type, corpses, fossil and Mayhem buff
- fossil waypoint: a box around the shaft's fossil
- chat summary after each shaft

</td>
<td width="50%" valign="top">

<h3><img src="docs/icons/money.png" height="16" alt=""> Real Value's</h3>

- coin value per shaft: mined gems, drops, corpse loot, scrap, crystals and Fossil Essence, minus keys and campfires
- Bazaar, lowest BIN or NPC prices
- each shaft keeps the prices from that day
- sell price, gem tier and Bazaar tax in `/sv settings`

</td>
</tr>
<tr>
<td width="50%" valign="top">

<h3><img src="docs/icons/overview.png" height="16" alt=""> Shaft Journal <code>/sv</code></h3>

- sessions grouped by day: length, shafts, avg spawn, shafts/h, powder, Lapis, coins and coins/h
- every shaft in a session, with its loot and coin breakdown
- sessions start and end automatically (15 min without mining ends one)
- session time pauses while you stand on the Base Camp spawn, `/sv session pause` pauses it anywhere
- `/sv session new` starts a new session
- right-drag over sessions or shafts to add them up, archive old sessions
- right-click a shaft to leave it out of your coins

</td>
<td width="50%" valign="top">

<h3><img src="docs/icons/stats.png" height="16" alt=""> Stats <code>/sv</code> → Stats</h3>

- drop chances per corpse type, from your own corpses
- avg coins per shaft type
- coins/h and avg spawn per session, as bars or a line
- efficiency per shaft type
- personal bests
- range: all time, last 7 days, last 5 sessions or since the last shaft patch

</td>
</tr>
<tr>
<td colspan="2" valign="top">

<h3><img src="docs/icons/calculator.png" height="16" alt=""> Calculator (WIP) <code>/sv</code> → Calculator</h3>

- which gem shafts are worth mining, by Lapis corpses looted, against leaving and spawning the next one
- green to mine, yellow for your call, red to skip, plus Mine from, Campfire and key corpse columns
- every number comes from your own shafts: spawn time, ticks, efficiency, freeze time, corpse odds and more
- type your own numbers to try another setup
- efficiency and route length per shaft layout, past shafts against what the list said
- math screen with every sum behind a cell, Copy puts it on your clipboard
- in a shaft: Mine, Your call or Skip on the entry title, Freeze in, Shaft gain, Campfire gain and Key corpses on the HUD

</td>
</tr>
<tr>
<td colspan="2" valign="top">

<h3>Progression <code>/sv</code> → Progression</h3>

- mining upgrades you don't have: what each adds / h, its price and when it pays back
- what to buy next, each buy valued on top of the ones before it
- consumables and HOTM powder by what they add / h
- reads your gear, pets, HOTM and attributes from the menus you open
- set an upgrade as your goal, with the coins left and time left on the HUD

</td>
</tr>
<tr>
<td colspan="2" valign="top">

<h3><img src="docs/icons/settings.png" height="16" alt=""> HUD <code>/sv</code> → Edit HUD</h3>

- default boxes: session, session profit, spawn timer and current shaft
- add your own boxes and lines: spawn timer, efficiency, shafts/h, powder, coins, drops, shaft pity, corpses, cold, consumable timers, FPS, ping, TPS and more
- periods: this shaft, session, today, per hour or all-time
- colour rules, f.e. spawn timer red above your avg
- snapping, boxes that stick to each other, presets, undo and redo
- custom text with `&` colour codes and `{tags}`
- shaft cooldown, portal despawn countdown, Mining XP and your Mining level past 60
- alerts with your own sounds: pickaxe ability ready, Hold your boost, pity stuck, effects and Will-o'-wisp running out
- Christmas look in December: snow or garland, a snowman and falling snow

</td>
</tr>
</table>

<details>
<summary><b>All screenshots</b> (click to open)</summary>
<br>

| | |
|:-:|:-:|
| <img src="docs/screenshots/overview.png" alt="Overview"><br>Sessions by day | <img src="docs/screenshots/session.png" alt="Session"><br>Session with a shaft opened |
| <img src="docs/screenshots/stats.png" alt="Stats"><br>Stats | <img src="docs/screenshots/stats-line.png" alt="Line charts"><br>Line charts |
| <img src="docs/screenshots/calculator.png" alt="Calculator"><br>Calculator | <img src="docs/screenshots/calculator-cell.png" alt="Calculator cell"><br>How a cell adds up |
| <img src="docs/screenshots/calculator-math.png" alt="Math screen"><br>Math screen | <img src="docs/screenshots/hud-editor.png" alt="HUD editor"><br>Edit HUD |
| <img src="docs/screenshots/settings.png" alt="Settings"><br>Settings | |

</details>

## Install

1. Minecraft 26.2 or 26.3 with [Fabric Loader](https://fabricmc.net/use/) 0.20.1+
2. Put these in your `mods` folder:
   - [Fabric API](https://modrinth.com/mod/fabric-api) 0.161.0+
   - [owo-lib](https://modrinth.com/mod/owo-lib) 0.13.1+, only on 26.2 (the 26.3 jar has it built in)
   - Surveyor from [Releases](../../releases), the jar with `+26.3` in its name for 26.3
3. Join Hypixel and type `/sv`

Coming from the older private mod ShaftJournal? Remove the old jar. Your data and hotkey will move over automatically.

## Commands to know

| Command | Opens |
| --- | --- |
| `/sv` | journal (`/surveyor` and `/sj` work too) |
| `/sv settings` | settings |
| `/sv hud` | HUD editor |
| `/sv session new` | starts a new session |
| `/sv session pause` | pauses your session |
| `/sv calc` | quick calculator, for sums with your HUD values |
| `/sv bug` or `/sv report` | makes a bug report |

The journal and the quick calculator can also get a hotkey in Controls, under Surveyor.

## More info

### Is it safe?
Surveyor reads what your game already receives and draws its own screens, HUD and waypoints. By itself it never
sends chat, commands, clicks or packets. It doesn't press keys for you or click inside menus, and it has no ESP or
x-ray.

Three things go further than reading:

| What | How it works |
|---|---|
| Menu buttons | A button on the Progression tab opens a game menu for you, like `/pets` or `/hotm`. One click sends that one command. Nothing else in Surveyor sends anything to Hypixel. |
| Block early entry | Stops your click on Enter Mineshaft while the shaft cooldown runs, so you don't waste your portal. Off by default, and it stops no other click. |
| Fossil and corpse waypoints | These show through walls. Fossils and possible corpse spots come from Surveyor's own list of shaft layouts. A spot on it gets a corpse box once your Organ Donor pings, or the number of corpses left, prove there is one. Any other box is for a corpse you already had in plain sight, and it stays until you loot it. You can turn both off in Settings. |

Everything else it draws in the world is hidden behind blocks. Badges are added next to names, and the Christmas look
can change the scoreboard's background, but Surveyor never hides or changes the game's text. The code behind each
of these is in [ARCHITECTURE.md](ARCHITECTURE.md#safety).

It downloads public lists, and sends nothing about you unless you pick a cosmetic. No API key, no other hosts:

| From | What | How often |
|---|---|---|
| api.hypixel.net | Bazaar prices | every 5 min at most |
| | mayor | every 10 min at most |
| | item list | once a week |
| api.eliteskyblock.com | lowest BINs (hysky.de when it's down) | every 30 min at most |
| raw.githubusercontent.com | badge list | once per start |
| | upgrade data | once a day |
| | changelog | once per start, and when you open it |
| api.surveyormod.com | titles and nameplates of other players, only with Show cosmetics on | every 10 min |

Prices only update while you mine or open a Surveyor screen. Every download goes through one file,
[Net.java](src/main/java/dev/skysurveyor/util/Net.java).

Release jars are built by GitHub from this source, and each release lists the jar's SHA-256. To check a jar:
`gh attestation verify skysurveyor-<version>.jar --repo forenick/Surveyor`

### Badges
Surveyor's developer, contributors and respected miners get a small badge after their name in chat, the tab list,
nametags and menus. Where it goes is in Settings, Badges.

### Cosmetics
A title above your name and a nameplate behind it, that other players with Surveyor see. Off by default: turn on
Show cosmetics in Settings, Cosmetics, and pick one. `Your nametag in F5` shows you your own.

Surveyor's own server then keeps your Minecraft name, UUID and what you picked, and anyone can read that list. Your
Minecraft account proves it's you, but your password and login never go to our server. None takes it off, and
`Delete my data` removes everything. Backups lose it 14 days later. A year without Surveyor removes it too.

### Your data
Saved in `.minecraft/skysurveyor/`. Nothing leaves your PC unless you send it or pick a cosmetic. Updates keep your old data. BUT, it
is never a bad idea to keep a local backup.

Surveyor keeps a week of game logs of your mining (50 MB at most) for bug reports. Names are masked. You can turn
it off in Settings, Bug reports.

| In a game log | Not in it |
|---|---|
| game messages Surveyor reads (drops, Sacks, shaft and corpse lines, pet swaps) | player chat |
| messages with a mining word it doesn't know yet | every other message |
| the scoreboard and tab list lines it reads (cold, server, zone, pet, effects, corpses, stats) | your purse and bank, other players in the tab list |
| the action bar while it shows Mining XP | |
| blocks you mined, your mining gear | your position, menus you open |
| what Surveyor detected, your Surveyor settings | |

The Developer log (Settings, Bug reports, off by default) is the full one for hunting a bug. It adds every game
message, your position, name tags near you, your held item and menus you open. Player chat is left out.

### Bugs and ideas
For a bug, make a report in game: `/sv bug`, or Settings, Bug reports, Make a report. Pick what it's about, add a
line if you like and press Save report. A folder opens with the file: send it in a [bug report](../../issues/new/choose)
or a Discord DM to @forenick. You see everything before it's saved, and names are masked.

Settings, Bug reports also checks the usual setup problems for you (tab list widgets, Sacks messages, prices).

Ideas go in a [feature idea](../../issues/new/choose).

### License
[LGPL-3.0](LICENSE). Item IDs come from [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)
(MIT), see [NOTICE.md](NOTICE.md). Build it with `./gradlew build` (Java 25).

### Credits
Made by [forenick](https://github.com/forenick). Surveyor contains AI-generated code. I decide what goes in and test
every build in game. Contributors choose their own tools.

Glossy Gemstone chance fix by [NotWilcode](https://github.com/NotWilcode).
