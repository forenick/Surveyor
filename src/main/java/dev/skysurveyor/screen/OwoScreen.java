package dev.skysurveyor.screen;

import java.util.function.BooleanSupplier;

import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.util.Guard;

// an error anywhere in a screen closes it instead of crashing the game
public abstract class OwoScreen extends BaseOwoScreen<FlowLayout> implements ModScreen {
	private int builtWidth;
	private int builtHeight;
	private boolean failed;

	protected OwoScreen(Component title) {
		super(title);
	}

	@Override
	protected OwoUIAdapter<FlowLayout> createAdapter() {
		return OwoUIAdapter.create(this, UIContainers::verticalFlow);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	// owo calls build() only once, so a resize or a return to the screen refills here
	@Override
	protected final void init() {
		boolean first = uiAdapter == null;
		boolean resized = width != builtWidth || height != builtHeight;
		builtWidth = width;
		builtHeight = height;
		guarded("screen build", super::init);
		if (!first && !invalid) guarded("screen refill", () -> refill(resized));
	}

	protected void refill(boolean resized) {
	}

	@Override
	public final void tick() {
		guarded("screen tick", this::onTick);
	}

	protected void onTick() {
	}

	@Override
	public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		guarded("screen draw", () -> onDraw(graphics, mouseX, mouseY, delta));
		if (failed) minecraft.gui.setScreen(null);
	}

	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	@Override
	protected final void drawComponentTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		guarded("screen tooltip", () -> super.drawComponentTooltip(graphics, mouseX, mouseY, delta));
	}

	@Override
	public final boolean keyPressed(KeyEvent key) {
		return input("screen key", () -> onKey(key));
	}

	protected boolean onKey(KeyEvent key) {
		return super.keyPressed(key);
	}

	@Override
	public final boolean charTyped(CharacterEvent typed) {
		return input("screen typing", () -> super.charTyped(typed));
	}

	@Override
	public final boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
		return input("screen click", () -> onClick(click, doubled));
	}

	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		return super.mouseClicked(click, doubled);
	}

	@Override
	public final boolean mouseReleased(MouseButtonEvent release) {
		return input("screen release", () -> onRelease(release));
	}

	protected boolean onRelease(MouseButtonEvent release) {
		return super.mouseReleased(release);
	}

	@Override
	public final boolean mouseDragged(MouseButtonEvent drag, double dx, double dy) {
		return input("screen drag", () -> onDrag(drag, dx, dy));
	}

	protected boolean onDrag(MouseButtonEvent drag, double dx, double dy) {
		return super.mouseDragged(drag, dx, dy);
	}

	@Override
	public final boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		return input("screen scroll", () -> onScroll(mouseX, mouseY, scrollX, scrollY));
	}

	protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public final void removed() {
		super.removed();
		// not guarded(), a screen that failed still has to save on its way out
		Guard.run("screen close", this::onRemoved);
	}

	protected void onRemoved() {
	}

	private void guarded(String what, Runnable task) {
		if (!failed && !Guard.run(what, task)) failed = true;
	}

	private boolean input(String what, BooleanSupplier handler) {
		if (failed) return true;
		return Guard.get(what, handler::getAsBoolean, () -> failed = true);
	}
}
