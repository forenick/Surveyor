package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.MouseButtonEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.IconRules;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.data.SkyblockItems;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.FlaskUse;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.journal.OutsideMining;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.ScreenParts.label;

// the shafts of one session: the mined ones, a row that folds the others, and what was mined outside them
final class ShaftList {
	interface Host {
		void open(JournalEntry shaft);

		boolean isOpen(JournalEntry shaft);

		void editLayout();
	}

	private static final int GROUP_GAP = 3;
	private static final int INDENT = 8;
	private static final String UNKNOWN_ICON = "Skeleton Key";
	private static String sort; // null = the order they were played
	private static boolean flipped;

	private record Row(JournalEntry shaft, int index, boolean folded, FlowLayout view) {
	}

	private final PageHost host;
	private final Host page;
	private final JournalData data;
	private final ItemIcons icons;
	private final Picked<Long> picked;
	private final PickTable<Long> pickTable;
	private final Set<Long> openFolds = new HashSet<>();
	private final Font font = Minecraft.getInstance().font;
	private final List<Row> rows = new ArrayList<>();
	private SessionSummary session;
	private List<Double> coins = List.of();
	private Metrics look;
	private ListTable table;
	private List<ListTable.Column> columns = List.of();
	private boolean corpseNames;
	private KeptScroll scroll;
	private double dragY = Double.NaN;

	ShaftList(PageHost host, Host page, JournalData data, ItemIcons icons, Picked<Long> picked) {
		this.host = host;
		this.page = page;
		this.data = data;
		this.icons = icons;
		this.picked = picked;
		pickTable = new PickTable<>(picked, (position, index) -> surface(position));
	}

	List<JournalEntry> order() {
		return rows.stream().map(Row::shaft).toList();
	}

	void on(SessionSummary now) {
		if (session == null || now == null || session.id() != now.id()) rows.clear();
		session = now;
	}

	FlowLayout build(Metrics look, int width) {
		this.look = look;
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		List<JournalEntry> shafts = session.entries();
		coins = shafts.stream().map(money::withSales).toList();
		boolean grouped = Surveyor.SETTINGS.get().journal().groupNotMined();
		NotMined.Split played = NotMined.split(shafts, IntStream.range(0, shafts.size()).toArray(), grouped);
		NotMined.Sums sums = played == null ? null : NotMined.sums(shafts, played.fold(), coins, Surveyor.MONEY.excluded()::has);
		List<FlaskUse.Stretch> flasks = FlaskUse.stretches(shafts);
		int gutter = flasks.isEmpty() ? 0 : FlaskLine.GUTTER;
		table = measure(sums, width - KeptScroll.GUTTER - gutter);
		// only a column that's shown can sort, so the columns are picked first
		int[] order = order(shafts);
		NotMined.Split split = NotMined.split(shafts, order, grouped);
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.padding(Insets.right(KeptScroll.GUTTER));
		fill(body, split == null ? order : split.mined(), split == null ? new int[0] : split.fold(), sums, gutter);
		// a line joins shafts played in a row, and those only sit together in time order
		if (timeOrder(order)) flaskLines(flasks);
		if (!session.mining().isEmpty()) body.child(outside(money, gutter));
		stash(body);
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		out.child(titles(gutter));
		scroll = host.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag("shafts");
		return out.child(scroll);
	}

	private int[] order(List<JournalEntry> shafts) {
		String by = sort != null && columns.stream().anyMatch(c -> c.key().equals(sort)) ? sort : null;
		return ShaftCells.shaftOrder(shafts, coins, by, flipped, Surveyor.MONEY.settings().metalTierUsed().tier());
	}

	private ListTable measure(NotMined.Sums sums, int room) {
		columns = new ArrayList<>(List.of(ShaftColumns.SHAFT));
		for (String id : ShaftColumns.shown(Surveyor.SETTINGS.get().journalLayout())) {
			ListTable.Column column = ShaftColumns.SET.of(id);
			if (id.equals(ShaftColumns.MINED) && !look.wide()) column = new ListTable.Column(id, "Fine", true, column.weight(), 0);
			boolean empty = ShaftColumns.leavesWhenEmpty(id) && IntStream.range(0, session.shafts()).allMatch(i -> ScreenParts.strip(text(id, i)).equals("-"));
			if (!empty) columns.add(column);
		}
		ListTable.Fit full = ListTable.fit(font, look, columns, content(sums, true), room);
		ListTable.Fit brief = ListTable.fit(font, look, columns, content(sums, false), room);
		// names in full only when they push no other column off
		corpseNames = full.columns().size() == brief.columns().size() && Arrays.stream(full.widths()).sum() <= room;
		return new ListTable(look, corpseNames ? full : brief);
	}

	private String text(String id, int index) {
		JournalEntry shaft = session.entries().get(index);
		return ShaftColumns.text(id, shaft, index, coins.get(index), data.usualEfficiency(shaft.shaftType()));
	}

	private int[] content(NotMined.Sums sums, boolean names) {
		int[] content = new int[columns.size()];
		for (int i = 0; i < session.shafts(); i++) {
			JournalEntry shaft = session.entries().get(i);
			int name = ItemSprite.SIZE + ListTable.PART_GAP + font.width(JournalText.shaftCell(shaft)) + (NotMined.of(shaft) ? INDENT : 0);
			content[0] = Math.max(content[0], name);
			for (int c = 1; c < content.length; c++) {
				String id = columns.get(c).key();
				int needs = id.equals(ShaftColumns.CORPSES) ? CorpseText.width(font, CorpseCounts.of(shaft), names) : font.width(text(id, i));
				content[c] = Math.max(content[c], needs);
			}
		}
		if (sums == null) return content;
		content[0] = Math.max(content[0], ItemSprite.SIZE + ListTable.PART_GAP + font.width(foldName(sums)));
		for (int c = 1; c < content.length; c++) {
			String id = columns.get(c).key();
			content[c] = Math.max(content[c], id.equals(ShaftColumns.CORPSES) ? CorpseText.width(font, CorpseText.looted(sums.corpses()), names) : font.width(ShaftColumns.text(id, sums)));
		}
		return content;
	}

	private FlowLayout titles(int gutter) {
		FlowLayout titles = table.titles(column -> {
			if (!column.key().equals(sort)) return "§7" + column.title();
			String arrow = ShaftCells.ascending(column.key(), flipped) ? "▲" : "▼";
			return column.right() ? "§f" + arrow + " " + column.title() : "§f" + column.title() + " " + arrow;
		}, (column, cell) -> {
			ScreenParts.tip(cell, ShaftColumns.tips(column.key()).stream().map(line -> "§7" + line).toList());
			cell.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) page.editLayout();
				else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) sortBy(column.key());
				else return false;
				return true;
			});
		});
		FlaskLine.gutter(titles, gutter);
		return titles;
	}

	// first click sorts, the second turns it around, the third goes back to the order played
	private void sortBy(String key) {
		if (!key.equals(sort)) {
			sort = key;
			flipped = false;
		} else if (!flipped) {
			flipped = true;
		} else {
			sort = null;
		}
		host.rebuild(true);
	}

	private void fill(FlowLayout body, int[] mined, int[] fold, NotMined.Sums sums, int gutter) {
		rows.clear();
		pickTable.startRows();
		for (int i : mined) add(body, i, false, gutter);
		if (sums != null && fold.length > 0) {
			boolean open = openFolds.contains(session.id());
			List<JournalEntry> shafts = Arrays.stream(fold).mapToObj(session.entries()::get).toList();
			FlowLayout view = foldRow(sums, shafts, open);
			FlaskLine.gutter(view, gutter);
			body.child(view);
			if (open) for (int i : fold) add(body, i, true, gutter);
			else for (JournalEntry shaft : shafts) pickTable.add(shaft.enteredAt(), view, -1, -1);
		}
		pickTable.endRows();
		pickTable.paint();
	}

	private void add(FlowLayout body, int index, boolean folded, int gutter) {
		JournalEntry shaft = session.entries().get(index);
		FlowLayout view = shaftRow(shaft, index, folded);
		FlaskLine.gutter(view, gutter);
		pickTable.add(shaft.enteredAt(), view, rows.size(), index);
		rows.add(new Row(shaft, index, folded, view));
		body.child(view);
	}

	private Surface surface(int position) {
		if (position < 0) return picked.isEmpty() || !foldedPicked() ? Parts.ROW : Parts.picked(true, true);
		if (!on(position)) return Parts.ROW;
		boolean fold = rows.get(position).folded();
		boolean top = position == 0 || !on(position - 1) || rows.get(position - 1).folded() != fold;
		boolean bottom = position == rows.size() - 1 || !on(position + 1) || rows.get(position + 1).folded() != fold;
		return Parts.picked(top, bottom);
	}

	private boolean on(int position) {
		return picked.contains(rows.get(position).shaft().enteredAt());
	}

	private boolean foldedPicked() {
		return session.entries().stream().filter(NotMined::of).allMatch(shaft -> picked.contains(shaft.enteredAt()));
	}

	private FlowLayout shaftRow(JournalEntry shaft, int index, boolean folded) {
		FlowLayout row = new ListRow(look.row(), () -> page.isOpen(shaft), () -> { });
		Double usual = data.usualEfficiency(shaft.shaftType());
		for (ListTable.Column column : columns) {
			if (!table.has(column)) continue;
			row.child(switch (column.key()) {
				case "shaft" -> name(column, shaft, folded);
				case ShaftColumns.CORPSES -> table.cell(column, CorpseText.cell(font, CorpseCounts.of(shaft), corpseNames));
				case ShaftColumns.EFFICIENCY -> {
					FlowLayout cell = table.text(column, text(column.key(), index));
					if (EfficiencyStats.slow(Efficiency.shown(shaft.mining()), usual)) ScreenParts.tip(cell, List.of(ShaftPanel.usual(shaft, usual)));
					yield cell;
				}
				default -> table.text(column, text(column.key(), index));
			});
		}
		if (Surveyor.MONEY.excluded().has(shaft)) leftOut(row, false);
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				picked.clear();
				page.open(shaft);
				return true;
			}
			return event.button() == InputConstants.MOUSE_BUTTON_RIGHT && press(shaft, event);
		});
		return row;
	}

	private boolean press(JournalEntry shaft, MouseButtonEvent event) {
		dragY = Double.NaN;
		pickTable.down(shaft.enteredAt(), event.hasControlDown(), event.hasShiftDown());
		return true;
	}

	private FlowLayout name(ListTable.Column column, JournalEntry shaft, boolean folded) {
		FlowLayout cell = table.cell(column, UIComponents.item(icons.stack(icon(shaft))), label(JournalText.shaftCell(shaft)));
		if (folded) cell.child(0, UIContainers.horizontalFlow(Sizing.fixed(INDENT - ListTable.PART_GAP), Sizing.fixed(1)));
		return cell;
	}

	// a shaft looks like what's mined in it. a Vanguard shaft has no gem, so it gets its corpse's key
	static String icon(JournalEntry shaft) {
		return icon(shaft.shaftType() == null ? "" : ShaftNames.defaults().name(shaft.shaftType()));
	}

	static String icon(String name) {
		String gem = GemYield.fineName(name);
		if (SkyblockItems.defaults().get(gem) != null) return gem;
		String metal = "Refined " + name;
		return IconRules.defaults().has(metal) ? metal : UNKNOWN_ICON;
	}

	private static String foldName(NotMined.Sums sums) {
		return "§7" + sums.shafts() + " not mined";
	}

	private FlowLayout foldRow(NotMined.Sums sums, List<JournalEntry> shafts, boolean open) {
		FlowLayout row = new ListRow(look.row(), () -> false, () -> { });
		row.margins(Insets.top(GROUP_GAP));
		for (ListTable.Column column : columns) {
			if (!table.has(column)) continue;
			row.child(switch (column.key()) {
				case "shaft" -> {
					FlowLayout arrow = UIContainers.horizontalFlow(Sizing.fixed(ItemSprite.SIZE), Sizing.content());
					arrow.padding(Insets.left(ItemSprite.SIZE / 2 - 3));
					arrow.child(label(open ? "§7▼" : "§7▶"));
					yield table.cell(column, arrow, label(foldName(sums)));
				}
				case ShaftColumns.CORPSES -> table.cell(column, CorpseText.cell(font, CorpseText.looted(sums.corpses()), corpseNames));
				default -> table.text(column, ShaftColumns.text(column.key(), sums));
			});
		}
		Excluded excluded = Surveyor.MONEY.excluded();
		if (shafts.stream().allMatch(excluded::has)) leftOut(row, true);
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				if (!openFolds.remove(session.id())) openFolds.add(session.id());
				host.rebuild(true);
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
			if (!open) return press(shafts.getFirst(), event);
			picked.pickAll(shafts.stream().map(JournalEntry::enteredAt).toList(), event.hasControlDown() || event.hasShiftDown());
			host.rebuild(true);
			return true;
		});
		return row;
	}

	private static void leftOut(FlowLayout row, boolean more) {
		SessionList.grey(row);
		ScreenParts.tip(row, List.of("§fNot in the money totals", "§7Right-click to count " + (more ? "them" : "it") + " again"));
	}

	private FlowLayout outside(SessionMoney sessionMoney, int gutter) {
		MoneyStats money = sessionMoney.breakdown(session);
		Map<String, Double> fine = OutsideMining.fineGems(session.mining(), TextPatterns.defaults());
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.row()));
		row.surface(Parts.ROW);
		row.margins(Insets.top(GROUP_GAP));
		FlaskLine.gutter(row, gutter);
		int before = 0;
		boolean named = false;
		for (ListTable.Column column : columns) {
			if (!table.has(column)) continue;
			boolean gems = column.key().equals(ShaftColumns.MINED);
			if (!named && (gems || column.key().equals(ShaftColumns.COINS))) {
				row.child(table.wide(before, label("§fOutside shafts")));
				named = true;
			}
			if (!named) {
				before += table.width(column);
				continue;
			}
			FlowLayout cell = table.text(column, gems ? fine.isEmpty() ? "§7-" : "§f" + Format.decimal(fine.values().stream().mapToDouble(Double::doubleValue).sum())
					: column.key().equals(ShaftColumns.COINS) ? coinText(money.outside()) : "");
			row.child(cell);
		}
		if (!named) row.child(table.wide(before, label("§fOutside shafts")));
		ScreenParts.withTips(row, TooltipLines.of(CoinBreakdown.outside(money, host.screen().height - 10)));
		return row;
	}

	private void stash(FlowLayout body) {
		long stashed = Surveyor.JOURNAL.stashed(session.id());
		if (stashed <= 0) return;
		LabelComponent note = ScreenParts.wrapped("§7" + Coins.whole(stashed) + " items went to the stash (a sack is full). Not counted.");
		note.margins(Insets.of(5, 0, look.cellPad(), 0));
		body.child(note);
	}

	private static boolean timeOrder(int[] order) {
		boolean up = true;
		boolean down = true;
		for (int k = 1; k < order.length; k++) {
			if (order[k] < order[k - 1]) up = false;
			else down = false;
		}
		return up || down;
	}

	private void flaskLines(List<FlaskUse.Stretch> flasks) {
		for (int p = 0; p < rows.size(); p++) {
			Row row = rows.get(p);
			FlaskUse.Stretch flask = flasks.stream().filter(f -> f.has(row.index())).findFirst().orElse(null);
			if (flask == null) continue;
			boolean top = p == 0 || rows.get(p - 1).folded() != row.folded() || !flask.has(rows.get(p - 1).index());
			boolean bottom = p == rows.size() - 1 || rows.get(p + 1).folded() != row.folded() || !flask.has(rows.get(p + 1).index());
			List<Long> keys = session.entries().subList(flask.first(), flask.last() + 1).stream().map(JournalEntry::enteredAt).toList();
			FlaskLine.add(row.view(), top, bottom, flask.size(), add -> {
				picked.pickAll(keys, add);
				host.rebuild(true);
			});
		}
	}

	void pickAll() {
		picked.pickAll(session.entries().stream().map(JournalEntry::enteredAt).toList(), false);
		host.rebuild(true);
	}

	void reveal(JournalEntry shaft) {
		if (scroll == null) return;
		int top = 0;
		boolean inFold = false;
		for (Row row : rows) {
			if (row.folded() && !inFold) {
				inFold = true;
				top += look.row() + GROUP_GAP;
			}
			if (Objects.equals(row.shaft(), shaft)) {
				scroll.reveal(top, top + look.row(), look.row());
				return;
			}
			top += look.row();
		}
	}

	// opens the fold a shaft is in, so it can be shown
	void unfold(SessionSummary session, JournalEntry shaft) {
		if (NotMined.of(shaft)) openFolds.add(session.id());
	}

	boolean drag(MouseButtonEvent drag) {
		if (!picked.dragging()) return false;
		dragY = drag.y();
		dragPick();
		return true;
	}

	private void dragPick() {
		if (Double.isNaN(dragY) || scroll == null) return;
		pickTable.dragTo(scroll.clampY(dragY));
		host.answerChanged();
	}

	void tick() {
		if (picked.dragging() && scroll != null && !Double.isNaN(dragY) && scroll.nudge(dragY)) dragPick();
	}

	// a right click on one row leaves it out of the money, or counts it again
	boolean release(MouseButtonEvent release) {
		if (!picked.dragging() || release.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
		List<Long> pressed = pickTable.pressedRow();
		if (picked.up() == Picked.Click.EMPTY) leaveOut(session.entries().stream().filter(shaft -> pressed.contains(shaft.enteredAt())).toList());
		host.rebuild(true);
		return true;
	}

	static void leaveOut(List<JournalEntry> shafts) {
		List<JournalEntry> can = shafts.stream().filter(Surveyor.MONEY::canExclude).toList();
		Excluded excluded = Surveyor.MONEY.excluded();
		if (!can.isEmpty()) Surveyor.MONEY.setExcluded(can, can.stream().anyMatch(shaft -> !excluded.has(shaft)));
	}
}
