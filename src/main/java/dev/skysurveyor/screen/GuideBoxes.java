package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.TextureComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;

import static dev.skysurveyor.screen.ScreenParts.clickable;
import static dev.skysurveyor.screen.ScreenParts.label;

final class GuideBoxes {
	static final int HEIGHT = 12;
	static final int ICON = 8;
	static final String UNDO = "§8Right-click to undo";
	private static final int PAD = 4;
	private static final int GAP = 3;
	private static final int MIN = 42;
	private static final String[] SAMPLES = {"88.8%", "88,888", "888.8k", "8m 88s"};
	private static final int FILL = 0x66000000;
	private static final int EDGE = 0xFF4A4A4A;
	private static final int EDGE_HOVER = 0xFFA0A0A0;
	private static final Identifier RESET = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/reset_icon.png");

	record Spot(String key, Function<String, Double> parse, String hint) {
	}

	private static final class Field {
		final Spot spot;
		final TextBoxComponent box;
		final String shown;
		boolean wasFocused;

		Field(Spot spot, TextBoxComponent box) {
			this.spot = spot;
			this.box = box;
			this.shown = box.getValue();
		}
	}

	private final PageHost host;
	private final List<Field> fields = new ArrayList<>();
	private final Map<String, String> unread = new HashMap<>(); // text a box couldn't read, kept so it stays there in red
	private boolean needsRehome;
	private String editingKey;
	private String refocus;

	GuideBoxes(PageHost host) {
		this.host = host;
	}

	void beforeBuild() {
		fields.clear();
		needsRehome = true;
	}

	boolean open(Spot spot) {
		return spot.key().equals(editingKey) || unread.containsKey(spot.key());
	}

	boolean unread(Spot spot) {
		return unread.containsKey(spot.key());
	}

	TextBoxComponent field(Spot spot, String text, Num num, int width) {
		String bad = unread.get(spot.key());
		TextBoxComponent box = UIComponents.textBox(Sizing.fixed(width));
		box.verticalSizing(Sizing.fixed(HEIGHT));
		box.setMaxLength(12);
		box.text(bad != null ? bad : text);
		// the colour needs its alpha byte, without it the text is invisible
		box.setTextColor(bad != null ? 0xFFFF5555 : num.source() == Source.SET ? 0xFFFFFF55 : 0xFFFFFFFF);
		fields.add(new Field(spot, box));
		return box;
	}

	List<String> tip(Spot spot, List<String> tip) {
		String bad = unread.get(spot.key());
		if (bad == null) return tip;
		List<String> lines = new ArrayList<>(List.of("§cCan't read \"" + bad + "\"", "§7Takes " + spot.hint(), "§8Empty it or right-click to put the number back", ""));
		lines.addAll(tip);
		return lines;
	}

	static int usual() {
		int widest = 0;
		for (String sample : SAMPLES) widest = Math.max(widest, width(sample));
		return Math.max(MIN, widest);
	}

	private static int width(String text) {
		return font().width(text) + 2 * PAD + 2;
	}

	static int slot() {
		return usual() + GAP + ICON;
	}

	FlowLayout boxed(Spot spot, String text, Num num, int column, List<String> tip) {
		return slot(spot, text, num, column, Math.max(usual(), width(text)), undoes(spot, num), tip);
	}

	// the box takes the whole column. without its mark a right-click still undoes it
	FlowLayout filled(Spot spot, String text, Num num, int column, boolean mark, List<String> tip) {
		boolean undo = mark && undoes(spot, num) && (!open(spot) || unread(spot));
		return slot(spot, text, num, column, undo ? column - GAP - ICON : column, undo, tip);
	}

	boolean undoes(Spot spot, Num num) {
		return num.source() == Source.SET || unread(spot);
	}

	static int least(String text) {
		return Math.max(MIN, width(text));
	}

	private FlowLayout slot(Spot spot, String text, Num num, int column, int wide, boolean mark, List<String> tip) {
		FlowLayout slot = UIContainers.horizontalFlow(Sizing.fixed(column), Sizing.fixed(HEIGHT));
		slot.horizontalAlignment(HorizontalAlignment.RIGHT);
		slot.verticalAlignment(VerticalAlignment.CENTER);
		slot.gap(GAP);
		TextureComponent reset = mark ? UIComponents.texture(RESET, 0, 0, ICON, ICON, ICON, ICON) : null;
		if (reset != null) slot.child(reset.blend(true));
		slot.child(open(spot) ? field(spot, text, num, wide) : new Box(spot, text, num, wide));
		undo(slot, spot, num);
		ScreenParts.tip(slot, tip(spot, tip));
		if (reset != null) {
			clickable(reset, "guide undo", () -> undo(spot, num));
			ScreenParts.applyTooltip(reset, List.of(Component.literal("§fClick to undo")));
		}
		return slot;
	}

	void undo(UIComponent row, Spot spot, Num num) {
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !undoes(spot, num)) return false;
			if (unread(spot)) dropUnread(spot);
			else reset(spot);
			return true;
		});
	}

	void undo(Spot spot, Num num) {
		if (num.source() == Source.SET) reset(spot);
		else dropUnread(spot);
	}

	private final class Box extends FlowLayout {
		Box(Spot spot, String text, Num num, int width) {
			super(Sizing.fixed(width), Sizing.fixed(HEIGHT), Algorithm.HORIZONTAL);
			surface(Surface.flat(FILL));
			padding(Insets.horizontal(PAD));
			horizontalAlignment(HorizontalAlignment.RIGHT);
			verticalAlignment(VerticalAlignment.CENTER);
			String colour = switch (num.source()) {
				case SET -> "§e";
				case TRACKED -> "§f";
				default -> "§7";
			};
			child(label(colour + text));
			clickable(this, "guide edit", () -> edit(spot));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
			graphics.drawRectOutline(x, y, width, height, isInBoundingBox(mouseX, mouseY) ? EDGE_HOVER : EDGE);
		}
	}

	void edit(Spot spot) {
		editingKey = spot.key();
		refocus = editingKey;
		host.rebuild(true);
	}

	void leave() {
		editingKey = null;
	}

	void reset(Spot spot) {
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(spot.key(), null)));
		dropUnread(spot);
	}

	private void dropUnread(Spot spot) {
		// drop the box first, or the rebuild saves what's typed in it again
		fields.removeIf(f -> f.spot.key().equals(spot.key()));
		unread.remove(spot.key());
		host.rebuild(true);
	}

	void clear() {
		fields.clear();
	}

	boolean any() {
		return !fields.isEmpty();
	}

	void saveTyped() {
		for (Field field : fields) {
			String key = field.spot.key();
			String text = field.box.getValue();
			if (text.equals(field.shown)) continue;
			if (text.isBlank()) {
				unread.remove(key);
				continue;
			}
			Double value = field.spot.parse().apply(text);
			if (value == null) {
				unread.put(key, text);
				continue;
			}
			unread.remove(key);
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withTyped(key, value)));
		}
		fields.clear();
	}

	void rehome() {
		if (!needsRehome) return;
		needsRehome = false;
		for (Field field : fields) {
			if (!field.box.isFocused()) ScreenParts.rehome(field.box);
		}
	}

	// the rebuild saves what's typed, so all this has to notice is a box losing focus
	void poll() {
		for (Field field : fields) {
			boolean focused = field.box.isFocused();
			if (field.wasFocused && !focused) {
				refocus = fields.stream().filter(f -> f.box.isFocused()).map(f -> f.spot.key()).findFirst().orElse(null);
				editingKey = refocus;
				host.rebuild(true);
				return;
			}
			field.wasFocused = focused;
		}
	}

	void refocus(FocusHandler focus) {
		String key = refocus;
		refocus = null;
		if (key == null || focus == null) return;
		for (Field field : fields) {
			if (!field.spot.key().equals(key)) continue;
			focus.focus(field.box, UIComponent.FocusSource.KEYBOARD_CYCLE);
			field.wasFocused = true;
			return;
		}
	}

	boolean enter() {
		for (Field field : fields) {
			if (field.box.isFocused()) {
				editingKey = null;
				host.rebuild(true);
				return true;
			}
		}
		return false;
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
