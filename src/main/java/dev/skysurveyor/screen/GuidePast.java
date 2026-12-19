package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.calc.PastShafts;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

final class GuidePast {
	private static final int ROW = 14;
	private static final int PAD = 5;
	private static final int PAD_END = 7;
	private static final double OFF = 0.10;

	private enum Kind {
		SHAFT("Shaft", 120), WHEN("When", 80), LOOTED("Corpses looted", 80), LIST("List said", 75), MADE("You made", 75), OFF("Off by", 55);

		final String title;
		final int wide;

		Kind(String title, int wide) {
			this.title = title;
			this.wide = wide;
		}

		boolean left() {
			return this == SHAFT || this == WHEN;
		}
	}

	private final List<PastShafts.Line> lines;
	private final Map<Kind, Integer> cols = new EnumMap<>(Kind.class);
	private final List<Kind> dropped = new ArrayList<>();

	GuidePast(PastShafts.Check check, int width) {
		lines = check.lines();
		for (Kind kind : Kind.values()) {
			int widest = font().width(kind.title);
			for (PastShafts.Line line : lines) widest = Math.max(widest, font().width(text(kind, line)));
			cols.put(kind, widest + PAD + PAD_END);
		}
		for (Kind kind : List.of(Kind.WHEN, Kind.LOOTED)) {
			if (total() > width) {
				cols.remove(kind);
				dropped.add(kind);
			}
		}
		int spare = Math.max(0, width - total());
		int wanted = Math.max(1, cols.entrySet().stream().mapToInt(col -> missing(col.getKey(), col.getValue())).sum());
		cols.replaceAll((kind, least) -> least + missing(kind, least) * Math.min(spare, wanted) / wanted);
	}

	private static int missing(Kind kind, int least) {
		return Math.max(0, kind.wide - least);
	}

	private int total() {
		return cols.values().stream().mapToInt(Integer::intValue).sum();
	}

	boolean isEmpty() {
		return lines.isEmpty();
	}

	FlowLayout heading() {
		FlowLayout titles = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(GuideTable.TITLES));
		cols.forEach((kind, width) -> {
			FlowLayout title = cell(kind, width, GuideTable.TITLES, "§7" + kind.title);
			List<String> tip = tip(kind);
			if (!tip.isEmpty()) ScreenParts.tip(title, tip);
			titles.child(title);
		});
		return GuideTable.heading(titles);
	}

	void rows(FlowLayout page) {
		for (int i = 0; i < lines.size(); i++) {
			PastShafts.Line line = lines.get(i);
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
			if (i % 2 == 1) row.surface(Surface.flat(GuideTable.STRIPE));
			cols.forEach((kind, width) -> row.child(cell(kind, width, ROW, text(kind, line))));
			if (!dropped.isEmpty()) ScreenParts.tip(row, dropped.stream().map(kind -> "§7" + kind.title + " " + text(kind, line)).toList());
			page.child(row);
		}
	}

	private static FlowLayout cell(Kind kind, int width, int height, String text) {
		FlowLayout cell = GuideTable.cell(width, height, kind.left(), kind.left() ? PAD : PAD_END);
		cell.child(label(text));
		return cell;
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
			case OFF -> (Math.abs(line.off()) > OFF ? "§e" : "§7") + (line.off() >= 0 ? "+" : "-") + Format.percent(Math.abs(line.off()));
		};
	}

	private static List<String> tip(Kind kind) {
		return switch (kind) {
			case SHAFT -> List.of("§fShaft", "§7Your newest " + PastShafts.NEWEST + " mined shafts,", "§7ones with a campfire left out");
			case LIST -> List.of("§fList said", "§7What the list says now for that layout", "§7and that many corpses looted");
			case MADE -> List.of("§fYou made", "§7Gems and other drops at today's prices,", "§7corpse loot left out");
			case OFF -> List.of("§fOff by", "§7What you made against the list", "§eYellow §7more than " + Format.percent(OFF) + " off",
					"§8Your numbers come from the newest of these,", "§8so on average they match");
			default -> List.of();
		};
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
