package dev.skysurveyor.money;

import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.OldSaves;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalFile;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.sell.SellPlan.Ways;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.GemTier;
import dev.skysurveyor.settings.MoneySettings.OfferWait;
import dev.skysurveyor.settings.MoneySettings.SellPrice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SellToTest {
	private static final ItemIds IDS = ItemIds.bundled(Map.of("Glossy Gemstone", "GLOSSY_GEMSTONE"));
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final double TAX = 1 - 1.125 / 100;
	private static final List<String> GEMS = List.of("Onyx", "Peridot", "Jade", "Amber", "Sapphire", "Amethyst", "Topaz", "Citrine", "Aquamarine");

	private static JournalEntry entry() {
		List<JournalEntry> entries = new JournalFile(OldSaves.ROOT.resolve("0.30.0-alpha.38/journal.jsonl"), Runnable::run).load().join();
		return entries.reversed().stream().filter(e -> e.prices() != null && e.prices().containsKey("FLAWLESS_SAPPHIRE_GEM")
				&& e.prices().containsKey("GLOSSY_GEMSTONE")).findFirst().orElseThrow();
	}

	private static PriceRules rules(JournalEntry entry, MoneySettings settings) {
		return new PriceRules(ShaftValue.layered(entry.prices(), id -> null), settings, IDS, PATTERNS);
	}

	private static MoneySettings money(SellPrice sell, GemTier tier) {
		return MoneySettings.DEFAULTS.withSellPrice(sell).withGemTier(tier);
	}

	@Test
	void eachSellToValuesAtTheBestAllowedWay() {
		JournalEntry entry = entry();
		for (String id : List.of("FLAWLESS_ONYX_GEM", "FINE_SAPPHIRE_GEM", "GLOSSY_GEMSTONE", "FLAWLESS_JADE_GEM")) {
			ItemPrice p = entry.prices().get(id);
			double insta = p.buyOrder() * TAX;
			double offer = Math.max(p.buyOrder(), p.sellOffer()) * TAX;
			assertEquals(insta, rules(entry, money(SellPrice.INSTA_SELL, GemTier.FLAWLESS)).sell(id), 1e-6, id);
			assertEquals(Math.max(insta, p.npcSell()), rules(entry, money(SellPrice.BEST, GemTier.FLAWLESS)).sell(id), 1e-6, id);
			assertEquals(offer, rules(entry, money(SellPrice.SELL_OFFER, GemTier.FLAWLESS)).sell(id), 1e-6, id);
			assertEquals(Math.max(offer, p.npcSell()), rules(entry, money(SellPrice.NPC_AND_OFFER, GemTier.FLAWLESS)).sell(id), 1e-6, id);
		}
		assertEquals(3_072_000, rules(entry, money(SellPrice.NPC_AND_OFFER, GemTier.FLAWLESS)).sell("FLAWLESS_ONYX_GEM"), "npc beats the offer");
		assertEquals(1_413_629.4 * TAX, rules(entry, money(SellPrice.NPC_AND_OFFER, GemTier.FLAWLESS)).sell("GLOSSY_GEMSTONE"), 1e-6, "offer beats npc");
	}

	@Test
	void bestTierPicksTheBetterOfFineAndFlawlessPerGem() {
		JournalEntry entry = entry();
		for (SellPrice sell : SellPrice.values()) {
			PriceRules best = rules(entry, money(sell, GemTier.BEST));
			PriceRules fine = rules(entry, money(sell, GemTier.FINE));
			PriceRules flawless = rules(entry, money(sell, GemTier.FLAWLESS));
			for (String gem : GEMS) {
				double f = fine.gemPerFine(gem);
				double fl = flawless.gemPerFine(gem);
				assertEquals(Math.max(f, fl), best.gemPerFine(gem), 1e-6, sell + " " + gem);
				assertEquals(f > fl ? GemTier.FINE : GemTier.FLAWLESS, best.gemTier(Part.MINED, gem), sell + " " + gem);
			}
		}
		PriceRules insta = rules(entry, money(SellPrice.INSTA_SELL, GemTier.BEST));
		assertEquals(GemTier.FINE, insta.gemTier(Part.MINED, "Sapphire"));
		assertEquals(29_569.4 * TAX, insta.gemPerFine("Sapphire"), 1e-6);
		assertEquals(GemTier.FLAWLESS, insta.gemTier(Part.MINED, "Onyx"));
		assertEquals(2_933_833.7 * TAX / GemYield.RECIPE, insta.gemPerFine("Onyx"), 1e-6);
	}

	@Test
	void shaftLinesFollowTheWinningTier() {
		JournalEntry entry = entry();
		for (SellPrice sell : SellPrice.values()) {
			ShaftValue best = ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), money(sell, GemTier.BEST), IDS, PATTERNS);
			ShaftValue fine = ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), money(sell, GemTier.FINE), IDS, PATTERNS);
			ShaftValue flawless = ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), money(sell, GemTier.FLAWLESS), IDS, PATTERNS);
			Map<String, Line> byGem = new HashMap<>();
			for (Line line : best.lines()) {
				String gem = ShaftValue.minedGemName(line);
				if (gem != null) byGem.put(gem, line);
			}
			assertFalse(byGem.isEmpty());
			PriceRules rules = rules(entry, money(sell, GemTier.BEST));
			byGem.forEach((gem, line) -> {
				String tier = rules.gemTier(Part.MINED, gem) == GemTier.FINE ? "Fine " : "Flawless ";
				assertEquals(tier + gem + " Gemstone", line.item(), sell + " " + gem);
				double other = Math.max(mined(fine, gem), mined(flawless, gem));
				assertEquals(other, line.coins(), 1e-3, sell + " " + gem);
			});
			assertTrue(best.net() >= Math.max(fine.net(), flawless.net()) - 1e-3, sell.name());
		}
	}

	private static double mined(ShaftValue value, String gem) {
		return value.lines().stream().filter(l -> gem.equals(ShaftValue.minedGemName(l))).mapToDouble(Line::coins).sum();
	}

	@Test
	void ironmanStaysNpcAndFine() {
		JournalEntry entry = entry();
		MoneySettings old = OldSaves.OLD_MONEY.withIronman(true);
		double before = ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), old, IDS, PATTERNS).net();
		for (SellPrice sell : SellPrice.values()) {
			for (GemTier tier : GemTier.values()) {
				MoneySettings now = money(sell, tier).withIronman(true);
				assertEquals(before, ShaftValue.of(entry, ShaftValue.layered(entry.prices(), id -> null), now, IDS, PATTERNS).net(), 1e-6);
			}
		}
	}

	@Test
	void sellPlanReadsTheSameSetting() {
		assertEquals(new Ways(true, false, 24, 100_000), Ways.of(MoneySettings.DEFAULTS));
		assertEquals(new Ways(false, false, 24, 100_000), Ways.of(OldSaves.OLD_MONEY));
		assertEquals(new Ways(true, true, 168, 250_000), Ways.of(MoneySettings.DEFAULTS.withSellTo(true, true).withOffersWithin(OfferWait.WEEK).withMinGain(250_000)));
		assertEquals(new Ways(false, true, 1, 100_000), Ways.of(MoneySettings.DEFAULTS.withSellTo(false, true).withOffersWithin(OfferWait.HOUR)));
		assertEquals(Ways.ironman(100_000), Ways.of(MoneySettings.DEFAULTS.withIronman(true)));
	}

	@Test
	void sellToKeepsItsOldNames() {
		assertEquals(SellPrice.INSTA_SELL, SellPrice.of(false, false));
		assertEquals(SellPrice.BEST, SellPrice.of(true, false));
		assertEquals(SellPrice.SELL_OFFER, SellPrice.of(false, true));
		assertEquals(SellPrice.NPC_AND_OFFER, SellPrice.of(true, true));
		for (SellPrice sell : SellPrice.values()) {
			assertEquals(sell, SellPrice.of(sell.npc(), sell.offer()));
			assertEquals(sell.npc(), ItemRules.Sell.of(sell).npc());
			assertEquals(sell.offer(), ItemRules.Sell.of(sell).offer());
		}
	}

	private static MoneySettings load(String json) {
		return LiveSettings.fromJson(JsonParser.parseString(json).getAsJsonObject()).money();
	}

	@Test
	void previousVersionConfigLoadsWithItsValues() throws Exception {
		MoneySettings money = load(Files.readString(OldSaves.ROOT.resolve("0.30.0-beta.4/config.json")));
		assertEquals(SellPrice.BEST, money.sellPrice());
		assertTrue(money.npcOn());
		assertFalse(money.offerOn());
		assertEquals(GemTier.FLAWLESS, money.gemTier());
		assertEquals(OfferWait.DAY, money.offersWithinUsed());
		assertTrue(money.sellPlanOn());
		assertEquals(100_000, money.minGainUsed());

		MoneySettings older = load(Files.readString(OldSaves.ROOT.resolve("0.14.0/config.json")));
		assertEquals(SellPrice.SELL_OFFER, older.sellPrice());
		assertEquals(GemTier.FINE, older.gemTier());

		MoneySettings bare = load("{\"money\":{\"bazaarTax\":1.125}}");
		assertEquals(SellPrice.INSTA_SELL, bare.sellPrice(), "an old file without the key had insta-sell");
		assertEquals(GemTier.FLAWLESS, bare.gemTier());
	}
}
