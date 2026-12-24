package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.changelog.Changelog;

import static dev.skysurveyor.screen.ScreenParts.label;

public final class ChangelogScreen extends OwoScreen {
	private static final int BAR = 28;
	private static final int GAP = 5;
	private static final int PADDING = 8;

	private final Screen parent;
	private final ChangelogRows rows = new ChangelogRows(this::fill);
	private FlowLayout root;
	private KeptScroll scroll;
	private Changelog shown;

	public ChangelogScreen(Screen parent) {
		super(Component.literal("Surveyor Changelog"));
		this.parent = parent;
		Surveyor.CHANGELOG.refresh();
	}

	static IconButton button(Screen parent) {
		boolean newer = ChangelogRows.newer(Surveyor.CHANGELOG.current()) != null;
		IconButton button = IconButton.item(Component.literal(newer ? "Update" : "Changelog"), ItemSprite.BOOK,
				b -> Minecraft.getInstance().gui.setScreen(new ChangelogScreen(parent)));
		if (newer) button.renderer(PackButton.NEWS);
		return button;
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		root.surface(Surface.VANILLA_TRANSLUCENT);
		root.padding(Insets.of(PADDING));
		root.gap(GAP);
		fill();
	}

	@Override
	protected void refill(boolean resized) {
		fill();
	}

	@Override
	protected void onTick() {
		if (Surveyor.CHANGELOG.current() != shown) fill();
	}

	private void fill() {
		double offset = scroll == null ? 0 : scroll.offset();
		shown = Surveyor.CHANGELOG.current();
		root.clearChildren();
		root.child(bar());
		int inner = width - 4 * PADDING;
		scroll = new KeptScroll(Sizing.fill(100), Sizing.fixed(height - 2 * PADDING - BAR - GAP), rows.build(shown, inner));
		scroll.surface(ScreenParts.PANEL);
		scroll.paddedWithBar(PADDING);
		scroll.offset(offset);
		root.child(scroll);
	}

	private FlowLayout bar() {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BAR));
		bar.surface(ScreenParts.PANEL);
		bar.padding(Insets.of(4, 4, 6, 4));
		bar.gap(4);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		bar.child(ItemSprite.BOOK.component());
		bar.child(label("§fChangelog"));
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		FlowLayout status = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		status.margins(Insets.right(4));
		status.child(label(ChangelogRows.status(shown)));
		bar.child(status);
		bar.child(PackButton.button(Component.literal("Done"), b -> onClose()).sizing(Sizing.fixed(font.width("Done") + 20), Sizing.fixed(20)));
		return bar;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}
}
