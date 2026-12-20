package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.money.ItemRules;

public record MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals,
		Boolean ironman, MetalTier metalTier, OwnMetal ownMetal, UpgradePrice upgradePrices, ItemRules itemRules, RareDrops rareDrops,
		Boolean vanguardSales, Integer vanguardMinutes, OwnMetal campfires, OwnMetal consumables, OfferWait offersWithin, Boolean sellPlan,
		Double minGain, Boolean sellPlanFolded) {
	public static final MoneySettings DEFAULTS = new MoneySettings(SellPrice.BEST, GemTier.BEST, 1.125,
			OldShafts.THAT_DAY, Crystals.PERFECT_MINUS_FLAWLESS, false, MetalTier.ENCHANTED, OwnMetal.INSTA_BUY, UpgradePrice.INSTA_BUY, null,
			RareDrops.AT_AVG, false, 3, null, null, OfferWait.DAY, true, 100_000.0, null);
	// missing key in old files
	static final SellPrice OLD_SELL_PRICE = SellPrice.INSTA_SELL;
	static final GemTier OLD_GEM_TIER = GemTier.FLAWLESS;
	public static final double MAX_MIN_GAIN = 1e9;
	public static final int MIN_VANGUARD_MINUTES = 1;
	public static final int MAX_VANGUARD_MINUTES = 10;

	// empty as null, matches old files
	public MoneySettings {
		if (itemRules != null && itemRules.isEmpty()) itemRules = null;
	}

	public MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals, Boolean ironman,
			MetalTier metalTier, OwnMetal ownMetal, UpgradePrice upgradePrices, ItemRules itemRules, RareDrops rareDrops, Boolean vanguardSales,
			Integer vanguardMinutes, OwnMetal campfires, OwnMetal consumables, OfferWait offersWithin, Boolean sellPlan, Double minGain) {
		this(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, null);
	}

	public MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals, Boolean ironman,
			MetalTier metalTier, OwnMetal ownMetal) {
		this(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, UpgradePrice.INSTA_BUY, null, null, null, null, null, null, null, null, null, null);
	}

	public MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals, Boolean ironman,
			MetalTier metalTier, OwnMetal ownMetal, ItemRules itemRules) {
		this(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, UpgradePrice.INSTA_BUY, itemRules, null, null, null, null, null, null, null, null, null);
	}

	public MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals, Boolean ironman,
			MetalTier metalTier, OwnMetal ownMetal, ItemRules itemRules, RareDrops rareDrops) {
		this(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, UpgradePrice.INSTA_BUY, itemRules, rareDrops, null, null, null, null, null, null, null);
	}

	// saved names, never rename
	public enum SellPrice {
		@SerializedName("insta_sell")
		INSTA_SELL,
		@SerializedName("sell_offer")
		SELL_OFFER,
		@SerializedName("insta_sell_or_npc")
		BEST,
		@SerializedName("npc_and_sell_offer")
		NPC_AND_OFFER;

		public boolean npc() {
			return this == BEST || this == NPC_AND_OFFER;
		}

		public boolean offer() {
			return this == SELL_OFFER || this == NPC_AND_OFFER;
		}

		public static SellPrice of(boolean npc, boolean offer) {
			if (npc) return offer ? NPC_AND_OFFER : BEST;
			return offer ? SELL_OFFER : INSTA_SELL;
		}
	}

	public enum GemTier {
		@SerializedName("fine")
		FINE,
		@SerializedName("flawless")
		FLAWLESS,
		@SerializedName("best")
		BEST
	}

	public enum OfferWait {
		@SerializedName("hour")
		HOUR(1),
		@SerializedName("day")
		DAY(24),
		@SerializedName("week")
		WEEK(168);

		private final int hours;

		OfferWait(int hours) {
			this.hours = hours;
		}

		public int hours() {
			return hours;
		}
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

	public MoneySettings repaired() {
		double tax = bazaarTax == null || !(bazaarTax >= 0 && bazaarTax <= 100) ? DEFAULTS.bazaarTax : bazaarTax;
		return new MoneySettings(sellPrice == null ? OLD_SELL_PRICE : sellPrice, gemTier == null ? OLD_GEM_TIER : gemTier,
				tax, oldShafts == null ? DEFAULTS.oldShafts : oldShafts, crystals == null ? DEFAULTS.crystals : crystals,
				ironman == null ? DEFAULTS.ironman : ironman, metalTier == null ? DEFAULTS.metalTier : metalTier,
				ownMetal == null ? DEFAULTS.ownMetal : ownMetal, upgradePrices == null ? DEFAULTS.upgradePrices : upgradePrices, itemRules, rareDropsUsed(), vanguardSalesOn(), vanguardMinutesUsed(), campfires, consumables,
				offersWithinUsed(), sellPlanOn(), minGainUsed(), sellPlanFolded);
	}

	public MoneySettings withSellPrice(SellPrice value) {
		return new MoneySettings(value, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withBazaarTax(double value) {
		return new MoneySettings(sellPrice, gemTier, value, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withOldShafts(OldShafts value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, value, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withGemTier(GemTier tier) {
		return new MoneySettings(sellPrice, tier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withCrystals(Crystals value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, value, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withIronman(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, value, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withMetalTier(MetalTier value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, value, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withOwnMetal(OwnMetal value) {
		// pin both, else they follow keys
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, value, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfiresUsed(), consumablesUsed(), offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withCampfires(OwnMetal value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, value, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withConsumables(OwnMetal value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfires, value, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public OwnMetal campfiresUsed() {
		return campfires != null ? campfires : ownMetal != null ? ownMetal : DEFAULTS.ownMetal;
	}

	public OwnMetal consumablesUsed() {
		OwnMetal own = consumables != null ? consumables : ownMetal;
		return own == OwnMetal.DONT_COUNT ? OwnMetal.DONT_COUNT : OwnMetal.INSTA_BUY;
	}

	public MoneySettings withUpgradePrices(UpgradePrice value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, value, itemRules, rareDrops, vanguardSales,
				vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withItemRules(ItemRules value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, value, rareDrops, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withRareDrops(RareDrops value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, value, vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withVanguardSales(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops, value,
				vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withVanguardMinutes(int value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, value, campfires, consumables, offersWithin, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withSellTo(boolean npc, boolean offer) {
		return withSellPrice(SellPrice.of(npc, offer));
	}

	public MoneySettings withOffersWithin(OfferWait value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, vanguardMinutes, campfires, consumables, value, sellPlan, minGain, sellPlanFolded);
	}

	public MoneySettings withSellPlan(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, value, minGain, sellPlanFolded);
	}

	public MoneySettings withMinGain(double value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, value, sellPlanFolded);
	}

	public MoneySettings withSellPlanFolded(boolean value) {
		return new MoneySettings(sellPrice, gemTier, bazaarTax, oldShafts, crystals, ironman, metalTier, ownMetal, upgradePrices, itemRules, rareDrops,
				vanguardSales, vanguardMinutes, campfires, consumables, offersWithin, sellPlan, minGain, value);
	}

	public boolean isSellPlanFolded() {
		return Boolean.TRUE.equals(sellPlanFolded);
	}

	public OfferWait offersWithinUsed() {
		return offersWithin == null ? DEFAULTS.offersWithin : offersWithin;
	}

	public boolean sellPlanOn() {
		return sellPlan == null ? DEFAULTS.sellPlan : sellPlan;
	}

	public double minGainUsed() {
		return minGain == null || !(minGain >= 0 && minGain <= MAX_MIN_GAIN) ? DEFAULTS.minGain : minGain;
	}

	public boolean npcOn() {
		return sellPrice != null && sellPrice.npc();
	}

	public boolean offerOn() {
		return sellPrice != null && sellPrice.offer();
	}

	public boolean vanguardSalesOn() {
		return vanguardSales != null && vanguardSales;
	}

	public int vanguardMinutesUsed() {
		if (vanguardMinutes == null) return DEFAULTS.vanguardMinutes;
		return Math.clamp(vanguardMinutes, MIN_VANGUARD_MINUTES, MAX_VANGUARD_MINUTES);
	}

	public RareDrops rareDropsUsed() {
		return rareDrops == null ? RareDrops.AT_AVG : rareDrops;
	}

	public boolean rareAtAvg() {
		return rareDropsUsed() == RareDrops.AT_AVG;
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
		return Boolean.TRUE.equals(ironman);
	}

	public double taxFactor() {
		return 1 - bazaarTax / 100;
	}
}
