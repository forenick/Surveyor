package dev.skysurveyor.report;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.TextUtil;

public final class LiveGear {
	private static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private ItemStack tool = ItemStack.EMPTY;
	private long at = -1;

	public void onBlockHit(ItemStack held) {
		if (!ItemStack.isSameItemSameComponents(held, tool)) tool = held.copy();
		at = System.currentTimeMillis();
	}

	public GearView.Item tool(Player player) {
		if (at >= 0 && !tool.isEmpty()) return item(tool, at);
		ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
		return held.isEmpty() ? null : item(held, -1);
	}

	public static List<String> armor(Player player) {
		List<String> names = new ArrayList<>();
		for (EquipmentSlot slot : ARMOR) {
			ItemStack stack = player == null ? ItemStack.EMPTY : player.getItemBySlot(slot);
			names.add(stack.isEmpty() ? null : TextUtil.toLegacy(stack.getHoverName()));
		}
		return names;
	}

	private static GearView.Item item(ItemStack stack, long at) {
		return new GearView.Item(TextUtil.toLegacy(stack.getHoverName()), GameText.lore(stack), at);
	}
}
