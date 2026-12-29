package dev.skysurveyor.gametest;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.GearTrees;
import dev.skysurveyor.progression.HotmTree;

import static dev.skysurveyor.gametest.ShotKit.*;

// chests that look like Hypixel's menus, and a player's two HOTM trees
final class TestMenus {
	static final long AT = 4_102_444_900_000L;
	static final String TUNNEL = """
			Mining Speed=1, Mining Speed Boost=1, Precision Mining=1, Mining Fortune=1, Efficient Miner=1, Sky Mall=1, Old-School=1, Professional=1, Mole=1,
			Gem Lover=1, Daily Grind=1, Core of the Mountain=10, Blockhead=1, Speedy Mineman=41, Fortunate Mineman=50, No Stone Unturned=50, Warm Heart=50,
			Surveyor=20, Mineshaft Mayhem=1, Metal Head=20, Eager Adventurer=100, Crystalline=50, Gifts from the Departed=100, Mining Master=10,
			Dead Man's Chest=50, Vanguard Seeker=50""";
	static final String SHAFT = """
			Mining Speed=50, Mining Speed Boost=1, Precision Mining=1, Mining Fortune=50, Efficient Miner=100, Sky Mall=1, Old-School=20, Professional=140,
			Mole=200, Gem Lover=20, Seasoned Mineman=100, Front Loaded=1, Core of the Mountain=10, Keep It Cool=1, Speedy Mineman=50, Powder Buff=50,
			Fortunate Mineman=50, Miner's Blessing=1, No Stone Unturned=50, Strong Arm=100, Steady Hand=100, Warm Heart=50, Surveyor=20, Rags to Riches=50,
			Eager Adventurer=100, Mining Master=10""";
	static final List<String> MAXED = List.of("Mining Speed", "Mining Fortune", "Efficient Miner", "Old-School", "Professional", "Mole", "Gem Lover",
			"Blockhead", "Speedy Mineman");

	private TestMenus() {}

	static Screen pages(String title) {
		Minecraft mc = Minecraft.getInstance();
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) {
			if (i < 9 || i >= 45 || i % 9 == 0 || i % 9 == 8) box.setItem(i, pane.copy());
		}
		for (int i = 0; i < 12; i++) box.setItem(10 + i / 7 * 9 + i % 7, new ItemStack(Items.BONE));
		ItemStack next = new ItemStack(Items.ARROW);
		next.set(DataComponents.CUSTOM_NAME, Component.literal("§aNext Page"));
		box.setItem(53, next);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new ContainerScreen(ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal(title));
	}

	static Screen leveling() {
		Minecraft mc = Minecraft.getInstance();
		SimpleContainer box = new SimpleContainer(54);
		ItemStack pane = new ItemStack(Items.STAINED_GLASS_PANE.black());
		pane.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 54; i++) box.setItem(i, pane.copy());
		ItemStack ways = new ItemStack(Items.WRITABLE_BOOK);
		ways.set(DataComponents.CUSTOM_NAME, Component.literal("§aWays to Level Up"));
		box.setItem(16, ways);
		ItemStack close = new ItemStack(Items.BARRIER);
		close.set(DataComponents.CUSTOM_NAME, Component.literal("§cClose"));
		box.setItem(49, close);
		return new ContainerScreen(ChestMenu.sixRows(1, mc.player.getInventory(), box),
				mc.player.getInventory(), Component.literal("SkyBlock Leveling"));
	}

	static Screen hotm(int top) {
		SimpleContainer box = new SimpleContainer(54);
		for (int i = 0; i < 54; i++) box.setItem(i, named(Items.STAINED_GLASS_PANE.black(), " "));
		for (int row = 0; row < 5; row++) {
			int tier = top - row;
			box.setItem(row * 9, named(Items.STAINED_GLASS_PANE.lime(), "§aTier " + tier));
			for (int column = 1; column < 9; column++) {
				HotmTree.Perk perk = HotmTree.defaults().at(tier, column + 1);
				if (perk != null) box.setItem(row * 9 + column, hotmPerk(perk));
			}
		}
		if (top == 10) box.setItem(53, named(Items.ARROW, "§aScroll Down"));
		else box.setItem(8, named(Items.ARROW, "§aScroll Up"));
		ItemStack slot = named(Items.CHEST, "§aHeart of the Mountain Slot");
		slot.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("§7Current: §acrystaline"))));
		box.setItem(47, slot);
		box.setItem(49, named(Items.BARRIER, "§cClose"));
		Inventory inventory = Minecraft.getInstance().player.getInventory();
		return new ContainerScreen(ChestMenu.sixRows(1, inventory, box), inventory, Component.literal("Heart of the Mountain"));
	}

	private static ItemStack hotmPerk(HotmTree.Perk perk) {
		int level = Surveyor.HOTM_PLANS.plan().now().level(perk);
		ItemStack stack = named(level == 0 ? Items.COAL : Items.EMERALD, "§e" + perk.name());
		String first = perk.max() == 1 ? "§7Gives something." : "§7Level " + Math.max(1, level) + "§8/" + perk.max();
		stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(first), Component.literal(level == 0 ? "§7Cost" : "§a§lENABLED"))));
		return stack;
	}

	private static ItemStack named(Item item, String name) {
		ItemStack stack = new ItemStack(item);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	static void feed(String name, boolean shaft, String levels, List<String> off, long at) {
		Map<String, Integer> have = new HashMap<>();
		for (String part : levels.split(",\\s+")) have.put(part.substring(0, part.indexOf('=')), Integer.parseInt(part.substring(part.indexOf('=') + 1)));
		HotmTree table = HotmTree.defaults();
		Map<String, Gear.Perk> perks = new LinkedHashMap<>();
		Map<String, Gear.Perk> singles = new LinkedHashMap<>();
		for (HotmTree.Perk p : table.perks()) {
			Gear.Perk seen = new Gear.Perk(at, have.getOrDefault(p.name(), 0), p.max(), !off.contains(p.name()), 0);
			(p.max() == 1 ? singles : perks).put(p.name(), seen);
		}
		long tokens = 25 - table.spent(have).getOrDefault(HotmTree.TOKEN, 0L);
		GearTrees.Bar bar = new GearTrees.Bar(at, Map.of("token", tokens, "mithril", 12_342_571L, "gemstone", 22_264_887L, "glacite", 50_301_802L), table.spent(have));
		Surveyor.PROGRESSION.gear().tree(name, shaft, perks, singles, bar, true, true, at);
	}
}
