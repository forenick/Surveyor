package dev.skysurveyor.hud;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HudDefaultsTest {
	@Test
	void defaultBoxesMatchTheMockup() {
		HudData example = HudData.EXAMPLE;
		List<Box> boxes = HudLayout.defaults().boxes;
		assertEquals(List.of("§eSession", "§7Shafts: §f6", "§7Shafts/h: §f19.4"),
				HudFixtures.lines(boxes.get(0), example, false));
		assertEquals(List.of("§7Spawn: §f1:42", "§7Avg: §f1:25", "§7Efficiency: §f69%"), HudFixtures.lines(boxes.get(1), example, false),
				"no colour rules on the defaults");
		assertEquals(List.of("§a§aJade 1§a", "§7Time inside: §f2:14", "§7Freeze in: §b5:08",
				"§7Shaft gain: §f§a+1.5M§f", "§7Campfire: §f§c-2.0M§f", "§7Keys: §f§7Tungsten §a+400.0k", "§7", "§7Coins: §62.4M",
				"§7Efficiency: §f69%"), HudFixtures.lines(boxes.get(2), example, false), "title in the shafts colour");
		assertEquals(List.of("§eSession profit", "§7Total: §614.8M", "§7Time: §f19:02", "§7Per hour: §646.8M",
				"§7With RNG meter: §652.3M", "§9Fine Jasper Gemstone §8x202", "§fGlossy Gemstone §8x2", "§9Fine Jade Gemstone §8x78",
				"§fRefined Mineral §8x7", "§fSuspicious Scrap §8x5", "§77 more", "§fTungsten Key", "§fChilled Pristine Potato"), HudFixtures.lines(boxes.get(3), example, false), "/h once, drops last");
		HudData noShaft = HudFixtures.empty();
		assertEquals("§7Time inside: §f-", HudFixtures.lines(boxes.get(2), noShaft, false).getFirst(), "no title w/o a shaft");
		Box old = boxes.get(2);
		old.title = "{shaft_type} Shaft";
		assertEquals("§a§aJade§a Shaft", HudFixtures.lines(old, example, false).getFirst(), "old saved title still works");
		assertEquals("§eShaft", HudFixtures.lines(old, noShaft, false).getFirst(), "yellow w/o a shaft");
	}

	@Test
	void hintOnlyOnFirstStartTillTheEditorOpens() throws Exception {
		HudLayout first = HudLayout.firstStart();
		assertTrue(first.boxes.stream().allMatch(Box::hint));
		assertFalse(HudLayout.defaults().toJson().contains("hint"), "reset all + presets get none");
		HudLayout saved = HudLayout.fromJson(first.toJson());
		assertTrue(saved.boxes.getFirst().hint());
		assertTrue(saved.dropHints());
		assertFalse(saved.dropHints());
		assertEquals(HudLayout.defaults().toJson(), saved.toJson(), "dropped = plain defaults, no hint key");
	}

	@Test
	void anAddedCoinLineIsGold() {
		for (HudValue value : List.of(HudValue.COINS, HudValue.COINS_WITH_METER)) {
			assertEquals("6", new Line(value).valueColor, value.id());
		}
	}

	@Test
	void titleColourAndNoRulesOnNewLines() {
		Box box = HudLayout.defaults().boxes.get(0);
		assertEquals("§eSession", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		box.titleColor = "b";
		box.titleBold = true;
		assertEquals("§b§lSession", HudFixtures.lines(box, HudData.EXAMPLE, false).getFirst());
		String json = HudLayout.defaults().toJson();
		assertFalse(json(HudLayout.defaults().boxes.get(0)).contains("titleColor") || json.contains("dashOutside"), "unset = left out of the file");
		assertEquals(List.of("shaft"), HudLayout.defaults().boxes.stream().map(b -> b.titleColor).filter(c -> c != null).toList());
		assertEquals("shaft", HudLayout.fromJson(json).boxes.get(2).titleColor, "kept on load");
		assertFalse(json(HudLayout.defaults().boxes.get(0)).contains("colorRules"), "no typed rules till someone types them");
		assertFalse(new Line(HudValue.SHAFT_COLD).readyRule, "new lines start w/o colour rules");
		assertFalse(new Line(HudValue.SHAFT_COLD).advancedMode());
	}

	@Test
	void presetsAddTheirLines() {
		List<HudLayout.Preset> presets = HudLayout.presets();
		assertEquals(List.of("Spawn", "Session", "Current shaft", "All-time", "Session profit", "Performance", "Consumables", "Coleweight", "Pity", "RNG meter"),
				presets.stream().map(HudLayout.Preset::name).toList());
		HudLayout defaults = HudLayout.defaults();
		assertEquals(defaults.boxes.get(1).id, presets.get(0).box().get().id);
		assertEquals(HudFixtures.lines(defaults.boxes.get(1), HudData.EXAMPLE, true), HudFixtures.lines(presets.get(0).box().get(), HudData.EXAMPLE, true),
				"same lines as the default box");
		Box allTime = presets.get(3).box().get();
		assertEquals(List.of("§eAll-time", "§7Shafts: §f412", "§7Shaft powder: §b1,204,310", "§7Corpse Fine: §9412.8"),
				HudFixtures.lines(allTime, HudData.EXAMPLE, true));
		assertEquals(json(defaults.boxes.get(3)), json(presets.get(4).box().get()), "same as the default box");
		Box performance = presets.get(5).box().get();
		assertTrue(performance.visible(false, false), "shown everywhere");
		assertEquals(List.of("§7FPS: §f144", "§7Ping: §f42ms", "§7TPS: §f19.9"),
				HudFixtures.lines(performance, HudData.EXAMPLE, true));
		assertTrue(presets.get(0).box().get() != presets.get(0).box().get(), "a new box each time");
		Box consumables = presets.get(6).box().get();
		assertTrue(consumables.visible(true, false) && consumables.visible(false, true), "mines + shafts");
		assertFalse(consumables.visible(false, false), "not elsewhere");
		assertEquals(List.of("§7Pristine Potato: §542m", "§7Filet O' Fortune: §942m", "§7Cold Resistance: §b30m", "§7Fiesta Flask: §f11m",
				"§7§f§6Will-o'-wisp§f: 4:12"), HudFixtures.lines(consumables, HudData.EXAMPLE, true));
		Box coleweight = presets.get(7).box().get();
		assertEquals(List.of("Coleweight", "Total: 3,316.9 #1,206", "Session: +2.4", "Per hour: 6.6", "To #1,205: 0.7 6m",
				"To top 1,000: 267.3 41h"),
				HudFixtures.lines(coleweight, HudData.EXAMPLE, true).stream().map(TextPatterns::strip).toList());
		assertEquals(List.of("Coleweight", "Session: -", "Per hour: ..."), HudFixtures.lines(coleweight, HudFixtures.empty(), false).stream().map(TextPatterns::strip).toList(),
				"not on the list");
	}

	private static String json(Box box) {
		HudLayout layout = new HudLayout();
		layout.boxes.add(box);
		return layout.toJson();
	}
}
