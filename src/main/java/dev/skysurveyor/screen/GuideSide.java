package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FiestaText;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.PastShafts;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class GuideSide {
	static final int ROW = 13;
	static final int PAD = 6;
	static final int DIVIDER = 9;
	private static final int LAYOUT_GAP = 6;
	private static final int TITLES = 11;
	private static final int LINE = 0x24FFFFFF;
	private static final int TIP_WIDTH = 220;
	static final String NO_PRICE = "§7No price for its gems yet";

	record Tile(String name, String value, List<String> tip) {
	}

	private final YourNumbers yours;
	private final ShaftModel.Guide worth;
	private final boolean grey;
	private final GuideBoxes boxes;
	private final Metrics look;
	private final ShaftNames names = ShaftNames.defaults();

	GuideSide(YourNumbers yours, ShaftModel.Guide worth, boolean grey, GuideBoxes boxes, Metrics look) {
		this.yours = yours;
		this.worth = worth;
		this.grey = grey;
		this.boxes = boxes;
		this.look = look;
	}

	static FlowLayout row(Tile t, Runnable click) {
		FlowLayout row = click == null ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW))
				: new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label("§7" + t.name()));
		row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		row.child(label(t.value()));
		tip(row, t.tip());
		if (click != null) clickable(row, "guide row", click);
		return row;
	}

	private FlowLayout row(String name, String value, List<String> tip) {
		return line(new Tile(name, value, tip), null);
	}

	private FlowLayout line(Tile t, Runnable click) {
		FlowLayout row = row(t, click);
		row.verticalSizing(Sizing.fixed(look.line()));
		return row;
	}

	static FlowLayout divider() {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
		line.surface((graphics, c) -> graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), LINE));
		line.margins(Insets.vertical(DIVIDER / 2));
		return line;
	}

	// without a click the last row is only a number
	List<FlowLayout> now(Runnable toPast) {
		List<FlowLayout> rows = new ArrayList<>();
		for (Tile tile : tiles()) rows.add(line(tile, null));
		Tile past = past(toPast != null);
		if (past != null) rows.add(line(past, toPast));
		return rows;
	}

	FlowLayout mineFrom() {
		FlowLayout list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		list.child(Parts.section("Mine from"));
		for (ShaftModel.Row row : worth.rows()) {
			list.child(row(names.colorCode(row.gem().code()) + row.gem().name(),
					row.perFine() == null ? "§8no price" : grey ? CalculatorParts.DASH : GuideText.mineFrom(row), List.of()));
		}
		return list;
	}

	void shaft(FlowLayout body, ShaftModel.Row row, boolean campfire) {
		String code = row.gem().code();
		body.child(Parts.section("This shaft"));
		if (!Surveyor.GUIDE.cachedMeasured().contains(code)) {
			FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.line()));
			line.verticalAlignment(VerticalAlignment.CENTER);
			line.child(label("§7Not measured yet"));
			tip(line, List.of("§fNot measured yet", "§7No mined " + row.gem().name() + " shaft yet, so its row", "§7is worked out from your other shafts"));
			body.child(line);
		}
		body.child(row("Your spawns", "§f" + Format.percent(row.chance()), List.of("§fYour spawns", "§7How many of the shafts you spawn are " + row.gem().name())));
		body.child(row("Ticks a block", "§f" + NumberId.TICKS_4000.format(row.ticks()) + ", " + NumberId.TICKS_4000.format(row.boostTicks()) + "§7 in boost",
				List.of("§fTicks a block", "§7From " + YourNumbers.ticksOf(row.gem().strength()).displayName() + " and " + NumberId.BOOST_TICKS.displayName() + ",",
						"§7under Your numbers")));
		if (!campfire && row.perFine() != null && worth.campfireCost() != null && CalculatorTips.sameCampfire(worth) == null) {
			body.child(row("Campfire", grey ? CalculatorParts.DASH : GuideText.campfire(row, worth::band), CalculatorTips.campfireTip(worth, row, grey)));
		}
	}

	void keys(FlowLayout body, ShaftModel.Row row) {
		for (CorpseType key : CorpseType.KEY_LOOT) {
			Double gain = CalculatorTips.keyGain(worth, row, key.label());
			if (gain != null) body.child(row(key.label() + " corpse", grey ? CalculatorParts.DASH : gain(gain, worth.keyBand(), gain < 0), CalculatorTips.keyTip(worth, row, key.label(), grey)));
		}
	}

	static String gain(double gain, double band, boolean grey) {
		return (grey ? GuideText.GREY : GuideText.colour(gain, band)) + Coins.signed(gain);
	}

	void sum(FlowLayout body, ShaftModel.Row row, int k) {
		ShaftModel.Shaft shaft = row.lapis().get(k);
		body.child(row("Gems", "§6+" + Coins.format(shaft.gems()), List.of("§fGems",
				"§f" + Math.round(shaft.fine()) + " Fine §7at §6" + Coins.format(row.perFine()) + " §7(" + CoinBreakdown.sellName(Surveyor.MONEY.settings()) + ")",
				"§f" + NumberId.FREEZE.format(shaft.seconds()) + (shaft.seconds() < worth.freeze() - 1 ? " §7inside on average, a route ends before you freeze"
						: " §7inside until you freeze"))));
		body.child(row("Other drops", "§6+" + Coins.format(shaft.other()), List.of("§fOther drops", "§f" + NumberId.OTHER.format(yours.get(NumberId.OTHER)) + " §7a minute for §f" + NumberId.FREEZE.format(shaft.seconds()))));
		body.child(row("Leaving instead", "§c-" + Coins.format(shaft.away() * worth.leaving()), List.of("§fLeaving instead",
				"§f" + NumberId.FREEZE.format(shaft.away()) + " §7with the way back, at §f" + Coins.format(worth.perHour(worth.leaving())) + " / h",
				"§8That is your Best loop: green and yellow ones mined")));
	}

	Unsure.Why why(ShaftModel.Row row, int k) {
		return grey ? null : Surveyor.GUIDE.unsure().of(row.gem().code(), k);
	}

	List<String> gainTip(ShaftModel.Row row, int k) {
		ShaftModel.Shaft shaft = row.lapis().get(k);
		List<String> lines = new ArrayList<>(List.of("§fGain over leaving"));
		List<GameData.Layout> layouts = layoutsOf(row);
		if (layouts.size() > 1) {
			for (GameData.Layout layout : layouts) {
				ShaftModel.Shaft own = worth.layouts().get(layout.id()).lapis().get(k);
				lines.add("§7" + Layouts.name(names, layout) + " " + gain(own.gain(), worth.band(own), grey));
			}
		}
		if (k < ShaftModel.MAX_LAPIS) lines.add("§8One more Lapis " + Coins.signed(row.lapis().get(k + 1).gain() - shaft.gain()));
		Unsure.Why why = why(row, k);
		if (why != null) lines.add("§7" + why.text(System.currentTimeMillis()));
		return lines;
	}

	private List<GameData.Layout> layoutsOf(ShaftModel.Row row) {
		return GameData.defaults().layoutsOf(row.gem().code()).stream().filter(l -> worth.layouts().containsKey(l.id()) && yours.layouts().containsKey(l.id())).toList();
	}

	void layouts(FlowLayout body, ShaftModel.Row row) {
		List<GameData.Layout> layouts = layoutsOf(row);
		if (layouts.isEmpty()) return;
		Font font = Minecraft.getInstance().font;
		body.child(Parts.section("Layouts"));
		int first = Math.max(GuideBoxes.least("88.8%"), font.width("Efficiency"));
		int second = Math.max(GuideBoxes.least("88,888"), font.width("Route blocks"));
		FlowLayout titles = line(TITLES);
		titles.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		titles.child(title("Efficiency", first, List.of("§fEfficiency", "§7Your Efficiency in each shaft layout: some have", "§7their gems closer together than others",
				"§8Click one to type your own")));
		titles.child(title("Route blocks", second, List.of("§fRoute blocks", "§7Gem blocks you break yourself until a layout's", "§7route is done. You leave then, even with cold left",
				"§80 = no route, you mine until you freeze", "§8Click one to type your own")));
		body.child(titles);
		for (GameData.Layout layout : layouts) {
			YourNumbers.LayoutNum mine = yours.layouts().get(layout.id());
			String name = Layouts.crystalGroup(layout) ? "Crystal" : Layouts.name(names, layout);
			FlowLayout line = line(GuideBoxes.HEIGHT + 2);
			line.child(label("§f" + name));
			line.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			line.child(box(new GuideBoxes.Spot(Layouts.typedKey(layout), NumberId.EFFICIENCY::parse, NumberId.EFFICIENCY.hint()),
					Layouts.format(mine.efficiency().value()), mine.efficiency(), first, efficiencyTip(mine, layout)));
			line.child(box(new GuideBoxes.Spot(Layouts.routeKey(layout), Layouts::parseRoute, "a block count, like 784"),
					Layouts.formatRoute(mine.route().value()), mine.route(), second, routeTip(mine.route(), layout)));
			body.child(line);
		}
	}

	private FlowLayout box(GuideBoxes.Spot spot, String text, Num num, int column, List<String> tip) {
		return boxes.filled(spot, text, num, column, true, tip);
	}

	private FlowLayout line(int height) {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(height));
		line.verticalAlignment(VerticalAlignment.CENTER);
		line.gap(LAYOUT_GAP);
		return line;
	}

	private static FlowLayout title(String text, int width, List<String> tip) {
		FlowLayout box = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(ROW));
		box.horizontalAlignment(HorizontalAlignment.RIGHT);
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.child(label("§7" + text));
		tip(box, tip);
		return box;
	}

	private void shared(List<String> lines, GameData.Layout layout, boolean route) {
		if (!Layouts.crystalGroup(layout)) return;
		List<String> gems = GameData.defaults().layouts().stream()
				.filter(l -> route ? Layouts.routeGroup(l).equals(Layouts.routeGroup(layout)) : l.group().equals(layout.group())).map(l -> names.name(l.gem())).toList();
		if (gems.size() > 1) lines.addAll(ScreenParts.wrap(Minecraft.getInstance().font, TIP_WIDTH, "§7", "One map, counts for " + String.join(", ", gems)));
	}

	private List<String> efficiencyTip(YourNumbers.LayoutNum mine, GameData.Layout layout) {
		Num num = mine.efficiency();
		List<String> lines = new ArrayList<>();
		lines.add("§f" + Layouts.groupName(names, layout, GameData.defaults()));
		lines.add("§7Your Efficiency in this layout, as the HUD");
		lines.add("§7shows it in a shaft");
		shared(lines, layout, false);
		lines.add("");
		String value = Layouts.format(num.value());
		String soFar = num.tracked() == null ? null : "§8Your " + num.basis() + " " + num.unit() + " here: " + Layouts.format(num.tracked());
		switch (num.source()) {
			case SET -> {
				lines.add(GuideNumbers.sourced(Source.SET, value));
				if (soFar != null) lines.add(soFar);
				lines.add(GuideBoxes.UNDO);
			}
			case TRACKED -> {
				lines.add(GuideNumbers.sourced(Source.TRACKED, value + " §8" + GuideNumbers.basis(num, false)));
				if (mine.preset() != null && num.basis() < Layouts.LAST_SHAFTS) {
					lines.add("§8Your shafts here: " + Layouts.format(num.tracked()) + ", the route's for you: " + Layouts.format(yours.scaled(mine)));
					lines.add("§8Each shaft counts 1 of " + Layouts.LAST_SHAFTS + ", the route's fills the rest");
					lines.add(routeLine(mine));
				} else {
					lines.add("§8Your newest " + Layouts.LAST_SHAFTS + " shafts here, whatever the range");
				}
			}
			default -> {
				lines.add(GuideNumbers.sourced(Source.CALCULATED, value));
				boolean typed = yours.num(NumberId.EFFICIENCY).source() == Source.SET;
				if (mine.preset() != null) {
					lines.add(routeLine(mine));
					if (typed) lines.add("§8Scaled to the Efficiency you set");
					else if (yours.level(mine) != null && yours.level(mine).source() == Source.TRACKED) lines.add("§8Your " + Format.percent(yours.level(mine).value())
							+ ": how your mined shafts compare with their routes");
				} else {
					lines.add("§8" + (typed ? "The Efficiency you set" : "Your Efficiency over all layouts") + ", at this gem's ticks");
				}
				if (typed) lines.add("§8Undo the Efficiency you set to use tracked ones");
				else if (num.rejected() == null) lines.add("§8Tracked once you mine a shaft here");
				if (soFar != null) lines.add(soFar);
			}
		}
		GuideNumbers.leftOut(lines, num, NumberId.EFFICIENCY);
		if (Layouts.crystalGroup(layout)) {
			lines.add("§8Counted as " + Format.percent(mine.weight()) + " of " + names.name(layout.gem()) + " shafts");
			return lines;
		}
		if (mine.gemShafts() > 0) lines.add("§8" + mine.seen() + " of your " + mine.gemShafts() + " " + names.name(layout.gem()) + " shafts");
		if (mine.gemShafts() < Layouts.FULL_GEM_SHAFTS) lines.add("§8Counted as " + Format.percent(mine.weight()) + ", even odds fill the rest until " + Layouts.FULL_GEM_SHAFTS);
		return lines;
	}

	private String routeLine(YourNumbers.LayoutNum mine) {
		Num level = yours.level(mine);
		String route = "§8The route players use: " + Layouts.format(mine.preset());
		return level == null || level.source() != Source.TRACKED ? route + " at your ticks" : route + " × your " + Format.percent(level.value());
	}

	private List<String> routeTip(Num num, GameData.Layout layout) {
		String value = Layouts.formatRoute(num.value());
		List<String> lines = new ArrayList<>();
		lines.add("§f" + Layouts.routeName(names, layout));
		lines.add("§7Gem blocks you break until the route is done");
		shared(lines, layout, true);
		lines.add("");
		String soFar = num.tracked() == null ? null : "§8Your " + num.basis() + " " + num.unit() + " left early here: " + Layouts.formatRoute(num.tracked());
		switch (num.source()) {
			case SET -> {
				lines.add(GuideNumbers.sourced(Source.SET, value));
				if (soFar != null) lines.add(soFar);
				lines.add(GuideBoxes.UNDO);
			}
			case TRACKED -> {
				lines.add(GuideNumbers.sourced(Source.TRACKED, value + " §8" + GuideNumbers.basis(num, false)));
				lines.add("§8The newest " + Layouts.LAST_SHAFTS + " you left early here, whatever the range,");
				lines.add("§8or more if you broke more before the cold");
			}
			case START -> {
				lines.add(GuideNumbers.sourced(Source.START, value));
				lines.add("§8No limit, you mine until you freeze");
				ownRoute(lines, soFar);
			}
			default -> {
				lines.add(GuideNumbers.sourced(Source.CALCULATED, value));
				lines.add("§8From the routes players use, simulated,");
				lines.add("§8or more if you broke more here");
				ownRoute(lines, soFar);
			}
		}
		if (num.value() > 0) {
			double inside = worth.layouts().get(layout.id()).lapis().getFirst().seconds();
			lines.add(inside < worth.freeze() - 1 ? "§7Done after §f" + NumberId.FREEZE.format(inside) + "§7, you freeze at " + NumberId.FREEZE.format(worth.freeze())
					: "§7You freeze before it is done");
		}
		return lines;
	}

	private static void ownRoute(List<String> lines, String soFar) {
		lines.add("§8Yours after " + Layouts.MIN_ROUTE_SHAFTS + " shafts here you leave with cold left,");
		lines.add("§8each with " + Format.percent(Layouts.ROUTE_FLOOR) + " of this route or more");
		if (soFar != null) lines.add(soFar);
	}

	Tile green() {
		String green = Coins.format(worth.perHour(worth.greenOnly())) + " / h";
		List<String> tip = new ArrayList<>(List.of("§fGreen shafts " + green, "§7What you make per hour if you leave, spawn",
				"§7again and mine only the green shafts", ""));
		tip.add("§7Yellow ones too §f" + Coins.format(worth.perHour(worth.leaving())) + " / h");
		tip.add("§8That is your Best loop, a cell's gain is against it");
		tip.add("");
		double cycle = yours.get(NumberId.SPAWN) + yours.get(NumberId.NOT_MINING);
		tip.add("§7A skipped shaft takes §f" + NumberId.SPAWN.format(cycle));
		tip.add("§7A green one §f" + NumberId.FREEZE.format(worth.away()) + " §7more on average, way back counted");
		if (!yours.own()) {
			String missing = yours.ownPace() ? "spawns are" : yours.ownSpawns() ? "mining is" : "spawns and mining are";
			tip.add("§8Starting values until your " + missing + " tracked");
		}
		return new Tile("Green shafts", "§6" + green, tip);
	}

	static Tile made() {
		Double made = Surveyor.GUIDE.cachedMade();
		if (made == null) return null;
		String text = Coins.format(made) + " / h";
		return new Tile("You made", "§6" + text, List.of("§fYou made " + text, "§7" + Surveyor.GUIDE.cachedSetup().range().description()));
	}

	private List<Tile> tiles() {
		List<Tile> tiles = new ArrayList<>();
		if (worth != null) {
			tiles.add(new Tile("Worth mining", (grey ? GuideText.GREY : "§f") + Format.percent(worth.minedShare()) + " §7of shafts",
					List.of("§fWorth mining " + Format.percent(worth.minedShare()), "§7Share of the shafts you spawn that are green:",
							"§7each layout by how often you spawn it", "§7with that many Lapis",
							"§8Yellow ones too " + Format.percent(worth.minedShare() + worth.closeShare()))));
			double adds = worth.perHour(worth.greenOnly() - worth.skipAll());
			String addsText = (adds >= 0 ? "+" : "-") + Coins.format(Math.abs(adds)) + " / h";
			tiles.add(new Tile("Mining adds", (adds > 0 && !grey ? "§a" : "§7") + addsText,
					List.of("§fMining adds " + addsText, "§7What mining the green shafts adds per hour", "§7over skipping every shaft", "",
							"§7Skip all §f" + Coins.format(worth.perHour(worth.skipAll())) + " / h", "§7Green ones mined §f" + Coins.format(worth.perHour(worth.greenOnly())) + " / h")));
		}
		long now = System.currentTimeMillis();
		Fiesta.Reading fiesta = Surveyor.JOURNAL.fiesta(now);
		Long flask = Surveyor.flaskRunning() ? Surveyor.EFFECTS.left().get(Consumable.FIESTA_FLASK) : null;
		tiles.add(new Tile("Mining Fiesta", FiestaText.tile(fiesta, flask), FiestaText.tip(fiesta, flask, now)));
		String same = worth == null ? null : CalculatorTips.sameCampfire(worth);
		if (same != null) tiles.add(new Tile("Campfire", grey ? CalculatorParts.DASH : campfireValue(same), campfireTip()));
		return tiles;
	}

	private static String campfireValue(String same) {
		String plain = ScreenParts.strip(same);
		return plain.equals("Never") ? "§7Never pays" : plain.equals("Always") ? "§aAlways" : "§aFrom " + plain;
	}

	private List<String> campfireTip() {
		List<String> tip = new ArrayList<>();
		tip.add("§fCampfire");
		tip.add("§7Adds §f" + NumberId.CAMPFIRE.format(worth.campfire()) + " §7of mining, costs §c" + Coins.format(worth.campfireCost()));
		ShaftModel.Row bestRow = null;
		int bestK = 0;
		for (ShaftModel.Row row : worth.rows()) {
			if (row.perFine() == null) continue;
			for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
				if (bestRow == null || row.lapis().get(k).campfire() > bestRow.lapis().get(bestK).campfire()) {
					bestRow = row;
					bestK = k;
				}
			}
		}
		if (bestRow != null) {
			ShaftModel.Shaft best = bestRow.lapis().get(bestK);
			tip.add("§7Best gain over leaving: " + bestRow.gem().name() + " at " + GuideText.lapis(bestK) + " " + gain(best.campfire(), worth.band(best), grey));
		}
		tip.add("§8The Campfire column comes back when shafts differ");
		return tip;
	}

	private static Tile past(boolean link) {
		PastShafts.Check check = Surveyor.GUIDE.cachedPast();
		if (check.lines().isEmpty() || check.medianOff() == null) return null;
		double off = check.medianOff();
		int count = check.lines().size();
		List<String> tip = new ArrayList<>(List.of("§fPast shafts", (count == 1 ? "§7Your mined shaft made " : "§7The middle of your newest " + count + " mined shafts made ")
				+ Format.percent(Math.abs(off)) + (off >= 0 ? " more" : " less"), "§7than the list said"));
		if (link) tip.add("§8Click for Past shafts");
		return new Tile(count == 1 ? "Your last shaft" : "Your last " + count + " shafts",
				"§f" + Format.percent(Math.abs(off)) + (off >= 0 ? " §7over" : " §7under") + (link ? " ›" : ""), tip);
	}
}
