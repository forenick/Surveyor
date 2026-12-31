package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.TextUtil;

public final class LiveMeterMenu {
	private record Item(String name, List<String> lore) {
	}

	private final LiveMoney money;
	private int ticks;

	public LiveMeterMenu(LiveMoney money) {
		this.money = money;
	}

	public void onTick(Minecraft client) {
		if (++ticks % 5 != 0) return;
		AbstractContainerScreen<?> shown = GameText.container(client.gui.screen());
		if (shown == null || !RngMeter.isMenu(TextPatterns.defaults(), TextUtil.toLegacy(shown.getTitle()))) return;
		List<Item> items = new ArrayList<>();
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			items.add(new Item(TextUtil.toLegacy(slot.getItem().getHoverName()), GameText.lore(slot.getItem())));
		}
		money.changeMeter(meter -> read(meter, items), System.currentTimeMillis());
	}

	private static RngMeter read(RngMeter meter, List<Item> items) {
		RngMeter read = meter;
		for (Item item : items) read = read.read(TextPatterns.defaults(), item.name(), item.lore());
		return read;
	}
}
