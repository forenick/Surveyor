package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.util.Format;

// hud drops line: what the coins are made of. items + spent add up to the lines net
// items biggest first, spent = keys + campfires (negative). unpriced = items w/o a price, not rows
public record DropList(List<Row> items, List<Row> spent, int unpriced, boolean ironman, boolean noPrices) {
	public static final DropList NONE = new DropList(List.of(), List.of(), 0, false, false);
	public static final DropList NO_PRICES = new DropList(List.of(), List.of(), 0, false, true);
	public static final String KEYS = "Keys";
	public static final String CAMPFIRES = "Campfires";

	public enum Kind {
		GEM, METAL, ITEM, MORE, SPENT
	}

	// gems counted in fine. color = § code char
	public record Row(Kind kind, String name, double count, double coins, char color) {
	}

	public DropList {
		items = List.copyOf(items);
		spent = List.copyOf(spent);
	}

	private static final class Sum {
		final Kind kind;
		final String name;
		final char color;
		double count;
		Double coins;

		Sum(Kind kind, String name, char color) {
			this.kind = kind;
			this.name = name;
			this.color = color;
		}
	}

	// shafts + outside kept apart, by source needs it later
	public static DropList of(List<Line> shafts, List<Line> outside, boolean ironman, TextPatterns patterns, ShaftNames names) {
		Map<String, Sum> sums = new LinkedHashMap<>();
		for (List<Line> lines : List.of(shafts, outside)) {
			for (Line line : lines) add(sums, line, patterns, names);
		}
		List<Row> items = new ArrayList<>();
		List<Row> spent = new ArrayList<>();
		int unpriced = 0;
		for (Sum sum : sums.values()) {
			if (sum.coins == null) {
				unpriced++;
				continue;
			}
			Row row = new Row(sum.kind, sum.name, sum.count, sum.coins, sum.color);
			if (sum.kind != Kind.SPENT) items.add(row);
			// dont count, ironman: free
			else if (sum.coins != 0) spent.add(row);
		}
		items.sort(Comparator.comparingDouble((Row r) -> -r.coins()).thenComparing(Row::name));
		spent.sort(Comparator.comparing((Row r) -> !r.name().equals(KEYS)));
		return new DropList(items, spent, unpriced, ironman, false);
	}

	private static void add(Map<String, Sum> sums, Line line, TextPatterns patterns, ShaftNames names) {
		Kind kind;
		String name;
		double count = line.count();
		char color = 'f';
		String mined = ShaftValue.minedGemName(line);
		Matcher gem = mined != null ? null : patterns.match("gem.item", line.item());
		if (line.part() == Part.KEYS || line.part() == Part.CAMPFIRES) {
			kind = Kind.SPENT;
			name = line.part() == Part.KEYS ? KEYS : CAMPFIRES;
			color = 'c';
		} else if (mined != null || gem != null) {
			kind = Kind.GEM;
			name = mined != null ? mined : gem.group("gem");
			count = mined != null ? ShaftValue.minedFine(line) : count / GemYield.countPerFine(gem.group("quality"));
			color = names.minedColor(name);
		} else if (line.part() == Part.MINED_METAL) {
			kind = Kind.METAL;
			name = line.item();
			Ladder ladder = Ladder.metalOfItem(name);
			if (ladder != null) color = names.minedColor(ladder.name(0, null));
		} else {
			kind = Kind.ITEM;
			name = line.item();
		}
		Sum sum = sums.get(kind + ":" + name);
		if (sum == null) sums.put(kind + ":" + name, sum = new Sum(kind, name, color));
		sum.count += count;
		sum.coins = MoneyStats.plus(sum.coins, line.coins());
	}

	public boolean isEmpty() {
		return items.isEmpty() && spent.isEmpty() && unpriced == 0;
	}

	// items + spent, = the coins line
	public double total() {
		double total = 0;
		for (Row row : items) total += row.coins();
		for (Row row : spent) total += row.coins();
		return total;
	}

	public double biggest() {
		return items.isEmpty() ? 0 : items.getFirst().coins();
	}

	// rows 0 = all. the rest folds into "N more", 1 left over shows itself
	public List<Row> shown(int rows) {
		if (rows <= 0 || items.size() <= rows + 1) return items;
		List<Row> shown = new ArrayList<>(items.subList(0, rows));
		double rest = 0;
		for (Row row : items.subList(rows, items.size())) rest += row.coins();
		shown.add(new Row(Kind.MORE, (items.size() - rows) + " more", 0, rest, '7'));
		return shown;
	}

	// gems + metals 1 decimal under 10, raw metal stays whole. no amount on a more row
	public static String amount(Row row) {
		if (row.kind() == Kind.MORE) return "";
		boolean decimal = row.kind() == Kind.GEM || row.kind() == Kind.METAL && Ladder.metal(row.name()) == null;
		if (decimal && Math.abs(row.count()) < 9.95) return Format.decimal(row.count());
		return Format.number(Math.round(row.count()));
	}
}
