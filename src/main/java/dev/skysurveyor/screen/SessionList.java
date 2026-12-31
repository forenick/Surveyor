package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudColor;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.FlaskUse;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;

// the rows of the Sessions page: one per session, or one per day that opens to its sessions
final class SessionList {
	static final int NAME_ROOM = 100;
	private static final int DAY_GAP = 3;
	private static final int DAY_ROOM = 6;
	private static final int ICON_GAP = 2;
	private static final int GEM_GAP = 4;
	private static final int GROUP_BAR = 3;
	private static final int TIP_WIDTH = 200;

	// a day's key is its first session's, below zero
	private record Row(SessionSum sum, long key, String day, boolean newDay, String name, FiestaUse fiesta, FlaskUse flask) {
		boolean isDay() {
			return key < 0;
		}

		List<Long> ids() {
			return sum.sessions().stream().map(SessionSummary::id).toList();
		}
	}

	private final PageHost host;
	private final JournalData data;
	private final ItemIcons icons;
	private final Picked<Long> picked;
	private final GroupEdit editGroup;
	private final Font font = Minecraft.getInstance().font;
	private final PickTable<Long> pickTable;
	private final Set<Long> openDays = new HashSet<>();
	private List<Row> rows = List.of();
	private Metrics look;
	private KeptScroll scroll;
	private Long shown;
	private boolean revealShown;
	private double dragY = Double.NaN;

	SessionList(PageHost host, JournalData data, ItemIcons icons, Picked<Long> picked, GroupEdit editGroup) {
		this.host = host;
		this.data = data;
		this.icons = icons;
		this.picked = picked;
		this.editGroup = editGroup;
		pickTable = new PickTable<>(picked, (position, index) -> surface(index));
	}

	interface GroupEdit {
		void open(long member, UIComponent bar);
	}

	private static boolean byDay() {
		return Surveyor.SETTINGS.get().journal().byDay();
	}

	boolean pointsAtDay() {
		return shown != null && shown < 0 && byDay();
	}

	SessionSum pointed() {
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		List<SessionSummary> sessions = data.sessions();
		if (pointsAtDay()) {
			List<SessionSummary> day = days(sessions).stream().filter(d -> d.getFirst().id() == -shown).findFirst().orElse(null);
			if (day != null) return SessionSum.of(counted(day), money.of(counted(day)));
		}
		SessionSummary session = sessions.stream().filter(s -> shown != null && s.id() == shown).findFirst().orElse(sessions.getFirst());
		return SessionSum.of(List.of(session), money.of(session));
	}

	private static List<List<SessionSummary>> days(List<SessionSummary> sessions) {
		List<List<SessionSummary>> days = new ArrayList<>();
		String last = null;
		for (SessionSummary session : sessions) {
			String day = day(session.start());
			if (!day.equals(last)) days.add(new ArrayList<>());
			days.getLast().add(session);
			last = day;
		}
		return days;
	}

	// archived sessions don't count in their day, unless there is nothing else in it
	private static List<SessionSummary> counted(List<SessionSummary> day) {
		List<SessionSummary> kept = day.stream().filter(s -> !JournalData.archived(s)).toList();
		return kept.isEmpty() ? day : kept;
	}

	List<Long> members(SessionBook.Group group) {
		Set<Long> there = data.sessions().stream().map(SessionSummary::id).collect(Collectors.toSet());
		return group.sessions().stream().filter(there::contains).toList();
	}

	private List<Row> rows() {
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		List<Row> out = new ArrayList<>();
		for (List<SessionSummary> day : days(data.sessions())) {
			long key = -day.getFirst().id();
			String date = day(day.getFirst().start());
			if (byDay()) {
				List<SessionSummary> counted = counted(day);
				String name = SessionsPage.count(counted.size());
				out.add(row(SessionSum.of(counted, money.of(counted)), key, date, true, "§7" + name));
				if (!openDays.contains(key)) continue;
			}
			for (SessionSummary session : day) {
				String name = book.name(session.id());
				out.add(row(SessionSum.of(List.of(session), money.of(session)), session.id(), date, !byDay() && session == day.getFirst(),
						"§f" + (name == null ? clock(session.start()) : ScreenParts.clip(font, name, NAME_ROOM))));
			}
		}
		return out;
	}

	private static Row row(SessionSum sum, long key, String day, boolean newDay, String name) {
		List<JournalEntry> shafts = sum.sessions().stream().flatMap(s -> s.entries().stream()).toList();
		return new Row(sum, key, day, newDay, name, FiestaUse.of(shafts), FlaskUse.of(shafts));
	}

	FlowLayout build(Metrics look, int width, Double average) {
		this.look = look;
		rows = rows();
		List<ListTable.Column> columns = new ArrayList<>(List.of(SessionColumns.SESSION));
		SessionColumns.shown(Surveyor.SETTINGS.get().journalLayout()).forEach(id -> columns.add(SessionColumns.SET.of(id)));
		String[][] texts = new String[rows.size()][columns.size()];
		int[] content = new int[columns.size()];
		int dayWidth = rows.stream().mapToInt(r -> font.width(r.day())).max().orElse(0) + DAY_ROOM;
		for (int r = 0; r < rows.size(); r++) {
			Row row = rows.get(r);
			content[0] = Math.max(content[0], dayWidth + ListTable.PART_GAP + font.width(row.name()) + marks(row));
			for (int c = 1; c < content.length; c++) {
				String id = columns.get(c).key();
				texts[r][c] = SessionColumns.text(id, row.sum(), average, data.allTimeSpawn());
				int needs = id.equals(SessionColumns.GEMS) ? minedWidth(row.sum().mined()) : font.width(texts[r][c]);
				content[c] = Math.max(content[c], needs + (id.equals(SessionColumns.RATE) ? UpArrow.WIDTH + ListTable.PART_GAP : 0));
			}
		}
		ListTable table = new ListTable(look, ListTable.fit(font, look, columns, content, width - KeptScroll.GUTTER));
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.padding(Insets.right(KeptScroll.GUTTER));
		pickTable.startRows();
		for (int r = 0; r < rows.size(); r++) {
			ListRow view = view(table, rows.get(r), texts[r], columns, dayWidth, average);
			if (r > 0 && rows.get(r).newDay()) view.margins(Insets.top(DAY_GAP));
			if (!rows.get(r).isDay()) pickTable.add(rows.get(r).key(), view, r, r);
			else if (!openDays.contains(rows.get(r).key())) for (long id : rows.get(r).ids()) pickTable.add(id, view, r, r);
			body.child(view);
		}
		pickTable.endRows();
		pickTable.paint();
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		out.child(table.titles());
		scroll = host.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag("sessions");
		out.child(scroll);
		if (revealShown) reveal();
		revealShown = false;
		return out;
	}

	private static int marks(Row row) {
		return (row.fiesta().any() ? FlaskMark.WIDTH + ListTable.PART_GAP : 0) + (row.flask().any() ? FlaskMark.WIDTH + ListTable.PART_GAP : 0);
	}

	private Surface surface(int index) {
		Row row = rows.get(index);
		if (!on(row)) return Parts.ROW;
		boolean top = index == 0 || row.newDay() || !on(rows.get(index - 1));
		boolean bottom = index == rows.size() - 1 || rows.get(index + 1).newDay() || !on(rows.get(index + 1));
		return Parts.picked(top, bottom);
	}

	private boolean on(Row row) {
		return row.ids().stream().allMatch(picked::contains);
	}

	private ListRow view(ListTable table, Row row, String[] texts, List<ListTable.Column> columns, int dayWidth, Double average) {
		ListRow view = new ListRow(look.row(), () -> picked.isEmpty() && shown != null && shown == row.key(), () -> point(row.key()));
		for (int c = 0; c < columns.size(); c++) {
			ListTable.Column column = columns.get(c);
			if (!table.has(column)) continue;
			view.child(switch (column.key()) {
				case "session" -> sessionCell(table, column, row, dayWidth);
				case SessionColumns.GEMS -> table.cell(column, mined(row.sum().mined()));
				case SessionColumns.LAPIS -> table.cell(column, Parts.lapis(texts[c]));
				case SessionColumns.RATE -> SessionSum.better(row.sum().worth().perHour(), average) ? table.cell(column, new UpArrow(), label(texts[c]))
						: table.text(column, texts[c]);
				default -> table.text(column, texts[c]);
			});
		}
		boolean archived = row.sum().sessions().stream().allMatch(JournalData::archived);
		if (archived) grey(view);
		List<Component> tip = tip(row, archived);
		if (!tip.isEmpty()) view.tooltip(tip);
		SessionBook.Group group = row.isDay() ? null : Surveyor.JOURNAL.sessionBook().group(row.key());
		if (group != null) view.child(groupBar(group, row.key()));
		view.mouseDown().subscribe((event, doubleClick) -> press(row, event));
		return view;
	}

	private void point(long key) {
		if (!picked.isEmpty()) return;
		shown = key;
		host.answerChanged();
	}

	private boolean press(Row row, MouseButtonEvent event) {
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			if (!row.isDay()) {
				host.openSession(row.sum().sessions().getFirst());
				return true;
			}
			if (!openDays.remove(row.key())) openDays.add(row.key());
			host.rebuild(true);
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
		if (row.isDay() && openDays.contains(row.key())) {
			pickDay(row, event.hasControlDown() || event.hasShiftDown());
			return true;
		}
		dragY = Double.NaN;
		pickTable.down(row.ids().getFirst(), event.hasControlDown(), event.hasShiftDown());
		return true;
	}

	private void pickDay(Row row, boolean more) {
		String day = row.day();
		picked.pickAll(data.sessions().stream().filter(s -> day(s.start()).equals(day)).map(SessionSummary::id).toList(), more);
		host.rebuild(true);
	}

	private FlowLayout sessionCell(ListTable table, ListTable.Column column, Row row, int dayWidth) {
		FlowLayout date = UIContainers.horizontalFlow(Sizing.fixed(dayWidth), Sizing.content());
		if (row.newDay()) {
			LabelComponent day = label(row.day());
			day.cursorStyle(CursorStyle.HAND);
			day.mouseEnter().subscribe(() -> day.color(Color.ofRgb(ScreenLook.onRgb())));
			day.mouseLeave().subscribe(() -> day.color(Color.WHITE));
			if (!row.isDay()) day.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
				pickDay(row, event.hasControlDown() || event.hasShiftDown());
				return true;
			});
			date.child(day);
		}
		FlowLayout cell = table.cell(column, date, label(row.name()));
		if (row.fiesta().any()) cell.child(FiestaMark.of(row.fiesta()));
		if (row.flask().any()) cell.child(FlaskMark.of(row.flask()));
		return cell;
	}

	private String amount(MinedGems gems) {
		return gems.amount(icons) + (look.wide() ? " " + gems.gem() : "");
	}

	private int minedWidth(List<MinedGems> mined) {
		int width = font.width(MinedGems.more(mined));
		for (MinedGems gems : MinedGems.inRow(mined)) width += ItemSprite.SIZE + 2 * ICON_GAP + GEM_GAP + font.width(amount(gems));
		return width;
	}

	private UIComponent mined(List<MinedGems> mined) {
		if (mined.isEmpty()) return label("§7-");
		FlowLayout out = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		out.verticalAlignment(VerticalAlignment.CENTER);
		out.gap(ICON_GAP);
		for (MinedGems gems : MinedGems.inRow(mined)) {
			out.child(UIComponents.item(icons.stack(GemYield.fineName(gems.gem()))));
			UIComponent text = label(amount(gems));
			text.margins(Insets.right(GEM_GAP));
			out.child(text);
		}
		if (!MinedGems.more(mined).isEmpty()) out.child(label(MinedGems.more(mined)));
		return out;
	}

	private List<Component> tip(Row row, boolean archived) {
		List<Component> tip = new ArrayList<>();
		if (row.isDay()) return tip;
		SessionSummary session = row.sum().sessions().getFirst();
		if (Surveyor.JOURNAL.sessionBook().name(session.id()) != null) tip.add(Component.literal("§f" + row.day() + " " + clock(session.start())));
		if (session.breakMillis() > 0) {
			tip.add(Component.literal("§7Start to end §f" + Format.duration(session.lengthMillis())));
			tip.add(Component.literal("§7Breaks left out §f" + Format.duration(session.breakMillis())));
		}
		String withMeter = CoinBreakdown.withMeter(row.sum().worth());
		if (withMeter != null) tip.add(Component.literal("§7" + CoinBreakdown.WITH_METER + " " + withMeter));
		if (archived) tip.add(Component.literal("§7Archived. Right-click it to restore it"));
		return tip;
	}

	static void grey(ParentUIComponent parent) {
		for (UIComponent child : parent.children()) {
			if (child instanceof LabelComponent text) text.text(Component.literal("§8" + ScreenParts.strip(text.text().getString())));
			else if (child instanceof ParentUIComponent inner) grey(inner);
		}
	}

	private UIComponent groupBar(SessionBook.Group group, long id) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(GROUP_BAR), Sizing.fixed(look.row()));
		bar.positioning(Positioning.absolute(0, 0));
		bar.surface(Surface.flat(HudColor.argb(group.color())));
		bar.cursorStyle(CursorStyle.HAND);
		List<Component> tip = new ArrayList<>();
		tip.add(Component.literal("§" + group.color() + (group.name() == null ? SessionsPage.count(group.sessions().size()) : group.name())));
		if (group.note() != null) {
			for (String line : group.note().split("\n")) ScreenParts.wrap(font, TIP_WIDTH, "§7", line).forEach(l -> tip.add(Component.literal(l)));
		}
		bar.tooltip(tip);
		bar.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				picked.pickAll(members(group), event.hasControlDown() || event.hasShiftDown());
				host.rebuild(true);
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
			editGroup.open(id, bar);
			return true;
		});
		return bar;
	}

	boolean key(KeyEvent key) {
		if (rows.isEmpty()) return false;
		if (key.isSelectAll()) {
			picked.pickAll(data.sessions().stream().map(SessionSummary::id).toList(), false);
			host.rebuild(true);
			return true;
		}
		int at = shown == null ? -1 : rows.stream().map(Row::key).toList().indexOf(shown);
		if (key.isConfirmation() && at >= 0) {
			Row row = rows.get(at);
			if (row.isDay()) return false;
			host.openSession(row.sum().sessions().getFirst());
			return true;
		}
		if (!key.isUp() && !key.isDown()) return false;
		int next = Math.clamp(at + (key.isDown() ? 1 : -1), 0, rows.size() - 1);
		point(rows.get(next).key());
		reveal();
		return true;
	}

	// back from an open session: its row is the one to look at
	void show(long session) {
		shown = session;
		revealShown = true;
		if (!byDay()) return;
		for (List<SessionSummary> day : days(data.sessions())) if (day.stream().anyMatch(s -> s.id() == session)) openDays.add(-day.getFirst().id());
	}

	private void reveal() {
		int at = rows.stream().map(Row::key).toList().indexOf(shown);
		if (at < 0 || scroll == null) return;
		int top = 0;
		for (int r = 1; r <= at; r++) top += look.row() + (rows.get(r).newDay() ? DAY_GAP : 0);
		scroll.reveal(top, top + look.row(), look.row());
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

	boolean release(MouseButtonEvent release) {
		if (!picked.dragging() || release.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
		if (picked.up() == Picked.Click.EMPTY) picked.pickRow(pickTable.pressed());
		host.rebuild(true);
		return true;
	}
}
