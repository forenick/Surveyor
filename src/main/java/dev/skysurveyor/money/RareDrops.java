package dev.skysurveyor.money;

import java.util.List;
import java.util.function.Predicate;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.money.ShaftValue.Line;

// what a corpse's rare drops really gave, next to what they give on average
// Coins / h counts what dropped, forecasts and the session review use the average
public record RareDrops(double dropped, double avg, double meter, double rolled, double pickedDropped, double luck) {
	// in no loot table, corpses do drop it
	private static final String DYE = "DYE_FROSTBITTEN";

	public double shift() {
		return avg + meter - dropped;
	}

	// the picked drop was already paid for corpse by corpse, so when it drops it can't count on top of that
	public double meterShift() {
		return meter - pickedDropped;
	}

	public double rolledShift() {
		return rolled + meter - dropped;
	}

	public RareDrops plus(RareDrops other) {
		return other == null ? this : new RareDrops(dropped + other.dropped, avg + other.avg, meter + other.meter, rolled + other.rolled,
				pickedDropped + other.pickedDropped, luck + other.luck);
	}

	static boolean rare(String corpseType, ItemCount item, ItemIds ids) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(corpseType);
		String id = ids.id(item.item());
		return DYE.equals(id) || table != null && id != null && table.rareDrop(id, item.count());
	}

	static RareDrops of(CorpseLoot corpse, List<Line> items, PriceRules today, boolean countRare, ItemIds ids) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(corpse.type());
		if (table == null) return null;
		RngMeter meter = today.prices().meter();
		double dropped = 0;
		double pickedDropped = 0;
		double rareDropped = 0;
		for (int i = 0; i < corpse.items().size(); i++) {
			ItemCount item = corpse.items().get(i);
			Line line = items.get(i);
			String id = ids.id(item.item());
			if (id == null || line.coins() == null) continue;
			boolean picked = meter.picked(id);
			if (picked) pickedDropped += line.coins();
			boolean rare = rare(corpse.type(), item, ids);
			if (rare) rareDropped += line.coins();
			if (picked || rare) dropped += line.coins();
		}
		double rarePerRoll = perRoll(table, today, table::rare);
		double pickedPerRoll = perRoll(table, today, row -> !table.rare(row) && meter.picked(row.id()));
		// loot the player leaves out can't come back as an average. the calculator counts all loot, it uses rolled
		double rareCounted = countRare ? rarePerRoll : 0;
		int bonus = corpse.bonusDrop() ? 1 : 0;
		double rolls = table.averageRolls() + bonus;
		return new RareDrops(dropped, (rareCounted + pickedPerRoll) * (table.wikiRolls() + bonus), today.meterCoins(corpse.type()),
				(rarePerRoll + pickedPerRoll) * rolls, pickedDropped, rareDropped - rareCounted * rolls);
	}

	private static double perRoll(CorpseLootTable.Table table, PriceRules today, Predicate<CorpseLootTable.Row> counts) {
		double perRoll = 0;
		int total = table.totalWeight();
		for (CorpseLootTable.Row row : table.rows()) {
			if (row.weight() <= 0 || !counts.test(row)) continue;
			Double each = today.loot(row.name(), row.id());
			if (each != null) perRoll += (double) row.weight() / total * row.amount() * each;
		}
		return perRoll;
	}
}
