package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.DiscreteSliderComponent;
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

import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.Setting.Option;
import dev.skysurveyor.settings.Setting.Toggle;
import dev.skysurveyor.settings.SettingText;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.settings.SettingsList.Preview;
import dev.skysurveyor.sound.AlertSound;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.clip;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// what the picked setting does and its controls. a change is drawn in place, so the box or slider in use stays
final class SettingControls {
	private static final int ROW = 20;
	private static final int TOP = 6;
	private static final int GAP = 3;
	private static final int SWATCH = 12;
	private static final int PREVIEW = 226;

	// what is unfolded, kept while the controls are built again
	static final class Unfolded {
		private boolean info;
		private boolean codes;
	}

	final FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
	private final Setting setting;
	private final SettingsHost host;
	private final Unfolded unfolded;
	private final Runnable again;
	private final int width;
	private final Font font = Minecraft.getInstance().font;
	private final FlowLayout unused = slot();
	private final FlowLayout wrong = slot();
	private final FlowLayout options = slot();
	private final FlowLayout preview = slot();
	private final FlowLayout resetText = slot();
	private final AlertTitles titles;
	private final List<AlertText> texts;
	private NumberField field;
	private Setting.Number typed;
	private DiscreteSliderComponent slider;
	private Setting.Number slides;
	private boolean syncing;
	private boolean slid;
	private int slidAt;
	private ColourPick colour;
	private FlowLayout square;
	private LabelComponent hex;
	private SoundPopup sound;
	private PackButton soundButton;
	private PackButton pickButton;
	private final List<Switch> flagSwitches = new ArrayList<>();

	SettingControls(Setting setting, SettingsHost host, Unfolded unfolded, Runnable again, int width) {
		this.setting = setting;
		this.host = host;
		this.unfolded = unfolded;
		this.again = again;
		this.width = width;
		titles = new AlertTitles(host);
		texts = AlertText.of(setting.name());
		String info = SettingsList.info(setting);
		box.child(about(info));
		if (info != null) box.child(fold(unfolded.info, "§7" + info));
		box.child(unused);
		controls();
		box.child(preview);
		// its line in the list has a value where the button would be
		if (setting instanceof Action action && PerformanceParts.value(action) != null && !action.button().isEmpty()) {
			box.child(Parts.button(action.button(), () -> SettingLinks.run(action, host.screen())).margins(Insets.top(TOP)));
		}
		if (!texts.isEmpty()) titleText();
		refresh();
	}

	private static FlowLayout slot() {
		return UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
	}

	private FlowLayout about(String info) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.margins(Insets.of(TOP, GAP, 0, 0));
		LabelComponent text = label("§7" + setting.description());
		text.horizontalSizing(Sizing.fixed(info == null ? width : width - Info.SIZE - GAP));
		row.child(text);
		if (info != null) {
			row.gap(GAP);
			row.child(icon(unfolded.info, () -> unfolded.info = !unfolded.info));
		}
		return row;
	}

	private UIComponent icon(boolean open, Runnable toggle) {
		return Info.icon(open, () -> {
			toggle.run();
			again.run();
		}).holder;
	}

	private static FlowLayout fold(boolean open, String text) {
		FlowLayout part = slot();
		if (open) part.child(wrapped(text).margins(Insets.bottom(GAP)));
		return part;
	}

	private FlowLayout row(String name, UIComponent... parts) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
		row.gap(GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		if (name != null) row.child(label("§7" + name)).child(Parts.space());
		row.children(List.of(parts));
		return row;
	}

	private void controls() {
		switch (setting) {
			case Choice<?> choice -> box.child(options);
			case Setting.Number number when number.slider() -> slider(number);
			case Setting.Number number -> number(number, null);
			case Toggle toggle -> toggle(toggle);
			case Setting.Flags flags -> flags(flags);
			case Action action -> {
				if (SettingsList.PER_ITEM.equals(action.id())) box.children(SettingLinks.perItem(host.settings().money(), font, width));
			}
		}
	}

	private void toggle(Toggle toggle) {
		if (toggle.beside() != null && toggle.beside().slider()) slider(toggle.beside());
		else if (toggle.beside() != null) number(toggle.beside(), toggle.beside().name());
		if (toggle.pick() != null) {
			pickButton = Parts.button("", () -> host.dropdown().toggle(toggle.pick(), pickButton, () -> ChoiceList.under(pickButton, toggle.pick(), host, font,
					(item, option) -> ScreenParts.tip(item, List.of("§f" + option.label(), "§7" + option.tip())))));
			pickButton.litWhile(() -> host.dropdown().isOpen(toggle.pick()));
			pickButton.horizontalSizing(Sizing.fixed(ChoiceList.buttonWidth(font, toggle.pick())));
			box.child(row(toggle.pick().name(), pickButton));
		}
		AlertSound alert = AlertSound.ofSetting(toggle.name());
		if (alert != null) {
			sound = new SoundPopup(alert, host, alert);
			soundButton = Parts.button("", () -> sound.toggle(soundButton));
			soundButton.litWhile(sound::isOpen);
			box.child(row("Sound", soundButton));
		}
		if (toggle.swatch() != null) {
			colour = new ColourPick(toggle.swatch(), host, this::paint);
			hex = label("");
			square = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
			box.child(row(toggle.swatch().name(), hex, square));
			box.child(colour.open(Math.min(width, PREVIEW)));
		}
	}

	private void flags(Setting.Flags flags) {
		for (Setting.Flag flag : flags.flags()) {
			Switch flip = new Switch(flag.get().test(host.settings()), false, on -> host.apply(s -> flag.set().apply(s, on)));
			flagSwitches.add(flip);
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.child(label("§f" + flag.label())).child(Parts.space()).child(flip);
			box.child(row);
			box.child(wrapped("§7" + flag.tip()).margins(Insets.bottom(GAP)));
		}
	}

	private void number(Setting.Number number, String name) {
		typed = number;
		field = new NumberField(number, host, NumberField.width(font, number), this::refresh);
		FlowLayout row = row(name, field.box);
		if (!number.unit().isEmpty()) row.child(label("§7" + number.unit().strip()));
		box.child(row);
		box.child(wrong);
	}

	private void slider(Setting.Number number) {
		slides = number;
		slider = new DiscreteSliderComponent(Sizing.fixed(Math.min(width, PREVIEW)), number.min(), number.max()) {
			// scrolling the page over it would change the setting
			@Override
			public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
				return false;
			}
		};
		slider.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		slider.margins(Insets.vertical(GAP));
		slider.setFromDiscreteValue(number.get().applyAsDouble(host.settings()));
		slider.message(text -> Component.literal(Setting.Number.format(slidTo(number)) + number.unit()));
		slider.onChanged().subscribe(value -> {
			if (syncing) return;
			slid = true;
			slidAt = host.ticks();
			fillPreview();
		});
		slider.slideEnd().subscribe(this::saveSlider);
		box.child(slider);
	}

	private double slidTo(Setting.Number number) {
		return Math.round(slider.discreteValue() / number.step()) * number.step();
	}

	private void saveSlider() {
		if (!slid) return;
		slid = false;
		double value = slidTo(slides);
		if (!host.apply(s -> slides.set().apply(s, value))) refresh();
	}

	// the settings with what is being dragged and not saved yet
	private Settings drawn() {
		Settings settings = host.settings();
		if (colour != null) settings = colour.with(settings);
		return slid ? slides.set().apply(settings, slidTo(slides)) : settings;
	}

	private void paint(int rgb) {
		square.surface(ColourPick.square(rgb));
		hex.text(Component.literal("§7" + Format.hex(rgb)));
		fillPreview();
	}

	private void titleText() {
		box.child(Parts.section("Title text", icon(unfolded.codes, () -> unfolded.codes = !unfolded.codes)));
		box.child(fold(unfolded.codes, AlertTitles.help(texts)));
		for (AlertText text : texts) {
			for (boolean line : new boolean[]{false, true}) {
				box.child(label(AlertTitles.name(text, line)).margins(Insets.of(GAP, 2, 0, 0)));
				// owo keeps a pixel free on every side of a text box
				box.child(titles.box(text, line, width - 2));
			}
		}
		resetText.margins(Insets.top(TOP));
		box.child(resetText);
	}

	private void fillPreview() {
		preview.clearChildren();
		Preview kind = SettingsList.preview(setting);
		if (kind == null) return;
		preview.gap(GAP);
		preview.children(SettingsPreviews.of(kind, drawn(), font, Math.min(width, PREVIEW), setting.name()));
	}

	private <T> void fillOptions(Choice<T> choice, boolean active) {
		options.clearChildren();
		T value = choice.get().apply(host.settings());
		for (Option<T> option : choice.options()) {
			boolean picked = option.value().equals(value);
			FlowLayout part = picked || !active ? slot() : new HoverFlow(Sizing.fill(100), Sizing.content(), HoverFlow.ROW, FlowLayout.Algorithm.VERTICAL);
			part.padding(Insets.of(3, 3, 5, 5));
			if (picked) part.surface(Surface.flat(0x24FFFFFF));
			FlowLayout name = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
			name.child(label(Dropdown.itemText(option.label(), picked, choice.isDefault(option), active ? "§f" : "§7").replace("§8", "§7")));
			if (option.rgb() != null) {
				FlowLayout colour = UIContainers.horizontalFlow(Sizing.fixed(8), Sizing.fixed(8));
				colour.surface(ColourPick.square(option.rgb()));
				name.child(Parts.space()).child(colour);
			}
			part.child(name);
			if (!option.tip().isEmpty()) part.child(wrapped("§7" + option.tip()).margins(Insets.top(2)));
			if (!picked && active) ScreenParts.clickable(part, "setting option", () -> host.apply(s -> choice.set().apply(s, option.value())));
			options.child(part);
		}
	}

	void refresh() {
		Settings settings = host.settings();
		String why = setting.unused(settings);
		boolean active = why == null;
		unused.clearChildren();
		if (why != null) unused.child(wrapped("§7" + why + ".").margins(Insets.bottom(GAP)));
		if (setting instanceof Choice<?> choice) fillOptions(choice, active);
		if (setting instanceof Setting.Flags flags) {
			for (int i = 0; i < flagSwitches.size(); i++) {
				flagSwitches.get(i).on(flags.flags().get(i).get().test(settings));
				flagSwitches.get(i).active(active);
			}
		}
		if (field != null) {
			String error = field.refresh(active);
			wrong.clearChildren();
			if (error != null) wrong.child(wrapped(error + typed.unit()));
		}
		if (slider != null) {
			slider.active(active);
			if (!slid) sync(slides.get().applyAsDouble(settings));
		}
		if (setting instanceof Toggle toggle) {
			boolean on = active && toggle.get().test(settings);
			if (pickButton != null) {
				pickButton.setMessage(Component.literal(SettingText.picked(toggle.pick(), settings) + Dropdown.ARROW));
				pickButton.active(on);
			}
			if (sound != null) soundName(on);
			if (colour != null) colour.refresh();
		}
		fillPreview();
		if (!texts.isEmpty()) fillReset();
	}

	private void sync(double value) {
		if (Math.abs(slider.discreteValue() - value) < 1e-9) return;
		syncing = true;
		try {
			slider.setFromDiscreteValue(value);
		} finally {
			syncing = false;
		}
	}

	private void soundName(boolean on) {
		String name = clip(font, sound.shown(), width / 2);
		soundButton.setMessage(Component.literal(name));
		soundButton.horizontalSizing(Sizing.fixed(font.width(name) + 14));
		soundButton.active(on);
	}

	private void fillReset() {
		resetText.clearChildren();
		if (!titles.changed(texts)) return;
		resetText.child(Parts.button("Reset text", () -> {
			titles.reset(texts);
			again.run();
		}));
	}

	void poll() {
		if (colour != null) colour.poll();
		if (field != null) field.poll();
		// the arrow keys move it too, and those have no end
		if (slid && host.ticks() - slidAt >= NumberField.TYPE_DELAY) saveSlider();
		titles.poll();
	}

	void flush() {
		if (colour != null) colour.flush();
		if (field != null) field.flush();
		saveSlider();
		titles.save();
	}
}
