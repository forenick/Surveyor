# Changelog

[SemVer](https://semver.org). Betas are `X.Y.Z-beta.N` (GitHub pre-releases).

## Unreleased

### 0.31.0-alpha.40
- Sell plan: a green edge on every click of a sell offer, from the gem in your inventory to Sell Offer.
- Sell plan: comes back after each sell offer, with the button to the next menu under your mouse.
- Sell plan: new look, like the rest of Surveyor.
- HOTM menu: green edge on the next click, yellow on the one after, and both move on as soon as you click.

### 0.31.0-alpha.39
- With All corpses, a shaft not worth mining says Loot only instead of Skip.
- Fixed nearly every shaft turning green with All corpses and Key corpse loot on Pristine only.

### 0.31.0-alpha.38
- Undo on the HOTM page, instead of asking before every change.
- Best tree says what it adds before you take it.
- Right-click the TNT for an empty tree.

### 0.31.0-alpha.37
- Coleweight column on the Sessions page, and a line in an open session (Layout).
- The Locker and the 3D cosmetics are hidden until they're ready.
- Sell plan: crafts only as many gems as buyers pay enough for, and never counts what you took out of a sack twice.
- Sell plan: at a big GUI scale the next step says which tier, and the last row is called Left in sacks.
- HOTM page: a tier you just unlocked opens right away, and after a reset the powder says so.
- Players page: searching a name shows what you need to pass them and how long that takes.
- A goal on the 2nd drill has the Recombobulator in its price.
- Sell to says Insta-sell too, and Far players says when it still needs `/p list`.
- Count the RNG meter is called RNG meter in Coins / h.
- Fixed Far players hiding someone who just joined your party.

### 0.31.0-alpha.36
- Coleweight you gained this session and per hour, on the HUD and in an open session
- Players page with the whole Coleweight leaderboard from ninjune.dev: who is around you and what you need for the next places
- Search the leaderboard by name or by place, like `#2500`
- Coleweight box in + New box, with your total, place, the next place and the next round one
- Badges on the Players page

### 0.31.0-alpha.35
- New Performance page in the settings: which video settings cost a lot of FPS in the mines, and how long Surveyor takes per frame.
- Far decoration, Far players and Far armor leave those out of the picture past a distance you pick, only in the Dwarven Mines and Glacite Tunnels. Off by default.
- Prices and coin settings no longer freeze the game for a moment with a big journal.
- Less stutter while mining and with an upgrade goal set.
- The game starts a bit faster.

### 0.31.0-alpha.34
- Fixed `All corpses` in the Calculator: a shaft counts by how many corpses it has, so 3 metal corpses are as good as 3 Lapis, and keys you use in shafts you skip count too.
- `Time per skip` and `Back after mining` leave out your pauses, and `Time per skip` is your average now.
- Corpses count for fewer items than the wiki says, in the Calculator and the RNG meter's chance.

### 0.31.0-alpha.32
- Fixed the game crashing at startup on Minecraft 26.3 with `Prefer Vulkan` on (reported by savedkarton on Discord).

### 0.31.0-alpha.31
- HOTM page: plan your Heart of the Mountain, see the powder it still needs and what it adds an hour ([#4](https://github.com/forenick/Surveyor/pull/4), suggested by @NotWilcode).
- `Best tree` fills in the best shaft or spawning tree for your tokens and powder.
- The next perk of your plan gets an outline in the Heart of the Mountain menu.
- Save HOTM trees by name and share them with a short code.

### 0.31.0-alpha.30
- Sell plan: a button beside the Bazaar, your sacks, NPC shops and gem recipes opens a plan for selling everything in your sacks for the most coins, one step at a time.
- Each step has a button that opens the right menu, and a green edge on what to click there.
- Only gems that earn more than you'd mine in the time they take get a row.
- Sell Sacks Now, Sell Inventory Now and Sell Instantly show what a click would lose.
- NPC shops: green edge on what to sell there, red on what the Bazaar pays more for. Ironman too.
- Sell to replaces Sell price: insta-sell, plus NPC and Sell offer where they pay more.
- Gem tier Best: each gem counts as Fine or Flawless, whichever pays more. The default for new installs.
- Fixed the icon of Enchanted Gold and other vanilla items.

### 0.31.0-alpha.28
No changes in game.

### 0.31.0-alpha.27
- Calculator, entry title and Shaft gain can count Umber and Tungsten corpses too: `All corpses` on the Shafts page.

### 0.31.0-alpha.26
- The 2nd Divan's Drill with Lustrous Reforge row in Upgrades also counts the start of a shaft, and says at how much Cold to swap to Glacial.
- A 2nd Divan's Drill in Upgrades counts as rare as your main one, with the Recombobulator in its price.

### 0.31.0-alpha.21
- The Christmas look on the sidebar costs a lot less FPS.
- HUD boxes cost less FPS.
- Bug reports show your FPS and how long Surveyor takes per frame.

### 0.31.0-alpha.11
- Anonymized game logs also hide names without a rank in guild, party and friend lists.

### 0.31.0-alpha.9
- Badges in /guild list, /party list, lobby chat and every other line from the game that names someone.
- Fixed efficiency going over 100% on the first blocks.
- Fixed a HUD box going back to its old size when you click another box.

### 0.31.0-alpha.8
- New Locker page: see every hat, back item and pet, try it on your player (drag to turn, scroll to zoom) and see what unlocks it.
- 3D cosmetics on your own player in F5: 13 hats, 6 back items, 15 pets, things around you and under you, and 22 more coming soon. Only you see them for now.
- Pets walk, run and climb on their own legs, stay on the ground when you jump, and look around, sit or lie down when you stand still.
- `Your nametag in F5` shows your own name and badge (Settings, Cosmetics).

### 0.31.0-alpha.6
- The corpse RNG meter counts in Coins / h and in key corpse gains, once you've opened its menu with a drop picked (suggested by .theartofgaming on Discord).
- RNG meter on the Stats page: what it makes an hour, how full it is and how long until it's full.
- RNG meter alert: a title in a Vanguard shaft when your meter is full and no drop is picked. Best timing also says when to take the Shattered Locket off and put it back.
- Count the RNG meter (Settings, Coins) turns it off for Coins / h, the Calculator and Upgrades.
- RNG meter box for the HUD: how full it is, how many Lapis, keys or Vanguards fill the rest, and what the corpses in your shaft still give.

## 0.30.0 (2026-12-28)

### Features

#### New look
- New look for the whole mod: pages in a sidebar, one list, and what it comes down to on the right.
- Overview is now called Sessions.
- Looks settings for how dark the menus and HUD boxes are, and the highlight colour.
- Setting to hide your own Snowrider rune in first person, off by default.
- Changelog page: what's new in every version. It says Update when a new version is out, and New versions in Settings picks if betas count.

#### Upgrades
- Upgrades page: the mining upgrades you don't have, what each adds / h and when it pays back.
- What to buy: the order to buy them in, each one valued on top of the ones before it.
- All upgrades, or the cheapest Pristine, Fortune, Speed, Cooldown or Cold Resistance. Click a column to sort by it (suggested by gpotato458 on Discord).
- Reads your gear, drills, pets, HOTM, attributes and SkyBlock Leveling from the menus you open, with buttons that open the right one.
- Mark an upgrade as owned or not owned yourself.
- Consumables: Pristine Potato, Filet O' Fortune, Cold Resistance potion and Century Cakes by coins / h after their cost.
- Powder: HOTM perks by what the next level adds / h, per powder.
- Owned: what you have, per item.
- Coins / h by setup cost chart, with a dot for you. Click the dot to see what your setup is worth.
- Set an upgrade as your goal: coins made since and time left, on the HUD too, with a title when you reach it.
- Upgrade prices setting: Insta-buy or Buy order.
- Upgrade data updates without a mod update.

#### Calculator
- Three views: Shafts, Your numbers and Past shafts, with a picture of the shaft you picked.
- Opens with your expected coins / h, next to what you made. Click a cell for how it adds up and its layouts.
- Mine from sits next to the shaft's name, and only the cells worth mining are filled in. A small button brings back the old cell look.
- Your numbers says in words where each value comes from.
- Counts fractional mining ticks, with a setting to turn it off.
- Pristine per corpse, from your own Glacite Golem.
- A grey ? on cells your sessions don't agree on ([#8](https://github.com/forenick/Surveyor/issues/8), suggested by @myracull).
- Says when your last shaft changed 10 or more cells, and which number did it.
- Shows when one session or shaft decides a lot of cells, with the table without it.
- Leave a session or shaft out of the Calculator and put it back later.
- A dropdown on Average spawn puts it back to the middle of your spawn times.
- Leaves out a tracked number that can't be right, like 83% Pristine, and gives it a red mark.
- Refined Mind and Glossy Fortune levels in Settings, for Glossy Gemstones during the Mining Fiesta ([#7](https://github.com/forenick/Surveyor/pull/7), suggested by @NotWilcode).
- Common drops only option for Key corpse loot.

#### Sessions and Stats
- Session review: an open session and the summary in chat say how far you were from your usual Coins / h, as luck and your play.
- Point at a session to see what you mined, its corpse loot and its numbers.
- Stats has pages for Coins, Shafts and Personal bests, also for just the sessions you picked.
- Point at a personal best to see its session or shaft.
- Copy card on a session: an image of it to share.
- `/sv session end` ends your session, with its length, coins and Coins / h in chat (suggested by blaccex on Discord).
- Session names (suggested by blaccex on Discord) and notes (suggested by pokeflame123 on Discord).
- Session groups with a name, colour and note, a click on the group's bar adds them up.
- Fiesta Flask and Mining Fiesta marks on sessions that had them.
- Flask lines beside a session's shafts, a click adds them up against the rest (suggested by pyr3__ on Discord).
- A shaft's efficiency shows red when it's 15% or more under your usual (suggested by gpotato458 on Discord).

#### Coins
- Per item prices: pick Insta-sell, Sell offer, NPC or Best per part or per drop.
- Drops can be left out of coins, like Glossy Gemstones as Ironman.
- Vanguard sales setting: a trade a few minutes after a Vanguard shaft counts as session coins, and the shaft shows what you sold it for (off by default, reported by pyr3__ on Discord).
- Metal tier Plate: mined Umber and Tungsten count as plates.
- Keys, campfires and consumables each have their own cost setting.

#### Shafts
- Shaft cooldown: a timer till you can enter a new shaft, on the HUD, the portal label and the Glacite Mineshaft menu, with a title when it's over.
- Block early entry: Enter Mineshaft does nothing while the shaft cooldown runs (off by default).
- Portal despawn countdown for the portal label and the HUD.
- Corpse boxes show without pings when every spot left must hold a corpse, like all three in a crystal shaft.
- A found corpse box shows its type when every corpse left is the same type.
- Leaping and Silk-Edge Sword landing spot, off by default (suggested by pimentoenjoyer on Discord).

#### Mining XP
- Mining XP on the HUD and Stats: XP / h, session XP, Mining level past 60 and time to the next level.
- Title for each Mining level past 60.

#### HUD and alerts
- Edit HUD has one panel with all your boxes in a list. It moves to the other side when the box you picked is under it.
- Alert titles, the entry title and the shaft toast can be moved and sized in Edit HUD.
- Ability countdown alert: 5, 4, 3, 2, 1 before your pickaxe ability is ready.
- The pickaxe ability line has its own colours, and `{ability_name}` and `{ability_time}` for custom text.
- Gem price for the HUD and entry title: the shaft's gem at your Gem tier (suggested by pyr3__ on Discord).
- The drop list shows your consumables and Vanguard sales, so it adds up to your coins.

#### Bug reports
- Save report saves one file to send and opens its folder.
- Report button on an upgrade.
- Reports say which session or shaft changes your Calculator the most.
- Developer log setting for the full game log, off by default. `/sv log start` writes that one too.

### Changes

#### Sessions
- The session list shows fewer columns by default. Columns you picked yourself stay.
- Archive session shows on your running session too, greyed out until you end it (reported by lionix__ on Discord).
- Mine or skip shows after 5 spawns in total, Fiesta and normal ones together.

#### Calculator
- "Leaving is worth" is gone, a cell is measured against Best loop (reported by pyr3__ on Discord).
- A shaft shows yellow up to 5% of its coins over leaving, was 500k. Takes coins too, like 500k.
- Mining numbers come from your newest 5 mined shafts in the same Fiesta state. New gear counts once 3 of them show it.
- A new Fiesta state starts from your other states and moves to its own numbers bit by bit.
- Coins per spawn and Other drops count Glossy Gemstones and Refined Minerals at your average or their own chance.
- Coins per spawn counts as yours from 5 spawns, Time per skip from your first skip.
- Average spawn is the average of the same spawns as Coins per spawn.
- Layout odds move from even to yours over 20 shafts of a gem.
- Shaft odds count every gem you spawn on, and go by the last block you mined.
- Spawns and shafts with a full sack, over 50% Pristine or a skipped portal stay out of your numbers.
- One rare corpse drop no longer turns a new player's whole table red.
- Past shafts uses today's prices, like the rest of the Calculator.

#### Coins
- Rare corpse drops count at their average in Coins / h, with a setting to count them as dropped.
- Pristine Potato and Filet O' Fortune cost Brynmor's price, also for Ironman.
- New installs start on Insta-sell or NPC as Sell price. Yours stays what it is.
- Mining Fiesta turns on at the first Glossy Gemstone or Refined Mineral you mine after a mayor switch.

#### HUD and looks
- The pickaxe ability timer counts down without the Pickaxe Ability widget, from the second use.
- Corpse boxes from Organ Donor pings only show on layouts where every corpse spot is known.
- Both Christmas looks redrawn in cleaner pixel art, with snow inside the boxes and no village under them.
- Settings has one line per setting, with its controls and preview on the right.
- New mod icon with a thin dark edge.

#### Game logs and reports
- Game logs only hold the game lines Surveyor reads: no position, name tags, held items, menus, player chat, profile ID or item IDs.
- Auto-log also runs in the Crystal Hollows, Deep Caverns and Golemforge.
- Names of your own sound files and session notes stay out of reports.
- Bug reports can leave out the session, and do unless they're about a wrong number or something not noticed.
- A Surveyor screen that hits an error closes and no longer crashes the game.
- Removed `/sv pause`, `/sv bug report` and `/sv debug info`. `/sv session pause` and `/sv report` do the same.

### Fixes

#### Sessions and Stats
- Fixed Cold at exit showing 0 after a freeze.
- Fixed left-out shafts counting in the coins of the Not mined row.
- Fixed picked shafts in a session leaving the time after your last shaft out of the rest.
- Fixed the shaft line in chat sometimes coming without the corpses and the verdict.
- Fixed journal, coin and XP lines getting lost when another program had the file open.

#### Calculator
- Fixed Pristine and Gems per block when your sacks compact Rough gems.
- Fixed Sapphire and Amber shafts showing too low once you broke more blocks there than the simulated route has.
- Fixed crystal shafts showing too low after you left a few just before the cold.
- Fixed the share of shafts worth mining going by the gem's average, not by layout like the HUD.
- Fixed Coins per spawn counting what you mined before a shaft with no spawn time.
- Fixed Coins per spawn during Mining Fiesta being too low when worked out from spawns without Fiesta.
- Fixed Extra corpse chance counting shafts you left before the corpse list showed.
- Fixed Lapis corpse averages using Flawed Peridot instead of Fine.
- Fixed Freeze in being minutes too low early in a shaft.
- Fixed one broken shaft or price throwing off your numbers.

#### Coins
- Fixed Titanium and Mithril counting twice once your sacks compact them, also Coal, Iron and Redstone (reported by nainteeth on Discord).
- Fixed Hard Stone counting wrong when your sacks make Concentrated Stone.
- Fixed mining right before a shaft sometimes counting for that shaft.
- Fixed a Cold Resistance potion costing a full brew in session costs, it's a third.
- Fixed a Fiesta Flask, potato or filet not counting when you switched slots right after using it, or counting after a drop or world switch.
- Fixed a broken lowest BIN answer replacing the prices you had.

#### HUD and alerts
- Fixed the pickaxe ability timer saying ready too early after a shaft reset your cooldown.
- Fixed the Pity stuck alert after skipping your own portal.
- Fixed fossil blocks setting the Efficiency (suggested by gpotato458 on Discord).
- Fixed a corpse box going away when you stand right next to the corpse.
- Fixed two corpses' pings sometimes boxing an empty spot.
- Fixed a missing corpse spot in OPAL_1.
- Fixed entry title lines sometimes sitting off-centre (reported by lionix__ on Discord).
- Fixed opening `/effects` not correcting the consumable timers.
- Fixed the Christmas look not starting or stopping at midnight while the game is open.
- Fixed an error with very long times in HUD texts.

#### Settings and reports
- Fixed settings and HUD files that a power cut could empty.
- Fixed the HUD layout being replaced when the HUD editor was opened right at startup.
- Fixed typed text and settings getting lost when you close a screen or quit right after.
- Fixed a setting jumping back right after you changed it.
- Fixed the bug report waiting forever when your Calculator numbers can't be worked out.
- Small Calculator, Edit HUD, settings and bug report fixes.

## 0.29.1 (2026-12-09)

### Features

#### Corpse waypoints
- Corpse waypoints: Organ Donor pings find the corpses in a shaft and a box marks each one until it's looted ([#2](https://github.com/forenick/Surveyor/pull/2), [#3](https://github.com/forenick/Surveyor/pull/3), by @NotWilcode).
- A corpse you can see gets a box with its type and armour colour.
- Small markers on spots a corpse can still be, gone once every corpse is found.

#### Portal waypoint
- Portal waypoint with its own line, box, beam and label, in Mining settings.

#### Entry title
- Entry title you can write yourself, with presets and values like corpses, Mayhem and the shaft event.
- Entry title can show in chat instead of or next to the title.

#### Journal
- Journal columns can go on the left or the right, with an Edit layout button in the footer.
- Shafts you didn't mine fold into one row under the rest, with a Group shafts not mined setting.
- Hovering a session's Length shows its breaks and the time without them.
- Settings for when a break, a new session and the Base Camp pause start.

#### Coins
- Potatoes, Filets, Fiesta Flasks and Cold Resistance potions you use count as session costs.

#### Alerts
- Swap drill alert at a Cold you pick.

### Changes
- Coins sit on the right of the journal by default.
- Ready sound and Ready title are one Ready alert.
- Clearer names and descriptions across the settings, and they stay when a setting is off.
- `/sv bug` opens the bug report.
- Bug report: after Copy it shows how to send it, with Open folder for the zip.
- Bug report: Close turns red and asks again if you haven't copied it yet.

### Fixes
- Fixed the pickaxe ability ready alert going off when you enter a shaft.
- Fixed the ability ready alert showing late when you weren't hitting a block right then.
- Fixed a "No Will-o'-wisp" title when placing a new Will-o'-wisp before the old one ran out.
- Fixed the Mine or skip line not getting its own title time when it shows up late ([#3](https://github.com/forenick/Surveyor/pull/3), reported by @NotWilcode).

## 0.29.0 (2026-12-08)

### Features

#### Christmas look
- Snowfall (deep snow, icicles, a little tree) or Garland (pine garland, a bow and presents) on your HUD boxes and the scoreboard sidebar, with a snowy village along the bottom.
- A snowman on your boxes. He hops, jumps between boxes, waves and throws snowballs.
- Falling snow, Light or Heavy.
- Looks settings page: Christmas look (Auto in December, On, Off), Style, Colour, Falling snow, Snowman moves, Opacity, HUD boxes, Scoreboard.

#### Journal
- Right-drag over sessions on the Overview to add them up: a panel against all time, Coins / h per session and Stats for just those sessions. Ctrl-click, Shift-click and day rows pick too, right-click clears, Ctrl+A picks all.
- Right-drag over shafts in a session to add them up against the rest of the session, each shaft with the time since the one before. Exclude or count them all at once.
- Archive sessions from the picked sessions panel or a session's own screen: they leave the list, day totals, Stats, personal bests and the HUD, with Undo right after and Show archived to bring them back. Nothing is deleted.
- Right-click a shaft to leave it out of your coins, right-click again to count it. Also a button in the shaft's details.
- Excluded shafts stay in the list greyed out, with their own coins. Coins, Coins / h, Stats, HUD money lines, Drops and coin personal bests leave them and their time out.
- Pick and order the columns of the Overview and the session table: right-click a column title, or drag the titles.
- Pick and order the Session card's numbers: right-click the card.
- Shaft columns you can add: Exit, Mayhem, Cold, Pristine, Scrap, Blocks, In boost. Campfire is one you add now.
- Overview columns you can add: Mined, Coins / shaft.
- Session numbers you can add: Shafts mined, Fastest spawn, Time inside, Lapis looted, Pristine procs, Coins / shaft.
- Pristine row under Corpses looted on the Stats tab.
- `/sv session pause` pauses your session (`/sv pause` still works).

#### Alerts
- Sound and title when your pickaxe ability is ready and you're mining.
- Hold your boost: once a boost used now wouldn't be back before you freeze, a ready one reads Hold for spawn on the HUD and a title shows.
- Alert when your shaft pity stops going up while you mine in the Glacite Tunnels, with a preview in Settings.
- Title and sound when your Will-o'-wisp or lantern runs out while you mine in a shaft.
- Title when you mine gemstones, Tungsten or Umber in a shaft for 3s with no Will-o'-wisp or lantern out, once per shaft.
- Title and sound when a Pristine Potato, Filet O' Fortune, Cold Resistance potion or Fiesta Flask runs out, in the Dwarven Mines, Glacite Tunnels and shafts.
- Pick a sound and volume for each alert with the speaker button in Mining settings, or use your own .ogg files from the sounds folder.
- Edit what each alert title says in the settings panel on the right, with colour codes.

#### HUD
- Pickaxe ability line: cooldown, Mining Speed Boost's active time, and how long it's been ready while you mine.
- Note when the Pickaxe Ability widget is off in /tab.
- Deployable line: time left on your Will-o'-wisp or lantern. Add it with Add line, new Consumables boxes have it.

#### Quick calculator
- `/sv calc` or a hotkey: sums with your HUD values like `shaft_powder / shafts`, Bazaar prices with `"Fine Jade Gemstone" * 64`, and buttons to click.

### Changes
- Session numbers sit in the right panel instead of the boxes on top. Click a shaft again or press Esc to see the session.
- Group by day is off by default.
- Session Coins hover no longer shows Per shaft.
- Coins / h record needs 5 shafts that aren't excluded.
- HUD all-time Coins, Outside coins and Drops now match the Stats tab.
- HUD Coins per shaft leaves shafts without a price out, like Stats.
- HUD Corpses line per type, like the journal: `1/2 L 1/1 T`.
- A pause ends by itself when you start mining or enter a shaft.
- Keys and campfires set to Don't count now covers the Skeleton Key too.
- The entry title says when Mine or skip is still waiting for your first mined shaft.
- Shorter setting texts, details behind an info icon.
- Fewer hint lines across the screens.

## 0.28.3 (2026-12-06)

### Features
- Badges show in chat for guests on a private island.
- Badges show for every island member in the tab list, also after one with a level.
- Open folder button for game logs on the Bug reports page.

### Changes
- Reset all no longer changes Auto-log and Keep game logs.
- Old game logs are kept when config.json can't be read.
- /sv pause on the Base Camp spawn says when your pause is off but the spawn still pauses the session.
- Reports: the crash report goes in the zip only with Other mods and PC on, other players' names in it and in Last events are masked, and user names with spaces are hidden.

### Fixes
- Fixed gems mined right before entering a shaft not counting when you didn't mine in the shaft yet.
- Fixed quickly skipped shafts under a Fiesta Flask not counting for the Calculator's Fiesta + flask numbers.
- Fixed shafts where the Fiesta Flask ran out just after entering counting as Cole shafts.
- Fixed mob drops compacted later lowering Coins outside shafts.
- Fixed Yellow up to reading 750,000 as 750 coins, and it takes 500k and 1.4M again.
- Fixed Calculator boxes losing what you typed after Math or Settings, or after undoing another number.
- Fixed badges missing in chat and the tab list on lines where another mod added an icon.
- Fixed badges missing in chat with Better Hypixel Chat.
- Fixed a report saying prices weren't fetched when they were fetched right after it opened.
- Small screen fixes.

## 0.28.2 (2026-12-06)

### Fixes
- Fixed the Calculator's Gems per block and Pristine when your Sacks compact Flawed gems into Fine.

## 0.28.1 (2026-12-04)

### Features
- HUD editor: search in Add a line, and adding a line keeps you in the list so you can add more.
- HUD: per hour lines show (break) while you're on a break.

### Changes
- Shaft drops only count Sacks messages from while you were mining. Corpse loot and rare drops count as before.
- Recordings are now called game logs: Auto-log setting, /sv log start and stop (/sv record still works), saved in skysurveyor/logs.
- Calculator: the spawn gem picker shows the gem in its colour and only lists gems you can spawn shafts with.
- Edit HUD is a button at the top of Settings, next to search, instead of its own category.
- Settings: a setting's choices sit indented under its explanation.
- Settings preview for Mine or skip highlights the line it adds.

### Fixes
- Fixed materials from your stash, picked up or sent to your sacks, counting as shaft drops or mining outside shafts.
- Fixed stash items compacted after a transfer lowering Coins outside shafts.
- Fixed the same item showing twice in the HUD drops list.
- Fixed the HUD editor's help only showing after the mouse left the ? button.
- Small settings text fixes.

## 0.28.0 (2026-12-04)

### Features
- Math screen on the Calculator tab: every sum behind a cell, from Math or a click on a cell. Copy puts it on the clipboard for Discord.
- Math screen: In a shaft shows the sums behind Freeze in, the entry title, Campfire gain and key corpses, Your numbers how each number is tracked.
- Make a report in Settings, Bug reports (or /sv report): pick what it's about, add a line, pick the session, see the whole report and copy it for a Discord DM to forenick or a GitHub issue.
- A report is also saved as a zip with your journal, HUD and settings files and that session's recordings, Open folder shows it.
- Reports hold checks, your marks, recent settings changes, the latest events and errors, what the Calculator worked from and more of your past sessions.
- Reports have a Gear section: the tool you last mined with, armor, pet and the tab list's Stats lines, with a switch to leave it out.
- Checks in Settings, Bug reports: what keeps the mod from working on your side and what to do about it.
- Settings, Bug reports says when the game crashed last time, and the next report includes the crash report.
- A chat line when something goes wrong in Surveyor, once per game start.
- Badges after the names of Surveyor's developer and contributors in chat, the tab list, the friends list, nametags, the Party Finder and Auction House, Bazaar and trade menus.
- Badge placement setting, at the front by default.
- Contributor badges for movlder and Loomi64.
- Session time and per hour numbers pause while you stand on the Base Camp spawn (setting, on by default).
- /sv pause pauses your session anywhere, paused lines on the HUD say (paused).
- Stats: Where your coins came from, a bar per source with its items in the hover.
- Stats: Coins / h under Coins.
- Stats: Avg coins per mined shaft, with how many shafts each is over.
- Stats: Shafts says how many you mined, and Time shafting splits into spawning and inside mined shafts.
- Calculator: Mining adds, what mining the green shafts adds per hour over skipping every shaft. Replaces Jasper only.
- Calculator: layouts you haven't mined start from the eff% sheet's numbers for the public routes, at your own ticks and boost.
- Calculator: route lengths follow the public routes, crystals included.
- Calculator: Step cost numbers to tune the starting layout numbers.
- Calculator: pick your spawn gem from a dropdown on Shafts of your spawn gem.
- Calculator: click the yellow mark to undo a number you typed.
- New default HUD layout: shaft box top right with campfire gain and key corpses, pity bar above the spawn box, consumables bottom right. Reset all in Edit HUD to get it.
- Pity preset in Edit HUD.
- Consumable timers follow the Effects widget in the tab list.
- Consumables and Pity boxes say when their widget is missing from the tab list.
- New mod icon: a spyglass in a gold slot.
- Tabs, buttons and settings categories use Minecraft item icons.
- Enchanted books from corpses (Ice Cold I) have a Bazaar price.

### Changes
- Calculator: Leaving is worth, Worth mining, Mining adds, Mining Fiesta, the campfire line, your last shafts and the colour legend are one box beside the list.
- Calculator: Your numbers, Efficiency per layout, Route blocks per layout and Past shafts are always there. Click a title to fold it, folded panels stay folded after a restart.
- Calculator: Math and Reset all are buttons at the top.
- Calculator: Your numbers shows plain values, click one to type your own.
- Calculator: tiles look like the session view's and are only as wide as their text.
- Calculator: a gem you haven't mined has the grey Starting value ring instead of a "?".
- Calculator: Gemstone Spread is now Spread blocks, Flawed share is now Pristine, Extra corpse is now Extra corpse chance.
- Calculator: Your call and Your call on keys moved to Settings, Journal, as Yellow up to and Yellow up to, on keys.
- Calculator: Lapis share, Campfire adds and Ticks lost per block left Your numbers. What a campfire adds is in Freeze after's hover.
- Calculator: while every shaft gives the same campfire answer, one line under the table replaces the Campfire column.
- Calculator: Shafts of your spawn gem, Extra corpse chance and Back after mining count from your first shaft, mixed with the starting value until there are enough.
- Calculator: Shafts of your spawn gem starts at 32% once your spawn gem is known, Back after mining at 40 s.
- Calculator: Freeze after is also tracked from shafts you left alive at 50 Cold or more, not only from freezing.
- Calculator: ticks on gems you haven't mined no longer change with the mix of your newest shafts, and show a ? when your ticks allow two counts.
- Calculator: layouts you haven't mined 5 times mix your own efficiency with the public route's.
- Calculator: an Efficiency you set keeps each layout's place above or below it.
- Calculator: Lapis corpse loot comes from every shaft, not only the range.
- Calculator: your own route length needs 3 shafts left with cold to spare, and a shaft under 70% of the route doesn't count.
- Calculator: Leaving is worth leaves out Lapis in Vanguard shafts, which have none.
- Calculator: a small mark after Your numbers that follow the range.
- Calculator: number boxes grow with wider fonts, a number they can't read stays red with a hover that says what they take.
- Calculator: spawn gem button in white, the gem's colour on a square before it.
- Calculator: Average spawn hover says it's the middle of your spawn times, not the HUD's average.
- Calculator: Past shafts leaves out shafts from before Mining Fiesta tracking once your Fiesta state has its own numbers.
- Math screen: Done instead of Close, the Calculator's icon before its title, a mark for Game data in the legend.
- Range picks on the Calculator and Stats tabs, charts, Math screen and report picks, and How it works are buttons, the picked one in yellow.
- Stats: Efficiency per shaft type sits under Where your coins came from, Shaft types seen goes last.
- Stats: Shafts with a corpse moved into the Corpses looted hover.
- Stats: both average lines are white, the legend is in the chart title's hover.
- Stats: two columns at GUI scale 4, the charts under them.
- Stats: the mined count uses the Calculator's rule (no metal shafts, needs an efficiency record).
- Journal: spawn bars are green when faster than your all-time average, grey when slower.
- Journal: Surveyor logo and /sv in the top left.
- Journal: back buttons say ‹ All sessions and ‹ Stats.
- Journal: footer hints on a panel, no longer over the hotbar.
- Session view: the session list folds to its strip at GUI scale 3 too, Powder drops out before Entered and Inside on narrow screens.
- Settings: choices are dropdowns that show the default.
- Settings: one Reset all button at the top that asks twice, instead of one per category.
- Settings: no more yellow count next to categories or yellow bar on changed settings.
- Settings: options Ironman turns off are greyed and can't be changed.
- Copy debug info is replaced by Make a report.
- Auto-record is on for new players, keeps a week and 50 MB of recordings at most.
- The event log keeps the last days, not just this game start.
- Dropdowns all look, open and close the same way, and only react to a left click.
- Event log and quick mark: Done instead of Close.
- HUD box titles are no longer bold by default, the Bold button still makes them bold.
- The Spawn box's values and the shaft summary toast's title are no longer bold.
- Shaft gain and Campfire colours in the default shaft box follow Yellow up to.
- The empty row in the default shaft box shows as a gap in Edit HUD.
- /sv pause only works during a session, and a new session starts unpaused.
- Badges in chat and menus no longer change the text other mods read.
- Prices check notices a failed lowest BIN fetch.
- Faster journal, Calculator, math screen, Bug reports page and report screen.

### Fixes
- Fixed Back after mining and Time per skip leaving out trips with a stop on the Base Camp spawn.
- Fixed Reset all staying on the Calculator tab after changing Yellow up to.
- Fixed idle time before a pause not counting as a break after a restart.
- Fixed paused time being lost when you quit while paused.
- Fixed /sv pause saying the session goes on while still paused on the spawn.
- Fixed a consumable timer sometimes ending early when two run out together.
- Fixed the Settings help pane keeping a check's help after leaving Bug reports.
- Fixed a report losing its note when copied right after typing it.
- Fixed Open folder on the report screen while the report is being worked out.
- Fixed the Settings page shifting when a dropdown opens and number boxes losing their left edge.
- Calculator number boxes no longer take things like 5d or 1e3.
- Small Calculator, math screen, badge, dropdown, pause and report fixes.

## 0.27.0 (2026-11-27)

- Calculator (WIP) tab in the journal: which gem shafts are worth mining, by Lapis corpses looted, against what leaving makes you. Green to mine, red to skip, yellow for your call. Hover a cell for the sum.
- Calculator: Mine from and Campfire columns show from how many Lapis a shaft or a campfire pays, the Tungsten key and Umber key columns whether a key corpse pays for its key.
- Calculator: tiles for what leaving is worth per hour, the share of shafts worth mining, Jasper only and the Mining Fiesta.
- Calculator: Your numbers, every number the list works with, tracked from your own shafts. Click one to type your own, right-click it to go back to the tracked one.
- Calculator: mining numbers come from your newest 5 mined shafts, so new gear shows after about 3. Newest 10 or the range in Settings.
- Calculator: Efficiency and route length per layout under Per layout, Past shafts shows what your mined shafts made against what the list says.
- Calculator: How it works explains the list, the colours and where your numbers come from.
- Sell price setting: Insta-sell or NPC, whichever pays more.
- Key corpse loot setting: the wiki's loot table, your own average or Pristine only.
- Shafts are named like Jasper 1, Jasper 2 or Jasper crystal in the gem's colour: journal, toast, chat summary, entry title and Stats.
- Entry title: the shaft's name, then mine, skip or your call once the corpses show, with what mining makes over leaving.
- Freeze in, Shaft gain, Campfire gain, Key corpses and Shaft name HUD lines.
- Default Shaft box shows Freeze in and Shaft gain, with the shaft's name as its title.
- The Session tab is gone: the journal opens on your current session, Overview has the rest.
- Every journal column has a hover that says what it counts.
- A new install's Overview and Stats say what will show up there.
- Stats: the range is picked with chips in a bar across the tab, and is remembered after a restart.
- Stats: the range "Since 0.27.3" is called "Since patch 0.27.3", the average spawn time is white.
- Personal bests: "Jasper drystreak" instead of "Jasper dry", a drystreak too long for its row shows the current count with the longest in its hover.
- Reset under your personal bests is red and asks twice.
- Shaft details: Exit says "Left by the exit".
- New Settings page: Coins, In a shaft, Journal, HUD and Bug reports, each setting with a line on what your pick does.
- Settings: a help pane on wide screens with every choice, the default and a preview of the toast, chat summary, entry title and waypoint.
- Settings: choices are a row of buttons, on and off is a switch, changed settings get a yellow edge, search also finds categories and sections.
- Edit HUD: switches like in Settings, a green tick on shown lines, format examples like 1:42, what each preset adds under + Preset.
- Edit HUD: boxes that show where you stand sit on top, click a box again to pick the one under it.
- Edit HUD: shorter help, hints keep off your boxes and the hotbar, Reset all is red.
- Chat summary: (froze) is red and (warped out) grey, like on the toast.
- The first chat line also says /sv hud moves the boxes.
- Controls: the journal key is called Open the Shaft Journal, the mark key only shows once you turned Auto-record on or bound it.
- The journal title steps aside on narrow screens so Settings and Edit HUD still fit.

## 0.26.0 (2026-11-25)

- Eff. column in the shaft table: how efficiently you mined each shaft, click to sort.
- Shaft details: hover the efficiency for blocks broken, ticks a block, boost, setup and paused time, with the number with setup time counted next to it in gray.
- Efficiency HUD line: this shaft from your first gem block, or your mining in the tunnels since the last shaft, and - while you loot. It can show a line of your last minutes, with your usual for that shaft type.
- Default Spawn and Shaft boxes show Efficiency.
- Stats tab: your efficiency in the range and per shaft type.
- Efficiency / shaft personal best, for shafts with 5 minutes or more of mining.
- Title when you enter a shaft: its type, then its corpses, whether it has a fossil and your Mayhem buff.
- Fossil waypoints (on by default): a box around the shaft's fossil, seen through walls, with how far it is. It goes away once the fossil is mined, and has a colour picker next to its setting.
- Fossil Essence from shaft fossils counts in your coins, at the Bazaar price, and has its own HUD line.
- Consumables HUD preset: time left on the Pristine Potato, Filet O' Fortune, Cold Resistance potion and Fiesta Flask.
- HUD boxes stick to each other: drop one on the 4 px gap under or next to another and it moves along when that box grows, shrinks or hides.
- Framed boxes snap by the frame of the resource pack in use, so it no longer touches the screen edge or another box.
- Crystals you collect in crystal shafts now count.
- Developer settings: Auto-record, Record screens, Anonymize recordings, Debug overlay and Copy debug info.
- Auto-record records your mining sessions, with a chat line when it starts and stops. Old auto recordings are deleted after 30 days, or another time you pick.
- Anonymize recordings (on): player names in recordings become Player1, Player2, yours becomes You.
- Mark key (unbound): marks the moment in a recording as Bug, Wrong number or Note, with an optional note.
- Recordings mark errors, chat Surveyor doesn't know yet and corpse loots that don't add up.
- Recordings note what menus like Sell Sacks show.
- Recordings are about 14 times smaller.
- /sv record start extra also records boss bars and sounds.
- /sv debug info copies debug info for GitHub issues, /sv debug log lists the last shaft events, unknown chat and errors.
- A patterns.txt in the skysurveyor folder adds to or fixes Surveyor's chat patterns, /sv debug reload reloads it.
- Corpse loot hidden in "+N other items" no longer lowers your mined gems.
- Spawn timer stops at a warp instead of counting the pause after it.
- Fixed breaks counting twice after a restart.
- Fixed Auction House items saved at their NPC price while Auction House prices couldn't load.
- Recordings no longer stall the game when they start or stop.
- Small HUD editor fixes.

## 0.25.0 (2026-11-18)

- Drops HUD line: what your coins are made of, by item or by source, for this shaft, the session or all-time.
- Shaft pity HUD line from the tab list's Pity widget, as text or a bar.
- Average spawn can show your last 12 shafts as bars in each shaft's colour.
- Session profit box in the default HUD: coins this session, per hour, per shaft, session time and drops.
- Default HUD boxes sit in a column on the left, away from the scoreboard.
- Default Spawn box hides in shafts, the default shaft box shows the shaft's coins instead of Cold, and the default Session box no longer shows Corpse Fine.
- Shaft box title in the shaft's colour, with a Shaft colour choice for box titles.
- Session and per hour coins count the shaft you're in.
- Item names look like Hypixel's: rarity colour, gem icon with Hypixel's pack, and the amount after the name (Fine Jasper Gemstone x931).
- RARE DROP! drops in a shaft count under other drops, also when you leave before your Sacks report them.
- "Since 0.27.3" range on the Stats tab.
- Journal updates while it's open.
- Esc in the journal steps back one step before it closes it.
- Opening a session scrolls its table to the selected shaft.
- Arrow keys in an open session: left and right switch sessions, up and down move through the shafts.
- Empty journal: no footer hints, and the Session tab says when your session has started.
- Hover the Corpses, Mined, Spawn or Lapis column title in the journal to see what it counts.
- Shaft details: the powder split sits on its own line, corpse counts on the right of "Corpse loot".
- A chat line points to /sv the first time you're in the Dwarven Mines, until your first shaft is saved.
- Mod Menu's config button opens Surveyor's Settings.
- Shaft toast hides while the journal, Edit HUD or Settings is open, and shows its remaining time after.
- Settings that don't apply are dimmed and say why: Selling, Gems and Metal with Ironman on, the toast settings with the toast off.
- Reset all in Settings asks twice.
- Edit HUD line page: Period row instead of Range, and the line's full name on top.
- Shafts lines switch between session, today, per hour and all-time on the Period row.
- Add line shows each value once with its periods under it, in the groups Spawn, Shafts and loot, Current shaft, Coins, Other and Game.
- Add line tooltips show the line's full name, its number now and the label it adds.
- Line list shows each line's period in grey, or in its tooltip on narrow screens.
- Typed labels get a button to go back to the automatic label.
- A line's colour button says "Same as box" when there's room.
- Frame boxes and the Frame toast snap and keep their margin by the frame's edge.
- Edit HUD help card explains periods and scrolls when it doesn't fit.
- New default HUD labels, period after the name: "Coins/h: ", "Coins all-time: ", "Outside coins: ", "Lapis corpses: ", "Jasper drystreak: " and more.
- Renamed: Shaft powder, Coins per shaft, Shafts / h, Shafts with a corpse, Entered (shaft table), the All-time preset and Stats range, and the Vanilla, Frame and Dark toast styles.
- Journal columns grow for wider fonts and longer dates instead of wrapping.
- Journal scrollbars are lighter and stay visible while there's more to scroll.
- Edit, Done, + Add PB and Reset under Personal bests look like buttons.
- Better small screens: the session table keeps the Mined column, Stats range names fit, narrow Stats bars are left out, Settings descriptions get more room.
- The HUD, Edit HUD, Stats tab and Settings search do less work and respond faster.
- Errors in Surveyor no longer disconnect you or crash the game.
- Ping, TPS and title recording turn off instead of crashing if a Minecraft hotfix breaks them.
- Needs Fabric API 0.161.0 or newer and owo-lib 0.13.
- Fixed Glacite and Hard Stone counted twice when your compactor compacts them, also when mined before a shaft.
- Fixed selling or withdrawing gems while mining lowering your mined gems.
- Fixed a corpse you looted right before leaving showing as not looted, also in older shafts.
- Fixed corpse loot cut off by a warp or disconnect counting in the next shaft.
- Fixed a HUD file Surveyor can't read being replaced by the default HUD without a backup.
- Fixed a very long or deeply nested HUD tag crashing the game. It shows as a mistake instead.
- Fixed one unreadable line in the journal hiding every shaft for that run.
- Fixed a per hour value showing "/h" twice when its label says per hour.
- Fixed the session table staying sorted by a column that isn't shown.
- Fixed new boxes in Edit HUD landing on the right middle.
- Resizing the window keeps the journal's scroll positions.
- Small fixes to the estimated gems from just before you leave.
- Small wording and look fixes.

## 0.24.0 (2026-11-15)
- Coins outside shafts: what you mine in the Dwarven Mines between shafts counts in session, day, Stats and HUD coins and Coins / h.
- Coins outside shafts HUD line with Session, Per hour and All-time ranges.
- Outside shafts row at the bottom of a session's shafts, and in the coins tooltips.
- A session lasts until your last mining, not the end of its last shaft.
- Per hour rates stop counting after 2 minutes without mining.
- Hover a session's length to see how much was a break.
- Time shafting on the Stats tab leaves breaks out.
- A session says how many items went to the material stash while you mined.
- Prices stay up to date during long shafts.
- Session Coins tooltip shows where the coins came from, then Earned, Spent and Net.
- Coins tooltips show how much Bazaar tax was taken off.
- Coins breakdown tooltips list the most valuable items first.
- Glossy Gemstones get their own row in the coins breakdown.
- Keys and campfires setting: insta-buy, crafted from your own Enchanted Tungsten or Umber, or not counted.
- A key saved by Resourceful costs nothing and the shaft says so.
- Shaft table's Gems column is now Mined: Fine for gem shafts, metal in your Metal tier for metal shafts.
- Mined amounts in the colour of the gem or metal, without the ≈.
- Hover a Mined value to see the whole amount, f.e. 303.3 Enchanted Tungsten.
- Sort the shafts in a session by clicking a column header.
- Make your own personal bests on the Stats tab: pick a value, per shaft or per session, highest or lowest, and a shaft type.
- Edit personal bests: drag to reorder, remove, rename, or reset to the default list.
- Metal / shaft and Drystreak personal bests, f.e. Jasper dry 9 (longest 18).
- Fastest spawn, Fastest session and Lapis / shaft are no longer in the default list.
- Click anywhere on a personal best to open it.
- Open sessions show your other sessions on the left, click one to switch. On small screens it folds to a strip.
- Back button moved to the top of that list.
- Arrows and chart bars in the journal light up when you hover them.
- Stats chart types (bars or line) are saved.
- Personal best HUD line: show any personal best from the Stats tab, f.e. `{pb:drystreak_jasp}`.
- Typos in `{pb:...}` tags show an error with a suggestion.
- Drystreak HUD line: shafts since your last shaft of a type you pick, f.e. `{dry:jasper}`.
- Corpses looted HUD line per corpse type, f.e. `{looted:umber}`, with Shaft, Session, Per hour and All-time ranges.
- Mined metal HUD line with Shaft, Session, Per hour and All-time ranges, in your Metal tier.
- Session length, Time since last shaft and Shafts today HUD lines.
- Times over an hour show hours, f.e. 1:16:00 or 1h 16m.
- `/sv hud` opens the HUD editor.
- New players see `(/sv hud)` under the default HUD boxes until they open the editor.
- Recordings also save what Surveyor detected live.
- Each HUD line has an Easy and an Advanced mode.
- Advanced: type the whole line with colours, values and maths, f.e. `{coins / shafts}`.
- Advanced lines can show several values.
- Colour rules are typed, one a line, f.e. `{cold} <= -80 &c`, with maths on both sides.
- Colour rules can use > >= < <= = and !=.
- Value list beside the line page: click a value, option, colour or sign to type it.
- Short value names in text: `{spawn}`, `{avg_spawn}`, `{shafts}`, `{cold}` and more. Old names still work.
- + Rule types a rule for the first value in the text.
- Mistakes in the text or rules say what's wrong.
- Numbers in rules can be typed as 1,5M, 150k, 90s or 1m 30s.
- Turning Advanced on starts with that line's ready-made rules, like Cold yellow at -50 and red at -80.
- Old lines with colour rules show as Advanced and look the same.
- Shaft lines show the last shaft while you're outside one: shaft type, time inside, corpses, Cold, campfires.
- "Outside" choice on shaft lines: last shaft or -.
- New HUD lines get their own value colour: coins gold, powder and Cold aqua, corpse Fine blue, campfires gold.
- Corpse types and the shaft type show in their own colours on the HUD.
- New lines and presets have no colour rules on.
- Money preset has white boxes with gold coin lines.
- Box titles can have their own colour and bold.
- Lines with their own colour show a colour square in the box's line list.
- "All lines" next to the box's Labels or Values colour puts it on every line.
- Colour menu can set a line back to its value's default colour.
- A line's label follows its range unless you typed your own, f.e. "All-time coins".
- Clearer HUD labels: Avg coins per shaft, Corpse Fine, Time inside, Clock.
- All-time Avg coins per shaft says "All-time avg coins/shaft:".
- Powder is now "Glacite Powder from shafts", labelled "Shaft powder".
- "Session" in Add line is now "Totals".
- Average spawn has Shaft, Session and All-time ranges.
- No format choice for FPS, Ping and Campfires.
- Negative times show as -0:13.
- Onyx shows in gray instead of dark gray.
- Hovering a value in Add line explains what it counts.
- Help card behind the ? in the Edit HUD toolbar.
- Edit HUD is lighter while a line page is open.
- Tungsten mined in Tungsten shafts and Umber in Umber shafts count as Mined metal.
- Metal tier setting: Enchanted, Tungsten or Umber, or Refined.
- Metal line in the shaft summary and Metal mined in the shaft view.
- Shaft summary as a toast. Chat, both or off in Settings.
- Toast style, time and position, top right or anywhere in Edit HUD.
- Ironman setting: coins from NPC sell prices.
- Cold at each campfire use in the shaft view, Session table and Stats.
- Mod icon with a midnight blue background.
- Even gaps between the journal's top bar buttons.
- Edit HUD button has a move icon.
- Settings title is white with the settings icon.
- Settings top bar is the same height as the journal's.
- Buttons use the resource pack's button texture.
- Buttons light up when picked with the keyboard.
- Fixed campfires missing from the shaft view and Session table when some weren't used.
- Fixed a broken character in the journal file hiding every shaft.
- Fixed a journal line with missing fields breaking the HUD and journal on every start.
- Fixed a cut off journal line losing the next shaft.
- Fixed one broken setting in config.json resetting the settings after it.

## 0.21.3 (2026-11-13)
- Fixed the HUD frame taking the colour of the last hovered item with Iconographic ([#1](https://github.com/forenick/Surveyor/issues/1), reported by @Raaf404).

## 0.21.2 (2026-11-13)
- Bars / Line and range arrows keep the Stats tab's scroll.
- Closing the game inside a shaft saves that shaft.
- Settings changed while prices load are kept when you quit.
- Price downloads can't get stuck.
- GitHub links in Mod Menu.
- Recordings leave out player chat.
- Small Stats tooltip fixes.
- An old ShaftTools jar can't run next to Surveyor.
- Square mod icon with a plain green background.

## 0.21.1 (2026-11-13)
- Open source under the LGPL-3.0.

## 0.21.0 (2026-11-13)
- Renamed to Surveyor, new icon. Remove the old `shaftjournal` jar.
- Data moves from `.minecraft/shaftjournal/` to `.minecraft/skysurveyor/` on first start.
- New commands `/surveyor` and `/sv`. `/sj` and `/shaftjournal` still work.
- Journal hotkey stays bound.

## 0.20.0 (2026-11-13)
- Stats charts can switch between bars and a line.
- Hover an average line for median, best, worst and more.
- Clearer range picker.
- Coins per shaft type bars show each type's share of all coins.

## 0.19.0 (2026-11-13)
- Stats range: All time, Last 7 days, Last 5 sessions.
- Average coins per shaft type.
- Drop chances in corpse tooltips.
- Coins / h per session chart.

## 0.18.4 (2026-11-13)
- Stats tooltips: gaps between groups, white part names, Shift icon.

## 0.18.3 (2026-11-13)
- Coins tooltip shows a full breakdown. Hold Shift for the short version.
- Corpse rows show only the average, total in the tooltip.
- Reordered All time totals.

## 0.18.2 (2026-11-13)
- Settings choices are radio options.
- Reset all button per category.

## 0.18.1 (2026-11-13)
- Settings page no longer undoes hand edits to `config.json`.
- Tax box applies after you stop typing.
- Footer turns red when settings can't be saved.
- Small settings page fixes.

## 0.18.0 (2026-11-13)
- Settings page (`/sj settings` or the journal's Settings button) with search.
- Money settings, price ages and Group by day are on it.

## 0.17.3 (2026-11-13)
- Sessions only count time in the Mines and shafts.
- New prices no longer scroll the journal to the top.
- Fixed a hitch on shaft entry with big journals.
- Small layout fixes.

## 0.17.2 (2026-11-13)
- Shaft view: net coins in the Coins heading.
- Back button fits at GUI scale 4.

## 0.17.1 (2026-11-13)
- `hud.json` is backed up before converting an old format.
- Builds now test that old saves still load.

## 0.17.0 (2026-11-12)
- Session tab shows only the current session. Older ones open from Overview with Back and < >.
- By day toggle.
- Tab icons.

## 0.16.0 (2026-11-12)
- Overview tab groups sessions by day with day totals.
- Journal opens on Overview, or Session while one is going.
- All-time Coins tooltip shows where coins came from.

## 0.15.0 (2026-11-12)
- Coins in the journal tables, Session tab and Stats.
- Money HUD values and a Money preset.

## 0.14.2 (2026-11-12)
- Fixed crystals counted when you already had them.
- Fixed bad price data wiping saved prices.
- Fixed Citrine and Peridot on Turkish systems.
- Smaller `journal.jsonl`.

## 0.14.1 (2026-11-12)
- Fixed Inside times wrapping at GUI scale 3.

## 0.14.0 (2026-11-12)
- Every shaft gets a coin value (gems, drops, corpse loot, scrap, crystals, minus keys and campfires).
- Coins line in the chat summary and a Coins section in the shaft view.
- Prices from the Bazaar and lowest BIN, cached for offline use.
- Each shaft saves the prices it was valued at.

## 0.13.2 (2026-11-12)
- Journal tables and charts use the full width at GUI scale 2.
- Edit HUD panel grows on wide screens and is opaque.

## 0.13.1 (2026-11-12)
- Ping works on Hypixel.
- Format tooltips show the unit.
- Colour rules only accept values that fit.

## 0.13.0 (2026-11-12)
- HUD values: FPS, Ping, TPS, Clock, mod and Minecraft version.
- + Preset button in Edit HUD.
- Number formats shown as format codes.

## 0.12.2 (2026-11-12)
- Small text tweaks in Edit HUD.

## 0.12.1 (2026-11-12)
- Small text tweak in Edit HUD.

## 0.12.0 (2026-11-12)
- Colour rules can compare against another value, like `{average_spawn}`.
- Breadcrumbs in the Edit HUD panel.

## 0.11.2 (2026-11-12)
- Per hour values show waiting dots until they're ready.
- Empty part of the side panel no longer blocks clicks.

## 0.11.1 (2026-11-12)
- Edit HUD panel is full height, no folding sections.
- Small layout tweaks.

## 0.11.0 (2026-11-12)
- Edit HUD on one page per box.
- Bigger buttons, colour picker grid, tooltips that fit the screen.
- Drag lines past the edge to scroll.

## 0.10.1 (2026-11-12)
- Fixed Enter or Space removing extra lines.
- Edit HUD keeps its scroll position.
- Many small Edit HUD fixes.

## 0.10.0 (2026-11-12)
- Edit HUD lines show how they look. Each line has its own page.
- Label, range, format and colour per line.
- Value and colour menus for custom text.

## 0.9.3 (2026-11-12)
- No changes in game.

## 0.9.2 (2026-11-12)
- No changes in game.

## 0.9.1 (2026-11-12)
- Fixed colour rules on custom text lines.
- Fixed Ctrl+Z while typing in Edit HUD.

## 0.9.0 (2026-11-12)
- Custom text lines with `&` colour codes and `{value}` tags.
- Colour rules: ready-made ones and your own.

## 0.8.0 (2026-11-12)
- Add your own HUD boxes and any value to any box.
- Time ranges: this shaft, session, per hour, all-time.

## 0.7.0 (2026-11-12)
- Fixed box titles not saving with Caxton.
- Edit HUD saves by itself.
- Drag lines to reorder.
- Show in: Shafts, Mines, Elsewhere.
- Undo and redo.

## 0.6.1 (2026-11-11)
- Boxes stay lined up at any window size or GUI scale.
- Broken `hud.json` is backed up instead of overwritten.
- Many small HUD fixes.

## 0.6.0 (2026-11-11)
- Edit HUD snaps boxes to the screen and to each other. Hold Ctrl to place freely.

## 0.5.3 (2026-11-11)
- Edit HUD toolbar moves out of the way.
- Arrow keys nudge the selected box.

## 0.5.2 (2026-11-11)
- Scroll on a box to resize it.
- Reset asks first.

## 0.5.1 (2026-11-11)
- Fixed an unentered portal's spawn time going to the next shaft.
- Fixed old sessions showing after a break.
- Small HUD fixes.

## 0.5.0 (2026-11-11)
- HUD with Session, Spawn and Current shaft boxes.
- Edit HUD to move and style boxes.

## 0.4.1 (2026-11-11)
- Fixed a crash when hovering next to journal text.

## 0.4.0 (2026-11-11)
- Renamed to ShaftJournal. Commands `/shaftjournal` and `/sj`.
- Corpse loot icons are real SkyBlock items (with texture packs).

## 0.3.6 (2026-11-11)
- Shafts / h best needs at least 5 shafts.

## 0.3.5 (2026-11-11)
- Journal re-lays itself out on resize.
- Small journal fixes.

## 0.3.4 (2026-11-11)
- Shorter personal best labels.

## 0.3.3 (2026-11-11)
- Reworked personal bests with arrows to open them.
- Spawn chart average line and Last 5 sessions average.

## 0.3.2 (2026-11-11)
- Shaft type bars in the gem's colour.

## 0.3.1 (2026-11-11)
- Shaft types seen and spawn chart axis on the Stats tab.

## 0.3.0 (2026-11-11)
- Journal screen with Session, Sessions and Stats tabs.

## 0.2.1 (2026-11-11)
- Spawn timer counts pickaxe abilities and caps breaks at 40 s.

## 0.2.0 (2026-11-11)
- Shaft journal, chat summary after each shaft, spawn timer and sessions.

## 0.1.0 (2026-11-08)
- First version: shaft detection.
