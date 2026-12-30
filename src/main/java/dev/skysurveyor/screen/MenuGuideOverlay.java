package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuGuide;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.TextUtil;

// only draws, it never clicks a slot or sends anything
public final class MenuGuideOverlay {
	private static final int GAP = 4;
	private static final int PAD = 5;
	private static final int LINE = 11;
	private static final int OUTLINE = 0xFFFFFF55;
	private static final MenuGuide GUIDE = new MenuGuide(TextPatterns.defaults());
	private static Supplier<Screen> back;

	private MenuGuideOverlay() {
	}

	// Fabric drops a screen's events on every init, so this runs again after each one
	public static void onInit(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> container)) return;
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Guard.run("menu guide", () -> draw(container, graphics)));
	}

	public static void started(Menu menu, Supplier<Screen> back) {
		MenuGuideOverlay.back = back;
		GUIDE.start(menu, System.currentTimeMillis());
	}

	static boolean passed(Menu menu) {
		return GUIDE.passed(menu, System.currentTimeMillis());
	}

	public static void onTick(Minecraft client) {
		if (GUIDE.menu() == null) return;
		String title = null;
		List<String> names = new ArrayList<>();
		if (client.gui.screen() instanceof AbstractContainerScreen<?> c) {
			title = TextUtil.toLegacy(c.getTitle());
			for (Slot s : c.getMenu().slots) {
				if (!(s.container instanceof Inventory) && !s.getItem().isEmpty()) names.add(TextUtil.toLegacy(s.getItem().getHoverName()));
			}
		}
		if (GUIDE.tick(title, names, client.gui.screen() != null, System.currentTimeMillis()) == MenuGuide.Step.BACK) {
			client.gui.setScreen(back.get());
		}
	}

	private static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
		if (GUIDE.menu() == null) return;
		String title = TextUtil.toLegacy(screen.getTitle());
		MenuGuide.View view = GUIDE.view(title);
		if (view == null) return;
		if (view.outline()) {
			for (Slot s : screen.getMenu().slots) {
				if (s.container instanceof Inventory || s.getItem().isEmpty() || !GUIDE.outline(title, TextUtil.toLegacy(s.getItem().getHoverName()))) {
					continue;
				}
				outline(screen, s, graphics);
			}
		}
		box(screen, graphics, lines(view), ((AbstractContainerScreenAccessor) screen).skysurveyor$getTopPos());
	}

	static boolean busy(String title) {
		MenuGuide.View view = GUIDE.view(title);
		return view != null && !view.done();
	}

	static int height(String title) {
		MenuGuide.View view = GUIDE.view(title);
		return view == null ? 0 : height(lines(view)) + GAP;
	}

	private static int height(List<String> lines) {
		return lines.size() * LINE - 2 + 2 * PAD;
	}

	private static List<String> lines(MenuGuide.View view) {
		List<String> lines = new ArrayList<>();
		lines.add("§f" + view.name());
		for (MenuGuide.Page p : view.pages()) lines.add((p.done() ? "§a" : "§7") + GUIDE.pageName(p.page()));
		if (view.done()) lines.add("§aDone");
		return lines;
	}

	private static void outline(AbstractContainerScreen<?> screen, Slot slot, GuiGraphicsExtractor graphics) {
		AbstractContainerScreenAccessor at = (AbstractContainerScreenAccessor) screen;
		graphics.outline(at.skysurveyor$getLeftPos() + slot.x - 1, at.skysurveyor$getTopPos() + slot.y - 1, 18, 18, OUTLINE);
	}

	static void box(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, List<String> lines, int top) {
		AbstractContainerScreenAccessor at = (AbstractContainerScreenAccessor) screen;
		Font font = Minecraft.getInstance().font;
		int width = 0;
		for (String l : lines) width = Math.max(width, font.width(l));
		int x = at.skysurveyor$getLeftPos() + at.skysurveyor$getImageWidth() + GAP;
		int height = height(lines);
		graphics.fill(x, top, x + width + 2 * PAD, top + height, 0xE8141414);
		graphics.outline(x, top, width + 2 * PAD, height, 0x30FFFFFF);
		int y = top + PAD;
		for (String l : lines) {
			graphics.text(font, l, x + PAD, y, 0xFFFFFFFF, true);
			y += LINE;
		}
	}
}
