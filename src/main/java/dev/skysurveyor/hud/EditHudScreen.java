package dev.skysurveyor.hud;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.inject.GreedyInputUIComponent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.screen.OwoScreen;
import dev.skysurveyor.screen.ScreenParts;

public final class EditHudScreen extends OwoScreen {
	private static final long SETTLE_MILLIS = 400; // a run of scrolls or nudges ends up as one undo step

	private final Screen parent;
	private final LiveHud hud;
	private final EditorCanvas canvas;
	private final EditorPanel panel;
	private FlowLayout root;
	private HudHistory history;
	private HudLayout shownLayout;
	private String unsettled;
	private long unsettledSince;
	private boolean dirty;
	private boolean mouseHeld;
	private boolean moving;
	private double clickX;
	private double clickY;

	public EditHudScreen(Screen parent, LiveHud hud) {
		super(Component.literal("Edit HUD"));
		this.parent = parent;
		this.hud = hud;
		if (hud.layout().dropHints()) hud.setLayout(hud.layout());
		history = new HudHistory(hud.layout().toJson());
		canvas = new EditorCanvas(this, hud, new EditorSpots(this, hud, Surveyor.SETTINGS::get));
		panel = new EditorPanel(this, hud, canvas);
	}

	FlowLayout root() {
		return root;
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		panel.rebuild();
	}

	@Override
	protected void refill(boolean resized) {
		panel.rebuild();
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		takeLayout();
		panel.refresh(history.canUndo(), history.canRedo());
		recordChanges(false);
		// a box on its way can go under the panel, so the panel waits until it's dropped
		canvas.draw(graphics, moving ? null : panel.pointed(mouseX, mouseY));
		if (moving) return;
		panel.fit(!mouseHeld);
		graphics.nextStratum();
		super.onDraw(graphics, mouseX, mouseY, delta);
		panel.draw(graphics, mouseY);
		if (canvas.dragging() || panel.dragging()) return;
		List<FormattedCharSequence> tip = panel.tipAt(mouseX, mouseY);
		if (tip != null) graphics.setTooltipForNextFrame(font, tip, ScreenParts.FIT, mouseX, mouseY, true);
	}

	// undo and reset set shownLayout themselves, so another one here is hud.json that finished loading late
	private void takeLayout() {
		if (hud.layout() == shownLayout) return;
		if (shownLayout != null) {
			canvas.forget();
			moving = false;
			history = new HudHistory(hud.layout().toJson());
			unsettled = null;
			panel.rebuild();
		}
		shownLayout = hud.layout();
		edited();
	}

	void edited() {
		dirty = true;
		canvas.changed();
	}

	@Override
	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		try {
			return clicked(click, doubled);
		} finally {
			edited();
		}
	}

	private boolean clicked(MouseButtonEvent click, boolean doubled) {
		panel.syncFields();
		recordChanges(true);
		mouseHeld = true;
		panel.swallowDrag(false);
		boolean left = click.button() == InputConstants.MOUSE_BUTTON_LEFT;
		boolean over = panel.over(click.x(), click.y());
		boolean again = doubled && Math.abs(click.x() - clickX) < 3 && Math.abs(click.y() - clickY) < 3;
		clickX = click.x();
		clickY = click.y();
		// the second click of a double click would hit the page that just opened
		if (panel.takeFresh() && again && over) return true;
		EditorMenu menu = panel.menu();
		if (menu.isOpen() && !menu.contains(click.x(), click.y())) {
			menu.close();
			return true;
		}
		panel.calmDown(click.x(), click.y());
		if (over) {
			if (!left) return true;
			if (menu.isOpen() || !panel.grab(click.x(), click.y())) return super.onClick(click, doubled);
			root.focusHandler().focus(null, null);
			return true;
		}
		if (!left) return false;
		root.focusHandler().focus(null, null);
		canvas.press(click.x(), click.y());
		if (!canvas.dragging()) panel.picked();
		return true;
	}

	@Override
	protected boolean onDrag(MouseButtonEvent drag, double dx, double dy) {
		if (panel.swallowsDrag()) return true;
		try {
			if (panel.dragging()) {
				panel.drag(drag.y());
			} else if (canvas.dragging()) {
				moving = true;
				canvas.drag(drag.x(), drag.y(), minecraft.hasControlDown());
			} else {
				return super.onDrag(drag, dx, dy);
			}
			return true;
		} finally {
			edited();
		}
	}

	@Override
	protected boolean onRelease(MouseButtonEvent release) {
		mouseHeld = false;
		panel.swallowDrag(false);
		try {
			if (panel.dragging()) {
				panel.drop();
			} else if (canvas.dragging()) {
				moving = false;
				canvas.release(release.x(), release.y());
				panel.picked();
			} else {
				return super.onRelease(release);
			}
			return true;
		} finally {
			edited();
		}
	}

	@Override
	protected boolean onScroll(double mouseX, double mouseY, double horizontal, double vertical) {
		EditorMenu menu = panel.menu();
		if (menu.isOpen() && !menu.contains(mouseX, mouseY)) menu.close();
		try {
			if (vertical != 0 && !panel.over(mouseX, mouseY) && canvas.scroll(mouseX, mouseY, vertical)) return true;
			return super.onScroll(mouseX, mouseY, horizontal, vertical);
		} finally {
			edited();
		}
	}

	@Override
	protected boolean onKey(KeyEvent key) {
		try {
			return pressed(key);
		} finally {
			edited();
		}
	}

	private boolean pressed(KeyEvent key) {
		if (key.key() == InputConstants.KEY_ESCAPE) {
			if (panel.menu().isOpen()) {
				panel.menu().close();
				return true;
			}
			if (panel.back()) return true;
		}
		if (key.key() == InputConstants.KEY_Z && key.hasControlDownWithQuirk()) {
			undo(key.hasShiftDown());
			return true;
		}
		if (canvas.selected() != null && !typing()) {
			int step = key.hasShiftDown() ? 10 : 1;
			int dx = key.isLeft() ? -step : key.isRight() ? step : 0;
			int dy = key.isUp() ? -step : key.isDown() ? step : 0;
			if (dx != 0 || dy != 0) {
				canvas.nudge(dx, dy);
				return true;
			}
		}
		return super.onKey(key);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	protected void onRemoved() {
		panel.syncFields();
		hud.save();
	}

	void resetAll() {
		HudLayout reset = HudLayout.defaults();
		reset.toast = hud.layout().toast;
		reset.alerts = hud.layout().alerts;
		reset.entryTitle = hud.layout().entryTitle;
		hud.setLayout(reset);
		shownLayout = hud.layout();
		canvas.forget();
		panel.rebuild();
	}

	private void recordChanges(boolean now) {
		if (!dirty) return;
		String json = hud.layout().toJson();
		if (json.equals(history.current())) {
			unsettled = null;
			dirty = false;
			return;
		}
		if (!now) {
			if (mouseHeld || typing()) return;
			long time = Util.getMillis();
			if (!json.equals(unsettled)) {
				unsettled = json;
				unsettledSince = time;
				return;
			}
			if (time - unsettledSince < SETTLE_MILLIS) return;
		}
		unsettled = null;
		dirty = false;
		history.record(json);
		hud.save();
	}

	// owo's mixins add this interface to the vanilla text fields, javac cannot see that
	private boolean typing() {
		return root.focusHandler().focused() instanceof GreedyInputUIComponent;
	}

	// owo keeps a removed component focused, Enter would still press it
	void dropFocusIn(UIComponent removed) {
		if (root.focusHandler() == null) return;
		for (UIComponent c = root.focusHandler().focused(); c != null; c = c.parent()) {
			if (c == removed) {
				root.focusHandler().focus(null, null);
				return;
			}
		}
	}

	void focus(UIComponent c) {
		root.focusHandler().focus(c, UIComponent.FocusSource.MOUSE_CLICK);
	}

	private static List<String> values(Box box) {
		return box.lines.stream().map(line -> line.value).toList();
	}

	void undo(boolean redo) {
		panel.syncFields();
		recordChanges(true);
		String json = redo ? history.redo() : history.undo();
		if (json == null) return;
		Box before = canvas.selected();
		HudLayout layout = HudLayout.fromJson(json);
		hud.setLayout(layout);
		shownLayout = layout;
		canvas.forget();
		moving = false;
		if (before != null) canvas.selectId(before.id);
		Box now = canvas.selected();
		if (now != null && !values(now).equals(values(before))) panel.forgetLine();
		panel.rebuild();
		hud.save();
		edited();
	}
}
