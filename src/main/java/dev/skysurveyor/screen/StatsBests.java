package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.PersonalBests.Per;
import dev.skysurveyor.journal.PersonalBests.Result;
import dev.skysurveyor.journal.PersonalBests.Stat;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// the personal bests of Stats: the pointed one is the answer, Edit makes the list yours
final class StatsBests {
	private static final ListTable.Column GRIP = new ListTable.Column("grip", "", false, 0, 0);
	private static final ListTable.Column NAME = new ListTable.Column("name", "Personal best", false, 1, 0);
	private static final ListTable.Column BEST = new ListTable.Column("best", "Best", true, 0, 0);
	private static final ListTable.Column WHEN = new ListTable.Column("when", "When", true, 0, 0);
	private static final ListTable.Column REMOVE = new ListTable.Column("remove", "", true, 0, 0);
	private static final int GRIP_WIDTH = 9;
	private static final int CONTROL = 20;
	private static final int NARROW_CONTROL = 19;
	private static final int CONTROLS_TOP = 6;
	private static final int NAME_BOX = 110;
	private static final int TITLE_ROOM = 120;

	private final PageHost host;
	private final Font font = Minecraft.getInstance().font;
	private final PbResults results = new PbResults();
	private final PbBuilder builder;
	private final List<FlowLayout> rows = new ArrayList<>();
	private JournalData.Stats range;
	private KeptScroll scroll;
	private int shown = -1; // its place in the saved list, -1 = the first one with a value
	private boolean editing;
	private boolean resetArmed;
	private boolean keepArmed; // every rebuild disarms the reset, except the one its own first click makes
	private int dragged = -1;
	private double dragY;

	StatsBests(PageHost host) {
		this.host = host;
		builder = new PbBuilder(host, results);
	}

	void beforeBuild(JournalData.Stats now) {
		builder.beforeBuild();
		if (!keepArmed) resetArmed = false;
		keepArmed = false;
		if (now != range) {
			results.forget();
			builder.forget();
		}
		range = now;
		results.over(range.entries(), range.sessions());
	}

	boolean editing() {
		return editing;
	}

	boolean busy() {
		return builder.open() || dragged >= 0;
	}

	private static String name(Def def) {
		return PersonalBests.name(def, ShaftNames.defaults());
	}

	// nobody without a metal shaft needs the default list's row for one
	private boolean hidden(Def def) {
		return !editing && def.type() == Stat.SHAFT_METAL && def.shaft() == null && results.of(def).value() == null;
	}

	private int pointed() {
		List<Def> list = results.list();
		if (shown >= 0 && shown < list.size() && !hidden(list.get(shown))) return shown;
		for (int i = 0; i < list.size(); i++) if (results.of(list.get(i)).value() != null) return i;
		return list.isEmpty() ? -1 : 0;
	}

	private static boolean streak(Def def) {
		return def.type() != null && def.type().per() == Per.STREAK;
	}

	private static String best(Def def, Result result) {
		if (result.value() == null || def.type() == null) return "§7-";
		if (streak(def)) return "§f" + Math.round(result.value());
		return PbResults.colour(def, result) + PbResults.text(def, result).replace(" avg", " §7avg");
	}

	private static String when(Result result) {
		if (result.current() != null) return "now " + result.current();
		if (result.entry() != null) return when(result.entry().enteredAt());
		return result.session() == null ? "" : when(result.session().start());
	}

	private static String when(long millis) {
		return day(millis) + "  " + clock(millis);
	}

	Answer answer(Double average) {
		int at = pointed();
		if (at < 0) return new Answer("§fPersonal bests", "", "", "§7None yet", "");
		Def def = results.list().get(at);
		Result result = results.of(def);
		String name = name(def);
		String when = when(result);
		Answer answer;
		if (streak(def)) {
			answer = new Answer("", "", best(def, result), "§fshafts without one", "");
		} else if (result.session() != null) {
			answer = session(def, result, average);
		} else if (result.entry() != null) {
			Double coins = Surveyor.MONEY.sessionMoney().shaft(result.entry());
			answer = new Answer("", "", best(def, result), JournalText.shaftCell(result.entry()), coins == null || def.type() == Stat.SHAFT_COINS ? "" : "§7" + Coins.signed(coins) + " coins");
		} else {
			answer = new Answer("", "", "§7-", "§7Nothing yet", "");
		}
		return new Answer("§f" + ScreenParts.clip(font, name, TITLE_ROOM), "§7" + when, answer.big(), answer.line(), answer.lineSide())
				.strip(answer.line(), "§7" + name + (when.isEmpty() ? "" : ", " + when));
	}

	private static Answer session(Def def, Result result, Double average) {
		boolean coinRecord = def.type() == Stat.SESSION_COINS || def.type() == Stat.SESSION_COIN_RATE;
		Worth worth = Surveyor.MONEY.sessionMoney().of(result.session(), coinRecord ? def.shaft() : null);
		String coins = worth.coins() == null ? "" : "§f" + Coins.signed(worth.coins()) + " coins";
		String rate = worth.perHour() == null ? "" : Coins.format(worth.perHour());
		String usual = average == null ? "" : "§7average " + Coins.format(average);
		return switch (def.type()) {
			case SESSION_COIN_RATE -> new Answer("", "", JournalText.rate(result.value()) + " / h", coins, usual);
			case SESSION_COINS -> new Answer("", "", best(def, result), rate.isEmpty() ? "" : "§f" + rate + " coins / h", usual);
			default -> new Answer("", "", best(def, result), coins, rate.isEmpty() ? "" : "§7" + rate + " / h");
		};
	}

	List<FlowLayout> details(Metrics look) {
		int at = pointed();
		if (at < 0) return List.of();
		Def def = results.list().get(at);
		Result result = results.of(def);
		if (result.session() != null) {
			SessionSummary session = result.session();
			return List.of(Parts.part(Parts.section("That session"), Parts.value(look, "Time", "§f" + Format.duration(Surveyor.MONEY.sessionMoney().of(session).moneyMillis())),
					Parts.value(look, "Shafts", "§f" + session.shafts())));
		}
		if (result.entry() == null) return look.wide() ? List.of() : List.of(Parts.part(label("§7Nothing yet")));
		JournalEntry shaft = result.entry();
		if (streak(def)) {
			return List.of(Parts.part(Parts.section("Ended by"), Parts.value(look, label(JournalText.shaftCell(shaft)), "§7" + when(shaft.enteredAt()))));
		}
		return List.of(Parts.part(Parts.section("That shaft"), Parts.value(look, "Spawned in", JournalText.spawnCell(shaft.searchMillis())),
				Parts.value(look, "Inside", "§f" + Format.duration(shaft.durationMillis()))));
	}

	List<ButtonComponent> open() {
		int at = pointed();
		if (at < 0) return List.of();
		Result result = results.of(results.list().get(at));
		Runnable open = PbResults.open(host, result);
		return open == null ? List.of() : List.of(Parts.button(result.entry() == null ? "Open session" : "Open shaft", open));
	}

	List<ButtonComponent> buttons() {
		List<ButtonComponent> buttons = new ArrayList<>();
		if (!editing) {
			buttons.add(button("Edit", false, "§fAdd, remove or reorder personal bests", this::edit));
			return buttons;
		}
		if (!results.list().equals(PersonalBests.DEFAULTS)) {
			buttons.add(button(resetArmed ? "§cReally reset?" : "Reset", false,
					resetArmed ? "§fClick again to bring back the default list. This can't be undone" : "§fBack to the default list", this::reset));
		}
		buttons.add(button("+ Add", builder.open() && builder.isNew(), "§fMake your own personal best", builder::startNew));
		buttons.add(Parts.button("Done", this::edit));
		return buttons;
	}

	private static ButtonComponent button(String text, boolean on, String tip, Runnable click) {
		ButtonComponent button = Parts.button(text, on, click);
		tip(button, List.of(tip));
		return button;
	}

	private void edit() {
		editing = !editing;
		builder.drop();
		host.rebuild(true);
	}

	private void reset() {
		if (resetArmed) {
			results.save(PersonalBests.DEFAULTS);
			shown = -1;
		} else {
			resetArmed = true;
			keepArmed = true;
		}
		host.rebuild(true);
	}

	UIComponent list(Metrics look, int room) {
		List<Def> list = results.list();
		rows.clear();
		if (list.isEmpty()) return Parts.message("§7No personal bests in your list");
		List<ListTable.Column> columns = editing ? List.of(GRIP, NAME, BEST, WHEN, REMOVE) : List.of(NAME, BEST, WHEN);
		int[] content = new int[columns.size()];
		int taken = 0;
		for (int i = 0; i < content.length; i++) {
			ListTable.Column column = columns.get(i);
			if (column == NAME) continue;
			content[i] = column == GRIP ? GRIP_WIDTH : list.stream().mapToInt(def -> font.width(text(column, def))).max().orElse(0);
			taken += Math.max(content[i], font.width(column.title())) + 2 * look.cellPad() + 1;
		}
		int names = room - taken - 2 * look.cellPad() - 1;
		ListTable table = new ListTable(look, ListTable.fit(font, look, columns, content, room));
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.padding(Insets.right(KeptScroll.GUTTER));
		for (int i = 0; i < list.size(); i++) if (!hidden(list.get(i))) body.child(row(table, look, list.get(i), i, names));
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		out.child(table.titles());
		scroll = host.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag("bests");
		return out.child(scroll);
	}

	private String text(ListTable.Column column, Def def) {
		if (column == REMOVE) return "§7x";
		return column == BEST ? best(def, results.of(def)) : "§7" + when(results.of(def));
	}

	private FlowLayout row(ListTable table, Metrics look, Def def, int at, int room) {
		Result result = results.of(def);
		ListRow row = new ListRow(look.row(), () -> builder.open() ? builder.changes(def) : dragged >= 0 ? dragged == at : pointed() == at, () -> point(at));
		if (editing) row.child(grip(table, at));
		String name = name(def);
		String clipped = ScreenParts.clip(font, name, room);
		row.child(table.text(NAME, "§f" + clipped));
		row.child(table.text(BEST, text(BEST, def)));
		row.child(table.text(WHEN, text(WHEN, def)));
		if (editing) row.child(remove(table, def));
		if (!clipped.equals(name)) tip(row, List.of("§f" + name));
		Runnable click = editing ? () -> builder.start(def) : PbResults.open(host, result);
		if (click == null) row.cursorStyle(CursorStyle.POINTER);
		else ScreenParts.clickable(row, "personal best", click);
		rows.add(row);
		return row;
	}

	private FlowLayout grip(ListTable table, int at) {
		FlowLayout grip = table.cell(GRIP);
		grip.surface(ScreenParts.GRIP);
		tip(grip, List.of("§fDrag to move"));
		grip.cursorStyle(CursorStyle.MOVE);
		grip.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || builder.open()) return false;
			dragged = at;
			shown = at;
			host.answerChanged();
			dragY = event.y() + grip.y();
			return true;
		});
		return grip;
	}

	private FlowLayout remove(ListTable table, Def def) {
		FlowLayout cell = table.text(REMOVE, text(REMOVE, def));
		tip(cell, List.of("§fRemove"));
		ScreenParts.clickable(cell, "remove personal best", () -> {
			if (builder.changes(def)) builder.drop();
			results.remove(def);
			host.rebuild(true);
		});
		return cell;
	}

	private void point(int at) {
		// the answer isn't there while the builder is, and filling the panel again would take the focus out of the name
		if (builder.open() || dragged >= 0) return;
		shown = at;
		host.answerChanged();
	}

	Page.Panel panel() {
		if (!builder.open()) return null;
		return new Page.Panel(builder.isNew() ? "§fNew personal best" : "§fEdit personal best", "", this::controls,
				List.of(Parts.button("Cancel", builder::cancel), Parts.button(builder.isNew() ? "Add" : "Save", builder::save)));
	}

	private void controls(FlowLayout into) {
		Stat stat = builder.stat();
		FlowLayout controls = Parts.part(control("Value", drop(PbBuilder.VALUE, stat.displayName())));
		controls.margins(Insets.top(CONTROLS_TOP));
		if (stat.per() != Per.STREAK) {
			boolean lowest = builder.def().lowest();
			controls.child(control("Per", per("Shaft", Per.SHAFT), per("Session", Per.SESSION)));
			controls.child(control("Best is", Parts.button("Highest", !lowest, () -> builder.lowest(false)), Parts.button("Lowest", lowest, () -> builder.lowest(true))));
		}
		controls.child(control("Shaft", drop(PbBuilder.SHAFT, builder.shaftText())));
		controls.child(control("Name", builder.nameField(Sizing.fixed(NAME_BOX), PackButton.HEIGHT)));
		into.child(controls);
		into.child(Parts.section("Now"));
		Def def = builder.def();
		String best = best(def, results.of(def));
		LabelComponent name = label("");
		FlowLayout now = Parts.value(host.look(), name, best);
		int room = (host.wide() ? host.look().card() - 2 * AnswerView.PAD : 2 * NAME_BOX) - font.width(best) - CONTROLS_TOP;
		builder.preview((typed, result, text) -> name.text(Component.literal("§7" + ScreenParts.clip(font, text, room))));
		tip(now, List.of("§7" + builder.hint()));
		into.child(now);
	}

	private ButtonComponent per(String text, Per per) {
		Stat twin = builder.stat().in(per);
		ButtonComponent button = Parts.button(text, builder.stat().per() == per, () -> builder.stat(twin));
		button.active(twin != null);
		return button;
	}

	private ButtonComponent drop(String which, String text) {
		PackButton[] self = new PackButton[1];
		self[0] = Parts.button(text + Dropdown.ARROW, () -> builder.openList(which, self[0]));
		return self[0].litWhile(() -> host.dropdown().isOpen(which));
	}

	private FlowLayout control(String name, UIComponent... controls) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(host.wide() ? CONTROL : NARROW_CONTROL));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(Parts.BUTTON_GAP);
		row.child(label("§7" + name)).child(Parts.space());
		for (UIComponent control : controls) row.child(control);
		return row;
	}

	boolean drag(double y) {
		if (dragged < 0) return false;
		dragY = y;
		int to = LayoutEdit.gap(y, rows.stream().map(row -> new int[] {row.y(), row.height()}).toList());
		if (dragged >= results.list().size() || to == dragged || to == dragged + 1) return true;
		results.move(dragged, to);
		dragged = to > dragged ? to - 1 : to;
		shown = dragged;
		host.rebuild(true);
		return true;
	}

	boolean release() {
		if (dragged < 0) return false;
		dragged = -1;
		host.rebuild(true);
		return true;
	}

	void tick() {
		builder.updatePreview();
		if (dragged >= 0 && scroll != null && scroll.nudge(dragY)) drag(dragY);
	}

	boolean enter() {
		if (!builder.open() || !builder.nameFocused()) return false;
		builder.save();
		return true;
	}

	boolean stepBack() {
		if (dragged >= 0) return release();
		if (builder.open()) {
			builder.cancel();
		} else if (editing) {
			edit();
		} else {
			return false;
		}
		return true;
	}

	void leave() {
		builder.drop();
		dragged = -1;
	}
}
