# Changelog

[SemVer](https://semver.org). Betas are `X.Y.Z-beta.N` (GitHub pre-releases).

## Unreleased

### 0.27.0-alpha.43
- Cole as minister no longer counts as the Mining Fiesta from the tab list
- Coins per spawn leaves out mining after your last shaft
- Ticks lost per block leaves out pauses
- Freeze in starts from the Calculator's Freeze after, typed or tracked
- Past shafts leaves out shafts where a Fiesta Flask ran for part of the time
- Small Calculator tab fixes

### 0.27.0-alpha.42
- New Calculator tab icon
- Shaft name HUD value, like "Jade 1"
- The default shaft box and the Current shaft preset show the shaft's name as their title
- A drystreak personal best too long for its row shows the current count, the longest is in its hover

### 0.27.0-alpha.41
- The entry title is the shaft's name only, like "Aquamarine 2"
- Close call is now Your call, on the entry title and the Calculator
- Edit HUD: click a box again to pick the one under it, the box you picked shows on top

### 0.27.0-alpha.40
- Personal bests: "Jasper drystreak" instead of "Jasper dry", like the HUD line
- Shaft details: Exit says "Left by the exit"
- The Calculator tab button has a hover that says what the tab is for
- Controls only lists the key that marks a recording if you turned Auto-record on or bound it before
### 0.27.0-alpha.39
- Stats: the range is picked with the same chips as on the Calculator, in a bar across the tab
- Stats and Calculator remember their range after a restart
- The range "Since 0.27.3" is called "Since patch 0.27.3"
- Stats: the average spawn time is white, the chart's yellow line stays
### 0.27.0-alpha.38
- Edit HUD: + Preset shows what each preset adds under its name
- Edit HUD: Efficiency is under Spawn in Add line and the value list
- Edit HUD: the help says how hidden boxes look now
### 0.27.0-alpha.37
- Edit HUD: Show in, the box title and the Drops line's Amount and Spent are switches like in Settings
- Edit HUD: a shown line has a green tick instead of an X
- Edit HUD: Format buttons show an example like 1:42 or 1m 42s instead of the pattern
- Edit HUD: Add line's periods look like buttons
- Edit HUD: the box's title row is called Title
- Edit HUD: the move icon on the toolbar, the red reset icon on Reset all, a magnifier on the value search
### 0.27.0-alpha.36
- Edit HUD: boxes that show where you stand sit on top, so the Spawn box no longer hides under the shaft box
- Edit HUD: when no box shows where you stand, one line says where they show instead of a tag per box
- Edit HUD: "hidden here" tags no longer land on each other or on a box
- Edit HUD: the box name at the top follows the title as you type
- Edit HUD: the hints keep off your boxes and the hotbar, small screens get one short hint
### 0.27.0-alpha.35
- Calculator: a line above the table says what a cell is and what green, yellow and red mean
- Calculator: Lapis columns under "Lapis corpses", Mine from and Campfire say "1 Lapis" instead of "1l+"
- Calculator: 4 tiles, Freeze after, Campfire adds and Spawn gem are in Your numbers
- Calculator: Ticks and Inside / h moved into the gem's hover
- Calculator: Your numbers folds to one bar that counts them, Show opens them
- Calculator: "? How it works" and its text match the new page
### 0.27.0-alpha.34
- New Settings page: Coins, In a shaft, Journal, HUD and Bug reports
- Each setting says in one line what your pick does
- Choices are one row of buttons, on and off is a switch
- A help pane on wide screens with every choice, the default and a preview of the toast, chat summary, entry title and waypoint
- Settings that depend on another sit under it and hide while it's off
- Changed settings get a yellow edge and a count per category
- The HUD entry opens Edit HUD
### 0.27.0-alpha.33
- Shafts are named like Jasper 1, Jasper 2 or Jasper crystal in the gem's colour: journal, toast, chat summary, entry title and Stats
- The shaft's details still show the scoreboard id under its name

### 0.27.0-alpha.32
- The first chat line also says /sv hud moves the boxes
- Chat summary: (froze) is red and (warped out) grey, like on the toast
- Controls: the journal key is called Open the Shaft Journal

### 0.27.0-alpha.31
- Settings: shorter descriptions, the footer says Changes save by themselves, Back is now Done
- Settings search also finds a category or section by its name
- Settings hovers start with the setting's name
- Edit HUD: shorter help, the hint lines hide while it's open
- Edit HUD: Reset all is red

### 0.27.0-alpha.30
- Every journal column has a hover that says what it counts
- A new install's Overview and Stats say what will show up there
- Reset under your personal bests is red and asks twice
- Journal and Calculator hints are easier to read
- Calculator: the range bar says Range, a Campfire answer of Never is grey
- Calculator: Past shafts says how far your middle shaft was off
- Small hover fixes on the Stats and Calculator tabs

### 0.27.0-alpha.29
- The Session tab is gone: the journal opens on your current session, Overview has the rest

### 0.27.0-alpha.28
- The Guide tab is now Calculator (WIP), in Settings and Edit HUD too

### 0.27.0-alpha.27
- Guide: a line on top says what is still missing while the list runs on starting values

### 0.27.0-alpha.26
- Guide: a crystal shaft lasts until you freeze, until your own route there is tracked

### 0.27.0-alpha.25
- Guide: mining numbers come from your newest 5 mined shafts, so new gear shows after about 3. Newest 10 or the range in Settings, Journal, Shaft guide
- Guide: a layout keeps its Efficiency and Route blocks from its last 5 shafts, whatever the range
- Guide: Back after mining and Time per skip no longer count a break
- Guide: Past shafts shows your newest 12 mined shafts

### 0.27.0-alpha.24
- Guide: How it works button explains the list, the colours and where your numbers come from
- Guide: Per layout and Past shafts sit next to Your numbers, Reset all stands apart with an icon and asks twice

### 0.27.0-alpha.23
- Fixed a typed number getting lost when you click Per layout or Past shafts
- HUD Campfire gain and key corpse lines stop at the end of a layout's route
- Past shafts leaves out shafts with a campfire
- Fixed the ? behind a gem you mined during another Fiesta state
- A crystal Efficiency typed in an earlier alpha counts again
- Small Guide tooltip fixes

### 0.27.0-alpha.22
- Guide: a ? behind a gem you have no mined shaft of, its row is worked out from your other shafts

### 0.27.0-alpha.21
- Guide: Past shafts button shows what your mined shafts made against what the list says

### 0.27.0-alpha.20
- Guide: a shaft ends when its route is done, so short layouts like Citrine count for less
- Guide: Route blocks per layout under the Per layout button, tracked from shafts you leave with cold left
- Guide: no campfire on a shaft whose route ends before you freeze

### 0.27.0-alpha.19
- Guide: Efficiency per layout is behind a button next to Your numbers
- Guide: one Efficiency for all BP9 crystal shafts, one for BP7 and one for BP6
- Guide: a layout you haven't mined uses your overall Efficiency
- Guide: Pristine per corpse is no longer a number to fill in, it is always 1

### 0.27.0-alpha.18

- Fixed a crash when hovering a key corpse cell on the Guide tab while a gem has no price.
- Fixed typing on the Guide tab after Enter, an undo or clicking from one number to the next.
- Esc in a Guide number saves it, a second Esc closes the journal. Closing the journal while typing keeps the number too.
- The Guide tab updates right after you change Key corpse loot in Settings or the Fiesta changes.
- "1,5" is read as 1.5, "1,500" as 1500.
- Key corpses counts the minutes a placed campfire adds.
- Campfire shows "no price" when a campfire has no price, and the Campfire gain line stays empty.
- Shaft gain, Campfire gain, Key corpses and the entry title show for players who mine other gems than the BP9 ones.
- The Guide tab says so when it couldn't work out your numbers.
- Shaft gain and Campfire gain show a + when above 0. Their colour preset uses your Close call.
- Small Guide tab fixes: a gem's layouts stay in one column, the tiles fill the row before prices load, very large typed numbers are refused.

### 0.27.0-alpha.17

- The guide updates in the background, no more short freezes when it does.

### 0.27.0-alpha.16

- Guide tab: the range switch moved from the top bar to a row above the tiles. It shows every range, click one to use it, hover one to see which sessions it counts.

### 0.27.0-alpha.15

- Efficiency per layout is tracked from your first mined shaft on a layout.
- Campfire shows the first green Lapis count, like Mine from.
- Number hovers say "from 1 shaft" instead of "from 1 shafts".

### 0.27.0-alpha.14

- Guide tab: Efficiency per layout, under Your numbers. Every shaft layout has its own Efficiency: tracked once you mined 3 shafts on it, worked out from your other shafts until then. Click one to type your own.
- The guide's rows, the entry title and the Shaft gain, Campfire gain and Key corpses HUD lines use the Efficiency of the layout.
- Leaving is worth and Worth mining count only the green shafts. Their hovers show the number with the yellow ones too.
- Mine from shows the first green Lapis count.
- Hover a gem or a Lapis column header to see how often you get it.

### 0.27.0-alpha.13

- No changes in game.

### 0.27.0-alpha.12

- New number Back after mining: the time from leaving a shaft you mined until you mine in the tunnels again. A mined shaft now costs that too, so gains are a bit lower.

### 0.27.0-alpha.11

- Shafts saved before 0.26.0-alpha.17 no longer feed Efficiency, Gemstone Spread, ticks and Gems per block: their block counts were off.
- Mine from and Campfire show the first Lapis count that beats leaving at all, yellow when that is a small gain. This matches Worth mining.
- Extra corpse, Lapis share and Extra loot roll use every shaft you have, not only the range.
- Key columns: a row you never mine shows the key without its Pristine. The hover shows both.

### 0.27.0-alpha.10

- Guide tab: clearer hovers. Column headers explain the colours, Mine from and Campfire, and the Tracked, Set by you, Starting value and Calculated icons have their own hover.
- Guide tab: shorter number hovers, one line per Fiesta state. Fiesta states read No Fiesta, Fiesta and Fiesta + flask.
- Renamed Not mining per shaft to Time per skip, Lapis, of all corpses to Lapis share, Close call inside to Close call.
- Campfire column says Never instead of No.
- Entry title line says what its number is: Mine: +1.3M over leaving.

### 0.27.0-alpha.9

- Guide tab: fixed a + that was cut off in the table on GUI scale 3, so a gain could look like a loss.
- Guide tab: the table uses the full width and the tiles, table and number panels line up.

### 0.27.0-alpha.8

- Anything under 0 is red. Yellow is from 0 up to the close call value, on the Guide tab, the entry title and the HUD lines.

### 0.27.0-alpha.7

- Guide tab: Lapis counts read 2l and 3l+.
- Key corpses have their own close call band (300k, under Your numbers), on the Guide tab and the Key corpses HUD line.
- Key columns no longer say "at 2 Lapis": a key gains the same whatever you looted.

### 0.27.0-alpha.6

- Guide tab: the Campfire column shows from how many Lapis a campfire pays, instead of the number at 2 Lapis. Hover it for every count.

### 0.27.0-alpha.5

- Ticks lost per block is tracked from your blocks in Mining Speed Boost against outside it.
- Spawn gem comes from the block you spawned each shaft on, once 10 new shafts have it.

### 0.27.0-alpha.4

- Gems per block, Other drops a minute and Coins per spawn are kept apart for no Cole, Cole and Cole with a Fiesta Flask. The guide, the entry title and the HUD lines use the one you're in.
- A Fiesta state without shafts yet is worked out from another one, until you mine a shaft in it.
- Hover those three numbers on the Guide tab to see each state. A number you type belongs to the state you're in.

### 0.27.0-alpha.3

- Guide tab: Mining Fiesta tile, on or off from Hypixel's election data.
- New shafts save whether the Mining Fiesta and a Fiesta Flask were on, the block you spawned on and your blocks in boost.

### 0.27.0-alpha.2

- Key corpse loot setting now changes the Guide tab and Keys line right away.
- Keys line counts the time your campfires add.
- No Bazaar tax line with Insta-sell or NPC.
- Last 7 days on the Guide tab drops old sessions without waiting for a new shaft.
- A number typed on the Guide tab is kept when you click elsewhere before pressing Enter.
- The entry title no longer stays up longer when prices refresh.
- Small Guide tab fixes.

### 0.27.0-alpha.1

- Freeze in HUD line: time left until you freeze in the shaft you're in.
- Guide tab in the journal: your freeze time, campfire time and spawn gem, and every number the shaft guide works with, tracked from your own shafts.
- Click a number on the Guide tab to type your own, right-click it to go back to the tracked one.
- The journal title steps aside on narrow screens so Settings and Edit HUD still fit.
- Guide tab: which gem shafts are worth mining, by Lapis corpses looted, against what leaving makes you. Green to mine, red to skip, yellow for a close call. Hover a cell for the sum.
- Guide tab: what leaving is worth per hour, Jasper only, the share of shafts worth mining and what a campfire adds or loses per gem.
- Sell price setting: Insta-sell or NPC, whichever pays more.
- Entry title: mine, skip or close call once the corpses show, with what mining it makes over leaving. Its own setting under Entry title.
- Shaft gain HUD line: what mining the shaft you're in makes over leaving.
- Default Shaft box shows Freeze in and Shaft gain.
- Campfire gain HUD line: what one more campfire in the shaft you're in adds or loses.
- Guide tab: Tungsten key and Umber key columns, whether looting that corpse pays for its key.
- Key corpses HUD line: each Umber and Tungsten corpse you haven't looted, against its key.
- Key corpse loot setting: the wiki's loot table, your own average or Pristine only.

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
