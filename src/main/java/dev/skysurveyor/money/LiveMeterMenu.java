package dev.skysurveyor.money;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.TextUtil;

public final class LiveMeterMenu {
	private final LiveMoney money;
	private int ticks;

	public LiveMeterMenu(LiveMoney money) {
		this.money = money;
	}

	public void onTick(Minecraft client) {
		if (++ticks % 5 != 0) return;
		AbstractContainerScreen<?> shown = GameText.container(client.gui.screen());
		if (shown == null || !RngMeter.isMenu(TextPatterns.defaults(), TextUtil.toLegacy(shown.getTitle()))) return;
		RngMeter meter = money.meter();
		if (meter == null) return;
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			meter = meter.read(TextPatterns.defaults(), TextUtil.toLegacy(slot.getItem().getHoverName()), GameText.lore(slot.getItem()));
		}
		money.meter(meter);
	}
}
