package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.hud.HudLayout.Align;
import dev.skysurveyor.hud.HudLayout.Background;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.screen.HoverFlow;
import dev.skysurveyor.screen.KeptScroll;
import dev.skysurveyor.screen.Parts;
import dev.skysurveyor.screen.ScreenParts;
import dev.skysurveyor.screen.Switch;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.strip;

final class BoxPage extends EditorPage {
	private static final int LINE = 14;
	private static final int GRIP = 9;
	private static final int TITLE = 120;
	private static final int DROP_LINE = 0xFFFFFF55;
	private static final int DRAGGED_LINE = 0x30FFFFFF;

	private final Box box;
	private final List<FlowLayout> rows = new ArrayList<>();
	private final List<UIComponent> grips = new ArrayList<>();
	private LabelComponent name;
	private String title;
	private int dragged = -1;
	private int gap;

	BoxPage(EditorPanel panel, Box box) {
		super(panel);
		this.box = box;
	}

	@Override
	void build() {
		title = box.title;
		name = panel.head("Boxes", panel.name(box), Parts.button("+ Line", panel::addLine));
		FlowLayout body = panel.body();
		body.child(Parts.section("Lines"));
		for (int i = 0; i < box.lines.size(); i++) body.child(line(i));
		if (box.lines.isEmpty()) body.child(label("§7No lines yet."));
		body.child(Parts.section("Box"));
		body.child(titleRow());
		List<ButtonComponent> backgrounds = new ArrayList<>();
		for (Background option : Background.values()) {
			backgrounds.add(panel.choice(EditorParts.name(option), box.background == option, () -> box.background = option));
		}
		body.child(panel.choices("Background", backgrounds));
		List<ButtonComponent> aligns = new ArrayList<>();
		for (Align option : Align.values()) {
			aligns.add(panel.choice(EditorParts.name(option), box.align == option, () -> box.align = option));
		}
		body.child(panel.choices("Align", aligns));
		body.child(panel.choices("Show in", List.of(
				place("Shafts", box.showInShaft, () -> box.showInShaft = !box.showInShaft, "In a Glacite Mineshaft"),
				place("Mines", box.showInMines, () -> box.showInMines = !box.showInMines, "In the Dwarven Mines, outside a shaft"),
				place("Elsewhere", box.showElsewhere, () -> box.showElsewhere = !box.showElsewhere,
						"The Hub, other islands, other servers"))));
		body.child(panel.sizeRow(box));
		panel.foot(List.of(Parts.button("Colours", () -> panel.show(EditorPanel.Page.COLOURS)),
				panel.sure("Delete box", null, () -> {
					panel.canvas().delete(box);
					panel.show(EditorPanel.Page.BOXES);
				}), panel.undoButton()));
	}

	private ButtonComponent place(String name, boolean on, Runnable flip, String tip) {
		ButtonComponent button = panel.choice(name, on, flip);
		panel.tip(button, tip);
		return button;
	}

	private FlowLayout titleRow() {
		TextBoxComponent field = panel.textField(box.title, 64, text -> box.title = text);
		field.horizontalSizing(Sizing.fixed(TITLE));
		panel.tip(field, "{shaft_name} shows the shaft, like Jade 1, {shaft_type} only its type.");
		Switch shown = new Switch(box.showTitle, false, on -> box.showTitle = on);
		panel.tip(shown, "Show the title");
		return panel.row("Title", field, shown);
	}

	private FlowLayout line(int index) {
		Line line = box.lines.get(index);
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(LINE), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(4);
		FlowLayout grip = UIContainers.horizontalFlow(Sizing.fixed(GRIP), Sizing.fixed(LINE));
		grip.surface(ScreenParts.GRIP);
		grip.cursorStyle(CursorStyle.MOVE);
		row.child(grip);
		String text = line.hudValue() == HudValue.GAP ? "§7(gap)" : HudBoxText.line(box, line, panel.data(), true).replace("§8", "§7");
		row.child(label(panel.clip(line.shown ? text : "§7" + strip(text), panel.inner() - GRIP - Switch.TRACK_WIDTH - 12)));
		row.child(Parts.space());
		Switch shown = new Switch(line.shown, false, on -> {
			line.shown = on;
			panel.rebuild();
		});
		row.child(shown);
		panel.tip(row, about(line));
		row.mouseDown().subscribe((click, doubled) -> {
			panel.openLine(index);
			return true;
		});
		rows.add(row);
		grips.add(grip);
		return row;
	}

	private static String about(Line line) {
		HudValue value = line.hudValue();
		String name = "§f" + value.lineName(line.range(), line.target());
		if (line.advancedMode()) return name + "\n§7Typed by you, with colour rules";
		HudValue.Period period = line.period();
		return period == null ? name : name + "\n§7" + period.description() + ".";
	}

	@Override
	void refresh() {
		if (box.title.equals(title)) return;
		title = box.title;
		name.text(Component.literal("§f" + panel.name(box)));
	}

	@Override
	boolean grab(double x, double y) {
		for (int i = 0; i < grips.size(); i++) {
			if (!grips.get(i).isInBoundingBox(x, y)) continue;
			dragged = i;
			gap = i;
			return true;
		}
		return false;
	}

	@Override
	boolean dragging() {
		return dragged >= 0;
	}

	@Override
	void drag(double y) {
		gap = 0;
		for (FlowLayout row : rows) {
			if (y > row.y() + row.height() / 2.0) gap++;
		}
	}

	@Override
	void drop() {
		int from = dragged;
		dragged = -1;
		box.moveLine(from, gap);
		panel.rebuild();
	}

	@Override
	void draw(GuiGraphicsExtractor graphics, int mouseY) {
		if (dragged < 0) return;
		scrollTo(mouseY);
		graphics.nextStratum();
		FlowLayout from = rows.get(dragged);
		graphics.fill(from.x(), from.y(), from.x() + from.width(), from.y() + from.height(), DRAGGED_LINE);
		if (gap == dragged || gap == dragged + 1) return;
		FlowLayout last = rows.getLast();
		int y = gap < rows.size() ? rows.get(gap).y() : last.y() + last.height();
		graphics.fill(from.x(), y - 1, from.x() + from.width(), y + 1, DROP_LINE);
	}

	private void scrollTo(int mouseY) {
		KeptScroll scroll = panel.scroll();
		int bottom = scroll.y() + scroll.height();
		FlowLayout last = rows.getLast();
		if (mouseY < scroll.y() + 12 && rows.getFirst().y() < scroll.y()) scroll.offset(scroll.offset() - 3);
		else if (mouseY > bottom - 12 && last.y() + last.height() > bottom) scroll.offset(scroll.offset() + 3);
		drag(mouseY);
	}
}
