package dev.skysurveyor.gametest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.screen.PerItemScreen;
import dev.skysurveyor.screen.SellNextScreen;
import dev.skysurveyor.screen.SellPanel;
import dev.skysurveyor.sell.PanelLayout;
import dev.skysurveyor.sell.SackBook;
import dev.skysurveyor.sell.SackText;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.settings.MoneySettings.OfferWait;

final class SellShots {
	private static final List<String> SELL_SACKS = List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "",
			"§r §a57§7x §5Glossy Gemstone §7for §669,540,028 coins", "§r §a71,680§7x §a Flawed Onyx Gemstone §7for §630,545,551 coins",
			"§r §a831§7x §9 Fine Peridot Gemstone §7for §630,379,781 coins", "§r §a71,680§7x §a Flawed Jade Gemstone §7for §623,711,744 coins",
			"§r §a597§7x §9 Fine Onyx Gemstone §7for §621,671,456 coins", "§r §a53,992§7x §a Flawed Amber Gemstone §7for §618,902,086 coins",
			"§r §a37,561§7x §a Flawed Aquamarine Gemstone §7for §616,079,864 coins",
			"§r §a42,736§7x §a Flawed Topaz Gemstone §7for §615,517,442 coins",
			"§r §a31,921§7x §a Flawed Peridot Gemstone §7for §613,623,883 coins",
			"§r §a28,694§7x §a Flawed Sapphire Gemstone §7for §69,842,042 coins", "§r §e584,866§7x §fOther items §7for §624,303,928 coins", "",
			"§7You earn: §6271,033,979 coins", "§cSome items can't be sold!", "§7(Not enough orders)", "", "§eClick to sell!");
	private static final List<String> SELL_INVENTORY = List.of("§7Instantly sell any items in your", "§7inventory that can be sold on the", "§7Bazaar.", "",
			"§r §a7§7x §5 Flawless Onyx Gemstone §7for §620,536,818 coins", "", "§7You earn: §620,305,779 coins", "", "§eClick to sell!");
	private static final List<String> SELL_INSTANTLY = List.of("§8 Flawless Onyx Gemstone", "", "§7Inventory: §a18 items", "", "§7Amount: §a18§7x",
			"§7Total: §652,214,895 coins", "§8Current tax: 1.1%", "", "§bRight-Click to pick amount!", "§eClick to sell!");
	private static final List<String> SUPERCRAFT_FINE = List.of("§r §a✔ §a71,680§a/80 §8(896x) §a\ue007 Flawed Onyx Gemstone", "§r  §880x from §bSacks", "",
			"§aCrafting §21 §aitem into your sacks!", "", "§bRight-Click to set amount!", "§eClick to craft!");
	private static final List<String> SUPERCRAFT_FLAWLESS = List.of("§r §a✔ §a1,493§a/80 §8(18x) §9\ue007 Fine Onyx Gemstone", "§r  §880x from §bSacks", "",
			"§aCrafting §21 §aitem into your inventory!", "", "§eClick to craft!");
	private static final List<String> SELL_GOLD = List.of("§7Instantly sell everything in your", "§7sacks on the Bazaar.", "",
			"§r §a45§7x §9Enchanted Gold Block §7for §63,150,000 coins", "§r §a63§7x §9\ue051 Fine Sapphire Gemstone §7for §62,013,726 coins", "",
			"§7You earn: §65,105,611 coins", "", "§eClick to sell!");
	private static final String AMBER = "§5\ue007 Flawless Amber Gemstone";
	private static final int SELL_INVENTORY_SLOT = 47;
	private static final int SELL_SACKS_SLOT = 48;
	private static final int SELL_INSTANTLY_SLOT = 11;

	private SellShots() {
	}

	static void shots(ClientGameTestContext context, int[] scales) {
		Market market = market();
		context.runOnClient(mc -> {
			SellPanel.market = () -> market;
			Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellPlan(true).withSellTo(true, false)));
			SackText text = new SackText(TextPatterns.defaults());
			Surveyor.SACKS.book().sellSacks(text.sellLore(SELL_SACKS), System.currentTimeMillis());
		});
		context.setScreen(SellShots::bazaar);
		atScales(context, scales, "sell-closed");
		scale(context, 2);
		hover(context, SELL_SACKS_SLOT);
		context.takeScreenshot("sell-closed-tooltip-scale2");
		clickToggle(context);
		context.waitTicks(5);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-panel-scale" + scale);
		}
		scale(context, 2);
		context.setScreen(SellShots::sacks);
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-sacks-scale2");
		context.setScreen(SellShots::bazaar);
		context.runOnClient(mc -> Surveyor.SACKS.book().gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 71_680),
				new SackText.Tier("Flawed Jade Gemstone", 71_680)), System.currentTimeMillis()));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-panel-counted-scale2");
		hover(context, SELL_SACKS_SLOT);
		context.takeScreenshot("sell-tooltip-sacks-scale2");
		hover(context, SELL_INVENTORY_SLOT);
		context.takeScreenshot("sell-tooltip-inventory-scale2");
		clickToggle(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-closed-hover-scale2");
		clickToggle(context);
		dragOntoPanel(context);
		// the slots of that drag are still in the game's list, a click on the panel may not drop the item now
		clickToggle(context);
		clickToggle(context);
		hoverRow(context, 0);
		context.takeScreenshot("sell-row-hover-scale2");
		hoverRow(context, 2);
		context.takeScreenshot("sell-row-hover-insta-scale2");
		context.setScreen(SellShots::product);
		hover(context, SELL_INSTANTLY_SLOT);
		context.takeScreenshot("sell-tooltip-instantly-scale2");
		context.setScreen(() -> recipe("Fine Onyx Gemstone", "§9 Fine Onyx Gemstone", "§a Flawed Onyx Gemstone", SUPERCRAFT_FINE));
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-recipe-scale" + scale);
		}
		scale(context, 2);
		context.setScreen(() -> recipe("Fine Onyx Gemstone", "§9 Fine Onyx Gemstone", "§a Flawed Onyx Gemstone", SUPERCRAFT_FINE, "§aSupercraft §b(896x crafts)"));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-recipe-maxed-scale2");
		context.runOnClient(mc -> Surveyor.TRACKER.onGameMessage(Component.literal("§eYou Supercrafted §9\ue007 Fine Onyx Gemstone §8x896§e!"), false));
		context.setScreen(() -> recipe("Flawless Onyx Gemstone", "§5 Flawless Onyx Gemstone", "§9 Fine Onyx Gemstone", SUPERCRAFT_FLAWLESS));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-recipe-after-craft-scale2");
		context.runOnClient(mc -> {
			for (int i = 0; i < 18; i++) Surveyor.TRACKER.onGameMessage(Component.literal("§eYou Supercrafted §5\ue007 Flawless Onyx Gemstone§e!"), false);
			for (int i = 0; i < 18; i++) mc.player.getInventory().setItem(9 + i, gem(Items.AMETHYST_SHARD, "§5\ue007 Flawless Onyx Gemstone §8x1"));
			for (int i = 0; i < 5; i++) mc.player.getInventory().setItem(27 + i, gem(Items.EMERALD, "§5\ue053 Flawless Jade Gemstone §8x1"));
			for (int i = 0; i < 3; i++) mc.player.getInventory().setItem(33 + i, gem(Items.PRISMARINE_CRYSTALS, "§9Glacite Jewel §8x1"));
			Surveyor.SACKS.book().inventory(Map.of("Flawless Onyx Gemstone", 18L, "Flawless Jade Gemstone", 5L, "Glacite Jewel", 3L), System.currentTimeMillis());
			SellPanel.market = () -> withJewel(market);
		});
		context.setScreen(SellShots::shop);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-shop-scale" + scale);
		}
		scale(context, 2);
		hover(context, 54 + 27 - 9);
		context.takeScreenshot("sell-shop-tooltip-red-scale2");
		hover(context, 54);
		context.takeScreenshot("sell-shop-tooltip-green-scale2");
		context.setScreen(() -> shop(lore(named(new ItemStack(Items.PAPER), "§5\ue007 Flawless Onyx Gemstone"), List.of("§8Collection Item", "", "§5§lEPIC GEMSTONE", "", "§7Cost", "§63,072,000 Coins", "", "§eClick to buyback!"))));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-shop-buyback-scale2");
		context.runOnClient(mc -> {
			Surveyor.TRACKER.onGameMessage(Component.literal("§aYou sold §5\ue007 Flawless Onyx Gemstone§8 x1 §afor §63,072,000 Coins§a!"), false);
			mc.player.getInventory().setItem(9, ItemStack.EMPTY);
		});
		context.setScreen(SellShots::bazaar);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-round-scale" + scale);
		}
		scale(context, 2);
		context.setScreen(SellShots::shop);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(true))));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-shop-ironman-scale2");
		hover(context, 54 + 27 - 9);
		context.takeScreenshot("sell-shop-ironman-tooltip-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(false))));
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			for (int i = 9; i < 32; i++) mc.player.getInventory().setItem(i, ItemStack.EMPTY);
		});
		offerShots(context, scales);
		goldShots(context, scales, market);
		context.runOnClient(mc -> SellPanel.market = () -> null);
		context.setScreen(SellShots::bazaar);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-no-prices-scale" + scale);
		}
		scale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			Surveyor.SACKS.book().clear();
			SellPanel.market = null;
		});
	}

	private static void offerShots(ClientGameTestContext context, int[] scales) {
		SackText text = new SackText(TextPatterns.defaults());
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellTo(true, true).withOffersWithin(OfferWait.DAY)));
			SackBook book = Surveyor.SACKS.book();
			book.clear();
			book.sellSacks(text.sellLore(SELL_SACKS), System.currentTimeMillis());
			book.gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 71_680), new SackText.Tier("Flawed Jade Gemstone", 71_680)), System.currentTimeMillis());
		});
		context.setScreen(SellShots::bazaar);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-offer-scale" + scale);
		}
		scale(context, 2);
		hoverRow(context, 0);
		context.takeScreenshot("sell-offer-row-hover-scale2");
		context.setScreen(SellShots::product);
		int more = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
			return PanelLayout.of(a.skysurveyor$getLeftPos(), a.skysurveyor$getTopPos(), a.skysurveyor$getImageWidth(), a.skysurveyor$getImageHeight(),
					screen.width, false, 30, 30).rows() - 2;
		});
		hoverRow(context, more);
		context.takeScreenshot("sell-more-row-hover-scale2");
		context.runOnClient(mc -> {
			SackBook book = Surveyor.SACKS.book();
			book.clear();
			book.gemSack(List.of(new SackText.Tier("Fine Jade Gemstone", 16)), System.currentTimeMillis());
			book.inventory(Map.of("Flawless Jade Gemstone", 11L, "Flawless Amber Gemstone", 8L), System.currentTimeMillis());
		});
		context.setScreen(SellShots::bazaar);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-offer-step-scale" + scale);
		}
		offerFlow(context, scales);
		context.runOnClient(mc -> {
			Surveyor.TRACKER.onGameMessage(Component.literal("§6[Bazaar] §eSell Offer Setup! §a11§7x §5\ue053 Flawless Jade Gemstone §7for §627,660,523 coins§7."), false);
			filled(8, "\ue007 Flawless Amber");
		});
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-claim-two-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.TRACKER.onGameMessage(
				Component.literal("§6[Bazaar] §7Claimed §621,356,778 coins §7from selling §a8§7x §5\ue007 Flawless Amber Gemstone §7at §62,699,992.1 §7each!"), false));
		context.runOnClient(mc -> filled(11, "\ue053 Flawless Jade"));
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-claim-scale" + scale);
		}
		scale(context, 2);
		context.runOnClient(mc -> {
			Surveyor.TRACKER.onGameMessage(
					Component.literal("§6[Bazaar] §7Claimed §627,660,523 coins §7from selling §a11§7x §5\ue053 Flawless Jade Gemstone §7at §62,543,209.5 §7each!"), false);
			if (!Surveyor.SACKS.book().offers().isEmpty()) throw new AssertionError("claimed offers stayed open: " + Surveyor.SACKS.book().offers());
			Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withOffersWithin(OfferWait.HOUR)));
			SackBook book = Surveyor.SACKS.book();
			book.clear();
			book.gemSack(List.of(new SackText.Tier("Fine Onyx Gemstone", 8_000)), System.currentTimeMillis());
		});
		park(context);
		context.waitTicks(5);
		hoverRow(context, 0);
		context.takeScreenshot("sell-offer-slow-hover-scale2");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE).withOffersWithin(OfferWait.DAY))));
		context.setScreen(() -> new PerItemScreen(null));
		park(context);
		context.waitTicks(10);
		context.takeScreenshot("sell-per-item-npc-offer-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellTo(true, false))));
	}

	private static void offerFlow(ClientGameTestContext context, int[] scales) {
		context.runOnClient(mc -> {
			for (int i = 0; i < 8; i++) mc.player.getInventory().setItem(9 + i, gem(Items.EMERALD, AMBER));
			mc.player.getInventory().setItem(17, gem(Items.AMETHYST_SHARD, "§5\ue053 Flawless Jade Gemstone"));
		});
		context.setScreen(SellShots::bazaar);
		atScales(context, scales, "sell-offer-item");
		scale(context, 2);
		context.setScreen(() -> offerPage("\ue053 Flawless Jade Gemstone"));
		atScales(context, new int[] {2}, "sell-offer-other-page");
		context.setScreen(() -> offerPage("\ue007 Flawless Amber Gemstone"));
		atScales(context, new int[] {2}, "sell-offer-page");
		context.setScreen(SellShots::offerPrice);
		atScales(context, scales, "sell-offer-price");
		scale(context, 2);
		context.setScreen(SellShots::offerConfirm);
		atScales(context, new int[] {2}, "sell-offer-confirm");
		context.runOnClient(mc -> {
			Surveyor.TRACKER.onGameMessage(Component.literal("§6[Bazaar] §eSell Offer Setup! §a8§7x " + AMBER + " §7for §621,356,778 coins§7."), false);
			for (int i = 0; i < 8; i++) mc.player.getInventory().setItem(9 + i, ItemStack.EMPTY);
		});
		context.waitTicks(3);
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof SellNextScreen)) throw new AssertionError("the plan came back over Hypixel's menu");
		context.setScreen(() -> null);
		context.waitTicks(3);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SellNextScreen)) throw new AssertionError("the plan didn't come back after a sell offer");
		for (int scale : scales) {
			scale(context, scale);
			context.waitTicks(5);
			context.takeScreenshot("sell-next-scale" + scale);
		}
		scale(context, 2);
		context.runOnClient(mc -> mc.gui.screen().onClose());
		context.waitTicks(5);
		if (context.computeOnClient(mc -> mc.gui.screen() != null)) throw new AssertionError("the plan came back twice");
		context.setScreen(SellShots::bazaar);
	}

	private static Screen offerPage(String gem) {
		SimpleContainer box = panes(36);
		List<String> lore = List.of("§8" + gem, "", "§eClick to setup!");
		box.setItem(10, lore(named(new ItemStack(Items.GOLDEN_HORSE_ARMOR), "§6Buy Instantly"), lore));
		box.setItem(SELL_INSTANTLY_SLOT, lore(named(new ItemStack(Items.HOPPER), "§6Sell Instantly"), lore));
		box.setItem(13, named(new ItemStack(Items.PAPER), "§5" + gem));
		box.setItem(15, lore(named(new ItemStack(Items.FILLED_MAP), "§aCreate Buy Order"), lore));
		box.setItem(16, lore(named(new ItemStack(Items.MAP), "§6Create Sell Offer"), lore));
		box.setItem(31, named(new ItemStack(Items.ARROW), "§aGo Back"));
		box.setItem(32, named(new ItemStack(Items.BOOK), "§aManage Orders"));
		return chest(box, "Amber ➜ Flawless Amber Gemsto", 4);
	}

	private static Screen offerPrice() {
		SimpleContainer box = panes(36);
		List<String> lore = List.of("§8Sell Offer Setup", "", "§7Selling: §a8§7x");
		box.setItem(10, lore(named(new ItemStack(Items.PAPER), "§6Same as Best Offer"), lore));
		box.setItem(12, lore(named(new ItemStack(Items.GOLD_NUGGET), "§6Best Offer -0.1"), lore));
		box.setItem(14, lore(named(new ItemStack(Items.GOLDEN_HORSE_ARMOR), "§610% of Spread"), lore));
		box.setItem(16, lore(named(new ItemStack(Items.OAK_SIGN), "§6Custom Price"), lore));
		box.setItem(30, lore(named(new ItemStack(Items.ARROW), "§aGo Back"), List.of("§7To \ue007 Flawless Amber Gemstone")));
		box.setItem(31, named(new ItemStack(Items.BARRIER), "§cCancel Sell Offer"));
		return chest(box, "At what price are you selling?", 4);
	}

	private static Screen offerConfirm() {
		SimpleContainer box = panes(36);
		box.setItem(13, lore(named(new ItemStack(Items.PAPER), "§6Sell Offer"), List.of("§8Bazaar", "", "§7Selling: §a8§7x " + AMBER)));
		box.setItem(30, lore(named(new ItemStack(Items.ARROW), "§aGo Back"), List.of("§7To pricing selection.")));
		box.setItem(31, named(new ItemStack(Items.BARRIER), "§cCancel Sell Offer"));
		return chest(box, "Confirm Sell Offer", 4);
	}

	private static SimpleContainer panes(int slots) {
		SimpleContainer box = new SimpleContainer(slots);
		for (int i = 0; i < slots; i++) box.setItem(i, named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " "));
		return box;
	}

	private static void atScales(ClientGameTestContext context, int[] scales, String name) {
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(15);
			context.takeScreenshot(name + "-scale" + scale);
		}
	}

	private static void goldShots(ClientGameTestContext context, int[] scales, Market market) {
		SackText text = new SackText(TextPatterns.defaults());
		context.runOnClient(mc -> {
			SellPanel.market = () -> withGold(market);
			SackBook book = Surveyor.SACKS.book();
			book.clear();
			book.gemSack(List.of(new SackText.Tier("Fine Sapphire Gemstone", 63)), System.currentTimeMillis());
			book.sellSacks(text.sellLore(SELL_GOLD), System.currentTimeMillis());
		});
		context.setScreen(() -> bazaar(SELL_GOLD));
		atScales(context, scales, "sell-gold");
		context.runOnClient(mc -> {
			Surveyor.TRACKER.onGameMessage(Component.literal("§6[Bazaar] §7Sold §a45§7x §9Enchanted Gold Block §7for §63,409,438 coins§7!"), false);
			Surveyor.TRACKER.onGameMessage(Component.literal("§6[Bazaar] §7Sold §a63§7x §9\ue051 Fine Sapphire Gemstone §7for §62,013,726 coins§7!"), false);
			Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellTo(false, false)));
		});
		atScales(context, scales, "sell-done");
		scale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellTo(true, false))));
	}

	private static void filled(int count, String gem) {
		Surveyor.TRACKER.onGameMessage(Component.literal("§6[Bazaar] §eYour §6Sell Offer §efor §a" + count + "§7x §5" + gem + " Gemstone §ewas filled!"), false);
	}

	private static void hoverRow(ClientGameTestContext context, int row) {
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
			PanelLayout layout = PanelLayout.of(a.skysurveyor$getLeftPos(), a.skysurveyor$getTopPos(), a.skysurveyor$getImageWidth(), a.skysurveyor$getImageHeight(),
					screen.width, false, 30, 30);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(layout.panel().x() + 60) * scale, (layout.rowsY() + row * PanelLayout.ROW + 9) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(5);
	}

	private static ItemStack gem(net.minecraft.world.item.Item item, String name) {
		return lore(named(new ItemStack(item), name), List.of("§8Collection Item", "", "§5§lEPIC GEMSTONE"));
	}

	private static Screen recipe(String title, String result, String input, List<String> supercraft) {
		return recipe(title, result, input, supercraft, "§aSupercraft");
	}

	private static Screen recipe(String title, String result, String input, List<String> supercraft, String name) {
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 54; i++) box.setItem(i, pane.copy());
		for (int i : new int[] {10, 12, 28, 30}) box.setItem(i, ItemStack.EMPTY);
		for (int i : new int[] {11, 19, 20, 21, 29}) {
			ItemStack in = named(new ItemStack(Items.PAPER), input);
			in.setCount(16);
			box.setItem(i, in);
		}
		box.setItem(23, lore(named(new ItemStack(Items.CRAFTING_TABLE), "§aCrafting Table"), List.of("§7Craft this recipe by using a crafting", "§7table or Supercraft.")));
		box.setItem(25, named(new ItemStack(Items.PAPER), result));
		box.setItem(32, lore(named(new ItemStack(Items.GOLDEN_PICKAXE), name), supercraft));
		box.setItem(48, lore(named(new ItemStack(Items.ARROW), "§aGo Back"), List.of("§7To \"onyx\" Recipes")));
		box.setItem(49, named(new ItemStack(Items.BARRIER), "§cClose"));
		return chest(box, title, 6);
	}

	private static Screen sacks() {
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 36; i < 54; i++) box.setItem(i, pane.copy());
		box.setItem(0, named(new ItemStack(Items.PLAYER_HEAD), "§5Large Enchanted Mining Sack"));
		for (int i = 1; i < 4; i++) box.setItem(i, lore(named(new ItemStack(Items.PLAYER_HEAD), "§5Large Gemstone Sack"), List.of("§eRight Click to open!")));
		box.setItem(4, named(new ItemStack(Items.PLAYER_HEAD), "§5Large Mining Sack"));
		box.setItem(49, named(new ItemStack(Items.BARRIER), "§cClose"));
		return chest(box, "Sack of Sacks", 6);
	}

	private static Screen shop() {
		return shop(lore(named(new ItemStack(Items.HOPPER), "§aSell Item"), List.of("§7Click items in your inventory to sell", "§7them to this Shop!")));
	}

	private static Screen shop(ItemStack sell) {
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 54; i++) if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		box.setItem(10, named(new ItemStack(Items.PUMPKIN_PIE), "§aPowder Pie"));
		box.setItem(11, named(new ItemStack(Items.COOKED_COD), "§9Filet O' Fortune"));
		box.setItem(12, named(new ItemStack(Items.BAKED_POTATO), "§5Chilled Pristine Potato"));
		box.setItem(13, named(new ItemStack(Items.PLAYER_HEAD), "§6Fiesta Flask"));
		box.setItem(49, sell);
		box.setItem(50, named(new ItemStack(Items.DYE.gray()), "§aShop Confirmations"));
		return chest(box, "Brynmor's Shop", 6);
	}

	private static void clickToggle(ClientGameTestContext context) {
		boolean before = context.computeOnClient(mc -> SellPanel.isOpen());
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
			screen.getMenu().setCarried(new ItemStack(Items.DIAMOND));
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(a.skysurveyor$getLeftPos() + a.skysurveyor$getImageWidth() + 3 + 10) * scale, (a.skysurveyor$getTopPos() + 10) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		boolean after = context.computeOnClient(mc -> SellPanel.isOpen());
		boolean carried = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			boolean kept = screen.getMenu().getCarried().is(Items.DIAMOND);
			screen.getMenu().setCarried(ItemStack.EMPTY);
			return kept;
		});
		if (after == before) throw new AssertionError("the sell plan button did nothing");
		if (!carried) throw new AssertionError("a click on the sell plan reached the chest");
	}

	private static void dragOntoPanel(ClientGameTestContext context) {
		context.runOnClient(mc -> ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu().setCarried(new ItemStack(Items.DIAMOND, 8)));
		hover(context, 54);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		hover(context, 55);
		hover(context, 56);
		hoverRow(context, 0);
		if (!dragging(context)) throw new AssertionError("no drag over the inventory slots");
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		if (dragging(context)) throw new AssertionError("a drag let go on the sell plan never ended");
		context.runOnClient(mc -> ((AbstractContainerScreen<?>) mc.gui.screen()).getMenu().setCarried(ItemStack.EMPTY));
	}

	private static boolean dragging(ClientGameTestContext context) {
		return context.computeOnClient(mc -> {
			AbstractContainerScreenAccessor drag = (AbstractContainerScreenAccessor) mc.gui.screen();
			return drag.skysurveyor$isQuickCrafting() && !drag.skysurveyor$getQuickCraftSlots().isEmpty();
		});
	}

	private static void hover(ClientGameTestContext context, int index) {
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
			Slot slot = screen.getMenu().slots.get(index);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(a.skysurveyor$getLeftPos() + slot.x + 8) * scale, (a.skysurveyor$getTopPos() + slot.y + 8) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(5);
	}

	private static void park(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
	}

	private static void scale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
	}

	private static Screen bazaar() {
		return bazaar(SELL_SACKS);
	}

	private static Screen bazaar(List<String> sellSacks) {
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 54; i++) if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		List<net.minecraft.world.item.Item> gems = List.of(Items.EMERALD, Items.AMETHYST_SHARD, Items.DIAMOND, Items.LAPIS_LAZULI, Items.REDSTONE, Items.QUARTZ,
				Items.PRISMARINE_CRYSTALS);
		for (int i = 0; i < gems.size(); i++) box.setItem(19 + i, new ItemStack(gems.get(i)));
		box.setItem(45, named(new ItemStack(Items.OAK_SIGN), "§aSearch"));
		box.setItem(SELL_INVENTORY_SLOT, lore(named(new ItemStack(Items.CHEST), "§aSell Inventory Now"), SELL_INVENTORY));
		box.setItem(SELL_SACKS_SLOT, lore(named(new ItemStack(Items.CAULDRON), "§bSell Sacks Now"), sellSacks));
		box.setItem(49, named(new ItemStack(Items.BARRIER), "§cClose"));
		box.setItem(50, named(new ItemStack(Items.BOOK), "§aManage Orders"));
		return chest(box, "Bazaar ➜ Mining", 6);
	}

	private static Screen product() {
		SimpleContainer box = panes(36);
		box.setItem(10, named(new ItemStack(Items.GOLDEN_HORSE_ARMOR), "§aBuy Instantly"));
		box.setItem(SELL_INSTANTLY_SLOT, lore(named(new ItemStack(Items.HOPPER), "§6Sell Instantly"), SELL_INSTANTLY));
		box.setItem(13, new ItemStack(Items.AMETHYST_SHARD));
		box.setItem(31, named(new ItemStack(Items.ARROW), "§aGo Back"));
		box.setItem(32, named(new ItemStack(Items.BOOK), "§aManage Orders"));
		return chest(box, "Onyx ➜ Flawless Onyx Gemstone", 4);
	}

	private static Screen chest(SimpleContainer box, String title, int rows) {
		Minecraft mc = Minecraft.getInstance();
		ChestMenu menu = rows == 6 ? ChestMenu.sixRows(1, mc.player.getInventory(), box) : new ChestMenu(MenuType.GENERIC_9x4, 1, mc.player.getInventory(), box, 4);
		return new ContainerScreen(menu, mc.player.getInventory(), Component.literal(title));
	}

	private static ItemStack named(ItemStack stack, String name) {
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	private static ItemStack lore(ItemStack stack, List<String> lines) {
		stack.set(DataComponents.LORE, new ItemLore(lines.stream().map(line -> (Component) Component.literal(line)).toList()));
		return stack;
	}

	private static Market market() {
		try {
			JsonObject prices = JsonParser.parseString(Files.readString(Path.of(System.getProperty("skysurveyor.sellPrices")), StandardCharsets.UTF_8))
					.getAsJsonObject();
			JsonObject bazaar = prices.getAsJsonObject("bazaar");
			PriceBook book = PriceBook.EMPTY.withBazaar(PriceBook.parseBazaar(bazaar), PriceBook.parseDepth(bazaar), 1).withNpc(numbers(prices, "npc"));
			return Market.of(book, numbers(prices, "weekly"));
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Market withGold(Market market) {
		OrderBook block = new OrderBook(List.of(new OrderBook.Order(1_000, 70_000)), null, false);
		return new Market(id -> id.equals("GOLD_BLOCK") ? block : market.orders().apply(id), id -> id.equals("GOLD_BLOCK") ? 76_800.0 : market.npc().apply(id),
				market.weekly(), name -> name.equals("Enchanted Gold Block") ? "GOLD_BLOCK" : market.ids().apply(name));
	}

	private static Market withJewel(Market market) {
		OrderBook jewel = new OrderBook(List.of(new OrderBook.Order(1_000, 40_000)), null, false);
		return new Market(id -> id.equals("GLACITE_JEWEL") ? jewel : market.orders().apply(id), id -> id.equals("GLACITE_JEWEL") ? 50_000.0 : market.npc().apply(id),
				market.weekly(), market.ids());
	}

	private static Map<String, Double> numbers(JsonObject prices, String key) {
		Map<String, Double> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : prices.getAsJsonObject(key).entrySet()) out.put(e.getKey(), e.getValue().getAsDouble());
		return out;
	}
}
