package dev.skysurveyor.screen;

import java.util.Map;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.progression.HotmCode;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.OVERLAY;
import static dev.skysurveyor.screen.ScreenParts.label;

final class HotmSavesPopup {
	static final Object KEY = new Object();
	static final String TITLE = "Saved trees";
	private static final String PASTE = "paste";
	private static final int PAD = 4;
	private static final int GAP = 3;
	private static final int BUTTON = 16;
	private static final int ROWS = 6;

	private final LiveHotmPlans plans;
	private final Dropdown.Open dropdown;
	private TextBoxComponent name;
	private ButtonComponent save;
	private String typed = "";
	private String armed;
	private String said;
	private boolean copied;

	HotmSavesPopup(LiveHotmPlans plans, Dropdown.Open dropdown) {
		this.plans = plans;
		this.dropdown = dropdown;
	}

	void toggle(UIComponent button, int x, int width) {
		Dropdown.Anchor anchor = Dropdown.Anchor.of(button);
		forget();
		typed = "";
		if (!plans.canWrite()) said = "Can't save hotm-plans.json";
		dropdown.toggle(KEY, button, () -> build(x, width, anchor), () -> name = null);
	}

	private void forget() {
		armed = null;
		said = null;
		copied = false;
	}

	private FlowLayout build(int x, int width, Dropdown.Anchor anchor) {
		if (name != null) typed = name.getValue();
		Font font = Minecraft.getInstance().font;
		int inner = width - 2 * PAD;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		panel.surface(OVERLAY);
		panel.padding(Insets.of(PAD));
		panel.gap(GAP);
		panel.mouseDown().subscribe((event, doubleClick) -> true);
		int height = 2 * PAD + SessionFields.FIELD + GAP + BUTTON;

		Map<String, Map<String, Integer>> trees = plans.saved();
		if (!trees.isEmpty()) {
			FlowLayout list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			trees.forEach((tree, levels) -> list.child(row(tree, levels, inner, font)));
			int high = Math.min(ROWS, trees.size()) * Dropdown.ITEM;
			if (trees.size() > ROWS) list.padding(Insets.right(KeptScroll.GUTTER));
			panel.child(trees.size() > ROWS ? new KeptScroll(Sizing.fill(100), Sizing.fixed(high), list) : list);
			height += high + GAP;
		}

		FlowLayout naming = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(SessionFields.FIELD));
		naming.gap(GAP);
		naming.verticalAlignment(VerticalAlignment.CENTER);
		name = SessionFields.nameField(typed, "Tree name");
		name.horizontalSizing(Sizing.expand());
		naming.child(name);
		save = PackButton.sized("Replace", 8, SessionFields.FIELD, b -> Guard.run("hotm tree save", this::save));
		naming.child(save);
		panel.child(naming);
		poll();

		FlowLayout codes = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BUTTON));
		codes.gap(GAP);
		int half = (inner - GAP) / 2;
		ButtonComponent copy = button(copied ? "§aCopied" : "Copy code", half, this::copy);
		copy.active(plans.picksAny());
		codes.child(copy);
		codes.child(button(PASTE.equals(armed) ? "§cReplace?" : "Paste code", half, this::paste));
		panel.child(codes);
		if (said != null) {
			panel.child(label("§c" + said));
			height += font.lineHeight + GAP;
		}

		int pad = ScreenParts.PADDING;
		panel.positioning(Positioning.absolute(x - pad, Math.max(pad, anchor.y() - 1 - height) - pad));
		return panel;
	}

	private static ButtonComponent button(String text, int width, Runnable click) {
		ButtonComponent out = PackButton.sized(text, 0, b -> Guard.run("hotm tree code", click));
		out.horizontalSizing(Sizing.fixed(width));
		return out;
	}

	private FlowLayout row(String tree, Map<String, Integer> levels, int width, Font font) {
		String load = "load " + tree;
		String delete = "delete " + tree;
		String text = load.equals(armed) ? "§cReplace your plan?" : delete.equals(armed) ? "§cDelete it?" : (plans.planned(levels) ? "§e" : "§f") + tree;
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(Dropdown.ITEM), HoverFlow.SMALL);
		row.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout x = ScreenParts.closeX("§7x", Insets.horizontal(3), "hotm tree delete", () -> {
			if (sure(delete)) plans.deleteTree(tree);
			dropdown.refresh();
		});
		LabelComponent shown = label(ScreenParts.clip(font, text, width - font.width("x") - 12 - KeptScroll.GUTTER));
		shown.margins(Insets.left(3));
		shown.horizontalSizing(Sizing.expand());
		row.child(shown);
		row.child(x);
		ScreenParts.clickable(row, "hotm tree load", () -> {
			if (plans.unsaved() && !sure(load)) {
				dropdown.refresh();
				return;
			}
			load(levels);
		});
		return row;
	}

	private void load(Map<String, Integer> levels) {
		forget();
		if (plans.load(levels)) {
			dropdown.close();
			return;
		}
		said = "Some perks don't connect";
		dropdown.refresh();
	}

	private boolean canSave() {
		return plans.canWrite() && plans.picksAny();
	}

	private boolean sure(String what) {
		boolean again = what.equals(armed);
		forget();
		if (!again) armed = what;
		return again;
	}

	private void copy() {
		forget();
		Minecraft.getInstance().keyboardHandler.setClipboard(plans.code());
		copied = true;
		dropdown.refresh();
	}

	private void paste() {
		paste(Minecraft.getInstance().keyboardHandler.getClipboard());
	}

	void paste(String text) {
		HotmCode.Read read = plans.read(text);
		String wrong = switch (read.state()) {
			case READ -> null;
			case NONE -> "No tree code copied";
			case CUT_OFF -> "The code is cut off";
			case NEWER -> "Needs a newer Surveyor";
		};
		if (wrong != null) {
			forget();
			said = wrong;
		} else if (!plans.unsaved() || sure(PASTE)) {
			load(read.levels());
			return;
		}
		dropdown.refresh();
	}

	// Caxton cancels onValueChange, so the button follows the text from here
	void poll() {
		if (name == null) return;
		String text = SessionBook.name(name.getValue());
		save.active(text != null && canSave());
		save.setMessage(Component.literal(text != null && plans.saved().containsKey(text) ? "Replace" : "Save"));
	}

	boolean enter() {
		if (name == null || !name.isFocused()) return false;
		save();
		return true;
	}

	private void save() {
		String text = SessionBook.name(name.getValue());
		if (text == null || !canSave()) return;
		plans.saveTree(text);
		forget();
		name.text("");
		dropdown.refresh();
	}
}
