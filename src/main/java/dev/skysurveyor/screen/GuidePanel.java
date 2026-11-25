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
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.Patches;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.StatsRange;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.applyTooltip;
import static dev.skysurveyor.screen.ScreenParts.label;

// the journals Guide tab: the list + ur numbers (Docs/calculator-design.md, mockups/calculator-v2.html)
final class GuidePanel {
	// display choices from here, not game numbers
	private static final int GAP = 5;
	private static final int TILES = 6;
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
	// kept while the game runs, not saved. the numbers change w/ ur play, so recent sessions
	private static StatsRange range = StatsRange.LAST_5_SESSIONS;
	private final List<Field> fields = new ArrayList<>();
	private YourNumbers numbers;
	private List<SessionSummary> numbersOf;
	private StatsRange numbersRange;
	private Map<String, Double> numbersTyped;
	private int numbersChanges = -1;

	private static final class Field {
		final NumberId id;
		final TextBoxComponent box;
		final String shown;
		boolean wasFocused;

		Field(NumberId id, TextBoxComponent box, String shown) {
			this.id = id;
			this.box = box;
			this.shown = shown;
		}
	}

	GuidePanel(JournalScreen screen) {
		this.screen = screen;
	}

	StatsRange range() {
		return range;
	}

	void step(int step) {
		range = range.next(step);
	}

	// new journal snapshot
	void forget() {
		numbers = null;
	}

	YourNumbers numbers(List<SessionSummary> sessions) {
		List<SessionSummary> inRange = range.sessions(sessions, System.currentTimeMillis());
		Map<String, Double> typed = Surveyor.SETTINGS.get().calculator().typed();
		int changes = Surveyor.MONEY.changes();
		if (numbers != null && numbersRange == range && sameItems(numbersOf, inRange) && typed.equals(numbersTyped)
				&& changes == numbersChanges) {
			return numbers;
		}
		Patches.Patch patch = Patches.defaults().newest();
		numbers = Learner.learn(new Learner.Input(inRange, Surveyor.MONEY::value, Surveyor.MONEY::value, typed,
				patch == null ? 0 : patch.startMillis(), TextPatterns.defaults()), GameData.defaults());
		numbersOf = inRange;
		numbersRange = range;
		numbersTyped = typed;
		numbersChanges = changes;
		return numbers;
	}

	void build(FlowLayout content, List<SessionSummary> sessions, int width, boolean rangeHere) {
		fields.clear();
		YourNumbers yours = numbers(sessions);
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		column.gap(GAP);
		int inner = width - 2 * JournalScreen.PADDING - KeptScroll.GUTTER - 2;
		if (rangeHere) column.child(rangeRow());
		column.child(tiles(yours, inner));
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
		LabelComponent name = label("§7Range §f" + range.displayName());
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(arrow("<", -1));
		row.child(arrow(">", 1));
		tip(row, List.of("§fRange §e" + range.displayName(), "§7Which sessions your numbers come from"));
		return row;
	}

	private UIComponent arrow(String text, int step) {
		var button = PackButton.button(Component.literal(text), b -> screen.guideRange(step));
		button.horizontalSizing(Sizing.fixed(16));
		return button;
	}

	List<String> footer() {
		return List.of("§8Hover for details", "§8Click a number to type your own", "§8Right-click it to go back");
	}

	private FlowLayout tiles(YourNumbers yours, int inner) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(GAP);
		int tileWidth = (inner - (TILES - 1) * GAP) / TILES;
		Num freeze = yours.num(NumberId.FREEZE);
		row.child(tile(tileWidth, "Freeze after", "§b" + NumberId.FREEZE.format(freeze.value()),
				List.of("§fFreeze after " + NumberId.FREEZE.format(freeze.value()), "§7Time in a shaft until you freeze, without a campfire",
						"§8" + sourceLine(freeze))));
		Num campfire = yours.num(NumberId.CAMPFIRE);
		row.child(tile(tileWidth, "Campfire adds", "§b" + NumberId.CAMPFIRE.format(campfire.value()),
				List.of("§fA campfire adds " + NumberId.CAMPFIRE.format(campfire.value()), "§7The shaft keeps getting colder, so a 2nd adds less",
						"§8From your freeze time")));
		String gem = yours.spawnGem();
		ShaftNames names = ShaftNames.defaults();
		Num share = yours.num(NumberId.SPAWN_GEM);
		String gemText = gem == null ? "§8-" : "§" + colour(names, gem) + names.name(gem) + " §7" + NumberId.SPAWN_GEM.format(share.value());
		row.child(tile(tileWidth, "Spawn gem", gemText, gem == null
				? List.of("§fSpawn gem", "§7The gem you mine most in the tunnels", "§8None mined in this range")
				: List.of("§fSpawn gem " + names.name(gem), "§7The gem you mine most in the tunnels, and how many",
						"§7of your shafts are that gem", "§8" + sourceLine(share))));
		return row;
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
				Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withoutTyped()));
				screen.rebuild(true);
			});
			reset.verticalSizing(Sizing.fixed(14));
			tip(reset, List.of("§fReset all", "§7Every number you typed goes back to tracked"));
			bar.child(reset);
		}
		tip(bar, List.of("§fYour numbers", "§7What the guide works with, from your own shafts in the range",
				"§7Click a number to type your own"));
		return bar;
	}

	private static FlowLayout legend(Source source) {
		FlowLayout item = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		item.gap(3);
		item.verticalAlignment(VerticalAlignment.CENTER);
		item.child(icon(source));
		item.child(label("§7" + sourceName(source)));
		return item;
	}

	private FlowLayout segments(YourNumbers yours, int inner) {
		int perRow = (inner - 2 * GAP) / 3 >= SEGMENT_MIN ? 3 : 1;
		FlowLayout segments = perRow == 3 ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content())
				: UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		segments.gap(GAP);
		int segmentWidth = perRow == 3 ? (inner - 2 * GAP) / 3 : inner;
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(segmentWidth), Sizing.content());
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
				panel.child(numberRow(id, yours.num(id), segmentWidth - 12, index++));
			}
			segments.child(panel);
		}
		return segments;
	}

	private FlowLayout numberRow(NumberId id, Num num, int width, int index) {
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
			Field field = new Field(id, box, box.getValue());
			fields.add(field);
			row.child(box);
			row.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() != 1 || num.source() != Source.SET) return false;
				reset(id);
				return true;
			});
		} else {
			LabelComponent value = label("§7" + text);
			value.horizontalSizing(Sizing.fixed(BOX));
			value.margins(Insets.right(0));
			row.child(value);
		}
		row.child(icon(num.source()));
		tip(row, rowTip(id, num));
		return row;
	}

	private List<String> rowTip(NumberId id, Num num) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + id.displayName());
		lines.addAll(wrap("§7", id.description()));
		lines.add("");
		String value = id.format(num.value());
		switch (num.source()) {
			case SET -> {
				lines.add("§eSet by you §f" + value);
				if (num.tracked() != null) lines.add("§aTracked §7" + basis(num) + " §f" + id.format(num.tracked()));
				lines.add("");
				lines.add("§8Click to change it, right-click to go back");
			}
			case TRACKED -> {
				lines.add("§aTracked §7" + basis(num) + " §f" + value);
				lines.add("");
				lines.add("§8Click to type your own");
			}
			case START -> {
				lines.add("§7Starting value §f" + value);
				lines.add("§8" + startHint(id));
				if (id.typeable()) lines.add("§8Click to type your own");
			}
			case CALCULATED -> {
				lines.add("§9Calculated §f" + value);
				lines.add("§8" + (id == NumberId.CAMPFIRE ? "From your freeze time" : "From your speed on the gems you mined"));
				if (id.typeable()) lines.add("§8Click to type your own");
			}
		}
		return lines;
	}

	private static String startHint(NumberId id) {
		return switch (id) {
			case LOST_TICKS -> "Not tracked yet";
			case CLOSE_CALL -> "A display choice";
			case PER_CORPSE -> "Tracked from 8 mined shafts";
			default -> "Tracked once your shafts in the range have it";
		};
	}

	private static String basis(Num num) {
		return num.basis() == 0 ? "" : "(" + num.basis() + " " + num.basisText() + ")";
	}

	private static String sourceLine(Num num) {
		return switch (num.source()) {
			case SET -> "Set by you";
			case TRACKED -> "Tracked " + basis(num);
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

	private void reset(NumberId id) {
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(id.key(), null)));
		screen.rebuild(true);
	}

	// caxton: text set at 0 width can scroll its 1st letter out
	void rehome() {
		for (Field field : fields) {
			if (!field.box.isFocused()) ScreenParts.rehome(field.box);
		}
	}

	// polled every tick, caxton cancels onValueChange. a field u leave is saved
	void poll() {
		for (Field field : fields) {
			boolean focused = field.box.isFocused();
			if (field.wasFocused && !focused) {
				commit(field);
				return;
			}
			field.wasFocused = focused;
		}
	}

	// enter in a field, true = handled
	boolean enter() {
		for (Field field : fields) {
			if (field.box.isFocused()) {
				commit(field);
				return true;
			}
		}
		return false;
	}

	private void commit(Field field) {
		String text = field.box.getValue();
		Double value = text.equals(field.shown) ? null : field.id.parse(text);
		if (value != null) {
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(field.id.key(), value)));
		}
		// bad text = the old value back
		screen.rebuild(true);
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

	private static <T> boolean sameItems(List<T> a, List<T> b) {
		if (a == null || a.size() != b.size()) return false;
		for (int i = 0; i < a.size(); i++) {
			if (a.get(i) != b.get(i)) return false;
		}
		return true;
	}
}
