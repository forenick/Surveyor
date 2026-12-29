package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.TreeKind;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ProgressionMenus {
	private final Supplier<Screen> back;
	private List<MenuList.Row> all = List.of();
	private boolean loading;
	private boolean first;
	private List<Menu> passedShown = List.of();

	// back: the screen that opens again once the menu closes
	ProgressionMenus(Supplier<Screen> back) {
		this.back = back;
	}

	boolean stale() {
		return loading && Surveyor.PROGRESSION.gear() != null || first && !passed().equals(passedShown);
	}

	void reset() {
		first = false;
		loading = false;
	}

	// the file with your gear is read in the background
	boolean loading() {
		return loading;
	}

	List<MenuList.Row> all() {
		return all;
	}

	boolean read(Gear gear, long now) {
		loading = gear == null;
		all = loading ? List.of() : menuRows(gear, now);
		if (!loading && !gear.synced() && MenuList.synced(all, MenuGuideOverlay::passed)) Surveyor.PROGRESSION.synced();
		first = !loading && !gear.synced();
		passedShown = passed();
		return !loading && !first && !noMenuRead(all);
	}

	String hotmName() {
		return menuName(Menu.HOTM);
	}

	// to buy what's planned: the menu was read already, so no guide and no way back to this screen
	ButtonComponent openToBuy(TreeKind tree) {
		ButtonComponent button = PackButton.clickOnly("Open " + tree.nick(), BUTTON_PAD, b -> Guard.run("menu open", () -> send(tree.menu())));
		button.active(Surveyor.MENU_COMMANDS.canOpen(tree.menu()));
		return button;
	}

	ButtonComponent openHotm() {
		return open(all.stream().filter(r -> r.menu() == Menu.HOTM).findFirst().orElseThrow());
	}

	ButtonComponent open(MenuList.Row row) {
		return menuButton(row, "Open", System.currentTimeMillis());
	}

	static boolean unread(MenuList.Row row) {
		return row.state() != MenuList.State.READ && !MenuGuideOverlay.passed(row.menu());
	}

	ButtonComponent button(MenuList.Row r, long now) {
		return menuButton(r, menuText(r), now);
	}

	private static List<Menu> passed() {
		return Arrays.stream(Menu.values()).filter(MenuGuideOverlay::passed).toList();
	}

	private static List<MenuList.Row> menuRows(Gear gear, long now) {
		List<MenuList.Row> menus = new ArrayList<>(MenuList.rows(gear, now));
		menus.removeIf(r -> !r.menu().confirmed);
		menus.sort(Comparator.comparingInt(r -> r.menu().ordinal()));
		return menus;
	}

	private static boolean noMenuRead(List<MenuList.Row> menus) {
		return !menus.isEmpty() && menus.stream().allMatch(r -> r.state() == MenuList.State.NOT_YET);
	}

	// only called by a click on Open, MenuCommands decides when it may
	private static boolean send(Menu menu) {
		return Surveyor.MENU_COMMANDS.open(menu);
	}

	private ButtonComponent menuButton(MenuList.Row r, String text, long now) {
		Menu menu = r.menu();
		ButtonComponent button = PackButton.clickOnly(text, BUTTON_PAD, b -> Guard.run("menu open", () -> {
			if (send(menu)) MenuGuideOverlay.started(menu, back);
		}));
		button.active(Surveyor.MENU_COMMANDS.canOpen(menu));
		boolean nothing = r.state() != MenuList.State.READ && !unread(r);
		if (unread(r)) button.renderer(PackButton.ALERT);
		tip(button, List.of(nothing ? "§7Nothing to read" : readText(r, now)));
		return button;
	}

	private static String readText(MenuList.Row r, long now) {
		return (r.state() == MenuList.State.READ ? "§7Read " : "§e") + r.read(now);
	}

	FlowLayout firstRead(long now, int width, Font font) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.expand());
		box.horizontalAlignment(HorizontalAlignment.CENTER);
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.gap(4);
		int wide = 0;
		for (MenuList.Row r : all) wide = Math.max(wide, font.width(menuText(r)) + BUTTON_PAD);
		LabelComponent text = label(Surveyor.EFFECTS.onSkyblock() ? "§fOpen each menu once so the list knows what you own"
				: "§fJoin SkyBlock and open each menu once so the list knows what you own");
		text.margins(Insets.bottom(4));
		box.child(text);
		int half = (all.size() + 1) / 2;
		FlowLayout columns = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		columns.gap(4);
		for (int c = 0; c < 2; c++) {
			FlowLayout column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			column.gap(4);
			for (MenuList.Row r : all.subList(c * half, Math.min(all.size(), (c + 1) * half))) {
				ButtonComponent button = menuButton(r, menuText(r), now);
				button.horizontalSizing(Sizing.fixed(Math.max(wide, 120)));
				button.verticalSizing(Sizing.fixed(20));
				column.child(button);
			}
			columns.child(column);
		}
		box.child(columns);
		return box;
	}

	private static String menuText(MenuList.Row r) {
		String name = menuName(r.menu());
		return switch (r.state()) {
			case READ -> "§a✔ §f" + name;
			case PAGES -> "§f" + name + " " + r.seen() + "/" + r.of();
			case NOT_YET -> "§f" + name;
		};
	}

	private static String menuName(Menu menu) {
		return ProgressionText.tree(menu.label);
	}

	String from(Plain p) {
		Owned.ReadFrom from = Owned.readFrom(p.upgrade());
		return from.menu() == null ? from.text() : menuName(from.menu());
	}
}
