package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.FossilYield;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.MetalYield;
import dev.skysurveyor.money.ItemRules.Sell;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.MoneySettings.Crystals;
import dev.skysurveyor.settings.MoneySettings.GemTier;
import dev.skysurveyor.settings.MoneySettings.OldShafts;
import dev.skysurveyor.settings.MoneySettings.OwnMetal;

public record PriceRules(ShaftValue.Prices prices, MoneySettings settings, ItemIds ids, TextPatterns patterns) {
	// recipes: campfire = refined umber + 16 sticks, key = 192 enchanted + handle, perfect = 5 flawless + crystal
	private static final int CAMPFIRE_MATCH_STICKS = 16;
	private static final int KEY_ENCHANTED = 192;
	private static final int PERFECT_FLAWLESS = 5;
	// NPC shop prices, the market price of these three isn't used
	static final double FLASK = 2_500_000;
	static final double POTATO = 250_000;
	static final double FILET = 100_000;
	static final List<String> COLD_POTION = List.of("ENCHANTED_GLACITE", "ENCHANTED_REDSTONE", "ENCHANTED_GLOWSTONE");
	static final String SPLASH = "ENCHANTED_GUNPOWDER";
	static final int POTIONS_A_BREW = 3;

	public double meterCoins(String corpseType) {
		return prices.meter().coins(corpseType, this);
	}

	public Double loot(String name, String id) {
		Double each = each(Part.CORPSES, name);
		return each != null ? each : sell(Part.CORPSES, id);
	}

	public Double each(String item) {
		return each(null, item);
	}

	public Double each(Part part, String item) {
		String key = ruleKey(item);
		if (!counts(part, key)) return 0.0;
		Sell pick = pick(part, key);
		Matcher m = patterns.match("gem.item", item);
		if (m != null) {
			Double perFine = gemPerFine(m.group("gem"), pick);
			return perFine == null ? null : perFine / GemYield.countPerFine(m.group("quality"));
		}
		if ((m = patterns.match("crystal.item", item)) != null) return crystal(m.group("gem"), pick);
		return sell(ids.id(item), pick);
	}

	public String ruleKey(String item) {
		Matcher gem = patterns.match("gem.any_tier", item);
		if (gem != null) return ItemRules.gem(gem.group("gem"));
		Ladder metal = Ladder.metalOfItem(item);
		if (metal != null) return ItemRules.metal(metal.name(MetalYield.RAW, null));
		if (item.equals(FossilYield.ITEM)) return ShaftValue.FOSSIL_ESSENCE_ID;
		return ids.id(item);
	}

	public boolean counts(Part part, String key) {
		return settings.rules().counts(part, key);
	}

	public Double gemPerFine(String gem) {
		return gemPerFine(Part.MINED, gem);
	}

	public Double gemPerFine(Part part, String gem) {
		String key = ItemRules.gem(gem);
		if (!counts(part, key)) return 0.0;
		return gemPerFine(gem, pick(part, key));
	}

	public Double gemEach(String gem) {
		if (!counts(Part.MINED, ItemRules.gem(gem))) return null;
		Double perFine = gemPerFine(Part.MINED, gem);
		if (perFine == null) return null;
		// Best stays at a Flawless, or one gem would show the price of a Fine next to one of a Flawless
		return settings.gemTierUsed() == GemTier.FINE ? perFine : perFine * GemYield.RECIPE;
	}

	private Double gemPerFine(String gem, Sell pick) {
		Double fine = settings.gemTierUsed() == GemTier.FLAWLESS ? null : sell(gemId("FINE", gem), pick);
		Double flawless = settings.gemTierUsed() == GemTier.FINE ? null : sell(gemId("FLAWLESS", gem), pick);
		return tier(fine, flawless) == GemTier.FINE ? fine : flawless == null ? null : flawless / GemYield.RECIPE;
	}

	public GemTier gemTier(Part part, String gem) {
		GemTier tier = settings.gemTierUsed();
		if (tier != GemTier.BEST) return tier;
		Sell pick = pick(part, ItemRules.gem(gem));
		return tier(sell(gemId("FINE", gem), pick), sell(gemId("FLAWLESS", gem), pick));
	}

	private GemTier tier(Double fine, Double flawless) {
		if (settings.gemTierUsed() != GemTier.BEST) return settings.gemTierUsed();
		if (fine == null || flawless == null) return fine == null ? GemTier.FLAWLESS : GemTier.FINE;
		return fine > flawless / GemYield.RECIPE ? GemTier.FINE : GemTier.FLAWLESS;
	}

	public Double metalPerRaw(Ladder ladder) {
		String key = ItemRules.metal(ladder.name(MetalYield.RAW, null));
		if (!counts(Part.MINED_METAL, key)) return 0.0;
		int tier = settings.metalTierUsed().tier();
		Double price = sell(ids.id(ladder.name(tier, null)), pick(Part.MINED_METAL, key));
		// a plate also takes a bought item, its cost comes off the price
		String bought = ladder.bought(tier);
		if (price == null || bought == null) return price == null ? null : price / ladder.base(tier);
		String id = ids.id(bought);
		Double input = id == null ? null : market(prices.get(id));
		return input == null ? null : (price - input) / ladder.base(tier);
	}

	private Double crystal(String gem, Sell pick) {
		if (settings.isIronman()) return null;
		if (settings.crystals() == Crystals.ZERO) return 0.0;
		Double perfect = sell(gemId("PERFECT", gem), pick);
		Double flawless = sell(gemId("FLAWLESS", gem), pick);
		if (perfect == null || flawless == null) return null;
		return Math.max(0, perfect - PERFECT_FLAWLESS * flawless);
	}

	public Double sell(Part part, String id) {
		if (!counts(part, id)) return 0.0;
		return sell(id, pick(part, id));
	}

	public Double sell(String id) {
		return sell(id, Sell.of(settings.sellPrice()));
	}

	private Sell pick(Part part, String key) {
		Sell own = settings.rules().sell(part, key);
		return own != null ? own : Sell.of(settings.sellPrice());
	}

	private Double sell(String id, Sell pick) {
		if (id == null) return null;
		ItemPrice price = prices.get(id);
		if (settings.isIronman()) return price == null ? null : price.npcSell();
		if (pick == Sell.NPC) return npc(id, price);
		if (price == null) return null;
		Double side = bazaar(price, pick.offer());
		if (side != null) {
			double bazaar = side * settings.taxFactor();
			Double npc = price.npcSell();
			return pick.npc() && npc != null ? Math.max(bazaar, npc) : bazaar;
		}
		if (!price.onBazaar() && price.lowestBin() != null) return price.lowestBin();
		return price.npcSell();
	}

	private static Double bazaar(ItemPrice price, boolean offer) {
		Double insta = price.buyOrder();
		if (!offer) return insta;
		Double sellOffer = price.sellOffer();
		if (sellOffer == null || insta == null) return sellOffer == null ? insta : sellOffer;
		return Math.max(insta, sellOffer);
	}

	// older shafts were saved without NPC prices, so today's fills in
	private Double npc(String id, ItemPrice price) {
		if (price != null && price.npcSell() != null) return price.npcSell();
		ItemPrice today = prices.today(id);
		return today == null ? null : today.npcSell();
	}

	// our pick: Ironman players craft their own keys and campfires, so those cost nothing
	public Double buy(String id) {
		if (settings.isIronman()) return 0.0;
		if (id == null) return null;
		return market(prices.get(id));
	}

	public static Double market(ItemPrice price) {
		if (price == null) return null;
		return price.onBazaar() ? price.sellOffer() : price.lowestBin();
	}

	public static Double market(Consumable consumable, boolean splash, ShaftValue.Prices prices) {
		return switch (consumable) {
			case FIESTA_FLASK -> FLASK;
			case PRISTINE_POTATO -> POTATO;
			case FILET_O_FORTUNE -> FILET;
			case COLD_RESISTANCE -> {
				Double brew = saved(consumable, splash, prices);
				yield brew == null ? null : brew / POTIONS_A_BREW;
			}
		};
	}

	// one brew makes 3 potions, but the file holds the price of the whole brew: the callers divide it
	public static Double saved(Consumable consumable, boolean splash, ShaftValue.Prices prices) {
		if (consumable != Consumable.COLD_RESISTANCE) return market(consumable, splash, prices);
		double sum = 0;
		for (String id : splash ? concat(COLD_POTION, SPLASH) : COLD_POTION) {
			Double each = market(prices.get(id));
			if (each == null) return null;
			sum += each;
		}
		return sum;
	}

	private static List<String> concat(List<String> ids, String id) {
		List<String> out = new ArrayList<>(ids);
		out.add(id);
		return out;
	}

	public static Double consumable(Consumable consumable, Double saved, boolean splash, MoneySettings settings, ShaftValue.Prices prices) {
		// old lines saved a market price for the NPC ones, so their saved price is ignored
		if (consumable != Consumable.COLD_RESISTANCE) return market(consumable, splash, prices);
		Double today = prices == null ? null : market(consumable, splash, prices);
		return settings.oldShafts() == OldShafts.TODAY && today != null || saved == null ? today : Double.valueOf(saved / POTIONS_A_BREW);
	}

	public static boolean dontCount(MoneySettings settings) {
		return !settings.isIronman() && settings.consumablesUsed() == OwnMetal.DONT_COUNT;
	}

	public Double key(String key) {
		String id = ids.id(key);
		if (settings.ownMetal() == OwnMetal.DONT_COUNT) return 0.0;
		String metal = "TUNGSTEN_KEY".equals(id) ? "ENCHANTED_TUNGSTEN" : "UMBER_KEY".equals(id) ? "ENCHANTED_UMBER" : null;
		if (metal == null || !crafts(settings.ownMetal())) return buy(id);
		Double enchanted = sell(metal);
		Double handle = buy("BEJEWELED_HANDLE");
		return enchanted == null || handle == null ? null : KEY_ENCHANTED * enchanted + handle;
	}

	public Double campfireCost() {
		if (settings.campfiresUsed() == OwnMetal.DONT_COUNT) return 0.0;
		Double umber = crafts(settings.campfiresUsed()) ? refinedUmberFromOwn() : buy("REFINED_UMBER");
		Double sticks = buy("MATCH_STICKS");
		return umber == null || sticks == null ? null : umber + CAMPFIRE_MATCH_STICKS * sticks;
	}

	public static boolean free(MoneySettings settings, ShaftValue.Part part) {
		if (part != ShaftValue.Part.KEYS && part != ShaftValue.Part.CAMPFIRES) return false;
		if (settings.isIronman()) return true;
		return (part == ShaftValue.Part.KEYS ? settings.ownMetal() : settings.campfiresUsed()) == OwnMetal.DONT_COUNT;
	}

	private boolean crafts(OwnMetal choice) {
		return choice == OwnMetal.CRAFT && !settings.isIronman();
	}

	private Double refinedUmberFromOwn() {
		Ladder umber = Ladder.metal("Umber");
		Double enchanted = sell("ENCHANTED_UMBER");
		return enchanted == null ? null : enchanted * umber.base(MetalYield.REFINED) / umber.base(MetalYield.ENCHANTED);
	}

	private static String gemId(String tier, String gem) {
		return tier + "_" + gem.toUpperCase(Locale.ROOT) + "_GEM";
	}
}
