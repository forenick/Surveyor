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
import org.lwjgl.glfw.GLFW;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.screen.SellPanel;
import dev.skysurveyor.sell.SackText;
import dev.skysurveyor.sell.SellPlan.Market;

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
	private static final int SELL_INVENTORY_SLOT = 47;
	private static final int SELL_SACKS_SLOT = 48;
	private static final int SELL_INSTANTLY_SLOT = 11;

	private SellShots() {
	}

	static void shots(ClientGameTestContext context, int[] scales) {
		Market market = market();
		context.runOnClient(mc -> {
			SellPanel.market = () -> market;
			Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withSellPlan(true).withSellTo(true, false).withSellPlanFolded(false)));
			SackText text = new SackText(TextPatterns.defaults());
			Surveyor.SACKS.book().sellSacks(text.sellLore(SELL_SACKS), System.currentTimeMillis());
		});
		context.setScreen(SellShots::bazaar);
		for (int scale : scales) {
			scale(context, scale);
			park(context);
			context.waitTicks(5);
			context.takeScreenshot("sell-panel-scale" + scale);
		}
		scale(context, 2);
		context.runOnClient(mc -> Surveyor.SACKS.book().gemSack(List.of(new SackText.Tier("Flawed Onyx Gemstone", 71_680),
				new SackText.Tier("Flawed Jade Gemstone", 71_680)), System.currentTimeMillis()));
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-panel-counted-scale2");
		hover(context, SELL_SACKS_SLOT);
		context.takeScreenshot("sell-tooltip-sacks-scale2");
		hover(context, SELL_INVENTORY_SLOT);
		context.takeScreenshot("sell-tooltip-inventory-scale2");
		clickFold(context);
		park(context);
		context.waitTicks(5);
		context.takeScreenshot("sell-panel-folded-scale2");
		clickFold(context);
		context.setScreen(SellShots::product);
		hover(context, SELL_INSTANTLY_SLOT);
		context.takeScreenshot("sell-tooltip-instantly-scale2");
		context.setScreen(() -> null);
		context.runOnClient(mc -> SellPanel.market = null);
	}

	private static void clickFold(ClientGameTestContext context) {
		boolean before = context.computeOnClient(mc -> Surveyor.MONEY.settings().isSellPlanFolded());
		double[] at = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
			screen.getMenu().setCarried(new ItemStack(Items.DIAMOND));
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(a.skysurveyor$getLeftPos() + a.skysurveyor$getImageWidth() + 3 + 40) * scale, (a.skysurveyor$getTopPos() + 8) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
		boolean after = context.computeOnClient(mc -> Surveyor.MONEY.settings().isSellPlanFolded());
		boolean carried = context.computeOnClient(mc -> {
			AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
			boolean kept = screen.getMenu().getCarried().is(Items.DIAMOND);
			screen.getMenu().setCarried(ItemStack.EMPTY);
			return kept;
		});
		if (after == before) throw new AssertionError("clicking the sell plan title didnt fold it");
		if (!carried) throw new AssertionError("a click on the sell plan reached the chest");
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
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 54; i++) if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		List<net.minecraft.world.item.Item> gems = List.of(Items.EMERALD, Items.AMETHYST_SHARD, Items.DIAMOND, Items.LAPIS_LAZULI, Items.REDSTONE, Items.QUARTZ,
				Items.PRISMARINE_CRYSTALS);
		for (int i = 0; i < gems.size(); i++) box.setItem(19 + i, new ItemStack(gems.get(i)));
		box.setItem(45, named(new ItemStack(Items.OAK_SIGN), "§aSearch"));
		box.setItem(SELL_INVENTORY_SLOT, lore(named(new ItemStack(Items.CHEST), "§aSell Inventory Now"), SELL_INVENTORY));
		box.setItem(SELL_SACKS_SLOT, lore(named(new ItemStack(Items.CAULDRON), "§bSell Sacks Now"), SELL_SACKS));
		box.setItem(49, named(new ItemStack(Items.BARRIER), "§cClose"));
		box.setItem(50, named(new ItemStack(Items.BOOK), "§aManage Orders"));
		return chest(box, "Bazaar ➜ Mining", 6);
	}

	private static Screen product() {
		SimpleContainer box = new SimpleContainer(36);
		ItemStack pane = named(new ItemStack(Items.STAINED_GLASS_PANE.black()), " ");
		for (int i = 0; i < 36; i++) box.setItem(i, pane.copy());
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

	private static Map<String, Double> numbers(JsonObject prices, String key) {
		Map<String, Double> out = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : prices.getAsJsonObject(key).entrySet()) out.put(e.getKey(), e.getValue().getAsDouble());
		return out;
	}
}
