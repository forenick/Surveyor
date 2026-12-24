package dev.skysurveyor.screen;

import java.util.function.BiConsumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.Setting.Option;

// the options of a setting in a list under its button
final class ChoiceList {
	private static final int SWATCH = 7;
	private static final int PAD = 18;

	private ChoiceList() {
	}

	static boolean colours(Choice<?> choice) {
		return choice.options().stream().anyMatch(o -> o.rgb() != null);
	}

	static int buttonWidth(Font font, Choice<?> choice) {
		return Dropdown.buttonWidth(font, choice.options().stream().map(Option::label).toList(), PAD);
	}

	static <T> FlowLayout under(ButtonComponent button, Choice<T> choice, SettingsHost host, Font font, BiConsumer<UIComponent, Option<T>> each) {
		int width = Dropdown.width(button.width(), font, choice.options().stream().map(o -> o.label() + Dropdown.DEFAULT_TAG).toList())
				+ (colours(choice) ? SWATCH + 4 : 0);
		FlowLayout items = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		T value = choice.get().apply(host.settings());
		for (Option<T> option : choice.options()) {
			boolean picked = option.value().equals(value);
			String text = Dropdown.itemText(option.label(), picked, choice.isDefault(option));
			FlowLayout item = Dropdown.item(Sizing.fixed(width), Dropdown.ITEM, text, () -> {
				host.dropdown().close();
				if (!picked) host.apply(s -> choice.set().apply(s, option.value()));
			});
			if (option.rgb() != null) {
				FlowLayout square = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
				square.surface(ColourPick.square(option.rgb()));
				square.margins(Insets.right(4));
				item.child(0, square);
			}
			each.accept(item, option);
			items.child(item);
		}
		return Dropdown.under(items, choice.options().size(), width, Dropdown.Anchor.of(button), host.screen().height, host.margin());
	}
}
