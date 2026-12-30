package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;

// owo has no getter for the offset, and screens need it to keep their place over a rebuild
public final class KeptScroll extends ScrollContainer<FlowLayout> {
	static final int BAR = 2;
	static final int GUTTER = BAR + 1;
	private static final int SHORTEST_BAR = 12;
	private String tag;
	private int revealTop = -1;
	private int revealBottom;
	private int revealContext;
	private int pinTop = -1;
	private boolean laidOut;
	private boolean makesRoom;

	public KeptScroll(Sizing horizontalSizing, Sizing verticalSizing, FlowLayout child) {
		super(ScrollDirection.VERTICAL, horizontalSizing, verticalSizing, child);
		scrollbarThiccness(BAR);
		// owo's own bar fades out, and then a cut off row looks like the end of the list
		scrollbar((graphics, x, y, w, h, trackX, trackY, trackW, trackH, lastInteract, direction, active) -> {
			if (active) graphics.fill(x, y, x + w, y + h, 0x80FFFFFF);
		});
	}

	void paddedWithBar(int padding) {
		padding(Insets.of(padding, padding, padding, padding - GUTTER));
		child().padding(Insets.right(GUTTER));
	}

	// the bar gets room beside the text only when there's something to scroll
	void makeRoomForBar() {
		makesRoom = true;
	}

	public double offset() {
		return scrollOffset;
	}

	// where it is now, on its way to the offset
	double position() {
		return currentScrollPosition;
	}

	public void offset(double offset) {
		// before the first layout maxScroll is still 0, layout() clamps it then
		scrollOffset = laidOut ? Math.clamp(offset, 0, maxScroll) : offset;
		currentScrollPosition = scrollOffset;
	}

	String tag() {
		return tag;
	}

	void tag(String tag) {
		this.tag = tag;
	}

	void reveal(int top, int bottom, int context) {
		revealTop = top;
		revealBottom = bottom;
		revealContext = context;
		if (laidOut) applyReveal();
	}

	void scrollToChild(int top) {
		pinTop = top;
		if (laidOut) applyPin();
	}

	@Override
	public void layout(Size space) {
		super.layout(space);
		if (makesRoom && maxScroll > 0) {
			makesRoom = false;
			child().padding(Insets.right(GUTTER + 1));
			super.layout(space);
		}
		// in a list of thousands the bar would be too short to see or grab
		fixedScrollbarLength((long) height * height < (long) SHORTEST_BAR * childSize ? SHORTEST_BAR : 0);
		if (!laidOut) currentScrollPosition = scrollOffset;
		laidOut = true;
		if (revealTop >= 0) applyReveal();
		if (pinTop >= 0) applyPin();
	}

	double clampY(double mouseY) {
		int top = y + padding.get().top();
		int bottom = y + height - padding.get().bottom();
		return bottom <= top ? mouseY : Math.clamp(mouseY, top, bottom - 1);
	}

	boolean nudge(double mouseY) {
		int top = y + padding.get().top();
		int bottom = y + height - padding.get().bottom();
		double past = mouseY < top ? mouseY - top : mouseY > bottom ? mouseY - bottom : 0;
		if (past == 0) return false;
		double step = Math.copySign(Math.clamp(Math.abs(past), 4, 40), past);
		double next = Math.clamp(scrollOffset + step, 0, maxScroll);
		if (next == scrollOffset) return false;
		offset(next);
		return true;
	}

	private void applyPin() {
		offset(Math.clamp(pinTop, 0, maxScroll));
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		// layout can run more than once before the first draw, so both hold until then
		revealTop = -1;
		pinTop = -1;
		super.draw(graphics, mouseX, mouseY, partialTicks, delta);
	}

	private void applyReveal() {
		int view = height - padding.get().vertical();
		if (view <= 0) return;
		int top = revealTop - revealContext;
		int bottom = revealBottom + revealContext;
		if (bottom - top > view) {
			top = revealTop;
			bottom = revealBottom;
		}
		double offset = scrollOffset;
		if (top < offset) offset = top;
		else if (bottom > offset + view) offset = bottom - view;
		offset(Math.clamp(offset, 0, maxScroll));
	}
}
