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
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// Past shafts on the Calculator page
final class CalculatorPast {
	private static final double FAR_OFF = 0.10;

	private enum Kind {
		SHAFT, WHEN, LOOTED, LIST, MADE, OFF
	}

	private static final List<ListTable.Column> COLUMNS = List.of(column(Kind.SHAFT, "Shaft", 15, 0), column(Kind.WHEN, "When", 10, 2),
			column(Kind.LOOTED, "Corpses", 10, 1), column(Kind.LIST, "List said", 10, 0), column(Kind.MADE, "You made", 10, 0),
			column(Kind.OFF, "Off by", 10, 0));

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

	private static ListTable.Column column(Kind kind, String title, int weight, int drop) {
		return new ListTable.Column(kind.name(), title, kind != Kind.SHAFT, weight, drop);
	}

	private static Kind kind(ListTable.Column column) {
		return Kind.valueOf(column.key());
	}

	private static String text(ListTable.Column column, PastShafts.Line line) {
		return text(kind(column), line);
	}

	private static String text(Kind kind, PastShafts.Line line) {
		return switch (kind) {
			case SHAFT -> {
				ShaftNames names = ShaftNames.defaults();
				String id = line.entry().shaftId();
				yield names.colorCode(line.entry().shaftType()) + (id == null ? "Mineshaft" : names.shaftName(id));
			}
			case WHEN -> "§7" + Format.ago(System.currentTimeMillis() - line.entry().enteredAt());
			case LOOTED -> "§f" + line.looted();
			case LIST -> "§f" + Coins.format(line.predicted());
			case MADE -> "§6" + Coins.format(line.made());
			case OFF -> (Math.abs(line.off()) > FAR_OFF ? "§e" : "§7") + (line.off() >= 0 ? "+" : "-") + Format.percent(Math.abs(line.off()));
		};
	}

	private static List<String> tipOf(Kind kind) {
		return switch (kind) {
			case SHAFT -> List.of("§fShaft", "§7Your newest " + PastShafts.NEWEST + " mined shafts,", "§7ones with a campfire left out");
			case LIST -> List.of("§fList said", "§7What the list says now for that layout", "§7and that many corpses looted");
			case MADE -> List.of("§fYou made", "§7Gems and other drops at today's prices,", "§7corpse loot left out");
			case OFF -> List.of("§fOff by", "§7What you made against the list", "§eYellow §7more than " + Format.percent(FAR_OFF) + " off",
					"§8Your numbers come from the newest of these,", "§8so on average they match");
			default -> List.of();
		};
	}

	FlowLayout titles() {
		FlowLayout titles = table.titles();
		for (int i = 0; i < fit.columns().size(); i++) {
			List<String> tip = tipOf(kind(fit.columns().get(i)));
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
				row.child(kind(column) == Kind.SHAFT ? table.cell(column, UIComponents.item(icons.stack(GemYield.fineName(gem))), label(text)) : table.text(column, text));
			}
			if (!dropped.isEmpty()) tip(row, dropped.stream().map(column -> "§7" + column.title() + " " + text(column, line)).toList());
			into.child(row);
		}
	}
}
