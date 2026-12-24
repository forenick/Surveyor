package dev.skysurveyor.money;

import java.util.List;

import dev.skysurveyor.data.CorpseLootTable;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;

// a rare drop would swing Coins / h, so the rate counts what a corpse gives on average
// totals keep what really dropped
public record RareDrops(double dropped, double avg, double meter) {
	public RareDrops(double dropped, double avg) {
		this(dropped, avg, 0);
	}

	public double shift() {
		return avg + meter - dropped;
	}

	public RareDrops plus(RareDrops other) {
		return other == null ? this : new RareDrops(dropped + other.dropped, avg + other.avg, meter + other.meter);
	}

	static RareDrops of(CorpseLoot corpse, List<Line> items, PriceRules today, ItemIds ids) {
		CorpseLootTable.Table table = CorpseLootTable.defaults().of(corpse.type());
		if (table == null) return null;
		double dropped = 0;
		for (int i = 0; i < corpse.items().size(); i++) {
			ItemCount item = corpse.items().get(i);
			Line line = items.get(i);
			String id = ids.id(item.item());
			if (id != null && line.coins() != null && table.rareDrop(id, item.count())) dropped += line.coins();
		}
		return new RareDrops(dropped, avg(table, today, corpse.bonusDrop()), today.meterInRate(corpse.type()));
	}

	static double avg(CorpseLootTable.Table table, PriceRules today, boolean bonus) {
		double perRoll = 0;
		int total = table.totalWeight();
		for (CorpseLootTable.Row row : table.rareRows()) {
			if (row.weight() <= 0) continue;
			Double each = today.each(Part.CORPSES, row.name());
			if (each == null) each = today.sell(Part.CORPSES, row.id());
			if (each != null) perRoll += (double) row.weight() / total * row.amount() * each;
		}
		return perRoll * (table.averageRolls() + (bonus ? 1 : 0));
	}
}
