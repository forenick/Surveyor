package dev.skysurveyor.screen;

import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.Setting.Toggle;
import dev.skysurveyor.settings.SettingText;
import dev.skysurveyor.settings.Settings;

import static dev.skysurveyor.screen.ScreenParts.label;

// the line of one setting in the list: its name and its switch, value or button
final class SettingRow extends PickRow {
	private static final Identifier RESET_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/reset_icon.png");
	private static final int RESET = 12;
	private static final int SWATCH = 8;
	private static final int GAP = 4;

	final Setting setting;
	private final int width;
	private final int pad;
	private final Font font = Minecraft.getInstance().font;
	private final IconButton reset;
	private final Switch toggle;
	private final UIComponent control;
	private String shown;

	SettingRow(Setting setting, SettingsHost host, Metrics look, int width, Runnable pick, Runnable toggled) {
		super(width, look, "setting", pick);
		this.setting = setting;
		this.width = width;
		pad = look.cellPad();
		reset = new IconButton(RESET_ICON, b -> host.apply(setting::reset));
		reset.sizing(Sizing.fixed(RESET), Sizing.fixed(RESET));
		reset.margins(Insets.left(GAP));
		ScreenParts.tip(reset, List.of("§fReset to " + setting.defaultText()));
		toggle = setting instanceof Toggle t ? new Switch(t.get().test(host.settings()), false, on -> {
			toggled.run();
			host.apply(s -> t.set().apply(s, on));
		}) : null;
		control = toggle != null ? wholeRow(toggle, look) : setting instanceof Action action && PerformanceParts.value(action) == null ? button(action, host) : null;
	}

	// a click anywhere in the switch's part of the row is a click on the switch
	private static UIComponent wholeRow(Switch toggle, Metrics look) {
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(Switch.TRACK_WIDTH + 2 * look.cellPad()), Sizing.fill(100));
		cell.verticalAlignment(VerticalAlignment.CENTER);
		cell.padding(Insets.horizontal(look.cellPad()));
		cell.child(toggle);
		ScreenParts.clickable(cell, "setting switch", toggle::toggle);
		return cell;
	}

	private UIComponent button(Action action, SettingsHost host) {
		ButtonComponent button = Parts.button(action.button(), () -> SettingLinks.run(action, host.screen()));
		button.margins(Insets.of(0, 0, GAP, pad));
		return button;
	}

	private Integer colour(Settings settings) {
		if (setting instanceof Toggle t && t.swatch() != null) return t.swatch().get().applyAsInt(settings);
		return setting instanceof Choice<?> choice ? rgb(choice, settings) : null;
	}

	private static <T> Integer rgb(Choice<T> choice, Settings settings) {
		T value = choice.get().apply(settings);
		return choice.options().stream().filter(o -> o.value().equals(value)).findFirst().map(Setting.Option::rgb).orElse(null);
	}

	void refresh(Settings settings, boolean on) {
		picked(on);
		boolean used = setting.unused(settings) == null;
		if (toggle != null) {
			toggle.on(((Toggle) setting).get().test(settings));
			toggle.active(used);
		}
		if (control instanceof ButtonComponent button) button.active(used);
		boolean changed = !setting.isDefault(settings);
		Integer colour = colour(settings);
		String live = setting instanceof Action action ? PerformanceParts.value(action) : null;
		String value = live != null ? live : SettingText.value(setting, settings);
		String now = used + " " + changed + " " + colour + " " + value;
		if (now.equals(shown)) return;
		shown = now;
		clearChildren();
		int room = width - pad - (toggle == null ? pad : 0) - (control == null ? 0 : control.horizontalSizing().get().value) - (changed ? RESET + GAP : 0) - 2 * GAP
				- (value.isEmpty() ? 0 : font.width(value)) - (colour == null ? 0 : SWATCH + GAP);
		child(label((used ? "§f" : "§7") + ScreenParts.clip(font, setting.name(), room)));
		if (changed) child(reset);
		child(Parts.space());
		if (colour != null) {
			FlowLayout square = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
			square.surface(ColourPick.square(colour));
			square.margins(Insets.right(value.isEmpty() ? 0 : GAP));
			child(square);
		}
		if (!value.isEmpty()) child(label("§7" + value));
		child(control == null ? UIContainers.horizontalFlow(Sizing.fixed(pad), Sizing.fixed(1)) : control);
	}
}
