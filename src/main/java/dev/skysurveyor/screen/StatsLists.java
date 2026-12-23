package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.CoinBreakdown.Source;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.JournalSettings.ChartType;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

// the two lists of Stats: a chart, and bars for where the coins came from or which shafts were seen
record StatsLists(PageHost host, Metrics look, JournalData.Stats range, JournalData.Money money, boolean allTime, int room) {
	private static final int GOLD_BAR = 0xFFE09600;
	private static final int GREY_BAR = 0xFFB4B4B4;
	private static final int AVERAGE = 0x90FFFFFF;
	private static final int EARNED = 0xFFFFAA00;
	private static final int SPENT = 0xFFFF5555;
	private static final int SEEN = 0xFF8A8A8A;
	private static final int BAR = 5;
	private static final int GAP = 10;
	private static final int ROW = 16;
	private static final double LONGEST = 0.65; // of the room beside the text, only a display choice
	private static final ListTable.Column SHAFT = new ListTable.Column("shaft", "Shaft", false, 1, 0);
	private static final ListTable.Column SHARE = new ListTable.Column("seen", "Seen", false, 3, 0);

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	private int plot(int wide) {
		return look.wide() ? wide : look.folds() ? 42 : 64;
	}

	private FlowLayout chart(StatsBars chart, int plot) {
		return BarChart.of(font(), chart.bars(), chart.look(), room, new BarChart.Size(plot, true), host::openSession);
	}

	private StatsBars.Style style(int colour) {
		return new StatsBars.Style(ChartType.BARS, colour, 0, AVERAGE, allTime ? "all-time avg" : "avg");
	}

	private static FlowLayout title(String text, String average, StatsBars chart) {
		FlowLayout title = Parts.section(text, average == null ? "" : "§7average §f" + average);
		if (average != null && !chart.bars().isEmpty()) ScreenParts.withTips(title, TooltipLines.of(chart.averageTip()));
		return title;
	}

	List<UIComponent> coins() {
		StatsBars chart = StatsBars.coins(range.stats().oldestFirst(), money, style(GOLD_BAR));
		List<UIComponent> rows = new ArrayList<>(List.of(title("Coins / h per session", money.perHour() == null ? null : Coins.format(money.perHour()), chart), chart(chart, plot(160))));
		if (money.money().total() == null) return rows;
		List<Source> sources = CoinBreakdown.sources(money.money(), host.screen().height - 10).stream()
				.sorted(Comparator.comparingInt(StatsLists::kind).thenComparing(s -> s.coins() == null ? 0 : -Math.abs(s.coins()))).toList();
		if (sources.isEmpty()) return rows;
		rows.add(Parts.section("Coins from"));
		List<String> values = sources.stream().map(s -> s.coins() == null ? CoinBreakdown.noPrice(money.money().ironman()) : CoinBreakdown.coins(s.coins())).toList();
		int names = sources.stream().mapToInt(s -> font().width(s.name())).max().orElse(0);
		int numbers = values.stream().mapToInt(font()::width).max().orElse(0);
		double most = sources.stream().mapToDouble(StatsLists::size).max().orElse(0);
		int longest = (int) ((room - names - numbers - 2 * GAP) * LONGEST);
		for (int i = 0; i < sources.size(); i++) {
			Source source = sources.get(i);
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.line()));
			row.verticalAlignment(VerticalAlignment.CENTER);
			LabelComponent name = label("§f" + source.name());
			name.horizontalSizing(Sizing.fixed(names + GAP));
			row.child(name);
			if (size(source) > 0) row.child(bar(size(source) / most, longest, source.coins() < 0 ? SPENT : EARNED));
			row.child(Parts.space()).child(label(Parts.readable(values.get(i))));
			rows.add(ScreenParts.withTips(row, TooltipLines.of(source.tooltip())));
		}
		return rows;
	}

	// what was earned, then what has no price, then what was spent
	private static int kind(Source source) {
		return source.coins() == null ? 1 : source.coins() < 0 ? 2 : 0;
	}

	private static double size(Source source) {
		return source.coins() == null ? 0 : Math.abs(source.coins());
	}

	private static BoxComponent bar(double part, int longest, int colour) {
		return UIComponents.box(Sizing.fixed(Math.max(1, (int) Math.round(part * longest))), Sizing.fixed(BAR)).fill(true).color(Color.ofArgb(colour));
	}

	List<UIComponent> shafts(ItemIcons icons) {
		Long average = range.stats().averageSearchMillis();
		StatsBars chart = StatsBars.spawn(range.stats().oldestFirst(), average, style(GREY_BAR));
		List<UIComponent> rows = new ArrayList<>(List.of(title("Spawn time per session", average == null ? null : Format.duration(average), chart), chart(chart, plot(96))));
		Map<String, Map<String, Integer>> types = range.stats().types();
		if (types.isEmpty()) return rows;
		ShaftNames names = ShaftNames.defaults();
		int typed = range.stats().typedShafts();
		int most = types.values().stream().mapToInt(StatsText::total).max().orElse(1);
		int widest = types.keySet().stream().mapToInt(type -> font().width(names.name(type))).max().orElse(0);
		int share = font().width("100%") + ListTable.PART_GAP;
		ListTable table = new ListTable(look, ListTable.fit(font(), look, List.of(SHAFT, SHARE), new int[] {ItemSprite.SIZE + ListTable.PART_GAP + widest, 2 * share}, room));
		rows.add(table.titles());
		int longest = (int) ((table.width(SHARE) - 2 * look.cellPad() - share) * LONGEST);
		types.forEach((type, variants) -> {
			int seen = StatsText.total(variants);
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.surface(Parts.ROW);
			row.child(table.cell(SHAFT, UIComponents.item(icons.stack(ShaftList.icon(names.name(type)))), label(names.colorCode(type) + names.name(type))));
			LabelComponent percent = label("§f" + Math.round(100.0 * seen / typed) + "%");
			percent.horizontalSizing(Sizing.fixed(share));
			row.child(table.cell(SHARE, percent, bar(seen / (double) most, longest, SEEN)));
			ScreenParts.tip(row, StatsText.seen(type, variants, names));
			rows.add(row);
		});
		rows.getLast().margins(Insets.bottom(look.pad()));
		return rows;
	}
}
