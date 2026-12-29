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
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Guard.run("hotm outline", () -> draw(container, graphics)));
	}

	public void onTick(Minecraft client) {
		open = client.gui.screen() instanceof AbstractContainerScreen<?> c ? c : null;
		shown = open == null ? null : plans.menu(open);
	}

	private void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics) {
		if (shown == null || screen != open) return;
		String title = TextUtil.toLegacy(screen.getTitle());
		if (MenuGuideOverlay.busy(title)) return;
		if (shown.slot() != HotmMenu.NO_SLOT) {
			Slot slot = screen.getMenu().slots.get(shown.slot());
			// the menu can scroll between two ticks
			if (slot.hasItem() && !LiveHotmPlans.name(slot).equals(shown.name())) return;
			MenuGuideOverlay.outline(screen, slot, graphics);
		}
		int top = ((AbstractContainerScreenAccessor) screen).skysurveyor$getTopPos();
		MenuGuideOverlay.box(screen, graphics, shown.lines(), top + MenuGuideOverlay.height(title));
	}
}
