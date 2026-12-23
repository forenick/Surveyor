package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.progression.HotmPlan;
import dev.skysurveyor.progression.HotmPlan.Changes;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.progression.HotmText;
import dev.skysurveyor.progression.HotmTree.Kind;
import dev.skysurveyor.progression.HotmTree.Perk;
import dev.skysurveyor.progression.HotmWorth;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.LiveHotmPlans.View;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.progression.HotmTree.TIERS;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;

final class HotmPlanPanel {
	private static final int HALF = 5;
	private static final int COLUMNS = 9;
	private static final int GAME_HEIGHT = 222;
	private static final int GAP = 4;
	private static final int PAD = 5;
	private static final int LINE = 11;
	private static final int SIDE_WIDE = 170;
	private static final int RULE = 0x1CFFFFFF;
	private static final int ADDED = 0x55FFFF55;
	private static final int REMOVED = 0x66FF5555;
	private static final String TITLE = "Heart of the Mountain";
	private static final String BEST = "Best tree";
	private static final String UP = "Scroll Up";
	private static final String DOWN = "Scroll Down";

	private final LiveHotmPlans plans;
	private final Supplier<ButtonComponent> open;
	private final HotmSavesPopup saves;
	private final Map<UIComponent, String> rows = new HashMap<>();
	private Page page;
	private FlowLayout side;
	private KeptScroll scroll;
	private HotmChest chest;
	private int sideWidth;
	private int screenHeight;
	private int tiers = TIERS;
	private int top = HALF;
	private int shown;
	private HotmPlan asked;

	HotmPlanPanel(LiveHotmPlans plans, Supplier<ButtonComponent> open, Dropdown.Open dropdown) {
		this.plans = plans;
		this.open = open;
		saves = new HotmSavesPopup(plans, dropdown);
	}

	static List<String> help() {
		return List.of("§fClick §7one level", "§fShift + click §710 levels", "§fCtrl + click §7to its max", "§fRight-click §7one level off",
				"§fShift + right-click §7takes it out", "§fBest tree §7the most coins for your powder");
	}

	void build(FlowLayout content, int width, int height) {
		screenHeight = height;
		sideWidth = Math.min(SIDE_WIDE, (width - HotmChest.WIDTH) / 2 - GAP - ScreenParts.PADDING);
		page = new Page((width - HotmChest.WIDTH) / 2 - ScreenParts.PADDING);
		scroll = null;
		asked = null;
		plans.refresh();
		fill();
		content.child(page);
	}

	void poll() {
		plans.refresh();
		if (page != null && plans.version() != shown) fill();
		saves.poll();
	}

	boolean enter() {
		return saves.enter();
	}

	private void fill() {
		shown = plans.version();
		double offset = scroll == null ? 0 : scroll.offset();
		rows.clear();
		if (plans.plan() == null) {
			chest = null;
			scroll = null;
			page.clearChildren();
			page.child(openRow());
			return;
		}
		if (chest == null || chest.parent() != page) {
			page.clearChildren();
			chest = new HotmChest(TITLE);
			side = UIContainers.verticalFlow(Sizing.fixed(sideWidth), Sizing.fixed(0));
			side.surface(PANEL);
			side.padding(Insets.of(PAD, PAD, PAD, PAD - KeptScroll.GUTTER));
			side.gap(GAP);
			page.child(side);
			page.child(chest);
		}
		slots();
		side.clearChildren();
		View view = plans.view();
		if (view == null) return;
		scroll = new KeptScroll(Sizing.fill(100), Sizing.expand(), side(view));
		scroll.offset(offset);
		side.child(scroll);
		side.child(buttons(!view.changes().done()));
	}

	private FlowLayout buttons(boolean planned) {
		ButtonComponent trees = PackButton.sized(HotmSavesPopup.TITLE, 8, b -> Guard.run("hotm saved trees", () -> saves.toggle(b, side.x(), sideWidth)));
		boolean beside = Minecraft.getInstance().font.width(BEST + HotmSavesPopup.TITLE) + 16 + GAP <= sideWidth - 2 * PAD;
		FlowLayout fill = beside ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content()) : UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		fill.gap(GAP);
		ButtonComponent best = best();
		best.horizontalSizing(beside ? Sizing.expand() : Sizing.fill(100));
		if (!beside) trees.horizontalSizing(Sizing.fill(100));
		fill.child(best);
		fill.child(trees);
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		out.gap(GAP);
		out.padding(Insets.right(KeptScroll.GUTTER));
		if (planned) {
			ButtonComponent show = PackButton.sized((plans.shows() ? "§e" : "§f") + "Show in menu", 8,
					b -> Guard.run("hotm plan show", () -> plans.show(!plans.shows())));
			show.horizontalSizing(Sizing.fill(100));
			out.child(show);
		}
		out.child(fill);
		return out;
	}

	private ButtonComponent best() {
		boolean sure = asked == plans.plan();
		ButtonComponent out = PackButton.sized(sure ? "§cReplace?" : BEST, 8, b -> Guard.run("hotm best tree", () -> {
			if (sure || !plans.unsaved()) plans.best();
			else asked = plans.plan();
			fill();
		}));
		out.active(plans.hasBetter());
		return out;
	}

	private FlowLayout openRow() {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.surface(PANEL);
		row.padding(Insets.of(PAD));
		row.gap(GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(UIComponents.item(new ItemStack(Items.EMERALD)));
		LabelComponent name = label("§f" + TITLE);
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(open.get());
		return row;
	}

	private void slots() {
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
							fill();
						}));
				// stand-ins, real heads' skins unknown
				case 4 -> new HotmChest.Slot(tiers, column, Items.AMETHYST_BLOCK, null, 0, null, () -> HotmText.left(plan, view(plan).changes()), null);
				case 7 -> new HotmChest.Slot(tiers, column, Items.TNT, null, 0, null, () -> List.of("§cStart over", "§7Puts your own tree back."),
						left(() -> {
							plans.startOver();
							fill();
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
		if (plans.version() != shown) fill();
	}

	private View view(HotmPlan plan) {
		View view = plans.view();
		return view != null && view.plan() == plan ? view : View.of(plans.tree(), plan, HotmWorth.NONE);
	}

	private FlowLayout side(View view) {
		Font font = Minecraft.getInstance().font;
		HotmPlan plan = view.plan();
		Changes changes = view.changes();
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		out.padding(Insets.right(KeptScroll.GUTTER));
		int room = sideWidth - 2 * PAD;
		out.child(line("§7Tree", "§a" + ProgressionText.tree(view.tree()), room, font));
		out.child(line("§7Tokens", (plan.tokens() > plan.now().tokens() ? "§c" : "§f") + plan.tokens() + " / " + plan.now().tokens(), room, font));
		if (changes.done()) return out;
		if (view.worth().adds() != null) out.child(line("§7Adds / h", HotmText.gain(view.worth().adds()), room, font));
		if (changes.reset()) out.child(line("§cNeeds a reset", "", room, font));
		powders(out, changes, room, font);
		out.child(heading(changes.reset() ? "§7Taken out" : "§7Order"));
		if (changes.reset()) {
			for (Step s : changes.takenOut()) out.child(row(s.perk(), "§c", s.to() == 0 ? "" : "§f" + s.from() + " §7to §f" + s.to(), room, font));
			return out;
		}
		Step next = plans.next();
		for (Step s : changes.order()) {
			out.child(row(s.perk(), s == next ? "§e" : "§f", s.unlock() ? "§71 token" : ProgressionText.powder(s.perk().powder(), s.cost()), room, font));
		}
		return out;
	}

	private static void powders(FlowLayout out, Changes changes, int room, Font font) {
		List<String> kinds = HotmText.POWDERS.stream().filter(k -> changes.needs().getOrDefault(k, 0L) > 0).toList();
		if (kinds.isEmpty()) return;
		List<String> needs = new ArrayList<>(List.of("§7Needs"));
		List<String> have = new ArrayList<>(List.of("§7You have"));
		for (String k : kinds) {
			long need = changes.needs().get(k);
			long has = changes.have().getOrDefault(k, 0L);
			needs.add(ProgressionText.powder(k, need));
			have.add((has < need ? "§c" : "§f") + ScreenParts.strip(ProgressionText.powder(k, has)));
		}
		FlowLayout rule = rule(Sizing.fill(100));
		rule.margins(Insets.vertical(3));
		out.child(rule);
		int needsWide = needs.stream().mapToInt(font::width).max().orElse(0);
		int haveWide = have.stream().mapToInt(font::width).max().orElse(0) + GAP;
		for (int i = 0; i < needs.size(); i++) {
			String name = i == 0 ? "Powder" : ProgressionText.powderName(kinds.get(i - 1)).replace(" Powder", "");
			FlowLayout line = line("§7" + name, needs.get(i), room - haveWide, font);
			LabelComponent has = label(have.get(i));
			has.horizontalSizing(Sizing.fixed(haveWide));
			has.horizontalTextAlignment(HorizontalAlignment.RIGHT);
			line.child(has);
			out.child(line);
		}
	}

	private static FlowLayout rule(Sizing width) {
		FlowLayout rule = UIContainers.horizontalFlow(width, Sizing.fixed(1));
		rule.surface((graphics, c) -> graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + 1, RULE));
		return rule;
	}

	private static FlowLayout heading(String text) {
		FlowLayout out = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(LINE));
		out.margins(Insets.top(GAP));
		out.gap(GAP);
		out.verticalAlignment(VerticalAlignment.CENTER);
		out.child(label(text));
		out.child(rule(Sizing.expand()));
		return out;
	}

	private static FlowLayout line(String name, String value, int room, Font font) {
		return line(UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(LINE)), name, value, room, font);
	}

	private static FlowLayout line(FlowLayout out, String name, String value, int room, Font font) {
		out.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent left = label(ScreenParts.clip(font, name, room - font.width(value) - GAP));
		left.horizontalSizing(Sizing.expand());
		out.child(left);
		out.child(label(value));
		return out;
	}

	private FlowLayout row(Perk perk, String colour, String value, int room, Font font) {
		FlowLayout out = new HoverFlow(Sizing.fill(100), Sizing.fixed(LINE), HoverFlow.ROW);
		out.cursorStyle(CursorStyle.POINTER);
		rows.put(out, perk.name());
		return line(out, colour + perk.name(), value, room, font);
	}

	private String lit(int mouseX, int mouseY) {
		if (scroll == null || !scroll.isInBoundingBox(mouseX, mouseY)) return null;
		String name = ScreenParts.pick(rows, mouseX, mouseY, c -> true);
		if (name == null || tiers == TIERS) return name;
		int tier = plans.plan().table().perk(name).tier();
		return tier > top ? UP : tier <= top - HALF ? DOWN : name;
	}

	private final class Page extends FlowLayout {
		private final int left;

		Page(int left) {
			super(Sizing.fill(100), Sizing.expand(), Algorithm.VERTICAL);
			this.left = left;
		}

		@Override
		public void layout(Size space) {
			if (chest != null) place();
			super.layout(space);
		}

		private void place() {
			int fits = height >= GAME_HEIGHT ? TIERS : HALF;
			if (fits != tiers) {
				tiers = fits;
				slots();
			}
			int high = HotmChest.height(tiers + 1);
			int above = screenHeight - ScreenParts.PADDING - height;
			// the chest sits where the game opens the real menu, GAME_HEIGHT is its six row chest with the inventory
			int y = Math.max(0, Math.min((screenHeight - GAME_HEIGHT) / 2 - above, height - high));
			chest.verticalSizing(Sizing.fixed(high));
			chest.positioning(Positioning.absolute(left, y));
			side.verticalSizing(Sizing.fixed(high));
			side.positioning(Positioning.absolute(left - GAP - sideWidth, y));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			if (chest != null) chest.light(lit(mouseX, mouseY));
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
		}
	}
}
