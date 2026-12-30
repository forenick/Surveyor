package dev.skysurveyor.screen;

import java.util.function.Consumer;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import static dev.skysurveyor.screen.ScreenParts.label;

final class Sidebar {
	private static final String NAME = "Surveyor";
	private static final int LOGO_GAP = 5;
	private static final int BUTTON_PAD = 14;
	static final int TITLE = 9;
	private static final int UNDER_TITLE = 3;
	// the logo's own case, on the site and in the mod icon it has the same one
	private static final Surface CASE = (graphics, c) -> {
		graphics.fill(c.x() - 2, c.y() - 2, c.x() + c.width() + 2, c.y() + c.height() + 2, 0xFF0C0704);
		graphics.fill(c.x() - 1, c.y() - 1, c.x() + c.width() + 1, c.y() + c.height() + 1, 0xFF21140A);
	};

	private Sidebar() {
	}

	static int width(Font font, Metrics look) {
		int widest = ItemSprite.SIZE + LOGO_GAP + font.width(NAME) + 2;
		for (NavPage page : NavPage.values()) widest = Math.max(widest, font.width(page.label) + BUTTON_PAD);
		return widest + 2 * look.navPad();
	}

	static FlowLayout build(Font font, Metrics look, int height, NavPage open, Consumer<NavPage> go, Runnable fold) {
		FlowLayout bar = UIContainers.verticalFlow(Sizing.fixed(width(font, look)), Sizing.fill(100));
		bar.surface(Parts.PANEL);
		bar.padding(Insets.of(look.navPad()));
		bar.child(logo(look, fold));
		boolean titles = titles(look, height);
		for (NavPage.Group group : NavPage.GROUPS) {
			// the last group stands at the foot
			if (group == NavPage.GROUPS.getLast()) bar.child(UIContainers.verticalFlow(Sizing.fixed(1), Sizing.expand()));
			FlowLayout title = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(titles ? TITLE : 0));
			title.margins(Insets.of(look.groupTop(), UNDER_TITLE, 1, 0));
			if (titles) title.child(label("§7" + group.title()));
			bar.child(title);
			for (NavPage page : group.pages()) bar.child(button(page, page == open, look, go));
		}
		return bar;
	}

	// with them Settings falls off the bottom of a low window
	static boolean titles(Metrics look, int height) {
		return tall(look, TITLE) <= height;
	}

	static int tall(Metrics look, int title) {
		int groups = NavPage.GROUPS.size() * (look.groupTop() + title + UNDER_TITLE);
		int pages = NavPage.GROUPS.stream().mapToInt(group -> group.pages().size()).sum();
		return 2 * look.navPad() + ItemSprite.SIZE + groups + pages * look.button() + (pages - 1) * between(look);
	}

	private static int between(Metrics look) {
		return look.folds() ? 1 : 2;
	}

	private static ButtonComponent button(NavPage page, boolean open, Metrics look, Consumer<NavPage> go) {
		boolean news = page == NavPage.CHANGELOG && ChangelogRows.isBehind();
		ButtonComponent button = Parts.button(news ? "Update" : page.label, open, () -> go.accept(page));
		if (news && !open) button.renderer(PackButton.NEWS);
		button.sizing(Sizing.fill(100), Sizing.fixed(look.button()));
		boolean last = NavPage.GROUPS.getLast().pages().getLast() == page;
		button.margins(Insets.bottom(last ? 0 : between(look)));
		return button;
	}

	private static FlowLayout logo(Metrics look, Runnable fold) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ItemSprite.SIZE));
		row.gap(LOGO_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		if (look.folds()) {
			row.child(new FoldButton("", fold));
		} else {
			FlowLayout icon = UIContainers.horizontalFlow(Sizing.fixed(ItemSprite.SIZE), Sizing.fixed(ItemSprite.SIZE));
			icon.surface(CASE);
			icon.margins(Insets.left(2));
			icon.child(ItemSprite.SPYGLASS.component());
			row.child(icon);
		}
		row.child(label("§f" + NAME));
		return row;
	}
}
