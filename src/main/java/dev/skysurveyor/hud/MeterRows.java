package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.money.MeterAdvice;
import dev.skysurveyor.money.MeterView;
import dev.skysurveyor.money.RngMeter;
import dev.skysurveyor.util.Format;

final class MeterRows {
	// room for +27,500 next to the XP, so the box keeps its width when that shows
	private static final int WIDTH = 120;

	private MeterRows() {
	}

	static List<HudRow> of(MeterView view) {
		List<HudRow> rows = new ArrayList<>();
		if (view == null) return rows;
		RngMeter meter = view.meter();
		Double share = meter.share();
		if (share == null) {
			rows.add(row("§7" + (meter.item() == null ? "Pick a drop on your RNG meter" : "Open your RNG meter"), ""));
			return rows;
		}
		boolean off = Boolean.FALSE.equals(meter.selected());
		String color = share >= 1 ? "a" : off ? "7" : "d";
		rows.add(row((off ? "§7" : "§d") + meter.item(), off ? "§8off" : ""));
		rows.add(row("§f" + Format.number(Math.round(meter.stored())) + "§7/" + HudFormat.format(HudValue.Kind.INTEGER, 1, meter.need()),
				view.gain() != null ? gain(view.gain()) : (share >= 1 ? "§a" : "§f") + percent(share)));
		rows.add(new HudRow(null, new HudGraph.Bar(share, HudColor.argb(color), view.mark(), WIDTH)));
		if (view.advice() != null) rows.add(row("§d" + (view.advice() == MeterAdvice.PICK ? "Pick it now" : "Take it off now"), ""));
		if (share < 1) {
			left(rows, meter, CorpseType.LAPIS, "Lapis §7left");
			left(rows, meter, CorpseType.UMBER, "keys");
			left(rows, meter, CorpseType.VANGUARD, "Vanguards");
		}
		if (view.chance() != null) {
			String name = meter.item().substring(meter.item().lastIndexOf(' ') + 1);
			rows.add(row("§7" + name + " chance", "§f" + (view.chance() >= 1 ? "100%" : percent(view.chance()))));
		} else if (view.inHere() != null) {
			rows.add(row("§7In here", view.inHere() > 0 ? gain(view.inHere()) : "§8all looted"));
		}
		return rows;
	}

	private static void left(List<HudRow> rows, RngMeter meter, CorpseType type, String name) {
		double each = meter.each(type.label());
		if (each <= 0) return;
		String or = type == CorpseType.LAPIS ? "" : "§7or ";
		rows.add(row(or + CorpseType.color(type.label()) + name, "§f" + Format.number((long) Math.ceil((meter.need() - meter.stored()) / each))));
	}

	static String text(MeterView view) {
		Double share = view == null ? null : view.meter().share();
		return share == null ? HudFormat.MISSING : percent(share);
	}

	// rounded down, 100% means it's really full
	private static String percent(double share) {
		return String.format(Locale.ROOT, "%.1f%%", Math.floor(share * 1000) / 10);
	}

	private static String gain(double xp) {
		return "§a+" + Format.number(Math.round(xp));
	}

	private static HudRow row(String left, String right) {
		return HudRow.columns(left, right, false);
	}
}
