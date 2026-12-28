package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.DropsView;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.hud.HudLayout.ShowAs;
import dev.skysurveyor.screen.Parts;
import dev.skysurveyor.screen.Switch;

import static dev.skysurveyor.hud.EditorParts.COLOR_NAMES;
import static dev.skysurveyor.hud.EditorParts.RESET_ICON;
import static dev.skysurveyor.hud.EditorParts.iconButton;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.strip;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

final class LinePage extends EditorPage {
	private static final Surface PREVIEW = Surface.flat(0x70000000);

	private final Box box;
	private final int index;
	private final Line line;
	private LabelComponent preview;
	private String shown;
	private AdvancedPage advanced;

	LinePage(EditorPanel panel, Box box, int index) {
		super(panel);
		this.box = box;
		this.index = index;
		this.line = box.lines.get(index);
	}

	AdvancedPage advanced() {
		return advanced;
	}

	@Override
	void build() {
		HudValue value = line.hudValue();
		String name = value.lineName(line.range(), line.target());
		panel.head(panel.name(box), name, null);
		FlowLayout body = panel.body();
		body.child(preview("§f" + name + "\n§7" + value.description()));
		if (value == HudValue.DROPS) {
			drops(body);
		} else if (value != HudValue.GAP && !value.multiRow()) {
			body.child(modes());
			if (line.advancedMode()) {
				advanced = new AdvancedPage(panel, box, line);
				advanced.build(body);
			} else {
				easy(body);
			}
		}
		panel.foot(List.of(Parts.button("Remove line", () -> {
			box.lines.remove(index);
			panel.show(EditorPanel.Page.BOX);
		}), panel.undoButton()));
	}

	private FlowLayout preview(String tip) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.surface(PREVIEW);
		row.padding(Insets.of(4, 4, 4, 4));
		row.margins(Insets.vertical(4));
		row.verticalAlignment(VerticalAlignment.CENTER);
		preview = label("");
		panel.tip(preview, tip);
		row.child(preview);
		row.child(Parts.space());
		Switch on = new Switch(line.shown, false, value -> line.shown = value);
		panel.tip(on, "Show this line");
		row.child(on);
		return row;
	}

	private FlowLayout modes() {
		boolean typed = line.advancedMode();
		ButtonComponent easy = panel.choice("Easy", !typed, () -> mode(false));
		ButtonComponent own = panel.choice("Advanced", typed, () -> mode(true));
		panel.tip(own, "Type the line yourself, with {values}, maths and colour rules");
		return panel.choices("Mode", List.of(easy, own));
	}

	private void mode(boolean typed) {
		if (line.advancedMode() == typed) return;
		line.settle(box);
		line.advanced = typed;
	}

	private void easy(FlowLayout body) {
		HudValue value = line.hudValue();
		body.child(Parts.section("Label"));
		body.child(labelRow(value));
		body.child(Parts.section("Value"));
		if (!value.targets().isEmpty()) targets(body, value);
		if (!value.periods().isEmpty()) body.child(periods());
		List<String> formats = HudFormat.options(value.kind());
		if (formats.size() > 1 && value.hasFormatChoice()) body.child(formats(value, formats.size()));
		body.child(panel.row("Colour", colour(line.valueColor, box.valueColor, value.defaultColor(), code -> line.valueColor = code)));
		if (value.graph(line.range()) != HudValue.Graph.NONE) body.child(showAs(panel, line));
		if (value.followsShaft(line.range())) body.child(outside(panel, line));
	}

	private FlowLayout labelRow(HudValue value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(Parts.BUTTON_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		String auto = value.defaultPrefix(line.range(), line.target());
		ButtonComponent reset = iconButton(RESET_ICON, "Automatic label", b -> {
			panel.syncFields();
			line.prefix = auto;
			panel.rebuild();
		});
		panel.tip(reset, "Back to " + auto.strip());
		TextBoxComponent prefix = panel.textField(line.prefix, 64, typed -> {
			line.prefix = typed;
			boolean own = !value.isDefaultPrefix(typed);
			if (own && reset.parent() == null) row.child(1, reset);
			else if (!own && reset.parent() != null) row.removeChild(reset);
		});
		panel.tip(prefix, "The text before the value. Spaces count.");
		row.child(prefix);
		if (!value.isDefaultPrefix(line.prefix)) row.child(reset);
		row.child(colour(line.labelColor, box.labelColor, null, code -> line.labelColor = code));
		return row;
	}

	private void targets(FlowLayout body, HudValue value) {
		HudValue.Target kind = value.target();
		List<ButtonComponent> options = new ArrayList<>();
		for (String target : value.targets()) {
			String name = value.targetName(target);
			ButtonComponent option = panel.choice(name, line.target().equals(target), () -> line.setTarget(target));
			panel.tip(option, switch (kind) {
				case SHAFT_TYPE -> "Shafts since your last " + name + " shaft";
				case CORPSE_TYPE -> name + " corpses";
				default -> "Your " + name + " personal best";
			});
			options.add(option);
		}
		body.child(panel.choices(switch (kind) {
			case SHAFT_TYPE -> "Shaft";
			case CORPSE_TYPE -> "Corpse";
			default -> "Personal best";
		}, options));
		if (kind == HudValue.Target.PERSONAL_BEST && !value.hasTarget(line.target())) {
			body.child(wrapped("§7Not on your Stats page any more."));
		}
	}

	private FlowLayout periods() {
		HudValue.Period now = line.period();
		List<ButtonComponent> options = new ArrayList<>();
		for (HudValue.Period period : line.hudValue().periods()) {
			ButtonComponent option = panel.choice(period.name(), period.equals(now), () -> line.setPeriod(period));
			panel.tip(option, period.description() + ".");
			options.add(option);
		}
		return panel.choices("Period", options);
	}

	private FlowLayout formats(HudValue value, int count) {
		List<ButtonComponent> options = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			int format = i;
			ButtonComponent option = panel.choice(HudFormat.button(value.kind(), i), line.format == i, () -> line.format = format);
			panel.tip(option, "Shows as " + HudFormat.example(value.kind(), i, HudBoxText.suffix(value, line.range(), line.prefix)));
			options.add(option);
		}
		return panel.choices("Format", options);
	}

	private void drops(FlowLayout body) {
		body.child(periods());
		if (line.hudValue().followsShaft(line.range())) body.child(outside(panel, line));
		ButtonComponent items = view("Items", DropsView.ITEMS, "One row per item");
		ButtonComponent sources = view("Sources", DropsView.SOURCES, "One row per source: mined gems, corpse loot, outside shafts and so on");
		ButtonComponent both = view("Both", DropsView.BOTH, "Sources with their biggest items under them");
		body.child(panel.choices("Show", List.of(items, sources, both)));
		List<ButtonComponent> rows = new ArrayList<>();
		for (int n : new int[] {3, 5, 8, 0}) {
			ButtonComponent option = panel.choice(n == 0 ? "All" : String.valueOf(n), line.rowsOrDefault() == n, () -> line.rows = n);
			panel.tip(option, "How many items before the rest folds into one row");
			rows.add(option);
		}
		body.child(panel.choices("Rows", rows));
		body.child(showHide("Amount", "The amount after each name", line.hideAmounts, hide -> line.hideAmounts = hide));
		body.child(showHide("Spent", "Keys and campfires, with their cost in red", line.hideSpent, hide -> line.hideSpent = hide));
	}

	private ButtonComponent view(String name, DropsView view, String tip) {
		ButtonComponent option = panel.choice(name, line.dropsView() == view, () -> line.dropsView(view));
		panel.tip(option, tip);
		return option;
	}

	// null and not false when shown, so hud.json stays as it was for lines that never hid it
	private FlowLayout showHide(String name, String tip, Boolean hidden, Consumer<Boolean> set) {
		Switch on = new Switch(!Boolean.TRUE.equals(hidden), false, value -> set.accept(value ? null : true));
		panel.tip(on, tip);
		return panel.row(name, on);
	}

	static FlowLayout showAs(EditorPanel panel, Line line) {
		ShowAs now = line.showAs();
		String graph;
		String about;
		switch (line.hudValue().graph(line.range())) {
			case CHART -> {
				graph = "Chart";
				about = "Your last 12 shafts' spawn times, dashes are the average";
			}
			case LINE -> {
				graph = "Line";
				about = "The last minute, dashes are your usual for this shaft type";
			}
			default -> {
				graph = "Bar";
				about = "A bar without the number";
			}
		}
		ButtonComponent only = panel.choice(graph, now == ShowAs.GRAPH, () -> line.showAs(ShowAs.GRAPH));
		panel.tip(only, about);
		return panel.choices("Show", List.of(panel.choice("Text", now == ShowAs.TEXT, () -> line.showAs(ShowAs.TEXT)),
				panel.choice("Both", now == ShowAs.BOTH, () -> line.showAs(ShowAs.BOTH)), only));
	}

	static FlowLayout outside(EditorPanel panel, Line line) {
		ButtonComponent last = panel.choice("Last shaft", !line.dash(), () -> line.dashOutside = null);
		panel.tip(last, "Outside a shaft it shows the last shaft's number");
		ButtonComponent dash = panel.choice("-", line.dash(), () -> line.dashOutside = true);
		panel.tip(dash, "Outside a shaft it shows -");
		return panel.choices("Outside", List.of(last, dash));
	}

	// a line without a colour of its own follows the box
	private ButtonComponent colour(String own, String ofBox, String usual, Consumer<String> set) {
		String shown = own != null ? own : ofBox;
		ButtonComponent button = EditorParts.colourButton(panel.font(), HudColor.argb(shown), own == null ? "Box" : COLOR_NAMES[HudColor.index(own)],
				b -> panel.menu().colors(b, own, ofBox, usual, code -> {
					panel.menu().close();
					set.accept(code);
					panel.rebuild();
				}));
		panel.tip(button, own == null ? "Same colour as the box" : "Its own colour");
		return button;
	}

	@Override
	void refresh() {
		String text = HudBoxText.line(box, line, panel.data(), true);
		if (!line.shown) text = "§7" + strip(text);
		if (!text.equals(shown)) {
			shown = text;
			preview.text(Component.literal(panel.clip(text, panel.inner() - Switch.TRACK_WIDTH - 14)));
		}
		if (advanced != null) advanced.refresh(panel.focused());
	}

	@Override
	void draw(GuiGraphicsExtractor graphics, int mouseY) {
		if (advanced == null || panel.menu().isOpen()) return;
		advanced.drawPlaceholder(graphics, panel.scroll().y(), panel.scroll().y() + panel.scroll().height());
	}
}
