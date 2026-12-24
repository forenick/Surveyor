package dev.skysurveyor.money;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.EntryBuilder;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.money.ItemRules.Rule;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.SellPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemRulesTest {
	private static final Path JOURNAL = OldSaves.ROOT.resolve("0.28.0-alpha.4/journal.jsonl");
	private static final ItemIds IDS = ItemIds.bundled(Map.of("Glossy Gemstone", "GLOSSY_GEMSTONE"));
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final double TAX = 1 - 1.125 / 100;

	private static List<JournalEntry> journal() {
		return new JournalFile(JOURNAL, Runnable::run).load().join();
	}

	private static ShaftValue value(JournalEntry entry, MoneySettings settings) {
		return new Valuation(id -> null, settings, IDS).value(entry);
	}

	private static Line line(ShaftValue value, Part part, String item) {
		return value.lines().stream().filter(l -> l.part() == part && l.item().equals(item)).findFirst().orElseThrow();
	}

	private static ItemRules rules(Object... keyRule) {
		ItemRules rules = ItemRules.NONE;
		for (int i = 0; i < keyRule.length; i += 2) rules = rules.with((String) keyRule[i], (Rule) keyRule[i + 1]);
		return rules;
	}

	@Test
	void ownRuleThenPartThenSellPrice() {
		ItemRules rules = rules(ItemRules.part(Part.MINED), new Rule(Sell.SELL_OFFER, false), ItemRules.gem("Jade"), new Rule(Sell.NPC, null),
				"GLOSSY_GEMSTONE", new Rule(null, false));
		assertEquals(Sell.NPC, rules.sell(Part.MINED, "gem:jade"));
		assertFalse(rules.counts(Part.MINED, "gem:jade"), "own sell, count follows its part");
		assertEquals(Sell.SELL_OFFER, rules.sell(Part.MINED, "gem:onyx"));
		assertNull(rules.sell(Part.OTHER, "gem:onyx"), "other part = Sell price");
		assertTrue(rules.counts(Part.OTHER, "gem:onyx"));
		assertFalse(rules.counts(Part.CORPSES, "GLOSSY_GEMSTONE"), "own switch wherever it drops");
		assertTrue(rules.counts(Part.GLOSSY, null), "no key = its part");
		assertEquals(ItemRules.NONE, rules.withSell("gem:jade", null).withCount("GLOSSY_GEMSTONE", null).with("part:mined", Rule.FOLLOW),
				"back to follow = no rules");
		assertNull(PricedShafts.INSTA_SELL.withItemRules(ItemRules.NONE).itemRules(), "empty = none, like an old file");
		assertEquals(PricedShafts.INSTA_SELL, PricedShafts.INSTA_SELL.withItemRules(ItemRules.NONE));
	}

	@Test
	void keys() {
		PriceRules rules = new PriceRules(id -> null, PricedShafts.INSTA_SELL, IDS, PATTERNS);
		assertEquals("gem:jade", rules.ruleKey("Rough Jade Gemstone"));
		assertEquals("gem:jade", rules.ruleKey("Flawless Jade Gemstone"));
		assertEquals("gem:jade", rules.ruleKey("Perfect Jade Gemstone"));
		assertEquals("metal:umber", rules.ruleKey("Umber"));
		assertEquals("metal:umber", rules.ruleKey("Enchanted Umber"));
		assertEquals("metal:tungsten", rules.ruleKey("Refined Tungsten"));
		assertEquals("ENCHANTED_GLACITE", rules.ruleKey("Enchanted Glacite"), "glacite isnt a metal row");
		assertEquals("GLOSSY_GEMSTONE", rules.ruleKey("Glossy Gemstone"));
		assertEquals("ESSENCE_FOSSIL", rules.ruleKey("Fossil Essence"));
		assertEquals("part:mined_metal", ItemRules.part(Part.MINED_METAL));
	}

	@Test
	void noRulesKeepEveryNumber() {
		List<JournalEntry> entries = journal();
		for (MoneySettings base : List.of(PricedShafts.INSTA_SELL, PricedShafts.INSTA_SELL.withSellPrice(SellPrice.SELL_OFFER),
				PricedShafts.INSTA_SELL.withSellPrice(SellPrice.BEST), PricedShafts.INSTA_SELL.withIronman(true))) {
			ItemRules same = ItemRules.NONE;
			for (Part part : Part.values()) same = same.with(ItemRules.part(part), new Rule(Sell.of(base.sellPrice()), true));
			for (JournalEntry entry : entries) {
				ShaftValue old = value(entry, base);
				if (old == null) continue;
				assertEquals(old, value(entry, base.withItemRules(ItemRules.NONE)), "empty rules " + entry.enteredAt());
				assertEquals(old, value(entry, base.withItemRules(same)), "rules = Sell price " + entry.enteredAt());
			}
		}
	}

	@Test
	void anItemsOwnRuleBeatsItsPartsRule() {
		JournalEntry entry = journal().stream().filter(e -> e.gems() != null && e.otherDrops() != null
				&& e.otherDrops().containsKey("Enchanted Glacite") && e.prices() != null && e.prices().containsKey("ENCHANTED_GLACITE")).findFirst().orElseThrow();
		MoneySettings settings = PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.part(Part.MINED), new Rule(Sell.SELL_OFFER, null),
				"ENCHANTED_GLACITE", new Rule(Sell.NPC, null)));
		ShaftValue plain = value(entry, PricedShafts.INSTA_SELL);
		ShaftValue value = value(entry, settings);
		Map<String, ItemPrice> saved = entry.prices();

		String gem = entry.gems().gem();
		Line mined = line(value, Part.MINED, "Flawless " + gem + " Gemstone");
		double fine = entry.gems().fineEquivalent();
		double flawless = saved.get("FLAWLESS_" + gem.toUpperCase(Locale.ROOT) + "_GEM").sellOffer();
		assertEquals(flawless * TAX / GemYield.RECIPE * fine, mined.coins(), 1e-6, "sell offer w/ tax");

		long glacite = entry.otherDrops().get("Enchanted Glacite");
		ItemPrice glacitePrice = saved.get("ENCHANTED_GLACITE");
		assertEquals(1920.0, glacitePrice.npcSell(), "the saved npc price");
		assertEquals(glacite * glacitePrice.npcSell(), line(value, Part.OTHER, "Enchanted Glacite").coins(), 1e-6, "npc, no tax");
		assertEquals(glacite * glacitePrice.buyOrder() * TAX, line(plain, Part.OTHER, "Enchanted Glacite").coins(), 1e-6);

		for (Line other : value.lines()) {
			if (other.part() == Part.MINED || other.item().equals("Enchanted Glacite")) continue;
			assertEquals(line(plain, other.part(), other.item()), other, "rest stays insta-sell");
		}
	}

	@Test
	void tombhead() {
		MoneySettings ironman = PricedShafts.INSTA_SELL.withIronman(true);
		int priced = 0;
		for (ItemRules off : List.of(rules("GLOSSY_GEMSTONE", new Rule(null, false)), rules(ItemRules.part(Part.GLOSSY), new Rule(null, false)))) {
			for (JournalEntry entry : journal()) {
				if (entry.otherDrops() == null || !entry.otherDrops().containsKey(ShaftValue.GLOSSY)) continue;
				ShaftValue all = value(entry, ironman);
				ShaftValue without = value(entry, ironman.withItemRules(off));
				Line glossy = line(all, Part.GLOSSY, ShaftValue.GLOSSY);
				assertEquals(entry.otherDrops().get(ShaftValue.GLOSSY) * 200_000.0, glossy.coins(), 1e-6);
				priced++;
				assertEquals(all.net() - glossy.coins(), without.net(), 1e-6);
				Line notCounted = line(without, Part.GLOSSY, ShaftValue.GLOSSY);
				assertFalse(notCounted.counted());
				assertEquals(0.0, notCounted.coins());
				assertEquals(glossy.count(), notCounted.count());
				assertEquals(all.unpriced(), without.unpriced(), "never no price");
				assertEquals(0.0, without.total(Part.GLOSSY));
			}
		}
		assertEquals(24, priced, "12 glossy shafts, both ways");
	}

	@Test
	void ownPickWinsWhereverItDrops() {
		JournalEntry real = journal().stream().filter(e -> e.prices() != null && e.prices().containsKey("ENCHANTED_UMBER")
				&& e.loots().stream().anyMatch(l -> l.items().stream().anyMatch(i -> i.item().equals("Enchanted Umber")))).findFirst().orElseThrow();
		ItemPrice umber = real.prices().get("ENCHANTED_UMBER");
		JournalEntry entry = EntryBuilder.from(real).shaftId("UMBE_1").gems(null).metal(new MetalYield("Umber", 0, 100, 0)).build();
		MoneySettings settings = PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.metal("Umber"), new Rule(Sell.NPC, null)));
		ShaftValue value = value(entry, settings);
		assertEquals(100 * umber.npcSell(), line(value, Part.MINED_METAL, "Enchanted Umber").coins(), 1e-6);
		Line loot = line(value, Part.CORPSES, "Enchanted Umber");
		assertEquals(loot.count() * umber.npcSell(), loot.coins(), 1e-6);
		Line plain = line(value(entry, PricedShafts.INSTA_SELL), Part.CORPSES, "Enchanted Umber");
		assertEquals(plain.count() * umber.buyOrder() * TAX, plain.coins(), 1e-6);
	}

	@Test
	void notCountedCorpseLootLeavesCorpseValues() {
		JournalEntry entry = journal().stream().filter(e -> e.prices() != null && e.prices().containsKey("ENCHANTED_UMBER") && e.loots().stream()
				.anyMatch(l -> l.items().stream().anyMatch(i -> i.item().equals("Enchanted Umber")))).findFirst().orElseThrow();
		ShaftValue all = value(entry, PricedShafts.INSTA_SELL);
		ShaftValue without = value(entry, PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.metal("Umber"), new Rule(null, false))));
		double umber = line(all, Part.CORPSES, "Enchanted Umber").coins();
		double corpses = all.corpses().stream().mapToDouble(ShaftValue.CorpseValue::loot).sum();
		assertEquals(corpses - umber, without.corpses().stream().mapToDouble(ShaftValue.CorpseValue::loot).sum(), 1e-6);
		assertEquals(all.corpses().stream().mapToInt(ShaftValue.CorpseValue::unpriced).sum(),
				without.corpses().stream().mapToInt(ShaftValue.CorpseValue::unpriced).sum());
	}

	@Test
	void npcPickOnAnOldShaft() {
		Map<String, ItemPrice> saved = new HashMap<>();
		saved.put("GLOSSY_GEMSTONE", new ItemPrice(1_391_854.9, 1_459_581.0, null));
		ItemPrice today = new ItemPrice(1_391_854.9, 1_459_581.0, null, 200_000.0);
		JournalEntry entry = EntryBuilder.entry().otherDrops(Map.of(ShaftValue.GLOSSY, 3L)).prices(saved).build();
		MoneySettings npc = PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.part(Part.GLOSSY), new Rule(Sell.NPC, null)));
		ShaftValue value = new Valuation(id -> id.equals("GLOSSY_GEMSTONE") ? today : null, npc, IDS).value(entry);
		assertEquals(600_000.0, line(value, Part.GLOSSY, ShaftValue.GLOSSY).coins(), 1e-6);
		assertNull(line(new Valuation(id -> null, npc, IDS).value(entry), Part.GLOSSY, ShaftValue.GLOSSY).coins(), "no npc anywhere = no price");
	}

	@Test
	void snapshotIgnoresRules() {
		MoneySettings off = PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.part(Part.MINED), new Rule(Sell.NPC, false),
				ItemRules.part(Part.CORPSES), new Rule(null, false), ItemRules.part(Part.OTHER), new Rule(null, false)));
		List<JournalEntry> entries = journal();
		for (JournalEntry entry : entries.subList(entries.size() - 20, entries.size())) {
			Map<String, ItemPrice> prices = entry.prices();
			assertEquals(ShaftValue.snapshot(entry, prices::get, PricedShafts.INSTA_SELL, IDS, PATTERNS),
					ShaftValue.snapshot(entry, prices::get, off, IDS, PATTERNS));
		}
	}

	@Test
	void calculatorFollowsTheRules() {
		JournalEntry entry = journal().stream().filter(e -> e.prices() != null && e.prices().containsKey("GLOSSY_GEMSTONE") && e.prices().containsKey("FLAWLESS_JADE_GEM"))
				.findFirst().orElseThrow();
		Map<String, ItemPrice> saved = entry.prices();
		MoneySettings settings = PricedShafts.INSTA_SELL.withItemRules(rules(ItemRules.part(Part.MINED), new Rule(Sell.SELL_OFFER, null),
				"GLOSSY_GEMSTONE", new Rule(null, false)));
		PriceRules rules = new PriceRules(saved::get, settings, IDS, PATTERNS);
		assertEquals(saved.get("FLAWLESS_JADE_GEM").sellOffer() * TAX / GemYield.RECIPE, rules.gemPerFine(Part.MINED, "Jade"), 1e-6);
		assertEquals(0.0, rules.sell(Part.GLOSSY, "GLOSSY_GEMSTONE"));
		PriceRules plain = new PriceRules(saved::get, PricedShafts.INSTA_SELL, IDS, PATTERNS);
		assertEquals(saved.get("GLOSSY_GEMSTONE").buyOrder() * TAX, plain.sell(Part.GLOSSY, "GLOSSY_GEMSTONE"), 1e-6);
		assertEquals(plain.sell("GLOSSY_GEMSTONE"), rules.sell("GLOSSY_GEMSTONE"), "costs ignore rules");
	}

	@Test
	void notCountedShowsGreyed() {
		List<Line> lines = new ArrayList<>(List.of(new Line(Part.MINED, "Flawless Jade Gemstone", 2, 4_000_000.0),
				Line.notCounted(Part.GLOSSY, ShaftValue.GLOSSY, 12)));
		DropList list = DropList.of(lines, List.of(), List.of(), null, true, PATTERNS);
		assertEquals(1, list.items().size());
		assertEquals(ShaftValue.GLOSSY, list.notCounted().getFirst().name());
		assertEquals(12, list.notCounted().getFirst().count());
		assertEquals(4_000_000.0, list.total());
		assertEquals(0, list.unpriced());
		assertTrue(list.sources().stream().noneMatch(s -> s.row().name().equals(Part.GLOSSY.displayName())));

		ShaftValue value = new ShaftValue(lines, List.of(), null);
		MoneyStats stats = MoneyStats.of(List.of(EntryBuilder.entry().build()), e -> value, List.of(), e -> null, true);
		assertEquals(4_000_000.0, stats.coins());
		assertFalse(stats.parts().containsKey(Part.GLOSSY));
		List<String> hover = CoinBreakdown.detailed(stats, null, 0, false, null, 1_000);
		assertTrue(hover.contains("§8Glossy Gemstone x12 not counted"), hover.toString());
		assertTrue(CoinBreakdown.sources(stats, 1_000).stream().noneMatch(s -> s.name().equals(Part.GLOSSY.displayName())), "no stats bar");
		List<String> session = CoinBreakdown.session(stats, null, 0, null, PricedShafts.INSTA_SELL.withIronman(true), 1_000);
		assertTrue(session.contains("§8Glossy Gemstone x12 not counted"), session.toString());
		assertFalse(session.stream().anyMatch(l -> l.contains("without a price") || l.contains("no NPC price")));
	}
}
