package dev.skysurveyor.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.ColorPickerComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.PortalSettings;
import dev.skysurveyor.settings.PortalSettings.Edit;
import dev.skysurveyor.settings.PortalSettings.From;
import dev.skysurveyor.settings.PortalSettings.HideAfter;
import dev.skysurveyor.settings.PortalSettings.LabelSize;
import dev.skysurveyor.settings.PortalSettings.LineStyle;
import dev.skysurveyor.settings.PortalSettings.Preset;
import dev.skysurveyor.settings.PortalSettings.Whose;

import static dev.skysurveyor.screen.ScreenParts.label;

// panel on the right, the world (or a flat one on the title screen) shows every change. saves as u go
public final class PortalScreen extends BaseOwoScreen<FlowLayout> implements ModScreen {
	// fits 480x270, grows at scale 2. display choices
	private static final int PANEL_MIN = 204;
	private static final int PANEL_MAX = 260;
	private static final int PAD = 4;
	private static final int INNER_PAD = 5;
	private static final int CHIP = 14;
	private static final int CHIP_PAD = 8;
	private static final int SWATCH = 12;
	private static final int PICKER_HEIGHT = 50;
	private static final int SLIDER_HEIGHT = 14;
	// ticks w/o a change before a drag or typing saves
	private static final int SAVE_DELAY = 10;
	private static final String[] KEYS = {"Colour", "Width", "Style", "From", "Outline", "Fill", "Height", "Size", "Backing", "For",
			"Hide after"};

	private final Screen parent;
	private PortalSettings current = Surveyor.SETTINGS.get().portal();
	private FlowLayout content;
	private FlowLayout styleRow;
	private KeptScroll scroll;
	private int keyWidth;
	private TextBoxComponent text;
	private String lastText;
	// open colour picker by its key, null = none
	private String picking;
	private boolean unsaved;
	private int changedAt;
	private int ticks;

	public PortalScreen(Screen parent) {
		super(Component.literal("Portal waypoint"));
		this.parent = parent;
	}

	@Override
	protected OwoUIAdapter<FlowLayout> createAdapter() {
		return OwoUIAdapter.create(this, UIContainers::horizontalFlow);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	protected void build(FlowLayout root) {
		Surveyor.PORTAL.preview(() -> current);
		keyWidth = 0;
		for (String key : KEYS) keyWidth = Math.max(keyWidth, font.width(key));
		keyWidth += 4;
		boolean flat = minecraft.level == null;
		if (flat) root.surface(Surface.VANILLA_TRANSLUCENT);
		root.padding(Insets.of(PAD));
		root.gap(PAD);
		int panelWidth = panelWidth();
		int leftWidth = width - panelWidth - 3 * PAD;
		FlowLayout left = UIContainers.horizontalFlow(Sizing.fixed(Math.max(1, leftWidth)), Sizing.fill(100));
		left.verticalAlignment(VerticalAlignment.CENTER);
		if (flat && leftWidth > 40) {
			int h = Math.min(height - 2 * PAD, leftWidth * 6 / 10);
			left.child(new SettingsPreviews.Drawn(leftWidth, h,
					(graphics, x, y) -> PortalPreview.paint(graphics, font, current, x, y, leftWidth, h)));
		}
		root.child(left);

		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(panelWidth), Sizing.fill(100));
		panel.surface(ScreenParts.PANEL);
		panel.padding(Insets.of(INNER_PAD));
		panel.gap(3);
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(label("§fPortal waypoint"));
		head.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		head.child(ScreenParts.closeX("§7x", Insets.horizontal(3), "close portal panel", this::onClose));
		panel.child(head);

		content = UIContainers.verticalFlow(Sizing.fixed(inner()), Sizing.content());
		content.gap(2);
		scroll = new KeptScroll(Sizing.fixed(inner() + KeptScroll.GUTTER), Sizing.expand(), content);
		panel.child(scroll);
		fillContent();

		FlowLayout bottom = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		bottom.gap(4);
		int half = (panelWidth - 2 * INNER_PAD - 4) / 2;
		ButtonComponent reset = PackButton.button(Component.literal("Reset"), b -> reset());
		reset.horizontalSizing(Sizing.fixed(half));
		reset.verticalSizing(Sizing.fixed(16));
		ButtonComponent done = PackButton.button(Component.literal("Done"), b -> onClose());
		done.horizontalSizing(Sizing.fixed(half));
		done.verticalSizing(Sizing.fixed(16));
		bottom.child(reset);
		bottom.child(done);
		panel.child(bottom);
		root.child(panel);
	}

	private int panelWidth() {
		return Math.clamp(width * 30 / 100, PANEL_MIN, PANEL_MAX);
	}

	private int inner() {
		return panelWidth() - 2 * INNER_PAD - KeptScroll.GUTTER;
	}

	@Override
	public void tick() {
		super.tick();
		ticks++;
		// polled bc caxton cancels onValueChange
		if (text != null && !text.getValue().equals(lastText)) {
			lastText = text.getValue();
			edit(e -> e.labelText = lastText, false);
		}
		if (unsaved && ticks - changedAt >= SAVE_DELAY) save();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (text != null && !text.isFocused()) ScreenParts.rehome(text);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	@Override
	public void onClose() {
		save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		super.removed();
		save();
		Surveyor.PORTAL.preview(null);
	}

	// the switch on the settings row isnt ours, its saved value stays
	private void save() {
		if (!unsaved) return;
		unsaved = false;
		PortalSettings shown = current;
		Surveyor.SETTINGS.change(s -> s.withPortal(shown.withShow(s.portal().isShow())));
	}

	// rebuild = a switch or chip, not a drag or typing
	private void edit(Consumer<Edit> change, boolean rebuild) {
		PortalSettings next = current.edit(change);
		if (next.equals(current)) return;
		current = next;
		unsaved = true;
		changedAt = ticks;
		if (rebuild) {
			save();
			fillContent();
		} else fillStyle();
	}

	private void reset() {
		current = PortalSettings.DEFAULTS.withShow(current.isShow());
		unsaved = true;
		picking = null;
		save();
		fillContent();
	}

	private void fillContent() {
		double offset = scroll == null ? 0 : scroll.offset();
		content.clearChildren();
		text = null;
		styleRow = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		styleRow.gap(2);
		content.child(styleRow);
		fillStyle();

		PortalSettings s = current;
		content.child(heading("Line", s.line(), on -> edit(e -> e.line = on, true)));
		content.child(swatchRow("Colour", "line", true, PortalSettings::lineArgb));
		pickerIfOpen("line", true, s.lineArgb(), v -> edit(e -> e.lineColor = v, false));
		content.child(sliderRow("Width", PortalSettings.MIN_WIDTH, PortalSettings.MAX_WIDTH, s.lineWidth(), v -> edit(e -> e.lineWidth = v, true)));
		content.child(chips("Style", List.of(LineStyle.values()), s.lineStyle(), o -> o.label, o -> edit(e -> e.lineStyle = o, true)));
		content.child(chips("From", List.of(From.values()), s.lineFrom(), o -> o.label, o -> edit(e -> e.lineFrom = o, true)));

		content.child(heading("Box", s.box(), on -> edit(e -> e.box = on, true)));
		content.child(swatchRow("Outline", "outline", false, PortalSettings::boxRgb));
		pickerIfOpen("outline", false, 0xFF000000 | s.boxRgb(), v -> edit(e -> e.boxColor = v & 0xFFFFFF, false));
		content.child(swatchRow("Fill", "fill", true, PortalSettings::fillArgb));
		pickerIfOpen("fill", true, s.fillArgb(), v -> edit(e -> e.boxFill = v, false));
		content.child(sliderRow("Width", PortalSettings.MIN_WIDTH, PortalSettings.MAX_WIDTH, s.boxWidth(), v -> edit(e -> e.boxWidth = v, true)));

		content.child(heading("Beam", s.beam(), on -> edit(e -> e.beam = on, true)));
		content.child(swatchRow("Colour", "beam", true, PortalSettings::beamArgb));
		pickerIfOpen("beam", true, s.beamArgb(), v -> edit(e -> e.beamColor = v, false));
		content.child(sliderRow("Height", PortalSettings.MIN_BEAM, PortalSettings.MAX_BEAM, s.beamHeight(), v -> edit(e -> e.beamHeight = v, true)));

		content.child(heading("Label", s.label(), on -> edit(e -> e.label = on, true)));
		text = UIComponents.textBox(Sizing.fixed(inner()));
		text.verticalSizing(Sizing.fixed(16));
		text.setMaxLength(PortalSettings.MAX_TEXT);
		text.text(s.labelText());
		lastText = text.getValue();
		content.child(text);
		content.child(chips("Size", List.of(LabelSize.values()), s.labelSize(), o -> o.label, o -> edit(e -> e.labelSize = o, true)));
		content.child(swatchRow("Backing", "backing", true, PortalSettings::backingArgb));
		pickerIfOpen("backing", true, s.backingArgb(), v -> edit(e -> e.labelBacking = v, false));

		content.child(heading("Show", null, null));
		content.child(chips("For", List.of(Whose.values()), s.whose(), o -> o.label, o -> edit(e -> e.whose = o, true)));
		content.child(chips("Hide after", List.of(HideAfter.values()), s.hideAfter(), o -> o.label, o -> edit(e -> e.hideAfter = o, true)));
		scroll.offset(offset);
	}

	// presets, then Own once u changed one
	private void fillStyle() {
		if (styleRow == null) return;
		Preset now = current.preset();
		styleRow.clearChildren();
		for (Preset preset : Preset.values()) {
			styleRow.child(chip(preset.label, preset == now, () -> {
				current = preset.look(current);
				unsaved = true;
				save();
				fillContent();
			}));
		}
		if (now == null) styleRow.child(chip("Own", true, () -> {
		}));
	}

	private FlowLayout heading(String name, Boolean on, Consumer<Boolean> set) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(14));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.margins(Insets.top(4));
		row.child(label("§f" + name));
		row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		if (on != null) row.child(new Switch(on, false, set));
		return row;
	}

	private FlowLayout keyRow(String key) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(2);
		LabelComponent label = label("§7" + key);
		label.horizontalSizing(Sizing.fixed(keyWidth));
		row.child(label);
		return row;
	}

	private <T> FlowLayout chips(String key, List<T> options, T picked, Function<T, String> name, Consumer<T> pick) {
		FlowLayout row = keyRow(key);
		for (T option : options) row.child(chip(name.apply(option), option == picked, () -> {
			if (option != picked) pick.accept(option);
		}));
		return row;
	}

	private ButtonComponent chip(String name, boolean on, Runnable click) {
		ButtonComponent chip = PackButton.sized((on ? "§e" : "§f") + name, CHIP_PAD, b -> click.run());
		chip.verticalSizing(Sizing.fixed(CHIP));
		return chip;
	}

	private FlowLayout sliderRow(String key, int min, int max, int value, Consumer<Integer> set) {
		FlowLayout row = keyRow(key);
		DiscreteSliderComponent slider = UIComponents.discreteSlider(Sizing.fixed(inner() - keyWidth - 2), min, max);
		slider.verticalSizing(Sizing.fixed(SLIDER_HEIGHT));
		slider.snap(true);
		slider.setFromDiscreteValue(value);
		// saved once the drag ends, not every step
		slider.slideEnd().subscribe(() -> set.accept((int) Math.round(slider.discreteValue())));
		row.child(slider);
		return row;
	}

	// click opens its picker under the row
	private FlowLayout swatchRow(String key, String id, boolean alpha, ToIntFunction<PortalSettings> color) {
		FlowLayout row = keyRow(key);
		FlowLayout swatch = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
		swatch.cursorStyle(CursorStyle.HAND);
		swatch.surface((graphics, c) -> {
			// light + dark halves, so see-through shows
			graphics.fill(c.x(), c.y(), c.x() + c.width() / 2, c.y() + c.height(), 0xFFBBBBBB);
			graphics.fill(c.x() + c.width() / 2, c.y(), c.x() + c.width(), c.y() + c.height(), 0xFF444444);
			int argb = alpha ? color.applyAsInt(current) : 0xFF000000 | color.applyAsInt(current);
			graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), argb);
			graphics.drawRectOutline(c.x(), c.y(), c.width(), c.height(), 0xFF000000);
		});
		swatch.mouseDown().subscribe((event, doubled) -> {
			picking = id.equals(picking) ? null : id;
			fillContent();
			return true;
		});
		row.child(swatch);
		return row;
	}

	private void pickerIfOpen(String id, boolean alpha, int argb, Consumer<Integer> set) {
		if (!id.equals(picking)) return;
		ColorPickerComponent picker = new ColorPickerComponent();
		picker.horizontalSizing(Sizing.fixed(inner()));
		picker.verticalSizing(Sizing.fixed(PICKER_HEIGHT));
		picker.showAlpha(alpha);
		picker.selectedColor(alpha ? Color.ofArgb(argb) : Color.ofRgb(argb & 0xFFFFFF));
		picker.onChanged().subscribe(color -> set.accept(alpha ? color.argb() : 0xFF000000 | color.rgb()));
		content.child(picker);
	}
}
