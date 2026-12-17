package dev.skysurveyor.screen;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.CheckText;
import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.calc.Moved;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.TableChecks;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;

final class GuideChecks {
	private static final String LEAVE_OUT = "Leave out of calculator";
	private static final String BACK = "Back";
	private static final String PUT_BACK = "Put back";
	private static final String LIST = "Left out";
	private static final int ROW = 13;
	static final int BUTTON = 16;
	private static final int SMALL_BUTTON = ROW - 1;
	private static final int BUTTON_PAD = 12;
	private static final int BUTTON_GAP = 3;
	private static final int FLAG = 4;
	private static final int FLAG_GAP = 3;
	private static final int VALUE_GAP = 8;

	private final JournalScreen screen;
	private TableChecks.Without preview;
	private boolean listing;
	private TableChecks found = TableChecks.NONE;
	private LeftOut leftOut = LeftOut.NONE;
	private CheckText text;
	private List<JournalEntry> journal = List.of();

	private record Go(String name, String value, boolean flag, Runnable click) {
	}

	private record Item(String name, UnaryOperator<LeftOut> back) {
	}

	GuideChecks(JournalScreen screen) {
		this.screen = screen;
	}

	void refresh(boolean grey) {
		journal = Surveyor.JOURNAL.entries();
		text = new CheckText(DayText.Sessions.of(journal, ZoneId.systemDefault(), System.currentTimeMillis()));
		leftOut = Surveyor.SETTINGS.get().calculator().leftOutOrNone().known(journal);
		found = grey ? TableChecks.NONE : Surveyor.GUIDE.checks();
		if (preview != null) preview = found.rows().stream().filter(preview::same).findFirst().orElse(null);
		if (leftOut.isEmpty()) listing = false;
	}

	boolean close() {
		boolean open = preview != null || listing;
		preview = null;
		listing = false;
		return open;
	}

	boolean previewing() {
		return preview != null;
	}

	boolean open() {
		return preview != null || listing;
	}

	boolean anyLeftOut() {
		return !leftOut.isEmpty();
	}

	YourNumbers numbers() {
		return preview.table().numbers();
	}

	ShaftModel.Guide guide() {
		return preview.table().guide();
	}

	boolean outlined(String code, int lapis) {
		return preview != null && TableChecks.differs(Surveyor.GUIDE.guide(), guide(), code, lapis);
	}

	FlowLayout notice(boolean buttons, boolean table, int room) {
		Font font = font();
		if (preview != null) {
			List<ButtonComponent> parts = buttons ? List.of(leaveOut(), back()) : List.of();
			int left = room - parts.stream().mapToInt(b -> b.horizontalSizing().get().value + BUTTON_GAP).sum();
			FlowLayout row = line();
			row.child(label(ScreenParts.clip(font, "§e" + text.line(preview), left)));
			row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			parts.forEach(row::child);
			return row;
		}
		TableChecks.Changed changed = found.changed();
		if (changed == null || !table) return null;
		String line = "§f" + CheckText.changed(changed);
		String most = changed.most() == null ? "" : " §7" + changed.most().text();
		int left = room - FLAG - FLAG_GAP;
		FlowLayout row = line();
		row.child(flagged(font.width(line + most) <= left ? line + most : ScreenParts.clip(font, line, left)));
		return row;
	}

	private static FlowLayout line() {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BUTTON));
		row.gap(BUTTON_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		return row;
	}

	private static FlowLayout flagged(String words) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		row.gap(FLAG_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout square = UIContainers.horizontalFlow(Sizing.fixed(FLAG), Sizing.fixed(FLAG));
		square.surface(Surface.flat(0xFFFFAA00));
		row.child(square);
		row.child(label(words));
		return row;
	}

	List<FlowLayout> rows(int width) {
		List<Go> rows = new ArrayList<>();
		for (TableChecks.Without row : found.rows()) {
			rows.add(new Go("§f" + text.row(row), "§f" + row.cells() + " cells ›", true, () -> {
				preview = row;
				screen.rebuild(true);
			}));
		}
		if (!leftOut.isEmpty()) {
			rows.add(new Go("§7" + leftOut.text(), "§7›", false, () -> {
				listing = true;
				screen.rebuild(true);
			}));
		}
		return rows.stream().map(go -> row(go, width)).toList();
	}

	private static FlowLayout row(Go go, int width) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		String name = ScreenParts.clip(font(), go.name(), width - font().width(go.value()) - VALUE_GAP - (go.flag() ? FLAG + FLAG_GAP : 0));
		row.child(go.flag() ? flagged(name) : label(name));
		row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		row.child(label(go.value()));
		clickable(row, "guide check", go.click());
		return row;
	}

	void open(FlowLayout box, int width) {
		LabelComponent title = label(ScreenParts.clip(font(), "§7" + (preview == null ? LIST : text.row(preview)), width));
		title.margins(Insets.vertical(2));
		box.child(title);
		box.child(GuideSide.divider());
		if (preview == null) {
			for (Item item : items()) box.child(itemRow(item, width - font().width(PUT_BACK) - BUTTON_PAD - 4));
		} else {
			for (FlowLayout row : changes()) box.child(row);
		}
		box.child(GuideSide.divider());
		FlowLayout buttons = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		buttons.gap(BUTTON_GAP);
		for (ButtonComponent button : preview == null ? List.of(back()) : List.of(leaveOut(), back())) {
			button.horizontalSizing(Sizing.fill(100));
			buttons.child(button);
		}
		box.child(buttons);
	}

	List<FlowLayout> changes() {
		ShaftModel.Guide real = Surveyor.GUIDE.guide();
		ShaftModel.Guide then = guide();
		List<FlowLayout> rows = new ArrayList<>();
		for (Moved moved : preview.moved()) rows.add(change(moved.name(), moved.from(), moved.to()));
		rows.add(change("Green shafts", Coins.format(real.perHour(real.greenOnly())), Coins.format(then.perHour(then.greenOnly()))));
		rows.add(change("Worth mining", Format.percent(real.minedShare()), Format.percent(then.minedShare())));
		rows.add(GuideSide.row(new GuideSide.Tile("Cells that change", "§f" + preview.cells(), List.of()), null));
		return rows;
	}

	private static FlowLayout change(String name, String from, String to) {
		return GuideSide.row(new GuideSide.Tile(name, "§f" + (from.equals(to) ? to : from + " to " + to), List.of()), null);
	}

	private List<Item> items() {
		List<Item> items = new ArrayList<>();
		for (long id : leftOut.sessions()) items.add(new Item("§f" + text.session(id), had -> had.withoutSession(id)));
		for (JournalEntry shaft : journal) {
			if (leftOut.shafts().contains(shaft.enteredAt())) items.add(new Item("§f" + text.shaft(shaft), had -> had.withoutShaft(shaft.enteredAt())));
		}
		return items;
	}

	private FlowLayout itemRow(Item item, int names) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
		row.gap(4);
		row.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout name = UIContainers.horizontalFlow(Sizing.fixed(names), Sizing.content());
		name.child(label(ScreenParts.clip(font(), item.name(), names)));
		row.child(name);
		ButtonComponent put = button(PUT_BACK, () -> save(item.back()));
		put.verticalSizing(Sizing.fixed(SMALL_BUTTON));
		row.child(put);
		return row;
	}

	private ButtonComponent leaveOut() {
		return button(LEAVE_OUT, () -> {
			TableChecks.Without out = preview;
			preview = null;
			save(out::leaveOut);
		});
	}

	private ButtonComponent back() {
		return button(BACK, () -> {
			close();
			screen.rebuild(true);
		});
	}

	private void save(UnaryOperator<LeftOut> change) {
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLeftOut(change.apply(s.calculator().leftOutOrNone()))));
		screen.rebuild(true);
	}

	private static ButtonComponent button(String text, Runnable click) {
		ButtonComponent button = PackButton.button(Component.literal(text), b -> click.run());
		button.horizontalSizing(Sizing.fixed(font().width(text) + BUTTON_PAD));
		button.verticalSizing(Sizing.fixed(BUTTON));
		return button;
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
