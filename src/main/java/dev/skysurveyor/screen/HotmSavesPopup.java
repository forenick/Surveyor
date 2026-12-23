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

import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.OVERLAY;
import static dev.skysurveyor.screen.ScreenParts.label;

final class HotmSavesPopup {
	static final Object KEY = new Object();
	static final String TITLE = "Saved trees";
	private static final int PAD = 4;
	private static final int GAP = 3;
	private static final int BUTTON = 16;
	private static final int ROWS = 6;

	private final LiveHotmPlans plans;
	private final Dropdown.Open dropdown;
	private final HotmSaves saves;

	HotmSavesPopup(LiveHotmPlans plans, Dropdown.Open dropdown) {
		this.plans = plans;
		this.dropdown = dropdown;
		saves = new HotmSaves(plans, dropdown::refresh, dropdown::close);
	}

	void toggle(UIComponent button, int x, int width) {
		Dropdown.Anchor anchor = Dropdown.Anchor.of(button);
		saves.open();
		dropdown.toggle(KEY, button, () -> build(x, width, anchor), saves::close);
	}

	private FlowLayout build(int x, int width, Dropdown.Anchor anchor) {
		saves.keepTyped();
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
		TextBoxComponent name = saves.nameBox("Tree name");
		name.horizontalSizing(Sizing.expand());
		naming.child(name);
		ButtonComponent save = PackButton.sized("Replace", 8, SessionFields.FIELD, b -> Guard.run("hotm tree save", saves::save));
		naming.child(save);
		saves.saveButton(save);
		panel.child(naming);

		FlowLayout codes = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BUTTON));
		codes.gap(GAP);
		int half = (inner - GAP) / 2;
		ButtonComponent copy = button(saves.copyText("Copy code"), half, saves::copy);
		copy.active(plans.picksAny());
		codes.child(copy);
		codes.child(button(saves.pasteText("Paste code"), half, saves::paste));
		panel.child(codes);
		if (saves.said() != null) {
			panel.child(label("§c" + saves.said()));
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
		String asks = saves.asks(tree);
		String text = asks != null ? asks : (plans.planned(levels) ? "§e" : "§f") + tree;
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(Dropdown.ITEM), HoverFlow.SMALL);
		row.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout x = ScreenParts.closeX("§7x", Insets.horizontal(3), "hotm tree delete", () -> saves.deleteTree(tree));
		LabelComponent shown = label(ScreenParts.clip(font, text, width - font.width("x") - 12 - KeptScroll.GUTTER));
		shown.margins(Insets.left(3));
		shown.horizontalSizing(Sizing.expand());
		row.child(shown);
		row.child(x);
		ScreenParts.clickable(row, "hotm tree load", () -> saves.loadTree(tree, levels));
		return row;
	}

	void poll() {
		saves.poll();
	}

	boolean enter() {
		return saves.enter();
	}
}
