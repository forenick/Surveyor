package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import dev.skysurveyor.progression.HotmPlan;
import dev.skysurveyor.progression.HotmText;
import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.progression.HotmWorth;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.LiveHotmPlans.View;

import static dev.skysurveyor.progression.HotmTree.TIERS;

// the planner's chest: what is in its slots and what a click on one does to the plan
final class HotmBoard {
	static final String TITLE = "Heart of the Mountain";
	// the game's six row chest with the inventory under it, so ours sits where the real menu opens
	static final int GAME_HEIGHT = 222;
	private static final int HALF = 5;
	private static final int COLUMNS = 9;
	private static final int ADDED = 0x55FFFF55;
	private static final int REMOVED = 0x66FF5555;
	private static final String UP = "Scroll Up";
	private static final String DOWN = "Scroll Down";

	private final LiveHotmPlans plans;
	private final Runnable changed;
	private HotmChest chest;
	private int tiers = TIERS;
	private int top = HALF;
	private HotmPlan asked;

	HotmBoard(LiveHotmPlans plans, Runnable changed) {
		this.plans = plans;
		this.changed = changed;
	}

	void on(HotmChest chest) {
		this.chest = chest;
		slots();
	}

	// all ten tiers, or half of them and an arrow. returns the height of the chest
	int fit(int room) {
		int fits = room >= GAME_HEIGHT ? TIERS : HALF;
		if (fits != tiers) {
			tiers = fits;
			slots();
		}
		return HotmChest.height(tiers + 1);
	}

	String bestText() {
		return asked == plans.plan() ? "§cReplace?" : "Best tree";
	}

	// a plan that isn't saved anywhere only goes after a second click
	void best() {
		if (asked == plans.plan() || !plans.unsaved()) plans.best();
		else asked = plans.plan();
	}

	void forget() {
		asked = null;
	}

	// the slot to light up for a perk: itself, or the arrow to it
	String lit(String name) {
		if (name == null || tiers == TIERS) return name;
		int tier = plans.plan().table().perk(name).tier();
		return tier > top ? UP : tier <= top - HALF ? DOWN : name;
	}

	void slots() {
		List<HotmChest.Slot> out = new ArrayList<>();
		HotmPlan plan = plans.plan();
		int first = tiers == TIERS ? TIERS : top;
		for (int row = 0; row < tiers; row++) {
			int tier = first - row;
			boolean open = tier <= plan.now().tier();
			// locked pane colour unconfirmed
			Item pane = open ? Items.STAINED_GLASS_PANE.lime() : Items.STAINED_GLASS_PANE.red();
			out.add(new HotmChest.Slot(row, 0, pane, tier > 1 ? "" + tier : null, 0, null, () -> List.of((open ? "§aTier " : "§cTier ") + tier), null));
			for (int column = 1; column < COLUMNS; column++) {
				Perk perk = plan.table().at(tier, column + 1);
				if (perk != null) out.add(perk(plan, perk, row, column));
				else if (row == 0 && column == COLUMNS - 1 && first < TIERS) out.add(arrow(row, UP, TIERS));
				else out.add(pane(row, column));
			}
		}
		String other = plans.otherTree();
		for (int column = 0; column < COLUMNS; column++) {
			out.add(switch (column) {
				case 2 -> new HotmChest.Slot(tiers, column, Items.CHEST, null, 0, null, () -> HotmText.trees(plans.tree(), other),
						other == null ? null : left(() -> {
							plans.swap();
							changed.run();
						}));
				// stand-ins, real heads' skins unknown
				case 4 -> new HotmChest.Slot(tiers, column, Items.AMETHYST_BLOCK, null, 0, null, () -> HotmText.left(plan, view(plan).changes()), null);
				case 7 -> new HotmChest.Slot(tiers, column, Items.TNT, null, 0, null, () -> List.of("§cStart over", "§7Puts your own tree back."),
						left(() -> {
							plans.startOver();
							changed.run();
						}));
				case COLUMNS - 1 -> tiers < TIERS && first == TIERS ? arrow(tiers, DOWN, HALF) : pane(tiers, column);
				default -> pane(tiers, column);
			});
		}
		chest.slots(out);
	}

	private static HotmChest.Slot pane(int row, int column) {
		return new HotmChest.Slot(row, column, Items.STAINED_GLASS_PANE.black(), null, 0, null, null, null);
	}

	private HotmChest.Slot arrow(int row, String text, int to) {
		return new HotmChest.Slot(row, COLUMNS - 1, Items.ARROW, null, 0, text, () -> List.of("§a" + text), left(() -> {
			top = to;
			slots();
		}));
	}

	private static Consumer<MouseButtonEvent> left(Runnable click) {
		return event -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) click.run();
		};
	}

	private HotmChest.Slot perk(HotmPlan plan, Perk perk, int row, int column) {
		int level = plan.level(perk);
		int now = plan.now().level(perk);
		String count = level == 0 || level == perk.max() || perk.kind() == Kind.CORE ? null : (level == now ? "" : "§e") + level;
		return new HotmChest.Slot(row, column, item(plan, perk, level), count, level > now ? ADDED : level < now ? REMOVED : 0, perk.name(),
				() -> HotmText.perk(plan, view(plan).worth(), perk), event -> click(perk, event));
	}

	private static Item item(HotmPlan plan, Perk perk, int level) {
		if (perk.kind() == Kind.CORE || plan.off(perk)) return Items.REDSTONE_BLOCK;
		if (perk.kind() == Kind.ABILITY) return level == 0 ? Items.COAL_BLOCK : Items.EMERALD_BLOCK;
		return level == 0 ? Items.COAL : level == perk.max() ? Items.DIAMOND : Items.EMERALD;
	}

	private void click(Perk perk, MouseButtonEvent event) {
		HotmPlan plan = plans.plan();
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
			plans.change(plan.up(perk, event.hasControlDownWithQuirk() ? perk.max() : event.hasShiftDown() ? 10 : 1));
		} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			plans.change(plan.down(perk, event.hasShiftDown() ? perk.max() : 1));
		}
		changed.run();
	}

	// until the worker has the numbers of a plan, it has its steps without them
	View view(HotmPlan plan) {
		View view = plans.view();
		return view != null && view.plan() == plan ? view : View.of(plans.tree(), plan, HotmWorth.NONE);
	}
}
