package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.deployable.DeployableTimers;
import dev.skysurveyor.deployable.Deployables;
import dev.skysurveyor.detection.TabListParser;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.hud.HudData.SessionTotals;
import dev.skysurveyor.hud.HudData.Totals;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudValue.Range;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.money.Worth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudBoxTextTest {
	@Test
	void freezeInLine() {
		Box box = HudLayout.defaults().boxes.get(2);
		Line freeze = box.lines.get(1);
		assertEquals(HudValue.FREEZE_IN, freeze.hudValue());
		HudData none = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		assertEquals("§7Freeze in: §b-", HudBoxText.line(box, freeze, none, false), "- outside a shaft + before the cold says enough");
		assertEquals("§7Freeze in: §b5:08", HudBoxText.line(box, freeze, none.freezeIn(308_000L), false));
		assertEquals("§7Freeze in: §b0:49", HudBoxText.line(box, freeze, none.freezeIn(49_000L), false), "easy lines have no rules");
		assertEquals(List.of("{freeze_in} < 1:00 &c"), HudRules.preset(HudValue.FREEZE_IN), "offered on the Advanced page");
	}

	@Test
	void gainColoursFollowTheCloseCall() {
		Box box = HudLayout.defaults().boxes.get(2);
		Line gain = box.lines.get(2);
		assertEquals(HudValue.SHAFT_GAIN, gain.hudValue());
		assertEquals(List.of("{shaft_gain} >= {close_call} &a", "{shaft_gain} < 0 &c", "{shaft_gain} < {close_call} &e"), gain.colorRules);
		assertEquals(gain.colorRules, HudRules.preset(HudValue.SHAFT_GAIN), "same as turning Advanced on");
		assertTrue(HudRules.parse(gain.colorRules).stream().allMatch(r -> r.error() == null));
		assertEquals("§7Shaft gain: §f§e+700.0k§f", HudBoxText.line(box, gain, gain(700_000.0, 1_000_000.0), false));
		assertEquals("§7Shaft gain: §f§a+700.0k§f", HudBoxText.line(box, gain, gain(700_000.0, 500_000.0), false));
		assertEquals("§7Shaft gain: §f§c-10.0k§f", HudBoxText.line(box, gain, gain(-10_000.0, null), false), "red w/o a close call yet");
		assertEquals("§7Shaft gain: §f+700.0k", HudBoxText.line(box, gain, gain(700_000.0, null), false), "no green or yellow w/o one");
		gain.colorRules = List.of("{shaft_gain} >= 500000 &a", "{shaft_gain} < 0 &c", "{shaft_gain} < 500000 &e");
		assertEquals("§7Shaft gain: §f§a+700.0k§f", HudBoxText.line(box, gain, gain(700_000.0, 1_000_000.0), false), "typed numbers stay");
	}

	private static HudData gain(Double gain, Double closeCall) {
		return HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults()).shaftGain(gain).closeCall(closeCall);
	}

	@Test
	void gapRow() {
		Box box = HudLayout.defaults().boxes.get(2);
		Line gap = box.lines.get(5);
		assertEquals(HudValue.GAP, gap.hudValue());
		assertFalse(gap.advancedMode());
		assertEquals("§7", HudBoxText.rows(box, HudData.EXAMPLE, true).get(6).text(), "an empty row");
		assertEquals("§7", HudBoxText.line(box, gap, HudData.EXAMPLE, false), "same as the old blank row");
		assertNull(HudValue.byTag("gap"), "no {gap}");
		assertFalse(HudValue.GAP.inAddLine());
		Line old = new Line(HudValue.FPS);
		old.advanced = true;
		old.text = "";
		assertEquals("§7", HudBoxText.row(box, old, HudData.EXAMPLE, false).text(), "old blank row still a gap");
	}

	@Test
	void missingValuesShowADashOrTheExample() {
		Box spawn = HudLayout.defaults().boxes.get(1);
		HudData empty = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		assertEquals(List.of("§7Spawn: §f-", "§7Avg: §f-", "§7Efficiency: §f-"), HudFixtures.lines(spawn, empty, false));
		assertEquals(List.of("§7Spawn: §f1:42", "§7Avg: §f1:25", "§7Efficiency: §f69%"), HudFixtures.lines(spawn, empty, true));
		assertEquals("Shaft", HudBoxText.tags("{shaft_type} Shaft", empty, false).strip(), "a missing tag is left out");
		Box session = HudLayout.defaults().boxes.get(0);
		assertEquals("§7Shafts: §f0", HudFixtures.lines(session, empty, false).get(1), "the HUD shows the real zero");
		assertEquals(List.of("§eSession", "§7Shafts: §f6", "§7Shafts/h: §f19.4"),
				HudFixtures.lines(session, empty, true), "the editor previews a whole example session, not 0 shafts at 19.4/h");
	}

	@Test
	void freeText() {
		Box box = HudLayout.defaults().boxes.get(1);
		Line spawn = box.lines.getFirst();
		assertEquals("Spawn: &v{spawn}", HudBoxText.basicText(box, spawn));
		spawn.advanced = true;
		spawn.text = "Spawn &8» &e{spawn} &7(avg {avg_spawn:seconds}) {nope} {spawn:all_time} &lB&aG &rx";
		assertEquals("§7Spawn §8» §e1:42 §7(avg 85s) {nope} {spawn:all_time} §lB§aG §r§7x",
				HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(),
				"plain text starts in the label colour; unknown tags and options stay as typed; a colour ends bold");
		Line powder = new Line(HudValue.SESSION_POWDER);
		powder.range = Range.ALL_TIME;
		powder.format = 1;
		assertEquals("Shaft powder: &b{shaft_powder:all_time:short}", HudBoxText.basicText(new Box(), powder),
				"a line's own colour is written as a code");
		powder.advanced = true;
		powder.text = "{shaft_powder:per_hour} / {shaft_powder:shaft:plain}";
		Box one = new Box();
		one.lines.add(powder);
		assertEquals("§7137,166/h / 7120", HudFixtures.lines(one, HudData.EXAMPLE, false).getFirst());
		powder.text = "{session_powder:per_hour} / {session_powder:shaft:plain}";
		assertEquals("§7137,166/h / 7120", HudFixtures.lines(one, HudData.EXAMPLE, false).getFirst(), "old tag names still read");
		assertEquals("§a§lJade§e§l 1.2M", HudBoxText.tags("{shaft_type} {shaft_powder:all_time:short}", HudData.EXAMPLE, false),
				"titles take options too");
	}

	@Test
	void lineColours() {
		Box box = HudLayout.defaults().boxes.get(1);
		Line spawn = box.lines.getFirst();
		spawn.labelColor = "b";
		spawn.valueColor = "a";
		spawn.prefix = "Next: ";
		assertEquals("§bNext: §a1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		spawn.colorRules = List.of("{spawn} > 1:00 &c");
		assertEquals("§bNext: §a1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "Easy lines have no rules");
		spawn.valueColor = null;
		assertEquals("§bNext: §f1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(), "no own colour = box colour");
		spawn.shown = false;
		assertEquals("§bNext: §f1:42", HudBoxText.line(box, spawn, HudData.EXAMPLE, false), "hidden lines still render for the editor");
	}

	@Test
	void basicTextLooksTheSame() {
		for (Box box : HudLayout.defaults().boxes) {
			box.lines.getFirst().labelColor = "6";
			box.lines.getLast().prefix = "R&D &&{spawn_timer} {x: ";
			for (Line line : box.lines) {
				if (line.advancedMode()) continue;
				String basic = HudBoxText.line(box, line, HudData.EXAMPLE, false);
				line.text = HudBoxText.basicText(box, line);
				line.advanced = true;
				assertEquals(HudFixtures.visible(basic), HudFixtures.visible(HudBoxText.line(box, line, HudData.EXAMPLE, false)),
						"free text starts out looking like the line: " + line.text);
			}
		}
	}

	@Test
	void freeTextFollowsTheBox() {
		Box box = new Box();
		Line powder = new Line(HudValue.SESSION_POWDER);
		powder.valueColor = null;
		powder.text = HudBoxText.basicText(box, powder);
		powder.advanced = true;
		box.lines.add(powder);
		box.labelColor = "e";
		box.valueColor = "b";
		box.valueBold = true;
		assertEquals("§eShaft powder: §b§l43,436", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst(),
				"&v and the start follow the box theme later on");
		powder.text = "&aX &rY &vZ";
		assertEquals("§e§aX §r§eY §b§lZ", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		powder.text = "R&&D &{spawn_timer} &a!";
		assertEquals("§eR&D {spawn_timer} §a!", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
	}

	@Test
	void tagProblems() {
		assertEquals(List.of("{gems_hr}: not a value: gems_hr", "{shaft_powder:weekly}: shaft_powder has no :weekly",
				"{coins + time_inside}: can't add coins and a time"),
				HudBoxText.problems("{spawn} {gems_hr} {shaft_powder:weekly} {shaft_powder:per_hour:short} {coins + time_inside}"));
		assertEquals(List.of(), HudBoxText.problems("no tags here"));
		assertEquals(1, HudBoxText.problems("&{gems_hr} &&{nope}").size(), "&{ is a plain {, && a plain &");
		assertEquals(List.of("{coin}: not a value: coin. Did you mean coins?"), HudBoxText.problems("{coin}"));
	}

	@Test
	void hostileTagsShowAsTypedAndTheBoxStillDraws() {
		String chain = "{coins" + "+1".repeat(2000) + "}";
		String deep = "{" + "(".repeat(2000) + "coins" + ")".repeat(2000) + "}";
		Box box = HudLayout.defaults().boxes.get(1);
		List<String> before = HudFixtures.lines(box, HudData.EXAMPLE, true);
		Line bad = new Line(HudValue.COINS);
		bad.advanced = true;
		bad.text = "Bad " + chain + " " + deep;
		bad.colorRules = new ArrayList<>(List.of(chain + " > 1 &c", deep + " < 1 &a"));
		box.lines.add(1, bad);
		List<String> lines = HudFixtures.lines(box, HudData.EXAMPLE, true);
		assertEquals(List.of(before.get(0), "§7" + bad.text, before.get(1), before.get(2)), lines, "like any tag mistake: as typed");
		assertEquals(List.of(chain + ": too long", deep + ": too long"), HudBoxText.problems(bad.text));
		assertEquals(List.of("too long", "too long"), HudRules.parse(bad.colorRules).stream().map(HudRules.Rule::error).toList());
	}

	@Test
	void pityShowsBothNumbers() {
		HudData none = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.pity(new TabListParser.Pity(1_498, 2_000));
		assertEquals("1,498/2,000", HudBoxText.text(HudValue.PITY, null, null, 0, data, false));
		assertEquals("1.5k/2.0k", HudBoxText.text(HudValue.PITY, null, null, 1, data, false), "short format on both");
		assertEquals("-", HudBoxText.text(HudValue.PITY, null, null, 0, none, false), "no widget");
		assertEquals("1,498/2,000", HudBoxText.text(HudValue.PITY, null, null, 0, none, true), "editor example");
		assertEquals(1498.0, data.number(HudValue.PITY, null, false), "maths use the 1st number");

		Line line = new Line(HudValue.PITY);
		Box box = new Box();
		box.lines.add(line);
		assertEquals("§7Pity: §e1,498/2,000", HudFixtures.lines(box, data, false).getFirst());
		assertEquals("§7Pity: §e-", HudFixtures.lines(box, none, false).getFirst());
		line.advanced = true;
		line.text = "Shaft &v{pity} &r({pity:short})";
		assertEquals("§7Shaft §f1,498/2,000 §r§7(1.5k/2.0k)", HudFixtures.lines(box, data, false).getFirst());

		List<HudRules.Rule> rules = HudRules.parse(List.of("{pity} >= 1500 &c"));
		assertNull(HudRules.colors(rules, HudBoxText.values(data, false)).get("pity"));
		HudData at1500 = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.pity(new TabListParser.Pity(1_500, 2_000));
		assertEquals("c", HudRules.colors(rules, HudBoxText.values(at1500, false)).get("pity"));
	}

	@Test
	void gameValuesShowWithUnits() {
		HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.game(new HudData.Game(144, 42L, 19.94, "21:42", "0.13.0", "26.2"));
		Box box = new Box();
		for (HudValue value : List.of(HudValue.FPS, HudValue.PING, HudValue.TPS, HudValue.CLOCK, HudValue.MOD_VERSION,
				HudValue.MINECRAFT_VERSION)) {
			box.lines.add(new Line(value));
		}
		assertEquals(List.of("§7FPS: §f144", "§7Ping: §f42ms", "§7TPS: §f19.9", "§7Clock: §f21:42", "§7Surveyor §f0.13.0",
				"§7Minecraft §f26.2"), HudFixtures.lines(box, data, false));
		HudData unknown = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.game(new HudData.Game(60, null, null, "21:42", null, "26.2"));
		assertEquals("§7Ping: §f-", HudBoxText.line(box, box.lines.get(1), unknown, false), "no ms after a missing ping");
		assertEquals("§7Ping: §f42ms", HudBoxText.line(box, box.lines.get(1), unknown, true), "editor example");
		assertEquals("Ping 42ms", HudBoxText.tags("Ping {ping}", data, false), "tags carry the unit too");
	}

	@Test
	void shaftLinesSayLastShaftOutside() {
		Box money = new Box();
		Line shaftCoins = new Line(HudValue.COINS);
		shaftCoins.setRange(Range.SHAFT);
		shaftCoins.prefix = "This shaft: ";
		money.lines.add(new Line(HudValue.SPAWN_TIMER));
		money.lines.add(shaftCoins);
		money.lines.add(new Line(HudValue.COINS, "Session: ", true, 0));
		HudData outside = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults())
				.money(new HudData.Money(2_431_000.0, Worth.NONE, Worth.NONE));
		assertEquals("§7Last shaft: §62.4M", HudFixtures.lines(money, outside, false).get(1));
		assertEquals("§7This shaft: §62.4M", HudFixtures.lines(money, HudData.EXAMPLE, false).get(1));
		assertEquals("§7Session: §6-", HudFixtures.lines(money, outside, false).get(2), "other ranges keep their label");
		Line free = new Line(HudValue.COINS);
		free.advanced = true;
		free.text = "This shaft {coins:shaft}";
		Box box = new Box();
		box.lines.add(free);
		assertEquals("§7Last shaft 2.4M", HudFixtures.lines(box, outside, false).getFirst());
		free.text = "This shaft {coins}";
		assertEquals("§7This shaft -", HudFixtures.lines(box, outside, false).getFirst(), "only w/ a shaft tag");
	}

	@Test
	void averageSpawnRanges() {
		Line spawn = new Line(HudValue.AVERAGE_SPAWN);
		assertEquals(Range.SESSION, spawn.range);
		spawn.setRange(Range.SHAFT);
		Box box = new Box();
		box.lines.add(spawn);
		assertEquals("§7Spawn time this shaft: §f1:42", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		HudData outside = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		assertEquals("§7Spawn time last shaft: §f-", HudFixtures.lines(box, outside, false).getFirst());
		spawn.setRange(Range.ALL_TIME);
		assertEquals("§7Avg spawn all-time: §f1:31", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		assertEquals(Long.valueOf(15), new Totals(2, 0, 0, 30, 2, 0, Map.of(), 0).averageSpawn());
		assertNull(Totals.NONE.averageSpawn());
	}

	@Test
	void deployableLineHidesWhileNoneOut() {
		Box box = HudLayout.presets().get(6).box().get();
		HudData none = HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults(), MetalYield.ENCHANTED);
		assertEquals(List.of(), HudFixtures.lines(box, none.deployable(null), false));
		HudData lantern = HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults(), MetalYield.ENCHANTED)
				.deployable(new DeployableTimers.Shown(Deployables.defaults().byName("Glacite Lantern"), 59_001L, false));
		assertEquals(List.of("§7§f§5Glacite Lantern§f: 1:00"), HudFixtures.lines(box, lantern, false), "rounded up like the stand");
	}

	@Test
	void portalLineHidesWithoutAPortal() {
		Box box = HudLayout.defaults().boxes.get(2);
		Line portal = new Line(HudValue.PORTAL_LEFT);
		HudData none = HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults(), MetalYield.ENCHANTED);
		assertNull(HudBoxText.line(box, portal, none.portalLeft(null), false));
		assertEquals("§7Portal: §f0:30", HudBoxText.line(box, portal, none.portalLeft(29_725L), false), "rounded up like the label");
		assertEquals("§7Portal: §f0:00", HudBoxText.line(box, portal, none.portalLeft(0L), false));
	}

	@Test
	void consumableLinesHideWhileOff() {
		Box box = HudLayout.presets().get(6).box().get();
		HudData none = HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults(), MetalYield.ENCHANTED);
		assertEquals(List.of(), HudFixtures.lines(box, none, false));
		HudData potato = HudData.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults(), MetalYield.ENCHANTED)
				.consumables(Map.of(Consumable.PRISTINE_POTATO, 61_000L));
		assertEquals(List.of("§7Pristine Potato: §51:01"), HudFixtures.lines(box, potato, false));
		List<String> note = WidgetNote.EFFECTS.text();
		Set<WidgetNote> effects = Set.of(WidgetNote.EFFECTS);
		assertEquals(note, HudFixtures.lines(box, none.notes(effects), false), "note even w/o timers");
		assertEquals(List.of("§7Pristine Potato: §51:01", note.get(0), note.get(1)), HudFixtures.lines(box, potato.notes(effects), false),
				"effects keep their lines");
		assertFalse(HudFixtures.lines(HudLayout.presets().get(5).box().get(), none.notes(effects), false).contains(note.get(0)),
				"only boxes w/ a timer");
		assertEquals(List.of(), HudFixtures.lines(box, none.notes(effects), true).stream().filter(note::contains).toList(),
				"not in the editor");
	}

	@Test
	void pbReadsAreNoted() {
		Box plain = new Box();
		plain.lines.add(new Line(HudValue.SESSION_SHAFTS));
		HudData data = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		HudBoxText.rows(plain, data, false);
		assertFalse(data.pbRead());

		Box pb = new Box();
		pb.lines.add(new Line(HudValue.PERSONAL_BEST));
		HudBoxText.rows(pb, data, false);
		assertTrue(data.pbRead(), "an easy line, no result yet");

		Box tagged = new Box();
		Line text = new Line(HudValue.SESSION_SHAFTS);
		text.advanced = true;
		text.text = "Best: {pb:shaft_coins}";
		tagged.lines.add(text);
		HudData other = HudFixtures.live(SessionTotals.NONE, Totals.NONE, null, null, null, 0, ShaftNames.defaults());
		HudBoxText.rows(tagged, other, false);
		assertTrue(other.pbRead(), "a tag in advanced text");
	}
}
