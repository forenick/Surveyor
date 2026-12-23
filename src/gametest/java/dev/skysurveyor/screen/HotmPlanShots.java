package dev.skysurveyor.screen;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.base.BaseOwoScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.OwoUIAdapter;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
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
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.util.DataFolder;

public class HotmPlanShots implements FabricClientGameTest {
	public static final long AT = 4_102_444_900_000L;
	public static final String TUNNEL = """
			Mining Speed=1, Mining Speed Boost=1, Precision Mining=1, Mining Fortune=1, Efficient Miner=1, Sky Mall=1, Old-School=1, Professional=1, Mole=1,
			Gem Lover=1, Daily Grind=1, Core of the Mountain=10, Blockhead=1, Speedy Mineman=41, Fortunate Mineman=50, No Stone Unturned=50, Warm Heart=50,
			Surveyor=20, Mineshaft Mayhem=1, Metal Head=20, Eager Adventurer=100, Crystalline=50, Gifts from the Departed=100, Mining Master=10,
			Dead Man's Chest=50, Vanguard Seeker=50""";
	public static final String SHAFT = """
			Mining Speed=50, Mining Speed Boost=1, Precision Mining=1, Mining Fortune=50, Efficient Miner=100, Sky Mall=1, Old-School=20, Professional=140,
			Mole=200, Gem Lover=20, Seasoned Mineman=100, Front Loaded=1, Core of the Mountain=10, Keep It Cool=1, Speedy Mineman=50, Powder Buff=50,
			Fortunate Mineman=50, Miner's Blessing=1, No Stone Unturned=50, Strong Arm=100, Steady Hand=100, Warm Heart=50, Surveyor=20, Rags to Riches=50,
			Eager Adventurer=100, Mining Master=10""";
	public static final List<String> MAXED = List.of("Mining Speed", "Mining Fortune", "Efficient Miner", "Old-School", "Professional", "Mole", "Gem Lover",
			"Blockhead", "Speedy Mineman");

	private final LiveHotmPlans plans = Surveyor.HOTM_PLANS;

	@Override
	public void runTest(ClientGameTestContext context) {
		String only = System.getProperty("skysurveyor.shots", "");
		if (List.of("fresh", "badges", "pity", "calc", "picked", "sessions", "howto").stream().anyMatch(p -> Boolean.getBoolean("skysurveyor." + p))
				|| System.getProperty("skysurveyor.report") != null || !only.isBlank() && !Arrays.asList(only.split(",")).contains("progression")) {
			return;
		}
		String scales = System.getProperty("skysurveyor.scales", "");
		context.getInput().resizeWindow(1920, 1080);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			for (int scale : new int[] {2, 3, 4}) {
				if (scales.isBlank() || scales.contains("" + scale)) shots(context, scale);
			}
			context.setScreen(() -> null);
		}
	}

	private void shots(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		context.setScreen(JournalScreen::onProgression);
		for (int i = 0; i < 60 && !context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.state() == ProgressionRows.State.READY); i++) context.waitTicks(5);
		if (context.computeOnClient(mc -> plans.tree() == null)) shot(context, "hotm-open-scale" + scale);
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(10, 0, AT);
			feed("HOTM 1", true, SHAFT, List.of("Keep It Cool"), AT);
			feed("crystaline", false, TUNNEL, List.of(), AT + 1);
			// unmarks nothing, it only tells the planner that the gear changed
			Surveyor.PROGRESSION.unmark("none");
		});
		context.waitTicks(20);
		context.runOnClient(mc -> {
			if (!plans.tree().equals("crystaline")) plans.swap();
			plans.startOver();
		});
		park(context);
		shot(context, "hotm-real-scale" + scale);
		check(context.computeOnClient(mc -> plans.view().changes().done()), "untouched plan has changes");
		hover(context, "Speedy Mineman");
		shot(context, "hotm-next-level-scale" + scale);

		context.runOnClient(mc -> {
			for (String name : MAXED) plans.change(plans.plan().up(HotmTree.defaults().perk(name), 1_000));
		});
		park(context);
		shot(context, "hotm-plan-scale" + scale);
		System.out.println("[hotm] adds " + context.computeOnClient(mc -> plans.view().worth().adds()) + " order "
				+ context.computeOnClient(mc -> plans.view().changes().order().stream().map(s -> s.perk().name()).toList()));
		hover(context, scale == 4 ? "Professional" : "Speedy Mineman");
		shot(context, "hotm-planned-perk-scale" + scale);
		hoverSlot(context, 4, scale == 4 ? 5 : 10);
		shot(context, "hotm-powder-left-scale" + scale);
		row(context, "Mining Speed");
		shot(context, "hotm-row-scale" + scale);
		UIComponent help = context.computeOnClient(mc -> {
			UIComponent button = find(root(mc), c -> c instanceof ButtonComponent b && b.getMessage().getString().equals(PageBar.HELP));
			UIComponent card = PageBar.helpCard(mc.font, HotmPlanPanel.help(), Dropdown.Anchor.of(button), mc.gui.screen().height);
			root(mc).child(card);
			return card;
		});
		shot(context, "hotm-help-scale" + scale);
		context.runOnClient(mc -> root(mc).removeChild(help));

		clicks(context, scale);
		if (scale == 4) {
			hoverSlot(context, 8, 0);
			context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			context.waitTicks(3);
		}
		int dug = context.computeOnClient(mc -> plans.plan().levels().size());
		press(context, "Surveyor", InputConstants.MOUSE_BUTTON_RIGHT, InputConstants.MOD_SHIFT);
		check(context.computeOnClient(mc -> plans.plan().levels().size()) < dug - 1, "what hung on Surveyor stayed");
		park(context);
		shot(context, "hotm-reset-scale" + scale);
		hover(context, "Surveyor");
		shot(context, "hotm-taken-out-scale" + scale);

		context.waitTicks(20);
		Path file = context.computeOnClient(mc -> DataFolder.in(mc.gameDirectory.toPath()).resolve("hotm-plans.json"));
		try {
			String saved = Files.readString(file);
			check(saved.contains("crystaline") && !saved.contains("\"Surveyor\""), "saved plan is off: " + saved);
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		saves(context, scale);
		outline(context, scale);
		context.runOnClient(mc -> plans.swap());
		park(context);
		shot(context, "hotm-other-tree-scale" + scale);
		hover(context, "Rags to Riches");
		shot(context, "hotm-maxed-scale" + scale);
		context.runOnClient(mc -> plans.swap());
		context.waitTicks(20);
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(7, 8, AT);
			Surveyor.PROGRESSION.unmark("none");
		});
		hover(context, "Rags to Riches");
		shot(context, "hotm-tier-7-scale" + scale);
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(10, 0, AT + 2);
			feed("crystaline", false, "Core of the Mountain=10", List.of(), AT + 2);
			Surveyor.PROGRESSION.unmark("none");
		});
		context.waitTicks(20);
		context.runOnClient(mc -> plans.startOver());
		park(context);
		shot(context, "hotm-cleared-scale" + scale);
		check(context.computeOnClient(mc -> plans.plan() != null && plans.plan().levels().size() == 1), "cleared tree has no page");
		text(context, "Best tree", 4);
		context.waitTicks(20);
		park(context);
		shot(context, "hotm-best-scale" + scale);
		check(context.computeOnClient(mc -> plans.plan().tokens() == 25 && !plans.hasBetter()), "Best tree filled in the wrong tree");
		press(context, "Mole", InputConstants.MOUSE_BUTTON_RIGHT, 0);
		text(context, "Best tree", 4);
		park(context);
		shot(context, "hotm-best-replace-scale" + scale);
		check(context.computeOnClient(mc -> plans.hasBetter()), "Best tree replaced the plan without asking");
		text(context, "Replace?", 4);
		check(context.computeOnClient(mc -> !plans.hasBetter()), "Best tree didn't come back");
	}

	private void saves(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> plans.startOver());
		context.waitTicks(3);
		text(context, "Saved trees", 4);
		shot(context, "hotm-no-saves-scale" + scale);
		name(context, "Shaft gems");
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(3);
		check(context.computeOnClient(mc -> plans.saved().containsKey("Shaft gems")), "Enter saved nothing");
		context.runOnClient(mc -> plans.change(plans.plan().up(HotmTree.defaults().perk("Mole"), 1_000)));
		context.waitTicks(3);
		name(context, "Powder with a very long tree name");
		text(context, "Save", 4);
		check(context.computeOnClient(mc -> plans.saved().size() == 2 && !plans.unsaved()), "Save button saved nothing");
		name(context, "Shaft gems");
		park(context);
		shot(context, "hotm-saves-scale" + scale);
		context.runOnClient(mc -> plans.change(plans.plan().up(HotmTree.defaults().perk("Gem Lover"), 1_000)));
		text(context, "Shaft gems", 4);
		park(context);
		shot(context, "hotm-saves-replace-scale" + scale);
		check(context.computeOnClient(mc -> plans.unsaved()), "the plan went without asking");
		text(context, "Replace your plan?", 4);
		check(context.computeOnClient(mc -> plans.plan().levels().equals(plans.plan().now().levels())), "saved tree not loaded");
		text(context, "Saved trees", 4);
		text(context, "x", 1);
		text(context, "x", 1);
		check(context.computeOnClient(mc -> List.copyOf(plans.saved().keySet()).equals(List.of("Powder with a very long tree nam"))), "x deleted the wrong tree");
		context.runOnClient(mc -> root(mc).focusHandler().focus(null, null));
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		context.runOnClient(mc -> plans.saved().keySet().stream().toList().forEach(plans::deleteTree));
	}

	private void name(ClientGameTestContext context, String name) {
		context.runOnClient(mc -> {
			UIComponent box = find(root(mc), c -> c instanceof TextBoxComponent);
			root(mc).focusHandler().focus(box, UIComponent.FocusSource.KEYBOARD_CYCLE);
			((TextBoxComponent) box).text(name);
		});
		context.waitTicks(3);
	}

	private void text(ClientGameTestContext context, String text, int into) {
		double[] at = context.computeOnClient(mc -> {
			UIComponent c = find(root(mc), x -> x instanceof LabelComponent l && ScreenParts.strip(l.text().getString()).equals(text)
					|| x instanceof ButtonComponent b && ScreenParts.strip(b.getMessage().getString()).equals(text));
			check(c != null, "no " + text);
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(c.x() + into) * scale, (c.y() + 4) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);
	}

	private void outline(ClientGameTestContext context, int scale) {
		menu(context, 5, "hotm-menu-reset-scale" + scale);
		context.runOnClient(mc -> {
			plans.startOver();
			plans.change(plans.plan().up(HotmTree.defaults().perk("Professional"), 5));
		});
		menu(context, 5, "hotm-menu-perk-scale" + scale);
		menu(context, 10, "hotm-menu-arrow-scale" + scale);
		context.runOnClient(mc -> plans.show(false));
		menu(context, 5, "hotm-menu-off-scale" + scale);
		context.runOnClient(mc -> plans.show(true));
		context.setScreen(JournalScreen::onProgression);
		context.waitTicks(5);
	}

	private void menu(ClientGameTestContext context, int top, String shot) {
		context.setScreen(() -> fakeMenu(top));
		context.waitTicks(20);
		context.getInput().setCursorPos(2, 2);
		context.waitTicks(2);
		context.takeScreenshot(shot);
	}

	public static Screen fakeMenu(int top) {
		SimpleContainer box = new SimpleContainer(54);
		for (int i = 0; i < 54; i++) box.setItem(i, named(Items.STAINED_GLASS_PANE.black(), " "));
		for (int row = 0; row < 5; row++) {
			int tier = top - row;
			box.setItem(row * 9, named(Items.STAINED_GLASS_PANE.lime(), "§aTier " + tier));
			for (int column = 1; column < 9; column++) {
				HotmTree.Perk perk = HotmTree.defaults().at(tier, column + 1);
				if (perk != null) box.setItem(row * 9 + column, perk(perk));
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

	private static ItemStack perk(HotmTree.Perk perk) {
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

	private void clicks(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> plans.startOver());
		press(context, "Professional", InputConstants.MOUSE_BUTTON_LEFT, 0);
		level(context, "Professional", 2);
		press(context, "Professional", InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_SHIFT);
		level(context, "Professional", 12);
		press(context, "Professional", InputConstants.MOUSE_BUTTON_RIGHT, 0);
		level(context, "Professional", 11);
		park(context);
		shot(context, "hotm-half-planned-scale" + scale);
		press(context, "Professional", InputConstants.MOUSE_BUTTON_LEFT, InputConstants.MOD_CONTROL);
		level(context, "Professional", 140);
	}

	private void level(ClientGameTestContext context, String perk, int level) {
		int is = context.computeOnClient(mc -> plans.plan().level(plans.plan().table().perk(perk)));
		check(is == level, perk + " is " + is + ", not " + level);
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
	}

	public static void feed(String name, boolean shaft, String levels, List<String> off, long at) {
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

	private void openPlan(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			if (chest(root(mc)) != null) return;
			UIComponent view = find(root(mc), c -> c instanceof ButtonComponent b && ScreenParts.strip(b.getMessage().getString()).equals("HOTM plan"));
			((ButtonComponent) view).onPress(new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
		});
	}

	private void shot(ClientGameTestContext context, String name) {
		context.waitTicks(10);
		openPlan(context);
		context.waitTicks(2);
		context.takeScreenshot(name);
	}

	private void hover(ClientGameTestContext context, String perk) {
		int[] at = context.computeOnClient(mc -> {
			HotmTree.Perk p = plans.plan().table().perk(perk);
			boolean all = chest(root(mc)).height() > 200;
			return new int[] {p.column() - 1, all ? 10 - p.tier() : p.tier() > 5 ? 10 - p.tier() : 5 - p.tier()};
		});
		hoverSlot(context, at[0], at[1]);
	}

	private void hoverSlot(ClientGameTestContext context, int column, int row) {
		openPlan(context);
		context.waitTicks(2);
		double[] at = context.computeOnClient(mc -> {
			UIComponent chest = chest(root(mc));
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(chest.x() + 16 + column * 18) * scale, (chest.y() + 26 + row * 18) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
	}

	private void press(ClientGameTestContext context, String perk, int button, int modifiers) {
		hover(context, perk);
		context.runOnClient(mc -> {
			UIComponent chest = chest(root(mc));
			int scale = mc.getWindow().getGuiScale();
			double x = mc.mouseHandler.xpos() / scale - chest.x();
			double y = mc.mouseHandler.ypos() / scale - chest.y();
			chest.onMouseDown(new MouseButtonEvent(x, y, new MouseButtonInfo(button, modifiers)), false);
		});
		context.waitTicks(3);
	}

	private void row(ClientGameTestContext context, String perk) {
		double[] at = context.computeOnClient(mc -> {
			UIComponent row = find(root(mc), c -> c instanceof LabelComponent l && ScreenParts.strip(l.text().getString()).equals(perk));
			int scale = mc.getWindow().getGuiScale();
			return new double[] {(row.x() + 10) * scale, (row.y() + 5) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
	}

	private static void park(ClientGameTestContext context) {
		context.getInput().setCursorPos(0, 0);
	}

	private static UIComponent chest(ParentUIComponent in) {
		return find(in, c -> c instanceof HotmChest);
	}

	private static UIComponent find(ParentUIComponent in, Predicate<UIComponent> what) {
		for (UIComponent c : in.children()) {
			UIComponent found = what.test(c) ? c : c instanceof ParentUIComponent p ? find(p, what) : null;
			if (found != null) return found;
		}
		return null;
	}

	private static FlowLayout root(Minecraft mc) {
		try {
			Field field = BaseOwoScreen.class.getDeclaredField("uiAdapter");
			field.setAccessible(true);
			return (FlowLayout) ((OwoUIAdapter<?>) field.get(mc.gui.screen())).rootComponent;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
