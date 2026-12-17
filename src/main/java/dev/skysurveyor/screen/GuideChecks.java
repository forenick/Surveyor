package dev.skysurveyor.screen;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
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
import dev.skysurveyor.calc.CheckText;
import dev.skysurveyor.calc.LeftOut;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.TableChecks;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;

final class GuideChecks {
	private static final String LEAVE_OUT = "Leave out of calculator";
	private static final String BACK = "Back";
	private static final String PUT_BACK = "Put back";
	private static final String LIST = "Left out";
	private static final int ROW = 13;
	private static final int BUTTON = 14;
	private static final int SMALL_BUTTON = ROW - 1;
	private static final int BUTTON_PAD = 12;
	private static final int BUTTON_GAP = 3;
	private static final int FLAG = 4;
	private static final int FLAG_GAP = 3;
	private static final int STRIP_GAP = 14;

	private final JournalScreen screen;
	private TableChecks.Without preview;
	private boolean listing;
	private TableChecks found = TableChecks.NONE;
	private LeftOut leftOut = LeftOut.NONE;
	private CheckText text;
	private List<JournalEntry> journal = List.of();

	private record Go(String name, String value, boolean flag, Runnable click) {
		int width(Font font) {
			return (flag ? FLAG + FLAG_GAP : 0) + font.width(name) + (value.isEmpty() ? 0 : 6 + font.width(value));
		}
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

	UIComponent line(boolean beside, int room) {
		Font font = font();
		if (preview != null && beside) return label(ScreenParts.clip(font, "§e" + text.line(preview), room));
		TableChecks.Changed changed = found.changed();
		if (preview != null || changed == null) return null;
		String line = "§f" + CheckText.changed(changed);
		String most = changed.most() == null ? "" : " §7" + changed.most().text();
		int left = room - FLAG - FLAG_GAP;
		return flagged(font.width(line + most) <= left ? line + most : ScreenParts.clip(font, line, left));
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

	private List<Go> rows() {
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
		return rows;
	}

	private static FlowLayout row(Go go, Sizing width) {
		FlowLayout row = new HoverFlow(width, Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(go.flag() ? flagged(go.name()) : label(go.name()));
		boolean fill = width.method == Sizing.Method.FILL;
		row.child(UIContainers.horizontalFlow(fill ? Sizing.expand() : Sizing.fixed(6), Sizing.fixed(1)));
		row.child(label(go.value()));
		clickable(row, "guide check", go.click());
		return row;
	}

	int rowsWidth() {
		return rows().stream().mapToInt(go -> go.width(font()) + 6).max().orElse(0);
	}

	int openWidth() {
		Font font = font();
		if (preview == null) {
			int button = font.width(PUT_BACK) + BUTTON_PAD;
			return Math.max(font.width(LIST), items().stream().mapToInt(item -> font.width(item.name()) + 12 + button).max().orElse(0));
		}
		int most = Math.max(font.width(text.row(preview)), font.width(LEAVE_OUT) + BUTTON_PAD);
		for (GuidePanel.Tile tile : tiles()) most = Math.max(most, font.width(tile.name()) + 12 + font.width(tile.value()));
		return most;
	}

	int listHeight() {
		return listing ? 10 + 14 + items().size() * (ROW + 1) + 6 + BUTTON + 2 * BUTTON_GAP + 6 + ROW + 1 : 0;
	}

	void addRows(FlowLayout box, boolean divide) {
		List<Go> rows = rows();
		if (divide && !rows.isEmpty()) box.child(GuidePanel.sideDivider());
		for (Go go : rows) box.child(row(go, Sizing.fill(100)));
	}

	FlowLayout openBox(int width) {
		FlowLayout box = GuidePanel.panel(Sizing.fixed(width), ScreenParts.clip(font(), preview == null ? LIST : text.row(preview), width - 12), null);
		if (preview == null) {
			for (Item item : items()) box.child(itemRow(item, width - 12 - font().width(PUT_BACK) - BUTTON_PAD - 4));
		} else {
			for (GuidePanel.Tile tile : tiles()) box.child(GuidePanel.sideRow(tile, null));
		}
		box.child(GuidePanel.sideDivider());
		FlowLayout buttons = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		buttons.gap(BUTTON_GAP);
		buttons.margins(Insets.top(BUTTON_GAP));
		for (ButtonComponent button : preview == null ? List.of(back()) : List.of(leaveOut(), back())) {
			button.horizontalSizing(Sizing.fill(100));
			buttons.child(button);
		}
		box.child(buttons);
		return box;
	}

	List<GuidePanel.Tile> tiles() {
		ShaftModel.Guide real = Surveyor.GUIDE.guide();
		ShaftModel.Guide then = guide();
		Stream<GuidePanel.Tile> fixed = Stream.of(
				tile("Green shafts", Coins.format(real.perHour(real.greenOnly())), Coins.format(then.perHour(then.greenOnly()))),
				tile("Worth mining", Format.percent(real.minedShare()), Format.percent(then.minedShare())),
				new GuidePanel.Tile("Cells that change", "§f" + preview.cells(), List.of()));
		return Stream.concat(preview.moved().stream().map(moved -> tile(moved.name(), moved.from(), moved.to())), fixed).toList();
	}

	private static GuidePanel.Tile tile(String name, String from, String to) {
		return new GuidePanel.Tile(name, "§f" + (from.equals(to) ? to : from + " to " + to), List.of());
	}

	FlowLayout strip(int inner) {
		if (preview != null) return previewStrip(inner);
		if (listing) return listStrip();
		List<Go> rows = rows();
		if (rows.isEmpty()) return null;
		FlowLayout panel = stripPanel();
		FlowLayout current = null;
		int left = 0;
		for (Go go : rows) {
			int width = go.width(font());
			if (current == null || width > left) {
				current = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BUTTON));
				current.gap(STRIP_GAP);
				current.verticalAlignment(VerticalAlignment.CENTER);
				panel.child(current);
				left = inner - 12;
			}
			current.child(row(go, Sizing.content()));
			left -= width + STRIP_GAP;
		}
		return panel;
	}

	private static FlowLayout stripPanel() {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(3, 3, 6, 6));
		panel.gap(1);
		return panel;
	}

	private FlowLayout previewStrip(int inner) {
		ButtonComponent leave = leaveOut();
		ButtonComponent back = back();
		int room = inner - 12 - leave.horizontalSizing().get().value - back.horizontalSizing().get().value - 2 * BUTTON_GAP - 6;
		return stripPanel().child(spread(label(ScreenParts.clip(font(), "§e" + text.line(preview), room)), leave, back));
	}

	private FlowLayout listStrip() {
		FlowLayout panel = stripPanel();
		panel.child(spread(label("§7" + LIST), back()));
		panel.child(GuidePanel.sideDivider());
		int names = items().stream().mapToInt(item -> font().width(item.name())).max().orElse(0);
		for (Item item : items()) panel.child(itemRow(item, names));
		return panel;
	}

	private static FlowLayout spread(LabelComponent words, ButtonComponent... buttons) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(BUTTON_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(words);
		row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		for (ButtonComponent button : buttons) row.child(button);
		return row;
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
		List<JournalEntry> all = Surveyor.JOURNAL.allEntries();
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLeftOut(change.apply(s.calculator().leftOutOrNone()).known(all))));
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
