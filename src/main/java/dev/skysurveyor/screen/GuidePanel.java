package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FiestaText;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.applyTooltip;
import static dev.skysurveyor.screen.ScreenParts.label;

// the journals Guide tab: the list + ur numbers (Docs/calculator-design.md, mockups/calculator-v2.html)
final class GuidePanel {
	// display choices from here, not game numbers
	private static final int GAP = 5;
	private static final int TILES = 7;
	// when all 7 dont fit in a row
	private static final int TILES_NARROW = 4;
	private static final int TILE_MIN = 100;
	private static final int ROW = 13;
	private static final int BOX = 46;
	private static final int ICON = 5;
	// narrower and the segments go under each other
	private static final int SEGMENT_MIN = 230;
	private static final int TIP_WIDTH = 220;
	private static final int TRACKED_RGB = 0xFF55FF55;
	private static final int SET_RGB = 0xFFFFFF55;
	private static final int START_RGB = 0xFFAAAAAA;
	private static final int CALCULATED_RGB = 0xFF5599FF;

	private final JournalScreen screen;
	private final List<Field> fields = new ArrayList<>();

	private static final class Field {
		final NumberId id;
		// config.json key, per fiesta state for 3 of them
		final String key;
		final TextBoxComponent box;
		final String shown;
		boolean wasFocused;

		Field(NumberId id, String key, TextBoxComponent box, String shown) {
			this.id = id;
			this.key = key;
			this.box = box;
			this.shown = shown;
		}
	}

	GuidePanel(JournalScreen screen) {
		this.screen = screen;
	}

	// the same range the entry title + hud use
	StatsRange range() {
		return LiveGuide.range();
	}

	void step(int step) {
		LiveGuide.range(LiveGuide.range().next(step));
	}


	YourNumbers numbers() {
		return Surveyor.GUIDE.numbers();
	}

	// null = no prices yet
	ShaftModel.Guide guide() {
		return Surveyor.GUIDE.guide();
	}

	void build(FlowLayout content, int width, boolean rangeHere) {
		fields.clear();
		YourNumbers yours = numbers();
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		column.gap(GAP);
		int inner = width - 2 * JournalScreen.PADDING - KeptScroll.GUTTER - 2;
		if (rangeHere) column.child(rangeRow());
		ShaftModel.Guide worth = guide();
		column.child(tiles(yours, worth, inner));
		column.child(worth == null ? noPrices() : table(yours, worth, inner));
		column.child(numbersBar(yours));
		column.child(segments(yours, inner));
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.fill(100), column);
		scroll.tag("guide");
		column.padding(Insets.right(KeptScroll.GUTTER));
		content.child(scroll);
	}

	// narrow screens, the top bar has no room for it
	private FlowLayout rangeRow() {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.surface(PANEL);
		row.padding(Insets.of(3, 3, 6, 4));
		row.gap(4);
		row.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent name = label("§7Range §f" + range().displayName());
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(arrow("<", -1));
		row.child(arrow(">", 1));
		tip(row, List.of("§fRange §e" + range().displayName(), "§7Which sessions your numbers come from"));
		return row;
	}

	private UIComponent arrow(String text, int step) {
		var button = PackButton.button(Component.literal(text), b -> screen.guideRange(step));
		button.horizontalSizing(Sizing.fixed(16));
		return button;
	}

	private record Col(String key, String title, int width, String tip) {
	}

	// columns that fit, the rest dropped in this order. extra room goes to the lapis cells
	private static final List<String> DROP = List.of("ticks", "campfire", "umber", "tungsten", "inside");
	private static final List<String> LEFT = List.of("name", "from", "campfire");
	// corpse odds, Learner takes them over every shaft
	private static final List<NumberId> ALL_TIME = List.of(NumberId.EXTRA_CORPSE, NumberId.LAPIS_SHARE, NumberId.EXTRA_ROLL);
	private static final int COL_GAP = 4;
	private static final int FROM_GAP = 6;
	private static final int YES = 0x601D7A2A;
	private static final int CLOSE = 0x606A5D13;
	private static final int NO = 0x605E1C1C;

	private FlowLayout table(YourNumbers yours, ShaftModel.Guide worth, int inner) {
		Font font = font();
		ShaftNames names = ShaftNames.defaults();
		int nameWidth = 0;
		for (ShaftModel.Row row : worth.rows()) nameWidth = Math.max(nameWidth, font.width(row.gem().name()));
		// the widest value that shows: "+556.7k" is wider than "+12.1M" and lost half its + on scale 3
		int cell = font.width("+12.1M");
		int keyCell = font.width("-12.1M");
		for (ShaftModel.Row row : worth.rows()) {
			if (row.perFine() == null) continue;
			for (ShaftModel.Shaft shaft : row.lapis()) cell = Math.max(cell, font.width(Coins.signed(shaft.gain())));
			for (String type : List.of("Tungsten", "Umber")) {
				Double gain = worth.keyGain(row, 0, type);
				if (gain != null) keyCell = Math.max(keyCell, font.width(Coins.signed(gain)));
			}
		}
		cell += 6;
		List<Col> cols = new ArrayList<>();
		cols.add(new Col("name", "Shaft", nameWidth + 4, "Hover a gem for its ticks and price"));
		cols.add(new Col("ticks", "Ticks", Math.max(font.width("Ticks"), font.width("10.9")) + 6, "Ticks a block takes you, out of boost"));
		cols.add(new Col("inside", "Inside / h", font.width("Inside / h") + 6, "Coins per hour inside with no Lapis looted\nGems and other drops, setup time counted"));
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
			cols.add(new Col("lapis" + k, GuideText.lapis(k), cell, "Mining it over leaving, with " + k + " Lapis looted\n§aGreen §7mine, §eyellow §7a small gain, §cred §7skip\n"
					+ "§8Yellow from 0 up to " + Coins.format(worth.band())));
		}
		cols.add(new Col("from", "Mine from", font.width("Mine from") + 4 + FROM_GAP, "Mine it from this many Lapis looted\n§eYellow §7a small gain at that count\n§cSkip §7never beats leaving"));
		cols.add(new Col("campfire", "Campfire", font.width("Campfire") + 4, "Place one from this many Lapis looted\n§eYellow §7a small gain at that count\n§cNever §7doesn't pay"));
		for (String type : List.of("Tungsten", "Umber")) {
			cols.add(new Col(type.toLowerCase(java.util.Locale.ROOT), type + " key", Math.max(font.width(type + " key"), keyCell) + 6,
					"Looting it first: its loot and the Pristine\nit adds, minus the key\n§8Yellow from 0 up to " + Coins.format(worth.keyBand())));
		}
		int available = inner - 12;
		for (String drop : DROP) {
			if (width(cols) <= available) break;
			cols.removeIf(c -> c.key().equals(drop));
		}
		// spare room goes to the lapis cells, the table runs to the panels edge
		int lapisWidth = cell + Math.max(0, available - width(cols)) / (ShaftModel.MAX_LAPIS + 1);

		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(5, 5, 6, 6));
		panel.gap(1);
		FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
		header.gap(COL_GAP);
		header.verticalAlignment(VerticalAlignment.CENTER);
		for (Col col : cols) {
			LabelComponent title = label("§7" + col.title());
			FlowLayout box = cellBox(col, lapisWidth, !LEFT.contains(col.key()));
			box.child(title);
			List<String> tipLines = new ArrayList<>(List.of("§f" + col.title()));
			for (String line : col.tip().split("\n")) tipLines.add(line.startsWith("§") ? line : "§7" + line);
			tip(box, tipLines);
			header.child(box);
		}
		panel.child(header);
		panel.child(JournalScreen.divider());
		int index = 0;
		for (ShaftModel.Row row : worth.rows()) {
			FlowLayout line = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
			line.gap(COL_GAP);
			line.verticalAlignment(VerticalAlignment.CENTER);
			if (index++ % 2 == 1) line.surface(Surface.flat(0x08FFFFFF));
			String code = row.gem().code();
			for (Col col : cols) {
				FlowLayout box = cellBox(col, lapisWidth, !LEFT.contains(col.key()));
				switch (col.key()) {
					case "name" -> {
						box.child(label("§" + colour(names, code) + row.gem().name()));
						tip(box, gemTip(row));
					}
					case "ticks" -> box.child(label("§7" + NumberId.TICKS_4000.format(row.ticks())));
					case "inside" -> box.child(label(row.perFine() == null ? "§8-" : "§f" + Coins.format(row.insidePerHour())));
					case "from" -> box.child(label(row.perFine() == null ? "§8no price" : GuideText.mineFrom(row, worth.band())));
					case "campfire" -> {
						if (row.perFine() == null) {
							box.child(label("§8-"));
						} else {
							box.child(label(GuideText.campfire(row, worth.band())));
							tip(box, campfireTip(row, worth));
						}
					}
					case "tungsten", "umber" -> {
						String type = col.key().equals("umber") ? "Umber" : "Tungsten";
						// a row u never mine: nothing left for its pristine to work on
						Double gain = row.gainFrom(0) == null ? worth.keyGainSkipped(type) : worth.keyGain(row, 0, type);
						if (gain == null) {
							box.child(label("§8-"));
						} else {
							box.surface(Surface.flat(state(gain, worth.keyBand())));
							box.child(label(stateText(gain, worth.keyBand()) + Coins.signed(gain)));
							tip(box, keyTip(row, worth, type));
						}
					}
					default -> {
						int k = col.key().charAt(5) - '0';
						ShaftModel.Shaft shaft = row.lapis().get(k);
						if (row.perFine() == null) {
							box.child(label("§8-"));
						} else {
							box.surface(Surface.flat(state(shaft.gain(), worth.band())));
							box.child(label(stateText(shaft.gain(), worth.band()) + Coins.signed(shaft.gain())));
							tip(box, cellTip(row, k, worth));
						}
					}
				}
				line.child(box);
			}
			panel.child(line);
		}
		return panel;
	}

	private static int width(List<Col> cols) {
		return cols.stream().mapToInt(Col::width).sum() + COL_GAP * (cols.size() - 1);
	}

	private static FlowLayout cellBox(Col col, int lapisWidth, boolean right) {
		int width = col.key().startsWith("lapis") ? lapisWidth : col.width();
		FlowLayout box = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(ROW));
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.horizontalAlignment(right ? io.wispforest.owo.ui.core.HorizontalAlignment.RIGHT : io.wispforest.owo.ui.core.HorizontalAlignment.LEFT);
		// else "+4.7M Always" reads as one cell
		box.padding(col.key().equals("from") ? Insets.left(FROM_GAP) : Insets.horizontal(right ? 2 : 0));
		return box;
	}

	private static int state(double gain, double band) {
		return gain >= band ? YES : gain >= 0 ? CLOSE : NO;
	}

	private static String stateText(double gain, double band) {
		return GuideText.colour(gain, band);
	}

	private static List<String> gemTip(ShaftModel.Row row) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + row.gem().name());
		lines.add("§7" + NumberId.TICKS_4000.format(row.ticks()) + " ticks a block, " + NumberId.TICKS_4000.format(row.boostTicks()) + " in boost");
		if (row.perFine() == null) lines.add("§8No price for its gems yet");
		else lines.add("§7Fine at §6" + Coins.format(row.perFine()) + " §7(" + CoinBreakdown.sellName(Surveyor.MONEY.settings()) + ")");
		return lines;
	}

	private static List<String> cellTip(ShaftModel.Row row, int k, ShaftModel.Guide worth) {
		ShaftModel.Shaft shaft = row.lapis().get(k);
		List<String> lines = new ArrayList<>();
		lines.add("§f" + row.gem().name() + ", " + GuideText.lapis(k));
		lines.add("§7" + NumberId.FREEZE.format(shaft.seconds()) + " inside until you freeze");
		lines.add("");
		lines.add("§7Gems §8" + Math.round(shaft.fine()) + " Fine §6+" + Coins.format(shaft.gems()));
		lines.add("§7Other drops §6+" + Coins.format(shaft.other()));
		lines.add("§7Leaving instead §c-" + Coins.format(worth.away() * worth.leaving()));
		lines.add("§8" + NumberId.FREEZE.format(worth.away()) + " with the way back, at " + Coins.format(worth.perHour(worth.leaving())) + " / h");
		lines.add("");
		lines.add("§fGain over leaving " + stateText(shaft.gain(), worth.band()) + Coins.signed(shaft.gain()));
		if (k < ShaftModel.MAX_LAPIS) {
			double more = row.lapis().get(k + 1).gain() - shaft.gain();
			lines.add("§8One more Lapis " + Coins.signed(more));
		}
		return lines;
	}

	private static List<String> keyTip(ShaftModel.Row row, ShaftModel.Guide worth, String type) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + type + " corpse in " + row.gem().name());
		lines.add("§7Loot §6+" + Coins.format(worth.keyLoot()));
		lines.add("§7Pristine it adds §6+" + Coins.format(row.lapis().getFirst().pristine()));
		lines.add("§7Key §c-" + Coins.format(worth.keyCosts().get(type)));
		lines.add("");
		double gain = worth.keyGain(row, 0, type);
		double skipped = worth.keyGainSkipped(type);
		lines.add("§fGain " + stateText(gain, worth.keyBand()) + Coins.signed(gain) + " §7if you mine the shaft");
		lines.add("§7Skipping it, no Pristine " + stateText(skipped, worth.keyBand()) + Coins.signed(skipped));
		lines.add("§8Same at any Lapis count");
		lines.add("§8Worth less the later you loot it");
		return lines;
	}

	private static List<String> campfireTip(ShaftModel.Row row, ShaftModel.Guide worth) {
		List<String> lines = new ArrayList<>();
		lines.add("§fA campfire in " + row.gem().name());
		lines.add("§7Adds §f" + NumberId.CAMPFIRE.format(worth.campfire()) + " §7of mining, costs §c" + Coins.format(worth.campfireCost()));
		lines.add("§7Gain over leaving:");
		for (int k = 0; k <= ShaftModel.MAX_LAPIS; k++) {
			double gain = row.lapis().get(k).campfire();
			lines.add("§7" + GuideText.lapis(k) + " " + stateText(gain, worth.band()) + Coins.signed(gain));
		}
		return lines;
	}

	private static FlowLayout noPrices() {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(8));
		panel.child(label("§7Waiting for Bazaar prices"));
		return panel;
	}

	List<String> footer() {
		return List.of("§8Click a number to type your own", "§8Right-click it to undo");
	}

	private FlowLayout tiles(YourNumbers yours, ShaftModel.Guide worth, int inner) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(GAP);
		// narrow screens: 4 + 3, so "Leaving is worth" still fits
		int perRow = (inner - (TILES - 1) * GAP) / TILES >= TILE_MIN ? TILES : TILES_NARROW;
		int tileWidth = (inner - (perRow - 1) * GAP) / perRow;
		if (worth != null) {
			String leaving = Coins.format(worth.perHour(worth.leaving())) + " / h";
			List<String> tip = new ArrayList<>(List.of("§fLeaving is worth " + leaving, "§7What you make per hour if you leave, spawn",
					"§7again and mine only the shafts worth it", "§7A cell is green when the shaft beats this", ""));
			double cycle = yours.get(NumberId.SPAWN) + yours.get(NumberId.NOT_MINING);
			tip.add("§7A skipped shaft takes §f" + NumberId.SPAWN.format(cycle));
			tip.add("§7A mined one §f" + NumberId.FREEZE.format(worth.away()) + " §7more, way back counted");
			if (!yours.ownPace()) tip.add("§8Starting values until your mining is tracked");
			row.child(tile(tileWidth, "Leaving is worth", "§6" + leaving, tip));
			row.child(tile(tileWidth, "Jasper only", "§f" + Coins.format(worth.perHour(worth.jasperOnly())) + " / h",
					List.of("§fJasper only", "§7Per hour if you mine only Jasper shafts", "§7and skip the rest, at your spawn gem's mix")));
			row.child(tile(tileWidth, "Worth mining", "§f" + Format.percent(worth.minedShare()) + " §7of shafts",
					List.of("§fWorth mining " + Format.percent(worth.minedShare()), "§7Share of the shafts you spawn that beat", "§7leaving, at your Lapis odds")));
		}
		Num freeze = yours.num(NumberId.FREEZE);
		row.child(tile(tileWidth, "Freeze after", "§b" + NumberId.FREEZE.format(freeze.value()),
				List.of("§fFreeze after " + NumberId.FREEZE.format(freeze.value()), "§7Time in a shaft until you freeze, no campfire",
						"§8" + sourceLine(freeze))));
		Num campfire = yours.num(NumberId.CAMPFIRE);
		row.child(tile(tileWidth, "Campfire adds", "§b" + NumberId.CAMPFIRE.format(campfire.value()),
				List.of("§fA campfire adds " + NumberId.CAMPFIRE.format(campfire.value()), "§7A 2nd adds less, your Cold builds faster later",
						"§8Calculated from your freeze time")));
		String gem = yours.spawnGem();
		ShaftNames names = ShaftNames.defaults();
		Num share = yours.num(NumberId.SPAWN_GEM);
		String gemText = gem == null ? "§8-" : "§" + colour(names, gem) + names.name(gem) + " §7" + NumberId.SPAWN_GEM.format(share.value());
		row.child(tile(tileWidth, "Spawn gem", gemText, gem == null
				? List.of("§fSpawn gem", "§7The gem you mine to spawn shafts", "§8None mined in this range")
				: List.of("§fSpawn gem " + names.name(gem), "§7The gem you mine to spawn shafts",
						"§7" + NumberId.SPAWN_GEM.format(share.value()) + " of your shafts are " + names.name(gem), "§8" + sourceLine(share))));
		long now = System.currentTimeMillis();
		Fiesta.Reading fiesta = Surveyor.FIESTA.reading(now);
		Long flask = Surveyor.flaskRunning() ? Surveyor.EFFECTS.left().get(Consumable.FIESTA_FLASK) : null;
		// the last one takes the px the division left, so the row ends where the table does
		int lastWidth = perRow == TILES ? inner - (TILES - 1) * (tileWidth + GAP) : tileWidth;
		row.child(tile(lastWidth, "Mining Fiesta", FiestaText.tile(fiesta, flask), FiestaText.tip(fiesta, flask, now)));
		if (perRow == TILES) return row;
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		rows.gap(GAP);
		List<UIComponent> tiles = List.copyOf(row.children());
		FlowLayout current = null;
		for (int i = 0; i < tiles.size(); i++) {
			if (i % perRow == 0) {
				current = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
				current.gap(GAP);
				rows.child(current);
			}
			row.removeChild(tiles.get(i));
			current.child(tiles.get(i));
		}
		return rows;
	}

	private static String colour(ShaftNames names, String code) {
		Character color = names.hudColor(code);
		return color == null ? "f" : String.valueOf(color);
	}

	private FlowLayout tile(int width, String name, String value, List<String> tip) {
		FlowLayout tile = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		tile.surface(PANEL);
		tile.padding(Insets.of(4, 4, 5, 5));
		tile.gap(2);
		tile.child(label("§7" + clip(name, width - 10)));
		tile.child(label(clip(value, width - 10)));
		tip(tile, tip);
		return tile;
	}

	private FlowLayout numbersBar(YourNumbers yours) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		bar.surface(PANEL);
		bar.padding(Insets.of(4, 4, 6, 6));
		bar.gap(10);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent title = label("§fYour numbers");
		title.horizontalSizing(Sizing.expand());
		bar.child(title);
		for (Source source : Source.values()) bar.child(legend(source));
		boolean anyTyped = yours.numbers().values().stream().anyMatch(n -> n.source() == Source.SET);
		if (anyTyped) {
			var reset = PackButton.button(Component.literal("§fReset all"), b -> {
				fields.clear();
				Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withoutTyped()));
				screen.rebuild(true);
			});
			reset.verticalSizing(Sizing.fixed(14));
			tip(reset, List.of("§fReset all", "§7Undo every number you typed"));
			bar.child(reset);
		}
		tip(bar, List.of("§fYour numbers", "§7What the list is worked out from", "§8Click one to type your own"));
		return bar;
	}

	private static FlowLayout legend(Source source) {
		FlowLayout item = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		item.gap(3);
		item.verticalAlignment(VerticalAlignment.CENTER);
		item.child(icon(source));
		item.child(label("§7" + sourceName(source)));
		tip(item, List.of(switch (source) {
			case TRACKED -> "§aTracked";
			case SET -> "§eSet by you";
			case START -> "§7Starting value";
			case CALCULATED -> "§9Calculated";
		}, "§7" + switch (source) {
			case TRACKED -> "From your shafts in the range";
			case SET -> "You typed it, right-click it to undo";
			case START -> "Used until enough is tracked";
			case CALCULATED -> "Worked out from your other numbers";
		}));
		return item;
	}

	private FlowLayout segments(YourNumbers yours, int inner) {
		int perRow = (inner - 2 * GAP) / 3 >= SEGMENT_MIN ? 3 : 1;
		FlowLayout segments = perRow == 3 ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content())
				: UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		segments.gap(GAP);
		int segmentWidth = perRow == 3 ? (inner - 2 * GAP) / 3 : inner;
		// side by side: every segment as tall as the longest one
		int most = 0;
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			int rows = 0;
			for (NumberId id : NumberId.values()) {
				if (id.segment() == segment) rows++;
			}
			most = Math.max(most, rows);
		}
		NumberId.Segment lastSegment = NumberId.Segment.values()[NumberId.Segment.values().length - 1];
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			// the last one takes the px the division left
			int width = perRow == 3 && segment == lastSegment ? inner - 2 * (segmentWidth + GAP) : segmentWidth;
			FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
			panel.surface(PANEL);
			panel.padding(Insets.of(5, 5, 6, 6));
			panel.gap(1);
			LabelComponent heading = label("§7" + segment.displayName());
			heading.margins(Insets.bottom(2));
			panel.child(heading);
			panel.child(JournalScreen.divider());
			int index = 0;
			for (NumberId id : NumberId.values()) {
				if (id.segment() != segment) continue;
				panel.child(numberRow(id, yours, width - 12, index++));
			}
			for (int i = index; perRow == 3 && i < most; i++) panel.child(UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW)));
			segments.child(panel);
		}
		return segments;
	}

	private FlowLayout numberRow(NumberId id, YourNumbers yours, int width, int index) {
		Num num = yours.num(id);
		String key = Fiesta.typedKey(id, yours.fiesta().now());
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(4);
		row.padding(Insets.horizontal(2));
		if (index % 2 == 1) row.surface(Surface.flat(0x08FFFFFF));
		String text = id.format(num.value());
		LabelComponent name = label(clip(id.displayName(), width - BOX - ICON - 14));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		if (id.typeable()) {
			TextBoxComponent box = UIComponents.textBox(Sizing.fixed(BOX));
			box.verticalSizing(Sizing.fixed(ROW - 1));
			box.setMaxLength(12);
			box.text(text);
			// argb in 26.2, w/o alpha its invisible
			box.setTextColor(num.source() == Source.SET ? 0xFFFFFF55 : 0xFFFFFFFF);
			Field field = new Field(id, key, box, box.getValue());
			fields.add(field);
			row.child(box);
			row.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() != 1 || num.source() != Source.SET) return false;
				reset(key);
				return true;
			});
		} else {
			LabelComponent value = label("§7" + text);
			value.horizontalSizing(Sizing.fixed(BOX));
			value.margins(Insets.right(0));
			row.child(value);
		}
		row.child(icon(num.source()));
		tip(row, rowTip(id, num, yours.fiesta()));
		return row;
	}

	// a line per fiesta state, the one in use white. one line when all 3 rest on the same older shafts
	private static List<String> stateLines(NumberId id, YourNumbers.PerState fiesta) {
		List<String> lines = new ArrayList<>();
		Map<Fiesta.State, YourNumbers.StateNum> states = fiesta.of(id);
		if (states.values().stream().allMatch(YourNumbers.StateNum::pool)) {
			Num num = states.get(Fiesta.State.NONE).num();
			lines.add("§fEvery Fiesta state §f" + id.format(num.value()) + " §8tracked " + basis(num, true));
			lines.add("§8Older shafts don't say if the Fiesta was on");
			return lines;
		}
		for (Fiesta.State state : Fiesta.State.values()) {
			YourNumbers.StateNum stateNum = states.get(state);
			Num num = stateNum.num();
			String colour = state == fiesta.now() ? "§f" : "§7";
			String how = switch (num.source()) {
				case SET -> "set by you";
				case TRACKED -> "tracked " + basis(num, stateNum.pool());
				case START -> "starting value";
				case CALCULATED -> "scaled from " + stateNum.from().displayName();
			};
			lines.add(colour + state.displayName() + " " + colour + id.format(num.value()) + " §8" + how);
		}
		return lines;
	}

	// when a scaled number turns into the players own
	private static String ownOnce(NumberId id, Fiesta.State state) {
		String with = switch (state) {
			case NONE -> "without the Fiesta";
			case COLE -> "with the Fiesta on";
			case FLASK -> "with the Fiesta and a flask";
		};
		return (id == NumberId.COINS_PER_SPAWN ? "Your own after 5 spawns " : "Your own once you mine a shaft ") + with;
	}

	private List<String> rowTip(NumberId id, Num num, YourNumbers.PerState fiesta) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + id.displayName());
		lines.addAll(wrap("§7", id.description()));
		lines.add("");
		String value = id.format(num.value());
		// kept per fiesta state + the state is known: its lines say the source too
		if (fiesta.of(id) != null && fiesta.now() != null) {
			lines.addAll(stateLines(id, fiesta));
			if (num.source() == Source.CALCULATED) lines.add("§8" + ownOnce(id, fiesta.now()));
			if (num.source() == Source.SET) {
				if (num.tracked() != null) lines.add("§aTracked §f" + id.format(num.tracked()) + " §8" + basis(num, false));
				lines.add("§8Right-click to undo");
			}
			return lines;
		}
		if (fiesta.of(id) != null) lines.add("§8Fiesta unknown, all your shafts together");
		switch (num.source()) {
			case SET -> {
				lines.add("§eSet by you §f" + value);
				if (num.tracked() != null) lines.add("§aTracked §f" + id.format(num.tracked()) + " §8" + basis(num, false));
				lines.add("§8Right-click to undo");
			}
			case TRACKED -> {
				lines.add("§aTracked §f" + value + " §8" + basis(num, false));
				if (ALL_TIME.contains(id)) lines.add("§8From every shaft you have, whatever the range");
			}
			case START -> {
				lines.add("§7Starting value §f" + value);
				lines.add("§8" + startHint(id));
			}
			case CALCULATED -> {
				lines.add("§9Calculated §f" + value);
				lines.add("§8" + switch (id) {
					case CAMPFIRE -> "From your freeze time";
					case KEY_LOOT -> Surveyor.SETTINGS.get().calculator().keyLoot() == KeyLoot.PRISTINE_ONLY ? "Pristine only (Settings, Shaft guide)"
							: "The wiki's loot table at your prices";
					default -> "From your ticks on the gems you mined";
				});
				if (id == NumberId.KEY_LOOT && num.tracked() != null) {
					lines.add("§aYour own §f" + id.format(num.tracked()) + " §8" + basis(num, false));
				}
			}
		}
		return lines;
	}

	private static String startHint(NumberId id) {
		return switch (id) {
			case LOST_TICKS -> "Tracked once a shaft has 50 blocks in boost";
			case CLOSE_CALL, KEY_CLOSE_CALL -> "Not tracked, type your own";
			case PER_CORPSE -> "Tracked after 8 mined shafts";
			default -> "Tracked once you have enough shafts";
		};
	}

	// "from 4 shafts", older = saved before the fiesta was
	private static String basis(Num num, boolean older) {
		return num.basis() == 0 ? "" : "from " + num.basis() + (older ? " older " : " ") + num.basisText();
	}

	private static String sourceLine(Num num) {
		return switch (num.source()) {
			case SET -> "Set by you";
			case TRACKED -> ("Tracked " + basis(num, false)).strip();
			case START -> "Starting value, nothing tracked yet";
			case CALCULATED -> "Calculated";
		};
	}

	private static String sourceName(Source source) {
		return switch (source) {
			case TRACKED -> "Tracked";
			case SET -> "Set by you";
			case START -> "Starting value";
			case CALCULATED -> "Calculated";
		};
	}

	// 5x5, drawn so pack fonts cant lose a glyph
	private static final String[] TRACKED_SHAPE = {".###.", "#####", "#####", "#####", ".###."};
	private static final String[] SET_SHAPE = {"..#..", ".###.", "#####", ".###.", "..#.."};
	private static final String[] START_SHAPE = {".###.", "#...#", "#...#", "#...#", ".###."};
	private static final String[] CALCULATED_SHAPE = {"#####", ".....", "#####", ".....", "#####"};

	static UIComponent icon(Source source) {
		String[] shape = switch (source) {
			case TRACKED -> TRACKED_SHAPE;
			case SET -> SET_SHAPE;
			case START -> START_SHAPE;
			case CALCULATED -> CALCULATED_SHAPE;
		};
		int rgb = switch (source) {
			case TRACKED -> TRACKED_RGB;
			case SET -> SET_RGB;
			case START -> START_RGB;
			case CALCULATED -> CALCULATED_RGB;
		};
		FlowLayout icon = UIContainers.horizontalFlow(Sizing.fixed(ICON), Sizing.fixed(ICON));
		icon.surface((graphics, c) -> {
			for (int y = 0; y < shape.length; y++) {
				for (int x = 0; x < shape[y].length(); x++) {
					if (shape[y].charAt(x) == '#') graphics.fill(c.x() + x, c.y() + y, c.x() + x + 1, c.y() + y + 1, rgb);
				}
			}
		});
		return icon;
	}

	private void reset(String key) {
		// else saveTyped puts unsaved text back
		fields.clear();
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(key, null)));
		screen.rebuild(true);
	}

	// every field w/ new text that parses, w/o a rebuild. bad text = dropped
	void saveTyped() {
		for (Field field : fields) {
			String text = field.box.getValue();
			Double value = text.equals(field.shown) ? null : field.id.parse(text);
			if (value != null) Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(field.key, value)));
		}
		fields.clear();
	}

	// caxton: text set at 0 width can scroll its 1st letter out
	void rehome() {
		for (Field field : fields) {
			if (!field.box.isFocused()) ScreenParts.rehome(field.box);
		}
	}

	// polled every tick, caxton cancels onValueChange. a field u leave is saved by the rebuild, bad text = the old value back
	void poll() {
		for (Field field : fields) {
			boolean focused = field.box.isFocused();
			if (field.wasFocused && !focused) {
				screen.rebuild(true);
				return;
			}
			field.wasFocused = focused;
		}
	}

	// enter in a field, true = handled
	boolean enter() {
		for (Field field : fields) {
			if (field.box.isFocused()) {
				screen.rebuild(true);
				return true;
			}
		}
		return false;
	}

	private static void tip(UIComponent component, List<String> lines) {
		applyTooltip(component, lines.stream().map(line -> (Component) Component.literal(line)).toList());
	}

	private static String clip(String text, int max) {
		return ScreenParts.clip(font(), text, Math.max(10, max));
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	// tooltips dont wrap
	static List<String> wrap(String color, String text) {
		List<String> lines = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && font().width(next) > TIP_WIDTH) {
				lines.add(color + line);
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(next);
			}
		}
		if (!line.isEmpty()) lines.add(color + line);
		return lines;
	}
}
