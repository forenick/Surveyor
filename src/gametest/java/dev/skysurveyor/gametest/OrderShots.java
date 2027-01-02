package dev.skysurveyor.gametest;

import java.util.List;
import java.util.Map;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.screen.OrdersPanel;

final class OrderShots {
	private static final String EACH = "§7Price per unit: §6";

	private OrderShots() {
	}

	static void shots(ClientGameTestContext context, int[] scales) {
		Map<String, Double> lowest = Map.of("Flawless Onyx Gemstone", 3_049_990.1, "Suspicious Scrap", 131_225.5, "Refined Tungsten", 2_650_000.0, "Flawless Aquamarine Gemstone", 3_049_000.0);
		context.runOnClient(mc -> OrdersPanel.lowest = lowest::get);
		context.setScreen(() -> orders(true, true));
		for (int scale : scales) {
			SellShots.scale(context, scale);
			SellShots.park(context);
			context.waitTicks(5);
			context.takeScreenshot("orders-scale" + scale);
		}
		SellShots.scale(context, 2);
		point(context, 24 + 9);
		context.takeScreenshot("orders-row-hover-scale2");
		point(context, 24 + 3 * 18 + 9);
		context.takeScreenshot("orders-undercut-hover-scale2");
		point(context, 24 + 7 * 18 + 9);
		context.takeScreenshot("orders-more-hover-scale2");
		context.setScreen(() -> orders(true, false));
		SellShots.park(context);
		context.waitTicks(5);
		context.takeScreenshot("orders-selling-scale2");
		context.setScreen(() -> orders(false, true));
		point(context, 10);
		context.takeScreenshot("orders-buying-scale2");
		context.setScreen(() -> orders(false, false));
		SellShots.park(context);
		context.waitTicks(5);
		context.takeScreenshot("orders-none-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> OrdersPanel.lowest = null);
	}

	private static void point(ClientGameTestContext context, int down) {
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) (AbstractContainerScreen<?>) mc.gui.screen();
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(a.skysurveyor$getLeftPos() + a.skysurveyor$getImageWidth() + 43) * scale, (a.skysurveyor$getTopPos() + down) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(5);
	}

	private static Screen orders(boolean selling, boolean buying) {
		SimpleContainer box = new SimpleContainer(45);
		ItemStack pane = SellShots.named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 45; i++) if (i < 9 || i >= 36 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		if (selling) {
			box.setItem(10, order(Items.AMETHYST_SHARD, "§6§lSELL §5\ue007 Flawless Onyx Gemstone", "§7Offer amount: §a4§7x", "§7Filled: §62§7/4 §8(50%)", "", EACH + "3,049,999.0 coins"));
			box.setItem(11, order(Items.AMETHYST_SHARD, "§6§lSELL §5\ue007 Flawless Onyx Gemstone", "§7Offer amount: §a2§7x", "", EACH + "3,049,997.3 coins"));
			box.setItem(12, order(Items.GOLD_NUGGET, "§6§lSELL §5\ue015 Flawless Amber Gemstone", "§7Offer amount: §a9§7x", "", EACH + "2,749,989.7 coins"));
			box.setItem(13, order(Items.EMERALD, "§6§lSELL §5\ue053 Flawless Jade Gemstone", "§7Offer amount: §a15§7x", "§7Filled: §615§7/15 §a§l100%!", "",
					EACH + "3,198,370.0 coins", "", "§eYou have §647,435,825 coins §eto claim!"));
			box.setItem(14, order(Items.PRISMARINE_CRYSTALS, "§6§lSELL §5\ue004 Flawless Aquamarine Gemstone", "§7Offer amount: §a1§7x", "", EACH + "3,049,999.5 coins"));
			box.setItem(15, order(Items.EGG, "§6§lSELL §9Blue Goblin Egg", "§7Offer amount: §a3§7x", "", EACH + "1,896,237.9 coins"));
			box.setItem(16, order(Items.IRON_INGOT, "§6§lSELL §5Mithril Plate", "§7Offer amount: §a1§7x", "", EACH + "9,708,064.0 coins"));
			box.setItem(19, order(Items.NETHERITE_SCRAP, "§6§lSELL §9Suspicious Scrap", "§7Offer amount: §a81§7x", "", EACH + "131,231.8 coins"));
			box.setItem(20, order(Items.NETHERITE_SCRAP, "§6§lSELL §9Suspicious Scrap", "§7Offer amount: §a40§7x", "", EACH + "131,225.5 coins"));
			box.setItem(21, order(Items.NETHERITE_INGOT, "§6§lSELL §5Refined Tungsten", "§7Offer amount: §a2§7x", "§7Filled: §61§7/2 §8(50%)", "",
					EACH + "2,684,468.7 coins", "", "§eYou have §62,654,268 coins §eto claim!"));
			box.setItem(22, order(Items.LAPIS_LAZULI, "§6§lSELL §fLapis Lazuli", "§7Offer amount: §a1,344§7x", "", EACH + "6.0 coins"));
		}
		if (buying) {
			box.setItem(28, order(Items.TRIPWIRE_HOOK, "§a§lBUY §5Tungsten Key", "§7Order amount: §a32§7x", "§7Filled: §a4§7/32 §8(12.5%)", "", EACH + "2,963,172.6 coins", "",
					"§aYou have §24 items §ato claim!"));
		}
		box.setItem(39, SellShots.named(new ItemStack(Items.ARROW), "§aGo Back"));
		box.setItem(40, SellShots.named(new ItemStack(Items.BARRIER), "§cClose"));
		box.setItem(41, SellShots.named(new ItemStack(Items.HOPPER), "§aClaim All Coins"));
		Minecraft mc = Minecraft.getInstance();
		ChestMenu menu = new ChestMenu(MenuType.GENERIC_9x5, 1, mc.player.getInventory(), box, 5);
		return new ContainerScreen(menu, mc.player.getInventory(), Component.literal("Your Bazaar Orders"));
	}

	private static ItemStack order(Item item, String name, String... lore) {
		return SellShots.lore(SellShots.named(new ItemStack(item), name), List.of(lore));
	}
}
