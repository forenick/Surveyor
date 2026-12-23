package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.PersonalBests;
import dev.skysurveyor.journal.PersonalBests.Def;
import dev.skysurveyor.journal.PersonalBests.Per;
import dev.skysurveyor.journal.PersonalBests.Stat;

import static dev.skysurveyor.screen.ScreenParts.OVERLAY;
import static dev.skysurveyor.screen.ScreenParts.PADDING;
import static dev.skysurveyor.screen.ScreenParts.applyTooltip;
import static dev.skysurveyor.screen.ScreenParts.divider;
import static dev.skysurveyor.screen.ScreenParts.label;

final class PbPanel {
	private static final Identifier OPEN_ARROW = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/open_arrow.png");
	private static final int SMALL_BUTTON = 12;
	private static final int BUILDER_KEY = 52;
	private static final int CARD_MAX = 250;

	private final PageHost host;
	private final IntSupplier listRoom;
	private final PbResults results = new PbResults();
	private final PbBuilder builder;
	private boolean editing;
	private boolean resetArmed;
	private TextBoxComponent homeField;
	private final List<FlowLayout> rows = new ArrayList<>();
	private final List<FlowLayout> grips = new ArrayList<>();
	private List<Def> shown = List.of();
	private int drag = -1;
	private int gap = -1;

	PbPanel(PageHost host, IntSupplier listRoom) {
		this.host = host;
		this.listRoom = listRoom;
		builder = new PbBuilder(host, results);
	}

	private Font font() {
		return host.screen().getFont();
	}

	private void rebuild() {
		host.rebuild(true);
	}

	boolean editing() {
		return editing;
	}

	boolean busy() {
		return builder.open() || drag >= 0;
	}

	boolean stepBack() {
		if (builder.open()) {
			builder.drop();
		} else if (editing) {
			editing = false;
			drag = -1;
		} else {
			return false;
		}
		return true;
	}

	void closeBuilder() {
		builder.drop();
		host.dropdown().close();
	}

	void beforeBuild() {
		rows.clear();
		grips.clear();
		builder.beforeBuild();
	}

	void forget() {
		results.forget();
		builder.forget();
	}

	void rehome() {
		if (homeField == null) return;
		ScreenParts.rehome(homeField);
		homeField = null;
	}

	void updatePreview() {
		builder.updatePreview();
	}

	void addTo(FlowLayout totals, List<JournalEntry> entries, List<SessionSummary> sessions) {
		results.over(entries, sessions);
		FlowLayout header = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		header.margins(Insets.vertical(4));
		header.gap(3);
		header.child(divider());
		FlowLayout title = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		title.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent name = label("§7Personal bests");
		name.horizontalSizing(Sizing.expand());
		title.child(name);
		title.child(smallButton(editing ? "§eDone" : "§fEdit", editing ? "Stop editing" : "Add, remove or reorder personal bests", () -> {
			editing = !editing;
			rebuild();
		}));
		header.child(title);
		totals.child(header);

		List<Def> list = results.list();
		shown = list;
		ShaftNames names = ShaftNames.defaults();
		for (Def def : list) {
			PersonalBests.Result result = results.of(def);
			String defName = PersonalBests.name(def, names);
			if (!editing && def.type() == Stat.SHAFT_METAL && result.value() == null && def.shaft() == null) continue;
			if (editing) {
				totals.child(editRow(def, defName, text(def, result, defName)));
				continue;
			}
			Runnable open = PbResults.open(host, result);
			String longest = shortStreak(def, result, defName) ? "§7Longest §f" + Math.round(result.value()) : null;
			totals.child(record(defName, text(def, result, defName), open, longest));
		}
		if (editing) {
			FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
			buttons.gap(6);
			buttons.margins(Insets.top(3));
			buttons.child(smallButton("§a+ Add PB", "Make your own personal best", builder::startNew));
			boolean armed = resetArmed;
			// every rebuild disarms it, only the one right after the first click still asks
			resetArmed = false;
			if (!list.equals(PersonalBests.DEFAULTS)) {
				buttons.child(smallButton(armed ? "§cReally reset?" : "§cReset",
						armed ? "Click again to bring back the default list. This can't be undone" : "Back to the default list", () -> {
							if (armed) results.save(PersonalBests.DEFAULTS);
							else resetArmed = true;
							rebuild();
						}));
			}
			totals.child(buttons);
		}
	}

	private String text(Def def, PersonalBests.Result result, String key) {
		Stat stat = def.type();
		if (stat == null || result.value() == null) return null;
		String text = PbResults.text(def, result);
		int room = listRoom.getAsInt() - 20;
		if (stat == Stat.SHAFT_METAL && font().width(key + " " + text) > room) text = result.entry().metal().amount(PbResults.metalTier());
		if (shortStreak(def, result, key)) text = String.valueOf(result.current());
		return PbResults.colour(def, result) + text.replace(" avg", " §7avg").replace(" (longest", " §7(longest");
	}

	private boolean shortStreak(Def def, PersonalBests.Result result, String key) {
		if (def.type() == null || def.type().per() != Per.STREAK || result.value() == null || result.current() == null) return false;
		String text = PbResults.text(def, result);
		return font().width(key + " " + text) > listRoom.getAsInt() - 20;
	}

	private FlowLayout editRow(Def def, String key, String value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(3);
		row.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout grip = UIContainers.horizontalFlow(Sizing.fixed(7), Sizing.fixed(9));
		grip.surface(ScreenParts.GRIP);
		grip.cursorStyle(CursorStyle.MOVE);
		grip.tooltip(Component.literal("§fDrag to move"));
		row.child(grip);
		grips.add(grip);
		FlowLayout name = new HoverFlow(Sizing.expand(), Sizing.content(), HoverFlow.ROW);
		name.gap(4);
		LabelComponent keyLabel = label("§7" + key);
		keyLabel.horizontalSizing(Sizing.expand());
		name.child(keyLabel);
		name.child(label(value == null ? "§8-" : value));
		applyTooltip(name, List.of(Component.literal("§f" + key)));
		name.mouseDown().subscribe((event, doubleClick) -> {
			builder.start(def);
			return true;
		});
		row.child(name);
		row.child(textButton("§c×", "Remove", () -> {
			results.remove(def);
			rebuild();
		}));
		rows.add(row);
		return row;
	}

	private ButtonComponent smallButton(String text, String tip, Runnable action) {
		ButtonComponent button = PackButton.sized(text, 8, SMALL_BUTTON, b -> action.run());
		applyTooltip(button, List.of(Component.literal("§f" + tip)));
		return button;
	}

	private static FlowLayout textButton(String text, String tip, Runnable action) {
		FlowLayout button = new HoverFlow(Sizing.content(), Sizing.content(), HoverFlow.SMALL);
		button.padding(Insets.of(1, 1, 2, 2));
		button.child(label(text));
		applyTooltip(button, List.of(Component.literal("§f" + tip)));
		button.mouseDown().subscribe((event, doubleClick) -> {
			action.run();
			return true;
		});
		return button;
	}

	void buildBuilder(FlowLayout root) {
		if (!builder.open()) return;
		int width = host.screen().width;
		int height = host.screen().height;
		Stat now = builder.stat();
		boolean streak = now.per() == Per.STREAK;
		FlowLayout dim = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(height));
		dim.positioning(Positioning.absolute(-PADDING, -PADDING));
		dim.surface(Surface.flat(0x99000000));
		dim.mouseDown().subscribe((event, doubleClick) -> {
			builder.cancel();
			return true;
		});
		root.child(dim);

		int cardWidth = Math.min(CARD_MAX, width - 2 * PADDING);
		FlowLayout card = UIContainers.verticalFlow(Sizing.fixed(cardWidth), Sizing.content());
		card.surface(OVERLAY);
		card.padding(Insets.of(6));
		card.gap(3);
		card.positioning(Positioning.relative(50, 35));
		// or the click goes on to the dim behind it and closes the builder
		card.mouseDown().subscribe((event, doubleClick) -> true);
		card.child(label("§f" + (builder.isNew() ? "New personal best" : "Edit personal best")));

		ButtonComponent value = choice(now.label() + Dropdown.ARROW, false, b -> builder.openList(PbBuilder.VALUE, b));
		value.horizontalSizing(Sizing.expand());
		card.child(builderRow("Value", value));
		if (!streak) {
			Stat shaftTwin = now.in(Per.SHAFT);
			Stat sessionTwin = now.in(Per.SESSION);
			ButtonComponent perShaft = choice("Shaft", now.per() == Per.SHAFT, b -> builder.stat(shaftTwin));
			perShaft.active(shaftTwin != null);
			ButtonComponent perSession = choice("Session", now.per() == Per.SESSION, b -> builder.stat(sessionTwin));
			perSession.active(sessionTwin != null);
			card.child(builderRow("Per", perShaft, perSession));
			boolean lowest = builder.def().lowest();
			card.child(builderRow("Best is", choice("Highest", !lowest, b -> builder.lowest(false)), choice("Lowest", lowest, b -> builder.lowest(true))));
		}
		ButtonComponent shaft = choice(builder.shaftText() + Dropdown.ARROW, false, b -> builder.openList(PbBuilder.SHAFT, b));
		shaft.horizontalSizing(Sizing.expand());
		card.child(builderRow("Shaft", shaft));

		homeField = builder.nameField(Sizing.expand(), 14);
		card.child(builderRow("Name", homeField));

		FlowLayout preview = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		preview.surface(Surface.flat(0x80000000));
		preview.padding(Insets.of(3, 3, 5, 5));
		LabelComponent previewLabel = label("");
		previewLabel.horizontalSizing(Sizing.fill(100));
		preview.child(previewLabel);
		card.child(preview);
		builder.preview((def, result, key) -> {
			String best = text(def, result, key);
			previewLabel.text(Component.literal("§7" + key + " " + (best == null ? "§8-" : best)));
		});
		LabelComponent hint = label("§8" + builder.hint());
		hint.horizontalSizing(Sizing.fill(100));
		card.child(hint);

		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.horizontalAlignment(HorizontalAlignment.RIGHT);
		buttons.gap(4);
		buttons.margins(Insets.top(3));
		buttons.child(choice("Cancel", false, b -> builder.cancel()));
		buttons.child(choice("Done", false, b -> builder.save()));
		card.child(buttons);
		root.child(card);
	}

	private FlowLayout builderRow(String key, UIComponent... children) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(3);
		row.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent label = label("§7" + key);
		int widest = List.of("Value", "Per", "Best is", "Shaft", "Name").stream().mapToInt(font()::width).max().orElse(0);
		label.horizontalSizing(Sizing.fixed(TableColumns.atLeast(BUILDER_KEY, widest)));
		row.child(label);
		for (UIComponent child : children) row.child(child);
		return row;
	}

	private static ButtonComponent choice(String text, boolean on, Consumer<ButtonComponent> action) {
		return PackButton.choice(text, on, 12, 14, action);
	}

	boolean grab(MouseButtonEvent click) {
		if (!editing || builder.open() || click.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
		for (int i = 0; i < grips.size(); i++) {
			if (grips.get(i).isInBoundingBox(click.x(), click.y())) {
				drag = i;
				gap = i;
				return true;
			}
		}
		return false;
	}

	boolean dragging() {
		return drag >= 0;
	}

	void dragTo(double mouseY) {
		gap = rows.size();
		for (int i = 0; i < rows.size(); i++) {
			FlowLayout row = rows.get(i);
			if (mouseY < row.y() + row.height() / 2.0) {
				gap = i;
				break;
			}
		}
	}

	void drop() {
		int from = drag;
		int to = gap;
		drag = -1;
		// the list changed during the drag, so its indexes no longer fit
		if (!results.list().equals(shown)) {
			rebuild();
		} else if (to != from && to != from + 1) {
			results.move(from, to);
			rebuild();
		}
	}

	void drawDrag(GuiGraphicsExtractor graphics) {
		if (drag < 0 || drag >= rows.size()) return;
		FlowLayout from = rows.get(drag);
		graphics.fill(from.x(), from.y(), from.x() + from.width(), from.y() + from.height(), 0x30FFFFFF);
		if (gap == drag || gap == drag + 1) return;
		FlowLayout last = rows.getLast();
		int y = gap < rows.size() ? rows.get(gap).y() : last.y() + last.height();
		graphics.fill(from.x(), y - 1, from.x() + from.width(), y + 1, 0xFFFFFF55);
	}

	private static FlowLayout record(String key, String value, Runnable open, String extra) {
		FlowLayout row = open == null ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content())
				: new HoverFlow(Sizing.fill(100), Sizing.content(), HoverFlow.ROW);
		row.gap(4);
		row.verticalAlignment(VerticalAlignment.TOP);
		LabelComponent keyLabel = label("§7" + key);
		keyLabel.horizontalSizing(Sizing.expand());
		row.child(keyLabel);
		row.child(label(value == null ? "§8-" : value));
		if (open != null) {
			FlowLayout arrow = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			arrow.padding(Insets.of(2, 0, 2, 1));
			arrow.margins(Insets.top(-1));
			arrow.child(UIComponents.texture(OPEN_ARROW, 0, 0, 3, 5, 3, 5).blend(true));
			row.child(arrow);
			List<Component> tip = new ArrayList<>(List.of(Component.literal("§f" + key)));
			if (extra != null) tip.add(Component.literal(extra));
			applyTooltip(row, tip);
			row.mouseDown().subscribe((event, doubleClick) -> {
				open.run();
				return true;
			});
		} else if (extra != null) {
			applyTooltip(row, List.of(Component.literal("§f" + key), Component.literal(extra)));
		}
		return row;
	}
}
