package dev.skysurveyor.screen;

import java.util.List;

import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.calc.PastShafts;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.GemYield;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// Past shafts on the Calculator page
final class CalculatorPast {
	private static final List<ListTable.Column> COLUMNS = List.of(column(GuidePast.Kind.SHAFT, "Shaft", 15, 0), column(GuidePast.Kind.WHEN, "When", 10, 2),
			column(GuidePast.Kind.LOOTED, "Corpses", 10, 1), column(GuidePast.Kind.LIST, "List said", 10, 0), column(GuidePast.Kind.MADE, "You made", 10, 0),
			column(GuidePast.Kind.OFF, "Off by", 10, 0));

	private final List<PastShafts.Line> lines;
	private final ItemIcons icons;
	private final Metrics look;
	private final ListTable.Fit fit;
	private final ListTable table;

	CalculatorPast(Font font, Metrics look, List<PastShafts.Line> lines, ItemIcons icons, int room) {
		this.lines = lines;
		this.icons = icons;
		this.look = look;
		int[] content = new int[COLUMNS.size()];
		for (PastShafts.Line line : lines) {
			for (int i = 0; i < content.length; i++) content[i] = Math.max(content[i], font.width(text(COLUMNS.get(i), line)) + (i == 0 ? ItemSprite.SIZE + ListTable.PART_GAP : 0));
		}
		fit = ListTable.fit(font, look, COLUMNS, content, room);
		table = new ListTable(look, fit);
	}

	private static ListTable.Column column(GuidePast.Kind kind, String title, int weight, int drop) {
		return new ListTable.Column(kind.name(), title, kind != GuidePast.Kind.SHAFT, weight, drop);
	}

	private static GuidePast.Kind kind(ListTable.Column column) {
		return GuidePast.Kind.valueOf(column.key());
	}

	private static String text(ListTable.Column column, PastShafts.Line line) {
		return GuidePast.text(kind(column), line);
	}

	FlowLayout titles() {
		FlowLayout titles = table.titles();
		for (int i = 0; i < fit.columns().size(); i++) {
			List<String> tip = GuidePast.tip(kind(fit.columns().get(i)));
			if (!tip.isEmpty()) tip(titles.children().get(i), tip);
		}
		return titles;
	}

	void rows(FlowLayout into) {
		List<ListTable.Column> dropped = COLUMNS.stream().filter(column -> !fit.columns().contains(column)).toList();
		for (PastShafts.Line line : lines) {
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.row()));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.surface(Parts.ROW);
			for (ListTable.Column column : fit.columns()) {
				String text = text(column, line);
				String gem = ShaftNames.defaults().name(line.entry().shaftType());
				row.child(kind(column) == GuidePast.Kind.SHAFT ? table.cell(column, UIComponents.item(icons.stack(GemYield.fineName(gem))), label(text)) : table.text(column, text));
			}
			if (!dropped.isEmpty()) tip(row, dropped.stream().map(column -> "§7" + column.title() + " " + text(column, line)).toList());
			into.child(row);
		}
	}
}
