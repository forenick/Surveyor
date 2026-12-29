package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import dev.skysurveyor.hud.EditorParts.SureButton;
import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.screen.KeptScroll;
import dev.skysurveyor.screen.Metrics;
import dev.skysurveyor.screen.PackButton;
import dev.skysurveyor.screen.Parts;
import dev.skysurveyor.screen.ScreenParts;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.strip;

// the one panel beside the boxes, as high as its page, on the side where the picked box is free
final class EditorPanel {
	enum Page {
		BOXES, NEW_BOX, HELP, BOX, COLOURS, ADD_LINE, LINE;

		boolean ofBox() {
			return compareTo(BOX) >= 0;
		}
	}

	private static final int WIDE = 226;
	private static final int NARROW = 214;
	private static final int BAR_ROOM = 4;
	private static final int BACK_NAME = 70;
	private static final int SLIDER = 120;
	private static final int ROW_GAP = 4;
	private static final int CHOICE_PAD = 10;
	private static final int LIST_MIN = 170;
	private static final int LIST_MAX = 190;

	// everything of the page on screen, a rebuild starts a new one
	private static final class Built {
		EditorPage page;
		String key;
		FlowLayout frame;
		FlowLayout head;
		FlowLayout feet;
		FlowLayout body;
		KeptScroll scroll;
		final Map<UIComponent, List<FormattedCharSequence>> tips = new IdentityHashMap<>();
		final List<Field> fields = new ArrayList<>();
		final List<TextBoxComponent> homeFields = new ArrayList<>();
		final List<SureButton> sure = new ArrayList<>();
		ButtonComponent undo;
		ButtonComponent redo;
		DiscreteSliderComponent size;
		Box sized;
	}

	// polled on every frame, because Caxton cancels EditBox.onValueChange and owo's onChanged never fires
	private static final class Field {
		private final Supplier<String> value;
		private final Consumer<String> apply;
		private String polled;

		Field(Supplier<String> value, Consumer<String> apply) {
			this.value = value;
			this.apply = apply;
		}
	}

	private final EditHudScreen screen;
	private final LiveHud hud;
	private final EditorCanvas canvas;
	private final EditorMenu menu;
	private final AddLinePage addLine;
	private final Map<String, Double> scrolls = new HashMap<>();
	private Built built;
	private Page page = Page.BOXES;
	private String box; // the id, undo loads every box as a new object
	private int line = -1;
	private boolean left;
	private boolean typingRules;
	private boolean listOpen = true;
	private String listSearch = "";
	private boolean swallowDrag;
	private boolean fresh;

	EditorPanel(EditHudScreen screen, LiveHud hud, EditorCanvas canvas) {
		this.screen = screen;
		this.hud = hud;
		this.canvas = canvas;
		menu = new EditorMenu(screen);
		addLine = new AddLinePage(this);
	}

	EditHudScreen screen() {
		return screen;
	}

	LiveHud hud() {
		return hud;
	}

	EditorCanvas canvas() {
		return canvas;
	}

	EditorMenu menu() {
		return menu;
	}

	HudData data() {
		return hud.data();
	}

	Font font() {
		return screen.getFont();
	}

	FlowLayout body() {
		return built.body;
	}

	KeptScroll scroll() {
		return built.scroll;
	}

	private Metrics look() {
		return Metrics.of(screen.width, screen.height);
	}

	private int width() {
		return Math.min(look().wide() ? WIDE : NARROW, screen.width - 2 * look().margin());
	}

	int inner() {
		return width() - 2 * look().pad();
	}

	String clip(String text, int max) {
		return ScreenParts.clip(font(), text, max);
	}

	String name(Box box) {
		if (box.title.contains("{")) {
			for (HudLayout.Preset preset : HudLayout.presets()) {
				if (preset.box().get().id.equals(box.id)) return preset.name();
			}
		}
		String name = strip(HudBoxText.tags(box.title, data(), true)).strip();
		return name.isEmpty() ? "Box" : name;
	}

	void show(Page page) {
		this.page = page;
		if (!page.ofBox()) canvas.select(null);
		rebuild();
	}

	void open(Box box) {
		canvas.select(box);
		show(Page.BOX);
	}

	void openLine(int index) {
		line = index;
		typingRules = false;
		scrolls.remove(key(canvas.selected(), Page.LINE));
		show(Page.LINE);
	}

	void addLine() {
		addLine.reset();
		show(Page.ADD_LINE);
	}

	// the mouse picked a box on the screen, or nothing
	void picked() {
		Box now = canvas.selected();
		if (now == null) page = Page.BOXES;
		else if (!now.id.equals(box)) page = Page.BOX;
		rebuild();
	}

	// the line on the page went away or became another one
	void forgetLine() {
		if (page == Page.LINE) page = Page.BOX;
	}

	boolean back() {
		if (page == Page.BOXES) return false;
		show(page.ofBox() && page != Page.BOX ? Page.BOX : Page.BOXES);
		return true;
	}

	private static String key(Box box, Page page) {
		return (box == null ? "" : box.id + "/") + page;
	}

	private EditorPage page(Box picked) {
		if (HudLayout.isSpot(picked)) return new SpotPage(this, picked);
		return switch (page) {
			case BOXES -> new BoxListPage(this);
			case NEW_BOX -> new NewBoxPage(this);
			case HELP -> new EditorHelpPage(this);
			case BOX -> new BoxPage(this, picked);
			case COLOURS -> new ColoursPage(this, picked);
			case ADD_LINE -> addLine.of(picked);
			case LINE -> new LinePage(this, picked, line);
		};
	}

	private void settlePage(Box picked) {
		box = picked == null ? null : picked.id;
		if (picked == null && page.ofBox()) page = Page.BOXES;
		else if (picked != null && (!page.ofBox() || HudLayout.isSpot(picked))) page = Page.BOX;
		if (page == Page.LINE && line >= picked.lines.size()) page = Page.BOX;
	}

	void remove() {
		if (built == null) return;
		syncFields();
		menu.close();
		scrolls.put(built.key, built.scroll.offset());
		screen.dropFocusIn(built.frame);
		if (valueList() != null) valueList().remove();
		screen.root().removeChild(built.frame);
		built = null;
	}

	void rebuild() {
		remove();
		Box picked = canvas.selected();
		settlePage(picked);
		Metrics look = look();
		Built now = new Built();
		built = now;
		now.key = key(picked, page);
		now.frame = UIContainers.verticalFlow(Sizing.fixed(width()), Sizing.content());
		now.frame.surface(Parts.PANEL_ON_HUD);
		now.frame.padding(Insets.of(look.pad(), look.pad(), look.pad(), look.pad() - BAR_ROOM));
		// or a click on a heading or a gap goes to the box under the panel
		now.frame.mouseDown().subscribe((click, doubled) -> true);
		now.head = UIContainers.horizontalFlow(Sizing.fixed(inner()), Sizing.fixed(PackButton.HEIGHT));
		now.head.gap(6);
		now.head.verticalAlignment(VerticalAlignment.CENTER);
		now.body = UIContainers.verticalFlow(Sizing.fixed(inner()), Sizing.content());
		// no higher than it can be at any time, or owo cuts the kept place off before the page has its height
		now.scroll = new KeptScroll(Sizing.fill(100), Sizing.fixed(1), now.body);
		now.scroll.margins(Insets.top(ROW_GAP));
		now.feet = UIContainers.verticalFlow(Sizing.fixed(inner()), Sizing.content());
		now.feet.gap(Parts.BUTTON_GAP);
		now.page = page(picked);
		now.page.build();
		now.frame.child(now.head).child(now.scroll);
		if (!now.feet.children().isEmpty()) now.frame.child(now.feet);
		now.scroll.offset(scrolls.getOrDefault(now.key, 0.0));
		screen.root().child(now.frame);
		if (page == Page.ADD_LINE && addLine.search() != null) screen.focus(addLine.search());
		fresh = true;
	}

	LabelComponent head(String back, String title, ButtonComponent right) {
		int room = inner();
		if (back != null) {
			ButtonComponent button = Parts.button("< " + clip(back, BACK_NAME), this::back);
			tip(button, "Esc");
			built.head.child(button);
			room -= button.horizontalSizing().get().value + 6;
		}
		if (right != null) room -= right.horizontalSizing().get().value + 6;
		LabelComponent name = label(clip("§f" + title, room));
		name.horizontalSizing(Sizing.expand());
		built.head.child(name);
		if (right != null) built.head.child(right);
		return name;
	}

	void foot(List<ButtonComponent> buttons) {
		if (built.feet.children().isEmpty()) built.feet.margins(Insets.top(look().pad()));
		built.feet.child(buttons(buttons));
	}

	ButtonComponent undoButton() {
		built.undo = Parts.button("Undo", () -> screen.undo(false));
		tip(built.undo, "Ctrl+Z");
		return built.undo;
	}

	ButtonComponent redoButton() {
		built.redo = Parts.button("Redo", () -> screen.undo(true));
		tip(built.redo, "Ctrl+Shift+Z");
		return built.redo;
	}

	ButtonComponent sure(String text, String tip, Runnable click) {
		SureButton button = new SureButton(text, click);
		if (tip != null) tip(button, tip);
		built.sure.add(button);
		return button;
	}

	ButtonComponent choice(String text, boolean on, Runnable pick) {
		ButtonComponent button = Parts.button(text, on, () -> {
			pick.run();
			rebuild();
		});
		button.horizontalSizing(Sizing.fixed(font().width(text) + CHOICE_PAD));
		return button;
	}

	FlowLayout row(String name, UIComponent... controls) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(PackButton.HEIGHT));
		row.margins(Insets.bottom(ROW_GAP));
		row.gap(Parts.BUTTON_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label("§7" + name));
		row.child(Parts.space());
		for (UIComponent control : controls) row.child(control);
		return row;
	}

	// beside the name when they fit there, else in rows of their own under it
	FlowLayout choices(String name, List<ButtonComponent> options) {
		int needed = font().width(name) + options.stream().mapToInt(b -> b.horizontalSizing().get().value + Parts.BUTTON_GAP).sum();
		if (needed + Parts.BUTTON_GAP <= inner()) return row(name, options.toArray(UIComponent[]::new));
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.margins(Insets.of(2, ROW_GAP + 2, 0, 0));
		part.gap(ROW_GAP);
		part.child(label("§7" + name));
		part.child(buttons(options));
		return part;
	}

	// one row when their own widths fit, else rows of equal ones
	FlowLayout buttons(List<ButtonComponent> buttons) {
		int left = inner() + Parts.BUTTON_GAP - buttons.stream().mapToInt(b -> b.horizontalSizing().get().value + Parts.BUTTON_GAP).sum();
		if (left < 0) return Parts.buttons(buttons, inner());
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(Parts.BUTTON_GAP);
		for (int i = 0; i < buttons.size(); i++) {
			int more = left / (buttons.size() - i);
			buttons.get(i).horizontalSizing(Sizing.fixed(buttons.get(i).horizontalSizing().get().value + more));
			left -= more;
			row.child(buttons.get(i));
		}
		return row;
	}

	FlowLayout sizeRow(Box box) {
		DiscreteSliderComponent slider = new DiscreteSliderComponent(Sizing.fixed(SLIDER), HudLayout.MIN_SCALE, HudLayout.MAX_SCALE) {
			// scrolling the page over it would change the size
			@Override
			public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
				return false;
			}
		};
		slider.decimalPlaces(1);
		slider.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		slider.setFromDiscreteValue(box.scale);
		slider.message(text -> Component.literal(text + "x"));
		slider.onChanged().subscribe(value -> {
			if (Math.abs(slider.discreteValue() - box.scale) < 0.05) return;
			canvas.spots.adopt(box);
			EditorCanvas.scale(box, (float) slider.discreteValue());
		});
		tip(slider, "You can also scroll on the box");
		built.size = slider;
		built.sized = box;
		return row("Size", slider);
	}

	void field(Supplier<String> value, Consumer<String> apply) {
		built.fields.add(new Field(value, apply));
	}

	TextBoxComponent textField(String text, int maxLength, Consumer<String> apply) {
		TextBoxComponent field = UIComponents.textBox(Sizing.expand());
		field.verticalSizing(Sizing.fixed(PackButton.HEIGHT));
		// a hand-edited text can be longer, a fixed limit would cut it and then save the cut one
		field.setMaxLength(Math.max(maxLength, text.length()));
		field.text(text);
		String[] last = {text};
		field(field::getValue, typed -> {
			if (typed.equals(last[0])) return;
			last[0] = typed;
			apply.accept(typed);
		});
		// Caxton scrolls the first letter out while the field has no width yet, the next frame brings it back
		built.homeFields.add(field);
		return field;
	}

	void tip(UIComponent c, String text) {
		built.tips.put(c, EditorParts.tipLines(font(), text));
	}

	void untip(UIComponent c) {
		built.tips.remove(c);
	}

	void syncFields() {
		if (built == null) return;
		for (Field field : List.copyOf(built.fields)) {
			String value = field.value.get();
			if (!value.equals(field.polled)) {
				field.polled = value;
				screen.edited();
			}
			field.apply.accept(value);
		}
	}

	void refresh(boolean canUndo, boolean canRedo) {
		built.homeFields.forEach(ScreenParts::rehome);
		built.homeFields.clear();
		syncFields();
		built.page.refresh();
		if (built.undo != null) built.undo.active(canUndo);
		if (built.redo != null) built.redo.active(canRedo);
		Box picked = canvas.selected();
		// a press picks the next box before its page is built, this slider would write that size to its own box
		if (built.size != null && picked == built.sized && Math.abs(built.size.discreteValue() - picked.scale) > 0.06) {
			built.size.setFromDiscreteValue(picked.scale);
		}
	}

	// before the draw: owo has laid the page out by now, so it's as high as what's in it from the first frame
	void fit(boolean mayMove) {
		FlowLayout frame = built.frame;
		if (frame.width() == 0) return;
		int margin = look().margin();
		int most = screen.height - 2 * margin - (frame.height() - built.scroll.height());
		int high = Math.max(1, Math.min(built.body.height(), most));
		if (built.scroll.height() != high) built.scroll.verticalSizing(Sizing.fixed(high));
		int right = screen.width - margin - frame.width();
		Box picked = canvas.selected();
		if (mayMove && picked != null) {
			HudRenderer.Bounds bounds = canvas.bounds(picked);
			long here = bounds.overlapArea(new HudRenderer.Bounds(left ? margin : right, margin, frame.width(), frame.height()));
			long there = bounds.overlapArea(new HudRenderer.Bounds(left ? right : margin, margin, frame.width(), frame.height()));
			if (here > there) left = !left;
		}
		int x = left ? margin : right;
		if (frame.x() != x || frame.y() != margin) frame.positioning(Positioning.absolute(x, margin));
		if (valueList() != null) valueList().fit(frame, margin);
		menu.fit();
	}

	void draw(GuiGraphicsExtractor graphics, int mouseY) {
		built.page.draw(graphics, mouseY);
	}

	List<FormattedCharSequence> tipAt(int x, int y) {
		if (menu.isOpen()) return menu.contains(x, y) ? ScreenParts.pick(menu.tips(), x, y, c -> true) : null;
		return ScreenParts.pick(built.tips, x, y, c -> inView(c, x, y));
	}

	// rows scrolled out of a list keep their bounds
	private static boolean inView(UIComponent c, int x, int y) {
		for (UIComponent up = c.parent(); up != null; up = up.parent()) {
			if (up instanceof ScrollContainer<?> && !up.isInBoundingBox(x, y)) return false;
		}
		return true;
	}

	boolean over(double x, double y) {
		return menu.contains(x, y) || built != null && built.frame.isInBoundingBox(x, y) || valueList() != null && valueList().contains(x, y);
	}

	Box pointed(double x, double y) {
		return !menu.isOpen() && built.scroll.isInBoundingBox(x, y) ? built.page.pointed(x, y) : null;
	}

	boolean grab(double x, double y) {
		return built.scroll.isInBoundingBox(x, y) && built.page.grab(x, y);
	}

	boolean dragging() {
		return built != null && built.page.dragging();
	}

	void drag(double y) {
		built.page.drag(y);
	}

	void drop() {
		built.page.drop();
	}

	void calmDown(double x, double y) {
		for (SureButton button : built.sure) {
			if (!button.isInBoundingBox(x, y)) button.calmDown();
		}
	}

	boolean takeFresh() {
		boolean was = fresh;
		fresh = false;
		return was;
	}

	private ValueList valueList() {
		AdvancedPage advanced = advancedPage();
		return advanced == null ? null : advanced.list();
	}

	AdvancedPage advancedPage() {
		return built != null && built.page instanceof LinePage typed ? typed.advanced() : null;
	}

	UIComponent focused() {
		return screen.root().focusHandler().focused();
	}

	int listWidth() {
		return Math.clamp(screen.width * 20 / 100, LIST_MIN, LIST_MAX);
	}

	boolean listOpen() {
		return listOpen;
	}

	void listOpen(boolean open) {
		listOpen = open;
	}

	String listSearch() {
		return listSearch;
	}

	void listSearch(String search) {
		listSearch = search;
	}

	boolean typingRules() {
		return typingRules;
	}

	void typingRules(boolean rules) {
		typingRules = rules;
	}

	void swallowDrag(boolean swallow) {
		swallowDrag = swallow;
	}

	boolean swallowsDrag() {
		return swallowDrag;
	}
}
