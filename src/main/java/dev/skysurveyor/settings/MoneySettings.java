package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.money.ItemRules;

import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.within;

public record MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals,
		Boolean ironman, MetalTier metalTier, OwnMetal ownMetal, UpgradePrice upgradePrices, ItemRules itemRules, RareDrops rareDrops,
		Boolean vanguardSales, Integer vanguardMinutes, OwnMetal campfires, OwnMetal consumables) {
	public static final MoneySettings DEFAULTS = new MoneySettings(null, null, null, null, null, null, null, null, null, null, null, null, null, null,
			null);
	public static final int MIN_VANGUARD_MINUTES = 1;
	public static final int MAX_VANGUARD_MINUTES = 10;

	public MoneySettings {
		sellPrice = or(sellPrice, SellPrice.INSTA_SELL);
		gemTier = or(gemTier, GemTier.FLAWLESS);
		bazaarTax = within(bazaarTax, 0, 100, 1.125);
		oldShafts = or(oldShafts, OldShafts.THAT_DAY);
		crystals = or(crystals, Crystals.PERFECT_MINUS_FLAWLESS);
		ironman = or(ironman, false);
		metalTier = or(metalTier, MetalTier.ENCHANTED);
		ownMetal = or(ownMetal, OwnMetal.INSTA_BUY);
		upgradePrices = or(upgradePrices, UpgradePrice.INSTA_BUY);
		// empty as null, matches old files
		if (itemRules != null && itemRules.isEmpty()) itemRules = null;
		rareDrops = or(rareDrops, RareDrops.AT_AVG);
		vanguardSales = or(vanguardSales, false);
		vanguardMinutes = vanguardMinutes == null ? 3 : Math.clamp(vanguardMinutes, MIN_VANGUARD_MINUTES, MAX_VANGUARD_MINUTES);
	}

	public enum SellPrice {
		@SerializedName("insta_sell")
		INSTA_SELL,
		@SerializedName("sell_offer")
		SELL_OFFER,
		@SerializedName("insta_sell_or_npc")
		BEST
	}

	public enum GemTier {
		@SerializedName("fine")
		FINE,
		@SerializedName("flawless")
		FLAWLESS
	}

	public enum OldShafts {
		@SerializedName("that_day")
		THAT_DAY,
		@SerializedName("today")
		TODAY
	}

	public enum Crystals {
		@SerializedName("perfect_minus_flawless")
		PERFECT_MINUS_FLAWLESS,
		@SerializedName("zero")
		ZERO
	}

	public enum MetalTier {
		@SerializedName("raw")
		RAW,
		@SerializedName("enchanted")
		ENCHANTED,
		@SerializedName("refined")
		REFINED,
		@SerializedName("plate")
		PLATE;

		public int tier() {
			return ordinal();
		}
	}

	public enum RareDrops {
		@SerializedName("at_avg")
		AT_AVG,
		@SerializedName("as_dropped")
		AS_DROPPED
	}

	public enum OwnMetal {
		@SerializedName("insta_buy")
		INSTA_BUY,
		@SerializedName("craft")
		CRAFT,
		@SerializedName("dont_count")
		DONT_COUNT
	}

	public enum UpgradePrice {
		@SerializedName("insta_buy")
		INSTA_BUY,
		@SerializedName("buy_order")
		BUY_ORDER
	}

	public MoneySettings withSellPrice(SellPrice value) {
		return new MoneySettings(value, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withBazaarTax(double value) {
		return new MoneySettings(sellPrice, gemTier, value, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withOldShafts(OldShafts value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, value, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withGemTier(GemTier tier) {
		return new MoneySettings(sellPrice, tier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withCrystals(Crystals value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, value, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withIronman(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, value, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withMetalTier(MetalTier value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, value, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withOwnMetal(OwnMetal value) {
		// pin both, else they follow keys
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, value, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfiresUsed(), consumablesUsed());
	}

	public MoneySettings withCampfires(OwnMetal value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, value, consumables);
	}

	public MoneySettings withConsumables(OwnMetal value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfires, value);
	}

	public OwnMetal campfiresUsed() {
		return campfires != null ? campfires : ownMetal;
	}

	public OwnMetal consumablesUsed() {
		OwnMetal own = consumables != null ? consumables : ownMetal;
		return own == OwnMetal.DONT_COUNT ? OwnMetal.DONT_COUNT : OwnMetal.INSTA_BUY;
	}

	public MoneySettings withUpgradePrices(UpgradePrice value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, value, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withItemRules(ItemRules value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, value, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withRareDrops(RareDrops value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, value, vanguardSales, vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withVanguardSales(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, value,
				vanguardMinutes, campfires, consumables);
	}

	public MoneySettings withVanguardMinutes(int value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, value, campfires, consumables);
	}

	public boolean vanguardSalesOn() {
		return vanguardSales;
	}

	public int vanguardMinutesUsed() {
		return vanguardMinutes;
	}

	public RareDrops rareDropsUsed() {
		return rareDrops;
	}

	public boolean rareAtAvg() {
		return rareDrops == RareDrops.AT_AVG;
	}

	public ItemRules rules() {
		return itemRules == null ? ItemRules.NONE : itemRules;
	}

	public GemTier gemTierUsed() {
		return isIronman() ? GemTier.FINE : gemTier;
	}

	public MetalTier metalTierUsed() {
		return isIronman() ? MetalTier.RAW : metalTier;
	}

	public boolean isIronman() {
		return ironman;
	}

	public double taxFactor() {
		return 1 - bazaarTax / 100;
	}
}
