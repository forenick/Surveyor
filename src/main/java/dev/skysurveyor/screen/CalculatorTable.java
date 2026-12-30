package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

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

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideText;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.Unsure;
import dev.skysurveyor.calc.Verdict;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.money.Coins;

import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// the Calculator page's table: a row per gem, a cell per corpse count
final class CalculatorTable {
	private static final int LIT = 0x1BFFFFFF;
	private static final int MINE = 0x901E6B2E;
	private static final int CALL = 0x807A5E10;
	private static final int UNDER_LINE = 0x48000000;
	private static final int SWATCH = 7;
	private static final int SWATCH_EDGE = 0x40FFFFFF;
	private static final int LEAST_PAD = 2;
	private static final int USUAL_LESS_PAD = 2;

	private enum Kind {
		NAME, FROM, CAMPFIRE, LAPIS, KEY
	}

	private record Col(Kind kind, int lapis, ListTable.Column column, List<String> tip) {
		String key() {
			return column.key();
		}
	}

	private record Cell(String text, Verdict.State state, List<String> tip) {
	}

	private final ShaftModel.Guide worth;
	private final boolean grey;
	private final boolean legacy;
	private final boolean brief;
	private final GuideChecks checks;
	private final Unsure unsure;
	private final ItemIcons icons;
	private final Font font = Minecraft.getInstance().font;
	private final Metrics look;
	private final List<Col> cols;
	private final ListTable table;

	CalculatorTable(Metrics look, ShaftModel.Guide worth, boolean grey, GuideChecks checks, ItemIcons icons, int room) {
		this.worth = worth;
		this.grey = grey;
		this.checks = checks;
		this.icons = icons;
		brief = look.folds();
		legacy = Surveyor.SETTINGS.get().calculator().legacy() && !grey;
		unsure = grey || checks.previewing() ? Unsure.NONE : Surveyor.GUIDE.unsure();
		List<Col> all = columns();
		int[] needs = all.stream().mapToInt(this::need).toArray();
		List<Kind> gone = new ArrayList<>();
		int pad = pad(look.cellPad(), Math.max(LEAST_PAD, look.cellPad() - USUAL_LESS_PAD), all, needs, gone, room);
		for (Kind kind : List.of(Kind.CAMPFIRE, Kind.KEY)) {
			if (room(all, needs, gone, pad) <= room) break;
			gone.add(kind);
		}
		this.look = look.cellPad(pad(pad, LEAST_PAD, all, needs, gone, room));
		cols = all.stream().filter(col -> !gone.contains(col.kind())).toList();
		int[] wide = cols.stream().mapToInt(col -> needs[all.indexOf(col)] + 2 * this.look.cellPad()).toArray();
		table = new ListTable(this.look, ListTable.fit(cols.stream().map(Col::column).toList(), wide, room));
	}

	// closer columns before fewer columns
	private static int pad(int from, int least, List<Col> all, int[] needs, List<Kind> gone, int room) {
		int pad = from;
		while (pad > least && room(all, needs, gone, pad) > room) pad--;
		return pad;
	}

	private static int room(List<Col> all, int[] needs, List<Kind> gone, int pad) {
		int sum = 0;
		for (int i = 0; i < needs.length; i++) if (!gone.contains(all.get(i).kind())) sum += needs[i] + 2 * pad;
		return sum;
	}

	int pad() {
		return look.cellPad();
	}

	boolean keys() {
		return cols.stream().anyMatch(col -> col.kind() == Kind.KEY);
	}

	boolean campfire() {
		return cols.stream().anyMatch(col -> col.kind() == Kind.CAMPFIRE);
	}

	private List<Col> columns() {
		List<Col> out = new ArrayList<>();
		out.add(new Col(Kind.NAME, 0, new ListTable.Column("name", "Shaft", false, 15, 0), List.of()));
		out.add(new Col(Kind.FROM, 0, new ListTable.Column("from", brief ? "From" : "Mine from", false, 10, 0), CalculatorTips.fromTip(worth)));
		if (CalculatorTips.sameCampfire(worth) == null) {
			out.add(new Col(Kind.CAMPFIRE, 0, new ListTable.Column("campfire", "Campfire", false, 10, 0), CalculatorTips.campfireColumnTip(worth)));
		}
		for (int k = worth.metal().least(); k <= ShaftModel.MAX_CORPSES; k++) {
			out.add(new Col(Kind.LAPIS, k, new ListTable.Column(String.valueOf(k), GuideText.opened(worth.metal(), k), true, 10, 0), CalculatorTips.lapisTip(worth, k, legacy ? "§cred" : "§fgrey")));
		}
		for (CorpseType key : CorpseType.KEY_LOOT) {
			out.add(new Col(Kind.KEY, 0, new ListTable.Column(key.label(), key.label(), true, 10, 0), CalculatorTips.keyColumnTip(worth, key.label())));
		}
		return out;
	}

	private int need(Col col) {
		int widest = font.width(col.column().title());
		for (ShaftModel.Row row : worth.rows()) widest = Math.max(widest, font.width(cell(row, col).text()));
		return widest + (col.kind() == Kind.NAME ? ItemSprite.SIZE + ListTable.PART_GAP : 0);
	}

	FlowLayout titles() {
		FlowLayout titles = table.titles();
		for (int i = 0; i < cols.size(); i++) {
			if (!cols.get(i).tip().isEmpty()) tip(titles.children().get(i), cols.get(i).tip());
		}
		return titles;
	}

	void rows(FlowLayout into, String litCode, int pickedLapis, BiConsumer<String, Integer> pick) {
		boolean preview = checks.previewing();
		for (int r = 0; r < worth.rows().size(); r++) {
			ShaftModel.Row row = worth.rows().get(r);
			String next = r + 1 < worth.rows().size() ? worth.rows().get(r + 1).gem().code() : null;
			String code = row.gem().code();
			boolean lit = code.equals(litCode);
			CalculatorTips.Row line = new CalculatorTips.Row(look.row(), !preview);
			line.surface(lit ? Parts.ROW.and(Surface.flat(LIT)) : Parts.ROW);
			for (Col col : cols) {
				boolean picked = lit && col.kind() == Kind.LAPIS && col.lapis() == pickedLapis;
				boolean outlined = col.kind() == Kind.LAPIS && checks.outlined(code, col.lapis());
				FlowLayout box = box(row, col);
				if (picked) line.edges.add(new CalculatorTips.Row.Edge(box, true, true));
				if (outlined) {
					line.edges.add(new CalculatorTips.Row.Edge(box, col.lapis() == ShaftModel.MAX_CORPSES || !checks.outlined(code, col.lapis() + 1),
							next == null || !checks.outlined(next, col.lapis())));
				}
				int lapis = col.kind() == Kind.LAPIS ? col.lapis() : litCode == null ? CalculatorParts.usualCorpses(worth, row) : pickedLapis;
				if (!preview) clickable(box, "calculator pick", () -> pick.accept(code, lapis));
				line.child(box);
			}
			into.child(line);
		}
	}

	private FlowLayout box(ShaftModel.Row row, Col col) {
		Cell cell = cell(row, col);
		UIComponent text = label(cell.text());
		FlowLayout box = col.kind() == Kind.NAME ? table.cell(col.column(), UIComponents.item(icons.stack(GemYield.fineName(row.gem().name()))), text) : table.cell(col.column(), text);
		if (cell.state() != null) {
			if (legacy) box.surface(CalculatorTips.tile(cell.state()));
			else if (col.kind() == Kind.LAPIS && cell.state() != Verdict.State.SKIP) box.surface(fill(cell.state() == Verdict.State.MINE ? MINE : CALL));
		}
		if (!cell.tip().isEmpty()) tip(box, cell.tip());
		return box;
	}

	private static Surface fill(int colour) {
		return Surface.flat(colour).and((graphics, c) -> graphics.fill(c.x(), c.y() + c.height() - 1, c.x() + c.width(), c.y() + c.height(), UNDER_LINE));
	}

	private Cell cell(ShaftModel.Row row, Col col) {
		boolean priced = row.perFine() != null;
		return switch (col.kind()) {
			case NAME -> new Cell(ShaftNames.defaults().colorCode(row.gem().code()) + row.gem().name(), null, CalculatorTips.gemTip(row));
			case FROM -> new Cell(!priced ? "§8no price" : grey ? CalculatorParts.DASH : from(row), null, List.of());
			case CAMPFIRE -> campfire(row, priced);
			case LAPIS -> priced ? lapis(row, col.lapis()) : new Cell(CalculatorParts.DASH, null, List.of());
			case KEY -> key(row, col.key());
		};
	}

	private String from(ShaftModel.Row row) {
		if (row.mineFrom() == null) return GuideText.never(worth.metal());
		return "§f" + (brief && row.mineFrom() > worth.metal().least() ? String.valueOf(row.mineFrom()) : GuideText.from(worth.metal(), row.mineFrom()));
	}

	private Cell campfire(ShaftModel.Row row, boolean priced) {
		if (worth.campfireCost() == null) return new Cell(priced ? "§8no price" : CalculatorParts.DASH, null, List.of());
		if (!priced) return new Cell(CalculatorParts.DASH, null, List.of());
		return new Cell(grey ? CalculatorParts.DASH : GuideText.campfire(worth, row), null, CalculatorTips.campfireTip(worth, row, grey));
	}

	private Cell lapis(ShaftModel.Row row, int lapis) {
		ShaftModel.Shaft shaft = row.lapis().get(lapis);
		Verdict.State state = Verdict.State.of(shaft.gain(), worth.band(shaft));
		Unsure.Why why = unsure.of(row.gem().code(), lapis);
		return new Cell(coins(shaft.gain(), state) + (why == null ? "" : "?"), grey ? null : state, why == null ? List.of() : CalculatorTips.unsureTip(worth, row, lapis, why));
	}

	private Cell key(ShaftModel.Row row, String type) {
		Double gain = CalculatorTips.keyGain(worth, row, type);
		if (gain == null) return new Cell(CalculatorParts.DASH, null, List.of());
		List<String> tip = CalculatorTips.keyTip(worth, row, type, grey);
		Verdict.State state = Verdict.State.of(gain, worth.keyBand());
		return grey ? new Cell(CalculatorParts.DASH, null, tip) : new Cell(coins(gain, state), state, tip);
	}

	// a loss is grey, so the green and yellow ones stand out
	private String coins(double gain, Verdict.State state) {
		return (grey || state == Verdict.State.SKIP && !legacy ? GuideText.GREY : state.colour()) + Coins.signed(gain);
	}

	FlowLayout legend(PageHost host) {
		FlowLayout legend = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(GuideBoxes.HEIGHT));
		legend.verticalAlignment(VerticalAlignment.CENTER);
		legend.margins(Insets.top(4));
		UIComponent about = label("§7Gain over leaving");
		about.margins(Insets.of(0, 0, look.cellPad(), 6));
		tip(about, CalculatorTips.GAIN_TIP);
		legend.child(about);
		legend.child(CalculatorParts.cellsButton(host));
		legend.child(Parts.space());
		if (grey) return legend;
		for (Verdict.State state : Verdict.State.values()) {
			FlowLayout swatch = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
			swatch.surface(Surface.flat(swatch(state)).and(Surface.outline(SWATCH_EDGE)));
			swatch.margins(Insets.of(0, 0, 12, 4));
			UIComponent name = label("§7" + state.label(worth.metal()));
			tip(swatch, CalculatorTips.stateTip(worth, state));
			tip(name, CalculatorTips.stateTip(worth, state));
			legend.child(swatch);
			legend.child(name);
		}
		return legend;
	}

	private int swatch(Verdict.State state) {
		if (legacy) return CalculatorTips.legacyColour(state);
		return switch (state) {
			case MINE -> MINE;
			case CLOSE -> CALL;
			case SKIP -> 0;
		};
	}
}
