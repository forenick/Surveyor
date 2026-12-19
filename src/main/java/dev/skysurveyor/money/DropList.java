package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.util.Format;

public record DropList(List<Row> items, List<Row> spent, int unpriced, boolean ironman, boolean noPrices, List<Source> sources,
		List<Row> notCounted) {
	public static final DropList NONE = new DropList(List.of(), List.of(), 0, false, false);
	public static final DropList NO_PRICES = new DropList(List.of(), List.of(), 0, false, true);
	public static final String CAMPFIRE = "Portable Campfire";
	public static final String OUTSIDE = "Outside shafts";

	public enum Kind {
		GEM, METAL, ITEM, SOURCE, MORE, SPENT
	}

	public record Row(Kind kind, String name, double count, double coins, char color) {
		Row times(double times) {
			return new Row(kind, name, count * times, coins * times, color);
		}
	}

	public record Source(Row row, List<Row> items) {
		public Source {
			items = List.copyOf(items);
		}
	}

	public DropList {
		items = List.copyOf(items);
		spent = List.copyOf(spent);
		sources = List.copyOf(sources);
		notCounted = List.copyOf(notCounted);
	}

	public DropList(List<Row> items, List<Row> spent, int unpriced, boolean ironman, boolean noPrices) {
		this(items, spent, unpriced, ironman, noPrices, List.of());
	}

	public DropList(List<Row> items, List<Row> spent, int unpriced, boolean ironman, boolean noPrices, List<Source> sources) {
		this(items, spent, unpriced, ironman, noPrices, sources, List.of());
	}

	private static final class Sum {
		Kind kind;
		final String name;
		final char color;
		double count;
		Double coins;

		Sum(Kind kind, String name, char color) {
			this.kind = kind;
			this.name = name;
			this.color = color;
		}

		Row row() {
			return new Row(kind, name, count, coins, color);
		}
	}

	public static DropList of(List<Line> shafts, List<Line> outside, boolean ironman, TextPatterns patterns) {
		return of(shafts, outside, List.of(), null, ironman, patterns);
	}

	static DropList of(List<Line> shafts, List<Line> outside, List<Spend.Line> paid, Double sold, boolean ironman, TextPatterns patterns) {
		Map<String, Sum> sums = new LinkedHashMap<>();
		Map<String, Sum> notCountedSums = new LinkedHashMap<>();
		Map<String, Map<String, Sum>> bySource = new LinkedHashMap<>();
		for (Line line : shafts) {
			if (!line.counted()) {
				add(notCountedSums, line, patterns);
				continue;
			}
			add(sums, line, patterns);
			if (line.part() != Part.KEYS && line.part() != Part.CAMPFIRES) {
				add(bySource.computeIfAbsent(line.part().displayName(), k -> new LinkedHashMap<>()), line, patterns);
			}
		}
		for (Line line : outside) {
			if (!line.counted()) {
				add(notCountedSums, line, patterns);
				continue;
			}
			add(sums, line, patterns);
			add(bySource.computeIfAbsent(OUTSIDE, k -> new LinkedHashMap<>()), line, patterns);
		}
		List<Row> items = new ArrayList<>();
		List<Row> spent = new ArrayList<>();
		int unpriced = 0;
		for (Sum sum : sums.values()) {
			if (sum.coins == null) {
				if (sum.kind != Kind.SPENT) unpriced++;
				continue;
			}
			Row row = sum.row();
			if (sum.kind != Kind.SPENT) items.add(row);
			else if (sum.coins != 0) spent.add(row);
		}
		for (Spend.Line line : paid) {
			if (line.coins() == null || line.coins() == 0) continue;
			String name = line.consumable().item();
			spent.add(new Row(Kind.SPENT, name, line.count(), line.coins(), ItemNames.current().color(name)));
		}
		Row sales = sold == null || sold == 0 ? null : new Row(Kind.SOURCE, CoinBreakdown.SALES, 0, sold, 'f');
		if (sales != null) (sold > 0 ? items : spent).add(sales);
		items.sort(BIGGEST);
		spent.sort(Comparator.comparing((Row r) -> r.name().equals(CAMPFIRE)).thenComparingDouble(Row::coins));
		List<Source> sources = new ArrayList<>();
		bySource.forEach((name, sourceSums) -> {
			List<Row> sourceItems = new ArrayList<>();
			double coins = 0;
			for (Sum sum : sourceSums.values()) {
				if (sum.coins == null) continue;
				sourceItems.add(sum.row());
				coins += sum.coins;
			}
			if (coins == 0) return;
			sourceItems.sort(BIGGEST);
			sources.add(new Source(new Row(Kind.SOURCE, name, 0, coins, 'f'), sourceItems));
		});
		if (sales != null && sold > 0) sources.add(new Source(sales, List.of()));
		sources.sort(Comparator.comparing(Source::row, BIGGEST));
		List<Row> notCounted = new ArrayList<>(notCountedSums.values().stream().map(Sum::row).toList());
		notCounted.sort(Comparator.comparing(Row::name));
		return new DropList(items, spent, unpriced, ironman, false, sources, notCounted);
	}

	public static final class Lines {
		private final List<Line> shafts = new ArrayList<>();
		private final List<Line> outside = new ArrayList<>();
		private final List<Spend.Line> paid = new ArrayList<>();
		private Double sold;
		private boolean any;
		private boolean priced;
		private boolean unpriced;

		public Lines shaft(ShaftValue value) {
			any = true;
			if (value != null) {
				priced = true;
				shafts.addAll(value.lines());
			} else {
				unpriced = true;
			}
			return this;
		}

		public Lines outside(List<Line> lines) {
			any = true;
			if (lines != null) {
				priced = true;
				outside.addAll(lines);
			} else {
				unpriced = true;
			}
			return this;
		}

		public Lines paid(List<Spend.Line> spent, Double sales) {
			any |= sales != null || spent.stream().anyMatch(line -> line.coins() != null);
			paid.addAll(spent);
			sold = MoneyStats.plus(sold, sales);
			return this;
		}

		public Lines plus(Lines other) {
			Lines sum = new Lines();
			sum.paid.addAll(paid);
			sum.paid.addAll(other.paid);
			sum.sold = MoneyStats.plus(sold, other.sold);
			sum.shafts.addAll(shafts);
			sum.shafts.addAll(other.shafts);
			sum.outside.addAll(outside);
			sum.outside.addAll(other.outside);
			sum.any = any || other.any;
			sum.priced = priced || other.priced;
			sum.unpriced = unpriced || other.unpriced;
			return sum;
		}

		public Lines summed() {
			Lines sum = new Lines();
			sum.paid.addAll(paid);
			sum.sold = sold;
			sum.shafts.addAll(sum(shafts));
			sum.outside.addAll(sum(outside));
			sum.any = any;
			sum.priced = priced;
			sum.unpriced = unpriced;
			return sum;
		}

		public DropList list(boolean ironman, TextPatterns patterns) {
			if (!any) return NONE;
			DropList list = of(shafts, outside, paid, sold, ironman, patterns);
			if (priced || !unpriced) return list;
			return new DropList(list.items, list.spent, list.unpriced, ironman, true, list.sources, list.notCounted);
		}
	}

	static List<Line> sum(List<Line> lines) {
		Map<String, Line> sums = new LinkedHashMap<>();
		for (Line line : lines) {
			sums.merge(line.part() + ":" + line.item() + ":" + line.counted(), line, (a, b) -> new Line(a.part(), a.item(), a.count() + b.count(),
					MoneyStats.plus(a.coins(), b.coins()), a.counted()));
		}
		return List.copyOf(sums.values());
	}

	private static final Comparator<Row> BIGGEST = Comparator.comparingDouble((Row r) -> -r.coins()).thenComparing(Row::name);

	private static void add(Map<String, Sum> sums, Line line, TextPatterns patterns) {
		Kind kind;
		String name;
		double count = line.count();
		String mined = ShaftValue.minedGemName(line);
		Matcher gem = mined != null ? null : patterns.match("gem.item", line.item());
		if (line.part() == Part.KEYS || line.part() == Part.CAMPFIRES) {
			kind = Kind.SPENT;
			name = line.item();
		} else if (mined != null || gem != null) {
			kind = Kind.GEM;
			name = GemYield.fineName(mined != null ? mined : gem.group("gem"));
			count = mined != null ? ShaftValue.minedFine(line) : count / GemYield.countPerFine(gem.group("quality"));
		} else {
			kind = line.part() == Part.MINED_METAL ? Kind.METAL : Kind.ITEM;
			name = line.item();
		}
		char color = ItemNames.current().color(name);
		String key = (kind == Kind.METAL ? Kind.ITEM : kind) + ":" + name;
		Sum sum = sums.get(key);
		if (sum == null) sums.put(key, sum = new Sum(kind, name, color));
		if (kind == Kind.METAL) sum.kind = Kind.METAL;
		sum.count += count;
		sum.coins = MoneyStats.plus(sum.coins, line.coins());
	}

	public List<Source> shownSources(int rows) {
		return fold(sources, rows, s -> s.row().coins(), more -> new Source(more, List.of()));
	}

	private static <T> List<T> fold(List<T> all, int rows, ToDoubleFunction<T> coins, Function<Row, T> wrap) {
		if (rows <= 0 || all.size() <= rows + 1) return all;
		List<T> shown = new ArrayList<>(all.subList(0, rows));
		double rest = 0;
		for (T t : all.subList(rows, all.size())) rest += coins.applyAsDouble(t);
		shown.add(wrap.apply(new Row(Kind.MORE, all.size() - rows + " more", 0, rest, '7')));
		return shown;
	}

	public DropList times(double times) {
		return new DropList(times(items, times), times(spent, times), unpriced, ironman, noPrices,
				sources.stream().map(s -> new Source(s.row().times(times), times(s.items(), times))).toList(), times(notCounted, times));
	}

	private static List<Row> times(List<Row> rows, double times) {
		return rows.stream().map(row -> row.times(times)).toList();
	}

	public boolean isEmpty() {
		return items.isEmpty() && spent.isEmpty() && unpriced == 0 && notCounted.isEmpty();
	}

	public double total() {
		double total = 0;
		for (Row row : items) total += row.coins();
		for (Row row : spent) total += row.coins();
		return total;
	}

	public List<Row> shown(int rows) {
		return fold(items, rows, Row::coins, more -> more);
	}

	public static String amount(Row row) {
		if (row.kind() == Kind.MORE || row.kind() == Kind.SOURCE) return "";
		boolean decimal = row.kind() == Kind.GEM || row.kind() == Kind.METAL && Ladder.metal(row.name()) == null;
		if (decimal && row.count() != 0 && Math.abs(row.count()) < 0.05) return "<0.1";
		if (decimal && Math.abs(row.count()) < 9.95) return Format.decimal(row.count());
		return Format.number(Math.round(row.count()));
	}
}
