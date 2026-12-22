package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.util.TextUtil;

public final class LiveTradeMenu {
	private final LiveMoney money;
	private int ticks;

	public LiveTradeMenu(LiveMoney money) {
		this.money = money;
	}

	public void onTick(Minecraft client) {
		if (++ticks % 5 != 0 || !(client.gui.screen() instanceof AbstractContainerScreen<?> shown) || shown instanceof InventoryScreen
				|| shown instanceof CreativeModeInventoryScreen) {
			return;
		}
		String title = TextUtil.toLegacy(shown.getTitle());
		if (!money.readsTradeMenu(title)) return;
		List<VanguardSales.Item> items = new ArrayList<>();
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			ItemLore lore = slot.getItem().get(DataComponents.LORE);
			List<String> lines = lore == null ? List.of() : lore.lines().stream().map(TextUtil::toLegacy).toList();
			items.add(new VanguardSales.Item(slot.index, TextUtil.toLegacy(slot.getItem().getHoverName()), lines));
		}
		money.onTradeMenu(title, items);
	}
}
