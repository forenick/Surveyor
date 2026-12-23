package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.Valued;

import static dev.skysurveyor.screen.ScreenParts.label;

final class ProgressionCells {
	static final int PAD = 6;
	static final int ICON = 16;
	static final int ICON_GAP = 4;
	static final int ROW_PAD = 2;
	static final int LINE = 0x1CFFFFFF;
	static final int BUTTON_PAD = 12;
	static final int BUTTON_GAP = 4;
	static final String PERK_ICON = "Heart of the Mountain perk";
	static final String BLOCKED = "Can't be valued";

	private ProgressionCells() {
	}

	static String costText(UseRow u) {
		return ProgressionText.GOLD + (u.cost() == 0 ? "Free" : ProgressionText.two(u.cost()));
	}

	static String then(PlanStep step) {
		return ProgressionText.GOLD + ProgressionText.price(step.then());
	}

	static String perkAdds(PerkRow p) {
		return p.empty() ? ProgressionText.NONE : ProgressionText.gain(p.valued().gain()) + (p.why() == null ? "" : "§7?");
	}

	static String perkPer(PerkRow p) {
		return p.empty() || p.valued().gain() <= 0 ? ProgressionText.NONE : ProgressionText.GAIN + "+" + ProgressionText.two(p.perMillion());
	}

	static String adds(Row r) {
		return ProgressionText.gain(r.valued().gain()) + (r.why() == null ? "" : "§7?");
	}

	static Double payback(Valued v) {
		return v.payback() == null || v.payback() == 0 ? null : v.payback();
	}

	static LabelComponent cell(String text, int width) {
		LabelComponent l = label(text);
		l.horizontalSizing(Sizing.fixed(width));
		l.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		return l;
	}

	static Boolean hotm(Row r) {
		Gear gear = Surveyor.PROGRESSION.gear();
		return gear == null ? null : gear.hotm(r.hotm());
	}

	static String title(Row r) {
		return r.isBundle() ? "§f" + Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1) + " §7" + r.name() : "§f" + r.name() + " §7" + r.where();
	}

	static String statLine(Valued v, int room, Font font) {
		List<ProgressionText.Gives> gives = new ArrayList<>();
		for (ProgressionText.Gives g : ProgressionText.gives(v)) {
			if (g.points() != 0) gives.add(g);
		}
		for (ProgressionText.Extra x : ProgressionText.extras(v)) {
			int at = -1;
			for (int i = 0; i < gives.size(); i++) {
				if (gives.get(i).stat().equals(x.stat())) at = i;
			}
			if (at < 0) gives.add(new ProgressionText.Gives(x.stat(), x.points(), 0, null));
			else gives.set(at, new ProgressionText.Gives(x.stat(), gives.get(at).points() + x.points(), gives.get(at).gain(), gives.get(at).pointPrice()));
		}
		return statLine(gives, room, font);
	}

	static String statLine(List<ProgressionText.Gives> gives, int room, Font font) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < gives.size(); i++) {
			ProgressionText.Gives g = gives.get(i);
			String next = (i == 0 ? "" : ProgressionText.statColour(gives.get(i - 1).stat()) + ", ") + ProgressionText.stat(g.stat(), g.points());
			int left = gives.size() - i - 1;
			String more = left > 0 ? ProgressionText.statColour(g.stat()) + ", §f" + left + " more" : "";
			if (font.width(out + next + more) > room) {
				int rest = gives.size() - i;
				String tail = (i == 0 ? "§f" : ProgressionText.statColour(gives.get(i - 1).stat()) + ", §f") + rest + " more";
				return out + tail;
			}
			out.append(next);
		}
		return out.toString();
	}

	static List<ProgressionText.Gives> perkGives(PerkRow p) {
		java.util.Map<String, Double> points = new java.util.LinkedHashMap<>();
		p.shown().forEach((key, x) -> points.merge(dev.skysurveyor.progression.Upgrades.name(key), x, Double::sum));
		List<ProgressionText.Gives> out = new ArrayList<>();
		points.forEach((stat, x) -> {
			double gain = 0;
			for (Valued.StatPart part : p.valued().parts()) {
				if (part.stat().equals(stat)) gain = part.gain();
			}
			out.add(new ProgressionText.Gives(stat, x, gain, null));
		});
		return out;
	}
}
