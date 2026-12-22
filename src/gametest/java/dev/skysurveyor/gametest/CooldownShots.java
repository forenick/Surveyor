package dev.skysurveyor.gametest;


import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.screen.SettingsScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CooldownShots {
	static void run(ClientGameTestContext context) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "Mining");
		context.waitTicks(10);
		reveal(context, label("Block early entry"), "Block early entry row");
		hoverLabel(context, "Shaft cooldown");
		shot(context, "settings-cooldown-scale2");
		hoverLabel(context, "Block early entry");
		shot(context, "settings-block-entry-scale2");
		parkCursor(context);

		context.setScreen(() -> new EditHudScreen(null, Surveyor.HUD));
		context.waitTicks(10);
		clickButton(context, "+ New box");
		context.waitTicks(10);
		parkCursor(context);
		context.getInput().typeChars("cooldown");
		context.waitTicks(5);
		context.takeScreenshot("hud-cooldown-search-scale2");
		click(context, label("Shaft cooldown"), "Shaft cooldown");
		context.waitTicks(10);
		context.takeScreenshot("hud-cooldown-added-scale2");
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(10);
		context.takeScreenshot("hud-cooldown-box-scale2");
		hover(context, sibling(button("+ New box"), -2), "undo");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);

		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.showWait(12_000, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("cooldown-wait-title-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.showOver(System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("cooldown-over-title-scale2");

		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 18_000));
		openEntryMenu(context);
		context.takeScreenshot("cooldown-menu-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withBlockEarlyEntry(true))));
		context.waitTicks(5);
		context.takeScreenshot("cooldown-menu-blocked-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 30_000));
		context.waitTicks(4);
		context.takeScreenshot("cooldown-menu-go-scale2");
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(System.currentTimeMillis() - 18_000));
		clickEntrySlot(context, 13);
		if (!carried(context).isEmpty()) throw new AssertionError("Enter click not blocked, carried " + carried(context));
		clickEntrySlot(context, 31);
		if (!carried(context).is(Items.BARRIER)) throw new AssertionError("Close click blocked, carried " + carried(context));
		clickEntrySlot(context, 31);
		openEntryMenu(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withBlockEarlyEntry(false))));
		clickEntrySlot(context, 13);
		if (!carried(context).is(Items.IRON_PICKAXE)) throw new AssertionError("Enter click blocked w/ the setting off, carried " + carried(context));
		context.runOnClient(mc -> Surveyor.ENTRY_COOLDOWN.onEntered(Long.MIN_VALUE / 2));
		context.setScreen(() -> null);
		context.runOnClient(mc -> mc.player.containerMenu = mc.player.inventoryMenu);
	}

	private static void openEntryMenu(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			SimpleContainer items = new SimpleContainer(36);
			for (int i = 0; i < 36; i++) items.setItem(i, new ItemStack(Items.STAINED_GLASS_PANE.pick(DyeColor.BLACK)));
			items.setItem(13, named(Items.IRON_PICKAXE, "Enter Mineshaft", ChatFormatting.GREEN));
			items.setItem(31, named(Items.BARRIER, "Close", ChatFormatting.RED));
			items.setItem(32, named(Items.REDSTONE_TORCH, "Mineshaft Info!", ChatFormatting.GREEN));
			ChestMenu menu = new ChestMenu(MenuType.GENERIC_9x4, 77, mc.player.getInventory(), items, 4);
			mc.player.containerMenu = menu;
			mc.gui.setScreen(new ContainerScreen(menu, mc.player.getInventory(), Component.literal("Glacite Mineshaft")));
		});
		context.waitTicks(10);
	}

	private static ItemStack named(Item item, String name, ChatFormatting color) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(color));
		return stack;
	}

	private static ItemStack carried(ClientGameTestContext context) {
		return context.computeOnClient(mc -> mc.player.containerMenu.getCarried().copy());
	}

	private static void clickEntrySlot(ClientGameTestContext context, int index) {
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor pos = (AbstractContainerScreenAccessor) screen;
			Slot slot = screen.getMenu().slots.get(index);
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(pos.skysurveyor$getLeftPos() + slot.x + 8) * scale, (pos.skysurveyor$getTopPos() + slot.y + 8) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		parkCursor(context);
	}
}
