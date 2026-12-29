package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideRun;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;


final class CalculatorTips {
	private static final int OUTLINE = 0xFFFFFFFF;
	private static final int OLD_MINE = 0x601D7A2A;
	private static final int OLD_CALL = 0x606A5D13;
	private static final int OLD_SKIP = 0x605E1C1C;
	private static final int OLD_INSET = 2;
	static final List<String> GAIN_TIP = List.of("§fGain over leaving", "§7What mining a shaft makes over leaving it", "§7and spawning the next one");
	static final List<String> FROM_TIP = List.of("§fMine from", "§7Mine it from this many Lapis looted:", "§7the first green cell", "§cSkip §7never green");
	static final List<String> CAMPFIRE_TIP = List.of("§fCampfire", "§7Place one from this many Lapis looted:", "§7the first green count", "§7Never never green");

	static final List<String> OPENS = List.of("Lapis only", "All corpses");

	private CalculatorTips() {
	}

	static List<String> fromTip(ShaftModel.Guide worth) {
		if (!worth.metal().opened()) return FROM_TIP;
		return List.of(FROM_TIP.getFirst(), "§7Mine it from this many Lapis looted:", "§7green from there on", "§eYour call §7it depends on the count", "§cSkip §7never green");
	}

	static List<String> opensTip(int all) {
		return all == 0 ? List.of("§fLapis only", "§7Umber and Tungsten stay closed")
				: List.of("§fAll corpses", "§7Umber and Tungsten too, in every shaft you mine:", "§7the Pristine they add, their loot and their key");
	}

	static List<String> lapisTip(ShaftModel.Guide worth, int k, String skip) {
		List<String> lines = new ArrayList<>(List.of("§f" + GuideText.lapis(k), "§7Mining it over leaving, with " + k + " Lapis looted", "§aGreen §7mine, §eyellow §7a small gain, " + skip + " §7skip",
				"§8Yellow from 0 up to " + GuideText.yellowUpTo(worth), "§8" + Format.percent(worth.lapisChance()[k]) + " of shafts have " + k + " Lapis"));
		double metal = worth.rows().getFirst().lapis().get(k).metal();
		if (metal > 0) lines.add(2, "§7and §f" + Format.decimal(metal) + " §7metal corpses, the average next to " + k + " Lapis");
		return lines;
	}

	static List<String> keyColumnTip(ShaftModel.Guide worth, String type) {
		return List.of("§f" + type + " key", "§7Looting it first: its loot and the Pristine", "§7it adds, minus the key", "§8Yellow from 0 up to " + Coins.format(worth.keyBand()));
	}

	static final class Row extends HoverFlow {
		record Edge(UIComponent cell, boolean right, boolean bottom) {
		}

		final List<Edge> edges = new ArrayList<>();

		Row(int height, boolean clicks) {
			super(Sizing.fill(100), Sizing.fixed(height), ROW);
			if (!clicks) cursorStyle(CursorStyle.NONE);
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
			for (Edge edge : edges) {
				UIComponent c = edge.cell();
				int right = c.x() + c.width();
				int bottom = c.y() + c.height();
				graphics.fill(c.x(), c.y(), right, c.y() + 1, OUTLINE);
				graphics.fill(c.x(), c.y() + 1, c.x() + 1, bottom, OUTLINE);
				if (edge.right()) graphics.fill(right - 1, c.y() + 1, right, bottom, OUTLINE);
				if (edge.bottom()) graphics.fill(c.x() + 1, bottom - 1, edge.right() ? right - 1 : right, bottom, OUTLINE);
			}
		}
	}

	static List<String> unsureTip(ShaftModel.Row row, int lapis, Unsure.Why why) {
		return List.of("§f" + row.gem().name() + ", " + GuideText.lapis(lapis), "§7" + why.text(System.currentTimeMillis()));
	}

	static Surface tile(Verdict.State state) {
		int colour = legacyColour(state);
		return (graphics, c) -> {
			int left = c.x() + OLD_INSET;
			int right = c.x() + c.width() - OLD_INSET;
			int bottom = c.y() + c.height() - 1;
			graphics.fill(left, c.y(), right, bottom, colour);
		};
	}

	static int legacyColour(Verdict.State state) {
		return switch (state) {
			case MINE -> OLD_MINE;
			case CLOSE -> OLD_CALL;
			case SKIP -> OLD_SKIP;
		};
	}

	static List<String> stateTip(ShaftModel.Guide worth, Verdict.State state) {
		String band = GuideText.yellowUpTo(worth);
		String keyBand = Coins.format(worth.keyBand());
		return switch (state) {
			case MINE -> List.of("§aMine", "§7Makes " + band + " or more over leaving", "§8Key corpses from " + keyBand);
			case CLOSE -> List.of("§eYour call", "§7Makes 0 up to " + band + " over leaving", "§8Key corpses up to " + keyBand, "§8Change it in Settings, Journal");
			case SKIP -> List.of("§cSkip", "§7Makes less than leaving");
		};
	}

	// null = the rows differ or there's no price, one answer for all goes in the side panel
	static String sameCampfire(ShaftModel.Guide worth) {
		if (worth.campfireCost() == null) return null;
		String same = null;
		for (ShaftModel.Row row : worth.rows()) {
			if (row.perFine() == null) continue;
			String text = GuideText.campfire(row, worth::band);
			if (same != null && !same.equals(text)) return null;
			same = text;
		}
		return same;
	}

	static Double keyGain(ShaftModel.Guide worth, ShaftModel.Row row, String type) {
		return worth.skips(row) ? worth.keyGainSkipped(type) : worth.keyGain(row, 0, type);
	}

	static List<String> gemTip(ShaftModel.Row row) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + row.gem().name());
		if (row.perFine() == null) {
			lines.add("§8No price for its gems yet");
			return lines;
		}
		lines.add("§7Fine at §6" + Coins.format(row.perFine()) + " §7(" + CoinBreakdown.sellName(Surveyor.MONEY.settings()) + ")");
		lines.add("§7Inside §f" + Coins.format(row.insidePerHour()) + " / h §7with no Lapis looted");
		lines.add("§8Gems and other drops, setup time counted");
		return lines;
	}

	static List<String> meterInLoot() {
		YourNumbers yours = Surveyor.GUIDE.numbers();
		if (yours == null) return List.of();
		double meter = GuideRun.meterInKeyLoot(yours.num(NumberId.KEY_LOOT).source(), Surveyor.MONEY.rules(), Surveyor.SETTINGS.get().calculator().keyLoot());
		return Math.round(meter) == 0 ? List.of() : List.of("§8With §6" + Coins.format(meter) + " §8from the RNG meter");
	}

	static List<String> keyTip(ShaftModel.Guide worth, ShaftModel.Row row, String type, boolean grey) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + type + " corpse in " + row.gem().name());
		lines.add("§7Loot §6+" + Coins.format(worth.keyLoot()));
		lines.addAll(meterInLoot());
		Double gain = worth.keyGain(row, 0, type);
		if (gain != null) lines.add("§7Pristine it adds §6+" + Coins.format(row.lapis().getFirst().pristine()));
		lines.add("§7Key §c-" + Coins.format(worth.keyCosts().get(type)));
		lines.add("");
		double skipped = worth.keyGainSkipped(type);
		if (gain != null) lines.add("§fGain " + GuideSide.gain(gain, worth.keyBand(), grey) + " §7if you mine the shaft");
		lines.add("§7Skipping it, no Pristine " + GuideSide.gain(skipped, worth.keyBand(), grey));
		lines.add("§8Same at any Lapis count");
		lines.add("§8Worth less the later you loot it");
		return lines;
	}

	static List<String> campfireTip(ShaftModel.Guide worth, ShaftModel.Row row, boolean grey) {
		List<String> lines = new ArrayList<>();
		lines.add("§fA campfire in " + row.gem().name());
		lines.add("§7Adds §f" + NumberId.CAMPFIRE.format(worth.campfire()) + " §7of mining, costs §c" + Coins.format(worth.campfireCost()));
		lines.add("§7Gain over leaving:");
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
			ShaftModel.Shaft shaft = row.lapis().get(k);
			lines.add("§7" + GuideText.lapis(k) + " " + GuideSide.gain(shaft.campfire(), worth.band(shaft), grey));
		}
		return lines;
	}
}
