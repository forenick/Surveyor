package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import static dev.skysurveyor.screen.ScreenParts.label;

final class TopBar {
	private static final String TITLE = "Surveyor /sv";
	private static final int PADDING = 4;
	private static final int GAP = 4;
	private static final int SLACK = 40;
	private static final int LOGO_GAP = 3;

	private TopBar() {
	}

	// ends are the buttons on the right, the first one loses its text first
	static FlowLayout build(Font font, int width, Function<Boolean, List<ButtonComponent>> tabsWithWip, List<IconButton> ends) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		bar.surface(ScreenParts.PANEL);
		bar.padding(Insets.of(PADDING));
		bar.gap(GAP);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout title = title(font);
		ends.getFirst().margins(Insets.left(6));
		List<ButtonComponent> tabs = tabsWithWip.apply(true);
		if (room(width, tabs, ends) >= fixedWidth(title) + GAP) {
			bar.child(title);
		} else {
			if (room(width, tabs, ends) < SLACK) tabs = tabsWithWip.apply(false);
			for (IconButton end : ends) {
				if (room(width, tabs, ends) < SLACK) iconOnly(end);
			}
		}
		tabs.forEach(bar::child);
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		ends.forEach(bar::child);
		return bar;
	}

	private static FlowLayout title(Font font) {
		FlowLayout title = UIContainers.horizontalFlow(Sizing.fixed(ItemSprite.SIZE + LOGO_GAP + font.width(TITLE)), Sizing.content());
		title.gap(LOGO_GAP);
		title.verticalAlignment(VerticalAlignment.CENTER);
		title.margins(Insets.of(0, 0, 2, 8));
		title.child(ItemSprite.SPYGLASS.component());
		title.child(label("§f" + TITLE.replace("/sv", "§7/sv")));
		return title;
	}

	private static void iconOnly(IconButton button) {
		button.tooltip(List.of(Component.literal("§f" + button.getMessage().getString())));
		button.text(Component.empty());
	}

	private static int room(int width, List<ButtonComponent> tabs, List<IconButton> ends) {
		List<UIComponent> items = new ArrayList<>(tabs);
		items.addAll(ends);
		int used = 2 * ScreenParts.PADDING + 2 * PADDING + GAP * items.size();
		for (UIComponent item : items) used += fixedWidth(item);
		return width - used;
	}

	static int fixedWidth(UIComponent component) {
		Insets margins = component.margins().get();
		return component.horizontalSizing().get().value + margins.left() + margins.right();
	}
}
