package dev.skysurveyor.settings;

import com.google.gson.annotations.SerializedName;

import dev.skysurveyor.money.ItemRules;

import static dev.skysurveyor.settings.Records.clamp;
import static dev.skysurveyor.settings.Records.or;
import static dev.skysurveyor.settings.Records.with;
import static dev.skysurveyor.settings.Records.within;

public record MoneySettings(SellPrice sellPrice, GemTier gemTier, Double bazaarTax, OldShafts oldShafts, Crystals crystals,
		Boolean ironman, MetalTier metalTier, OwnMetal ownMetal, UpgradePrice upgradePrices, ItemRules itemRules, RareDrops rareDrops,
		Boolean vanguardSales, Integer vanguardMinutes, OwnMetal campfires, OwnMetal consumables, Boolean rngMeter,
		OfferWait offersWithin, Boolean sellPlan, Boolean ordersPanel) {
	public static final MoneySettings DEFAULTS = new MoneySettings(SellPrice.BEST, GemTier.BEST, null, null, null, null, null, null, null, null, null, null, null, null,
			null, null, null, null, null);
	public static final int MIN_VANGUARD_MINUTES = 1;
	public static final int MAX_VANGUARD_MINUTES = 10;

	public MoneySettings {
		// a file without these is older than they are, so its coins stay on Insta-sell and Flawless
		sellPrice = or(sellPrice, SellPrice.INSTA_SELL);
		gemTier = or(gemTier, GemTier.FLAWLESS);
		bazaarTax = within(bazaarTax, 0, 100, 1.125);
		oldShafts = or(oldShafts, OldShafts.THAT_DAY);
		crystals = or(crystals, Crystals.PERFECT_MINUS_FLAWLESS);
		ironman = or(ironman, false);
		metalTier = or(metalTier, MetalTier.ENCHANTED);
		ownMetal = or(ownMetal, OwnMetal.INSTA_BUY);
		upgradePrices = or(upgradePrices, UpgradePrice.INSTA_BUY);
		// no rules is null, the same as a file from before there were rules
		if (itemRules != null && itemRules.isEmpty()) itemRules = null;
		rareDrops = or(rareDrops, RareDrops.AS_DROPPED);
		vanguardSales = or(vanguardSales, false);
		vanguardMinutes = clamp(vanguardMinutes, 3, MIN_VANGUARD_MINUTES, MAX_VANGUARD_MINUTES);
		rngMeter = or(rngMeter, true);
		offersWithin = or(offersWithin, OfferWait.DAY);
		sellPlan = or(sellPlan, true);
		ordersPanel = or(ordersPanel, true);
	}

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
		// saved by versions where Coins / h could count averages, the same as as_dropped now
		@SerializedName("at_avg")
		AT_AVG,
		@SerializedName("as_dropped")
		AS_DROPPED,
		@SerializedName("left_out")
		LEFT_OUT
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
		return with(this, "sellPrice", value);
	}

	public MoneySettings withBazaarTax(double value) {
		return with(this, "bazaarTax", value);
	}

	public MoneySettings withOldShafts(OldShafts value) {
		return with(this, "oldShafts", value);
	}

	public MoneySettings withGemTier(GemTier tier) {
		return with(this, "gemTier", tier);
	}

	public MoneySettings withCrystals(Crystals value) {
		return with(this, "crystals", value);
	}

	public MoneySettings withIronman(boolean value) {
		return with(this, "ironman", value);
	}

	public MoneySettings withMetalTier(MetalTier value) {
		return with(this, "metalTier", value);
	}

	public MoneySettings withOwnMetal(OwnMetal value) {
		// until they're set, campfires and consumables follow this one, so pin them before it changes
		MoneySettings pinned = withCampfires(campfiresUsed()).withConsumables(consumablesUsed());
		return with(pinned, "ownMetal", value);
	}

	public MoneySettings withCampfires(OwnMetal value) {
		return with(this, "campfires", value);
	}

	public MoneySettings withConsumables(OwnMetal value) {
		return with(this, "consumables", value);
	}

	public OwnMetal campfiresUsed() {
		return or(campfires, ownMetal);
	}

	public OwnMetal consumablesUsed() {
		OwnMetal own = or(consumables, ownMetal);
		return own == OwnMetal.DONT_COUNT ? OwnMetal.DONT_COUNT : OwnMetal.INSTA_BUY;
	}

	public MoneySettings withUpgradePrices(UpgradePrice value) {
		return with(this, "upgradePrices", value);
	}

	public MoneySettings withItemRules(ItemRules value) {
		return with(this, "itemRules", value);
	}

	public MoneySettings withRareLoot(boolean value) {
		return with(this, "rareDrops", value ? RareDrops.AS_DROPPED : RareDrops.LEFT_OUT);
	}

	public MoneySettings withVanguardSales(boolean value) {
		return with(this, "vanguardSales", value);
	}

	public MoneySettings withVanguardMinutes(int value) {
		return with(this, "vanguardMinutes", value);
	}

	public MoneySettings withRngMeter(boolean value) {
		return with(this, "rngMeter", value);
	}

	public MoneySettings withSellTo(boolean npc, boolean offer) {
		return withSellPrice(SellPrice.of(npc, offer));
	}

	public MoneySettings withOffersWithin(OfferWait value) {
		return with(this, "offersWithin", value);
	}

	public MoneySettings withSellPlan(boolean value) {
		return with(this, "sellPlan", value);
	}

	public MoneySettings withOrdersPanel(boolean value) {
		return with(this, "ordersPanel", value);
	}

	public boolean npcOn() {
		return sellPrice.npc();
	}

	public boolean offerOn() {
		return sellPrice.offer();
	}

	public boolean countsMeter() {
		return rngMeter;
	}

	public boolean vanguardSalesOn() {
		return vanguardSales;
	}

	public boolean countsRareLoot() {
		return rareDrops != RareDrops.LEFT_OUT;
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
