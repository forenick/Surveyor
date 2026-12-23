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
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ProgressionMenus {
	private final Supplier<Screen> back;
	private List<MenuList.Row> all;
	private boolean first;
	private List<Menu> passedShown = List.of();
	private List<MenuList.Row> inBar;
	private boolean brief;
	private boolean pages;

	// back: the screen that opens again once the menu closes
	ProgressionMenus(Supplier<Screen> back) {
		this.back = back;
	}

	boolean stale() {
		return first && !passed().equals(passedShown);
	}

	void reset() {
		first = false;
	}

	boolean any() {
		return inBar != null;
	}

	List<MenuList.Row> all() {
		return all;
	}

	boolean read(Gear gear, long now, int inner, Font font) {
		all = gear == null ? null : menuRows(gear, now);
		if (all != null && !gear.synced() && MenuList.synced(all, MenuGuideOverlay::passed)) Surveyor.PROGRESSION.synced();
		first = all != null && !gear.synced();
		passedShown = passed();
		inBar = first || noMenuRead(all) ? null : all;
		int room = PageBar.room(inner, PageBar.SQUARE);
		brief = inBar != null && menusWidth(inBar, false, font) > room;
		pages = !brief || menusWidth(inBar, true, font) <= room;
		return !first && !noMenuRead(all);
	}

	String hotmName() {
		return menuName(Menu.HOTM, brief);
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
		return menuButton(r, menuText(r, brief), now);
	}

	private static List<Menu> passed() {
		return Arrays.stream(Menu.values()).filter(MenuGuideOverlay::passed).toList();
	}

	void menus(PageBar bar) {
		if (inBar == null) return;
		long now = System.currentTimeMillis();
		bar.word(PageBar.UPDATE, null);
		for (MenuList.Row r : inBar) {
			String text = pages || r.state() != MenuList.State.PAGES ? menuText(r, brief) : "§f" + menuName(r.menu(), brief);
			ButtonComponent button = menuButton(r, text, now);
			if (brief && !text.contains(r.menu().label)) tip(button, List.of("§f" + r.menu().label, readText(r, now)));
			bar.left(button);
		}
	}

	private static List<MenuList.Row> menuRows(Gear gear, long now) {
		List<MenuList.Row> menus = new ArrayList<>(MenuList.rows(gear, now));
		menus.removeIf(r -> !r.menu().confirmed);
		menus.sort(Comparator.comparingInt(r -> r.menu().ordinal()));
		return menus;
	}

	private static boolean noMenuRead(List<MenuList.Row> menus) {
		return menus != null && !menus.isEmpty() && menus.stream().allMatch(r -> r.state() == MenuList.State.NOT_YET);
	}

	// the only button that sends a command, MenuCommands decides when it may
	private ButtonComponent menuButton(MenuList.Row r, String text, long now) {
		Menu menu = r.menu();
		ButtonComponent button = PackButton.clickOnly(text, BUTTON_PAD, b -> Guard.run("menu open", () -> {
			if (Surveyor.MENU_COMMANDS.open(menu)) MenuGuideOverlay.started(menu, back);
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
		box.surface(PANEL);
		box.horizontalAlignment(HorizontalAlignment.CENTER);
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.gap(4);
		int wide = 0;
		for (MenuList.Row r : all) wide = Math.max(wide, font.width(menuText(r, false)) + BUTTON_PAD);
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
				ButtonComponent button = menuButton(r, menuText(r, false), now);
				button.horizontalSizing(Sizing.fixed(Math.max(wide, 120)));
				button.verticalSizing(Sizing.fixed(20));
				column.child(button);
			}
			columns.child(column);
		}
		box.child(columns);
		return box;
	}

	private static int menusWidth(List<MenuList.Row> menus, boolean brief, Font font) {
		int w = -PageBar.GAP;
		for (MenuList.Row r : menus) w += PageBar.GAP + font.width(menuText(r, brief)) + BUTTON_PAD;
		return w;
	}

	private static String menuText(MenuList.Row r, boolean brief) {
		String name = menuName(r.menu(), brief);
		return switch (r.state()) {
			case READ -> "§a✔ §f" + name;
			case PAGES -> "§f" + name + " " + r.seen() + "/" + r.of();
			case NOT_YET -> "§f" + name;
		};
	}

	private static String menuName(Menu menu, boolean brief) {
		if (!brief) return ProgressionText.tree(menu.label);
		return switch (menu) {
			case STATS -> "Stats";
			case ACCESSORIES -> "Accessories";
			case HOTM -> "HOTM";
			case ATTRIBUTES -> "Attributes";
			case LEVELS -> "Leveling";
			default -> menu.label;
		};
	}

	String from(Plain p) {
		Owned.ReadFrom from = Owned.readFrom(p.upgrade());
		return from.menu() == null ? from.text() : menuName(from.menu(), brief);
	}
}
