package dev.skysurveyor.screen;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.progression.HotmMenu;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.TextUtil;

// draws only, never clicks or sends
public final class HotmMenuOverlay {
	private final LiveHotmPlans plans;
	private AbstractContainerScreen<?> open;
	private HotmMenu.Shown shown;

	public HotmMenuOverlay(LiveHotmPlans plans) {
		this.plans = plans;
	}

	public void onInit(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> container)) return;
		// after the background, so the items and the game's own tooltip draw over it
		ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, delta) -> Guard.run("hotm outline", () -> draw(container, graphics)));
	}

	public void onTick(Minecraft client) {
		open = client.gui.screen() instanceof AbstractContainerScreen<?> c ? c : null;
		shown = open == null ? null : plans.menu(open);
	}

	private void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
		if (shown == null || screen != open) return;
		String title = TextUtil.toLegacy(screen.getTitle());
		if (MenuGuideOverlay.busy(title)) return;
		if (scrolled(screen, shown.next()) || scrolled(screen, shown.then())) return;
		edge(screen, graphics, shown.then(), SlotEdge.YELLOW);
		edge(screen, graphics, shown.next(), SlotEdge.GREEN);
		int top = ((AbstractContainerScreenAccessor) screen).skysurveyor$getTopPos();
		MenuGuideOverlay.box(screen, graphics, shown.lines(), top + MenuGuideOverlay.height(title));
	}

	// the menu can scroll between two ticks
	private static boolean scrolled(AbstractContainerScreen<?> screen, HotmMenu.Mark mark) {
		if (mark == null) return false;
		Slot slot = screen.getMenu().slots.get(mark.slot());
		return slot.hasItem() && !LiveHotmPlans.name(slot).equals(mark.name());
	}

	private static void edge(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, HotmMenu.Mark mark, int rgb) {
		if (mark != null) SlotEdge.draw(graphics, screen, screen.getMenu().slots.get(mark.slot()), rgb);
	}
}
