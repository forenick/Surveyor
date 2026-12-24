package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.screen.ScreenParts.label;

// one of these per editor and not per page, so the search and the open value stay after adding a line
final class AddLinePage extends EditorPage {
	private static final int TICK = 12;

	private final List<UIComponent> tipped = new ArrayList<>();
	private String query = "";
	private HudValue open;
	private Box box;
	private FlowLayout results;
	private TextBoxComponent search;

	AddLinePage(EditorPanel panel) {
		super(panel);
	}

	void reset() {
		query = "";
		open = null;
	}

	EditorPage of(Box box) {
		this.box = box;
		return this;
	}

	TextBoxComponent search() {
		return search;
	}

	@Override
	void build() {
		panel.head(panel.name(box), "Add a line", null);
		FlowLayout body = panel.body();
		search = panel.textField(query, 32, typed -> {
			query = typed;
			fill();
		});
		search.setHint(Component.literal("Search values"));
		body.child(search);
		results = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.child(results);
		fill();
	}

	private void fill() {
		// removed rows keep their bounds, so without this their tips would still show
		tipped.forEach(panel::untip);
		tipped.clear();
		results.clearChildren();
		for (HudValue.Group group : HudValue.Group.values()) {
			List<HudValue> shown = ValueListing.addLine(group, query);
			if (shown.isEmpty()) continue;
			results.child(Parts.section(group.displayName()));
			for (HudValue value : shown) {
				results.child(row(value));
				if (value == open) results.child(periods(value));
			}
		}
		if (results.children().isEmpty()) results.child(label("§7Nothing matches.").margins(Insets.top(6)));
		Parts.shadows(results);
	}

	private FlowLayout row(HudValue value) {
		FlowLayout row = EditorParts.row(() -> {
			if (value.periods().isEmpty()) {
				box.lines.add(new Line(value));
			} else {
				open = value == open ? null : value;
			}
			panel.rebuild();
		});
		if (value == open) row.surface(Parts.picked(true, true));
		int inner = panel.inner() - 2 * EditorParts.ROW_PAD;
		String now = panel.clip(now(value, value.defaultRange()), inner / 2);
		row.child(label(panel.clip("§f" + value.displayName(), inner - panel.font().width(now) - TICK - 4)));
		row.child(Parts.space());
		row.child(label(now));
		List<Line> has = ValueListing.lines(box, value);
		LabelComponent tick = label(has.isEmpty() ? "" : has.stream().anyMatch(line -> line.shown) ? "§a✔" : "§7✔");
		tick.horizontalSizing(Sizing.fixed(TICK));
		tick.margins(Insets.left(4));
		row.child(tick);
		tip(row, about(value));
		return row;
	}

	private FlowLayout periods(HudValue value) {
		List<ButtonComponent> buttons = new ArrayList<>();
		for (HudValue.Period period : value.periods()) {
			ButtonComponent button = panel.choice(period.name(), ValueListing.has(box, period), () -> box.lines.add(Line.of(period)));
			tip(button, "§f" + period.value().lineName(period.range(), null) + "\n§7" + period.description() + ".\n§7Now "
					+ now(period.value(), period.range()));
			buttons.add(button);
		}
		FlowLayout rows = panel.buttons(buttons);
		rows.margins(Insets.vertical(4));
		return rows;
	}

	private void tip(UIComponent c, String text) {
		panel.tip(c, text);
		tipped.add(c);
	}

	private String now(HudValue value, HudValue.Range range) {
		String color = value.defaultColor(value.defaultTarget());
		color = color == null ? "f" : color;
		return ("§" + color + HudBoxText.paint(HudBoxText.text(value, range, null, 0, panel.data(), true), color, "")).replace("§8", "§7");
	}

	private static String about(HudValue value) {
		String about = "§f" + value.displayName() + "\n§7" + value.description();
		return switch (value.target()) {
			case SHAFT_TYPE -> about + "\n§7Pick the shaft type on its line";
			case CORPSE_TYPE -> about + "\n§7Pick the corpse type on its line";
			case PERSONAL_BEST -> about + "\n§7Pick which one on its line";
			case NONE -> about;
		};
	}
}
