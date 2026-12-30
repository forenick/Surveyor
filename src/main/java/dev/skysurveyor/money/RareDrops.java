package dev.skysurveyor.money;

import java.util.List;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.money.ShaftValue.Line;

// a rare drop would swing Coins / h, so the rate counts what a corpse gives on average
// totals keep what really dropped
public record RareDrops(double dropped, double avg, double meter, double rolled) {
	public double shift() {
		return avg + meter - dropped;
	}

	public double rolledShift() {
		return rolled + meter - dropped;
	}

	public RareDrops plus(RareDrops other) {
		return other == null ? this : new RareDrops(dropped + other.dropped, avg + other.avg, meter + other.meter, rolled + other.rolled);
	}

	static RareDrops of(CorpseLoot corpse, List<Line> items, PriceRules today, ItemIds ids) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(corpse.type());
		if (table == null) return null;
		RngMeter meter = today.prices().meter();
		double dropped = 0;
		for (int i = 0; i < corpse.items().size(); i++) {
			ItemCount item = corpse.items().get(i);
			Line line = items.get(i);
			String id = ids.id(item.item());
			if (id != null && line.coins() != null && (table.rareDrop(id, item.count()) || meter.picked(id))) dropped += line.coins();
		}
		// avg stays on the wiki's rolls, or Coins / h of every old session changes. the calculator uses rolled
		double perRoll = perRoll(table, today);
		int bonus = corpse.bonusDrop() ? 1 : 0;
		return new RareDrops(dropped, perRoll * (table.wikiRolls() + bonus), today.meterCoins(corpse.type()), perRoll * (table.averageRolls() + bonus));
	}

	private static double perRoll(CorpseLootTable.Table table, PriceRules today) {
		double perRoll = 0;
		int total = table.totalWeight();
		// the picked item counts at its average everywhere, or the one a full meter gives comes on top of its share
		RngMeter meter = today.prices().meter();
		for (CorpseLootTable.Row row : table.rows()) {
			if (row.weight() <= 0 || !table.rare(row) && !meter.picked(row.id())) continue;
			Double each = today.loot(row.name(), row.id());
			if (each != null) perRoll += (double) row.weight() / total * row.amount() * each;
		}
		return perRoll;
	}
}
