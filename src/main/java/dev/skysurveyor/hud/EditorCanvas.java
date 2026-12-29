package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.hud.HudLayout.Anchor;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.screen.ScreenLook;
import dev.skysurveyor.util.Guard;

// the boxes on the player's screen: drawing them, picking one, dragging, nudging and resizing it
final class EditorCanvas {
	private static final int OUTLINE = 0x70FFFFFF;
	private static final int OUTLINE_POINTED = 0xFFFFFFFF;
	private static final int HIDDEN_SHADE = 0x60000000;
	private static final int COVER = 0xE0141414;
	private static final int GUIDE = 0xFFFF55FF;
	private static final int LINK = 6;
	private static final String TAG = "hidden here";
	private static final float SCALE_STEP = 0.1f;
	// no middle right, Hypixel's scoreboard is there
	private static final Anchor[][] NEW_BOX_SPOTS = {{Anchor.START, Anchor.MIDDLE}, {Anchor.START, Anchor.START},
			{Anchor.START, Anchor.END}, {Anchor.END, Anchor.END}, {Anchor.MIDDLE, Anchor.END}, {Anchor.MIDDLE, Anchor.MIDDLE}};

	private final EditHudScreen screen;
	private final LiveHud hud;
	final EditorSpots spots;
	private final Map<Box, HudRenderer.Bounds> drawn = new IdentityHashMap<>();
	private List<Box> order = List.of();
	private final Map<Box, HudRenderer.Measured> measured = new IdentityHashMap<>();
	private HudData measuredData;
	private int measuredLook;
	private Box selected;
	private Box dragging;
	private Box cycleFrom; // the picked box was clicked again, without a drag the release picks the one under it
	private double pressX;
	private double pressY;
	private double grabX;
	private double grabY;
	private List<HudSnap.Guide> guides = List.of();
	private double scrollLeft;

	EditorCanvas(EditHudScreen screen, LiveHud hud, EditorSpots spots) {
		this.screen = screen;
		this.hud = hud;
		this.spots = spots;
	}

	private Font font() {
		return screen.getFont();
	}

	private List<Box> boxes() {
		return hud.layout().boxes;
	}

	Box selected() {
		return selected;
	}

	void select(Box box) {
		if (box != selected) scrollLeft = 0;
		selected = box;
		if (box != null && HudLayout.TOAST_ID.equals(box.id)) spots.adopt(box);
	}

	void selectId(String id) {
		selected = spots.byId(id);
		for (Box box : boxes()) {
			if (box.id.equals(id)) selected = box;
		}
	}

	// the layout was replaced, so every box is a new object
	void forget() {
		selected = null;
		dragging = null;
		guides = List.of();
		measured.clear();
	}

	void changed() {
		measured.clear();
	}

	boolean dragging() {
		return dragging != null;
	}

	private HudRenderer.Measured measured(Box box) {
		HudData data = hud.data();
		int lookNow = HudRenderer.look().version();
		if (data != measuredData || lookNow != measuredLook) {
			measured.clear();
			measuredData = data;
			measuredLook = lookNow;
		}
		return measured.computeIfAbsent(box, b -> HudRenderer.measure(font(), b, rows(b)));
	}

	private List<HudRow> rows(Box box) {
		List<HudRow> rows = HudBoxText.rows(box, hud.data(), true);
		return rows.isEmpty() ? List.of(HudRow.text("§8(empty)")) : rows;
	}

	// the left side of the screen from the top, then the middle, then the right
	List<Box> fromTopLeft() {
		Map<Box, HudRenderer.Bounds> placed = placeAll();
		List<Box> sorted = new ArrayList<>(boxes());
		sorted.sort(Comparator.comparingInt((Box box) -> 3 * (2 * placed.get(box).x() + placed.get(box).width()) / (2 * screen.width + 1))
				.thenComparingInt(box -> placed.get(box).y()));
		return sorted;
	}

	private Map<Box, HudRenderer.Bounds> placeAll() {
		return HudPlace.place(boxes(), box -> HudRenderer.size(measured(box), box), box -> true, screen.width, screen.height);
	}

	// measured now and not taken from what was drawn, a held key repeats faster than the frames
	HudRenderer.Bounds bounds(Box box) {
		if (HudLayout.isSpot(box)) return spots.bounds(box);
		HudRenderer.Bounds placed = placeAll().get(box);
		return placed != null ? placed : HudRenderer.bounds(font(), box, rows(box), screen.width, screen.height);
	}

	void draw(GuiGraphicsExtractor graphics, Box pointed) {
		drawn.clear();
		Map<Box, HudRenderer.Bounds> placed = placeAll();
		order = EditorLayers.order(boxes(), hud::visible, selected);
		List<HudRenderer.Bounds> tags = tagSpots(placed);
		for (Box title : spots.titles()) {
			if (title != selected) drawTitle(graphics, title, pointed);
		}
		drawBoxes(graphics, placed, pointed);
		if (selected != null && spots.titles().contains(selected)) drawTitle(graphics, selected, pointed);
		Box toast = spots.toast();
		if (toast != null) {
			HudRenderer.Bounds bounds = spots.bounds(toast);
			drawn.put(toast, bounds);
			spots.draw(graphics, toast, bounds);
			outline(graphics, toast, bounds, pointed);
		}
		for (Box box : boxes()) drawLink(graphics, box);
		for (HudRenderer.Bounds tag : tags) {
			graphics.fill(tag.x(), tag.y(), tag.x() + tag.width(), tag.y() + tag.height(), 0xC0000000);
			graphics.text(font(), "§7" + TAG, tag.x() + 2, tag.y() + 1, 0xFFFFFFFF, false);
		}
		for (HudSnap.Guide guide : guides) {
			graphics.fill(guide.x(), guide.y(), guide.x() + guide.width(), guide.y() + guide.height(), GUIDE);
			if (guide.label() != null) graphics.text(font(), guide.label(), guide.labelX(), guide.labelY(), GUIDE, true);
		}
	}

	private void drawBoxes(GuiGraphicsExtractor graphics, Map<Box, HudRenderer.Bounds> placed, Box pointed) {
		List<HudLook.Drawn> looked = new ArrayList<>();
		for (Box box : order) {
			if (measured(box).looked()) looked.add(HudRenderer.drawn(box, measured(box), placed.get(box)));
		}
		for (Box box : order) {
			HudRenderer.Bounds bounds = placed.get(box);
			for (HudRenderer.Bounds under : drawn.values()) cover(graphics, bounds, under);
			drawn.put(box, bounds);
			for (HudLook.Drawn d : looked) {
				if (d.box() == box) Guard.run("hud look", () -> HudRenderer.look().paint(graphics, looked, d, false));
			}
			HudRenderer.draw(graphics, font(), HudTexts.PLAIN, box, measured(box), bounds);
			if (!hud.visible(box)) {
				graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), HIDDEN_SHADE);
			}
			outline(graphics, box, bounds, pointed);
		}
	}

	private void outline(GuiGraphicsExtractor graphics, Box box, HudRenderer.Bounds b, Box pointed) {
		int colour = box == selected ? 0xFF000000 | ScreenLook.onRgb() : box == pointed ? OUTLINE_POINTED : OUTLINE;
		graphics.outline(b.x() - 1, b.y() - 1, b.width() + 2, b.height() + 2, colour);
	}

	private void drawTitle(GuiGraphicsExtractor graphics, Box title, Box pointed) {
		HudRenderer.Bounds bounds = spots.bounds(title);
		if (drawn.values().stream().anyMatch(under -> bounds.overlapArea(under) > 0)) {
			graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), COVER);
		}
		drawn.put(title, bounds);
		spots.draw(graphics, title, bounds);
		outline(graphics, title, bounds, pointed);
	}

	private static void cover(GuiGraphicsExtractor graphics, HudRenderer.Bounds top, HudRenderer.Bounds under) {
		int x0 = Math.max(top.x(), under.x() - 1);
		int y0 = Math.max(top.y(), under.y() - 1);
		int x1 = Math.min(top.x() + top.width(), under.x() + under.width() + 1);
		int y1 = Math.min(top.y() + top.height(), under.y() + under.height() + 1);
		if (x0 < x1 && y0 < y1) graphics.fill(x0, y0, x1, y1, COVER);
	}

	// no tags when every box is hidden where the player stands, they'd say the same everywhere
	private List<HudRenderer.Bounds> tagSpots(Map<Box, HudRenderer.Bounds> placed) {
		List<HudRenderer.Bounds> hidden = order.stream().filter(box -> !hud.visible(box)).map(placed::get).toList();
		if (hidden.isEmpty() || hidden.size() == order.size()) return List.of();
		List<HudRenderer.Bounds> blocked = new ArrayList<>(placed.values());
		if (spots.toast() != null) blocked.add(spots.bounds(spots.toast()));
		for (Box title : spots.titles()) blocked.add(spots.bounds(title));
		return EditorLayers.tags(hidden, blocked, font().width(TAG) + 4, font().lineHeight + 1, screen.width, screen.height).stream()
				.filter(Objects::nonNull).toList();
	}

	private static HudSnap.Rect rect(Box box, HudRenderer.Bounds b) {
		return new HudSnap.Rect(b.x(), b.y(), b.width(), b.height(), box.anchorX, box.anchorY);
	}

	private void drawLink(GuiGraphicsExtractor graphics, Box box) {
		Box parent = HudPlace.parent(box, boxes());
		HudRenderer.Bounds b = drawn.get(box);
		HudRenderer.Bounds p = parent == null ? null : drawn.get(parent);
		if (b == null || p == null) return;
		if (b.overlapArea(p) > 0) return;
		boolean vertical = box.stickSide.vertical();
		HudSnap.Rect r = vertical ? rect(box, b).transposed() : rect(box, b);
		HudSnap.Rect q = vertical ? rect(parent, p).transposed() : rect(parent, p);
		if (Math.max(r.y(), q.y()) >= Math.min(r.y() + r.height(), q.y() + q.height())) return;
		int from = (int) Math.min(r.x() + r.width(), q.x() + q.width());
		int to = (int) Math.max(r.x(), q.x());
		HudSnap.Guide link = new HudSnap.Guide(from, HudSnap.middle(r.y(), r.height(), q.y(), q.height()) - LINK / 2, to - from,
				LINK, null, 0, 0);
		if (vertical) link = link.transposed();
		graphics.fill(link.x(), link.y(), link.x() + link.width(), link.y() + link.height(), GUIDE);
	}

	private boolean at(Box box, double x, double y) {
		HudRenderer.Bounds bounds = drawn.get(box);
		return bounds != null && bounds.contains(x, y);
	}

	// picks what is under the mouse and takes hold of it, nothing there picks nothing
	void press(double x, double y) {
		Box hit = EditorLayers.hit(order, box -> at(box, x, y));
		// same order as they are drawn: titles under the boxes, a picked one on top
		for (Box title : spots.titles()) {
			if (!at(title, x, y)) continue;
			if (title == selected || hit == null || HudLayout.isSpot(hit) && hit != selected) hit = title;
		}
		Box toast = spots.toast();
		if (toast != null && at(toast, x, y)) hit = toast;
		cycleFrom = hit != null && hit == selected ? hit : null;
		pressX = x;
		pressY = y;
		select(hit);
		if (hit == null) return;
		HudRenderer.Bounds bounds = drawn.get(hit);
		dragging = hit;
		grabX = x - bounds.x();
		grabY = y - bounds.y();
	}

	void drag(double mouseX, double mouseY, boolean free) {
		HudRenderer.Bounds bounds = drawn.get(dragging);
		if (bounds == null) return;
		spots.adopt(dragging);
		int width = screen.width;
		int height = screen.height;
		int x = (int) Math.round(mouseX - grabX);
		int y = (int) Math.round(mouseY - grabY);
		Anchor anchorX = null;
		Anchor anchorY = null;
		HudSnap.Stick stick = null;
		Box stickTo = null;
		guides = List.of();
		if (!free) {
			List<Box> otherBoxes = drawn.keySet().stream().filter(box -> box != dragging && !HudPlace.follows(box, dragging, boxes())).toList();
			List<HudSnap.Rect> others = otherBoxes.stream().map(box -> rect(box, drawn.get(box))).toList();
			HudSnap.Result snap = HudSnap.snap(new HudSnap.Rect(x, y, bounds.width(), bounds.height(), dragging.anchorX,
					dragging.anchorY), others, width, height, HudLayout.MARGIN);
			x = (int) Math.round(snap.x());
			y = (int) Math.round(snap.y());
			anchorX = snap.anchorX();
			anchorY = snap.anchorY();
			guides = snap.guides();
			stick = snap.stick();
			if (stick != null) stickTo = otherBoxes.get(stick.other());
		}
		x = Anchor.clamp(x, bounds.width(), width);
		y = Anchor.clamp(y, bounds.height(), height);
		HudRenderer.Bounds at = new HudRenderer.Bounds(x, y, bounds.width(), bounds.height());
		if (stickTo != null && !HudLayout.isSpot(dragging) && !HudLayout.isSpot(stickTo)) {
			boolean vertical = stick.side().vertical();
			Anchor across = stick.cross() != null ? stick.cross() : vertical ? stickTo.anchorX : stickTo.anchorY;
			HudPlace.stick(dragging, stickTo, stick.side(), across, drawn.get(stickTo), at, width, height);
			return;
		}
		HudPlace.free(dragging, at, width, height);
		if (anchorX != null) {
			dragging.anchorX = anchorX;
			dragging.offsetX = anchorX.offset(x, bounds.width(), width);
		}
		if (anchorY != null) {
			dragging.anchorY = anchorY;
			dragging.offsetY = anchorY.offset(y, bounds.height(), height);
		}
	}

	void release(double x, double y) {
		dragging = null;
		guides = List.of();
		Box from = cycleFrom;
		cycleFrom = null;
		if (from == null || Math.abs(x - pressX) > 1 || Math.abs(y - pressY) > 1) return;
		// the order without the picked box on top, or a pile of three only ever swaps two
		Box under = EditorLayers.below(EditorLayers.order(boxes(), hud::visible), box -> at(box, pressX, pressY), from);
		if (under != null) select(under);
	}

	// true when the mouse is on the picked box, also when the scroll was too small for a step
	boolean scroll(double x, double y, double amount) {
		if (selected == null || !at(selected, x, y)) return false;
		if (Math.signum(amount) != Math.signum(scrollLeft)) scrollLeft = 0;
		scrollLeft += amount;
		// touchpads send tiny steps, and ten of 0.1 add up to 0.9999999, so a nudge before the cut
		int steps = (int) (scrollLeft + Math.copySign(1e-6, scrollLeft));
		if (steps == 0) return true;
		scrollLeft -= steps;
		if (Math.abs(scrollLeft) < 1e-6) scrollLeft = 0;
		spots.adopt(selected);
		scale(selected, selected.scale + steps * SCALE_STEP);
		return true;
	}

	static void scale(Box box, float scale) {
		box.scale = Math.clamp(Math.round(scale * 10) / 10f, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
	}

	void nudge(int dx, int dy) {
		spots.adopt(selected);
		int width = screen.width;
		int height = screen.height;
		HudRenderer.Bounds bounds = bounds(selected);
		int x = Anchor.clamp(bounds.x() + dx, bounds.width(), width);
		int y = Anchor.clamp(bounds.y() + dy, bounds.height(), height);
		HudRenderer.Bounds moved = new HudRenderer.Bounds(x, y, bounds.width(), bounds.height());
		Box parent = HudPlace.parent(selected, boxes());
		if (parent == null) {
			selected.offsetX = selected.anchorX.offset(x, bounds.width(), width);
			selected.offsetY = selected.anchorY.offset(y, bounds.height(), height);
		} else if (selected.stickSide.vertical() ? dy == 0 : dx == 0) {
			HudPlace.stick(selected, parent, selected.stickSide, selected.stickSide.vertical() ? selected.anchorX : selected.anchorY,
					placeAll().get(parent), moved, width, height);
		} else {
			HudPlace.free(selected, moved, width, height);
		}
	}

	// in its own place when that's free, else in the first free spot
	void add(Box box) {
		if (boxes().stream().anyMatch(b -> box.id == null || box.id.equals(b.id))) box.id = newId();
		if (box.id == null) box.id = newId();
		if (!free(box)) {
			box.offsetX = 0;
			box.offsetY = 0;
			for (Anchor[] spot : NEW_BOX_SPOTS) {
				box.anchorX = spot[0];
				box.anchorY = spot[1];
				if (free(box)) break;
			}
		}
		boxes().add(box);
		select(box);
	}

	private boolean free(Box box) {
		HudRenderer.Bounds bounds = HudRenderer.bounds(font(), box, rows(box), screen.width, screen.height).grown(HudLayout.MARGIN);
		return drawn.values().stream().noneMatch(b -> bounds.overlapArea(b) > 0);
	}

	private String newId() {
		for (int n = 1;; n++) {
			String id = "box" + n;
			if (boxes().stream().noneMatch(b -> id.equals(b.id))) return id;
		}
	}

	// the boxes that hang on it stay where they are
	void delete(Box box) {
		Map<Box, HudRenderer.Bounds> placed = placeAll();
		for (Box other : boxes()) {
			if (HudPlace.parent(other, boxes()) == box) HudPlace.free(other, placed.get(other), screen.width, screen.height);
		}
		boxes().remove(box);
		selected = null;
	}
}
