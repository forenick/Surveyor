package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;

// the parts under the answer of the Upgrades page
final class UpgradeDetails {
	private static final int BOX_ROW = 18;
	private static final int PART_ICON = 8;
	private static final int GAP = 6;

	private final Metrics look;
	private final Font font;
	private final ItemIcons icons;
	private final int width;
	private final ProgressionList.Result result;
	private final ProgressionMenus menus;
	private final ProgressionBoxes boxes;

	UpgradeDetails(Metrics look, Font font, ItemIcons icons, int width, ProgressionList.Result result, ProgressionMenus menus, ProgressionBoxes boxes) {
		this.look = look;
		this.font = font;
		this.icons = icons;
		this.width = width;
		this.result = result;
		this.menus = menus;
		this.boxes = boxes;
	}

	List<FlowLayout> of(ProgressionList.Picked pick) {
		return switch (pick) {
			case Row row -> row(row);
			case UseRow use -> use(use);
			case PerkRow perk -> perk(perk);
			case Plain plain -> plain(plain);
			default -> List.of();
		};
	}

	private List<FlowLayout> row(Row row) {
		List<FlowLayout> parts = new ArrayList<>();
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal != null && goal.id().equals(row.id())) parts.add(Parts.part(Parts.section("Goal"), box("Saved already", boxes.saved(goal))));
		yours(parts, row, row.unseen() && !row.isBundle(), !row.isBundle());
		gives(parts, ProgressionText.gives(row.valued()), ProgressionText.extras(row.valued()), false);
		prices(parts, row.parts(), row.name(), null);
		Boolean hotm = ProgressionCells.hotm(row);
		if (!Boolean.TRUE.equals(hotm)) parts.add(Parts.part(Parts.section("Needs"), label((hotm == null ? "§f" : "§c") + "HOTM " + row.hotm())));
		if (row.priced()) coins(parts, row);
		changes(parts, row.changes());
		if (row.sameAs() != null) {
			Row same = result.row(row.sameAs());
			parts.add(text("About the same", "§f", same == null ? row.sameAs() : (same.name() + " " + same.where()).strip()));
		}
		return parts;
	}

	private void yours(List<FlowLayout> parts, UpgradeRow up, boolean unseen, boolean level) {
		FlowLayout yours = Parts.part(Parts.section("You have"));
		if (level && up.upgrade().on().typed() != null) yours.child(box("Level", boxes.level(up.id(), System.currentTimeMillis())));
		if (unseen) yours.child(readFrom(up));
		if (yours.children().size() > 1) parts.add(yours);
	}

	private FlowLayout readFrom(UpgradeRow up) {
		Owned.ReadFrom from = Owned.readFrom(up.upgrade());
		Menu menu = from.menu();
		MenuList.Row row = menu == null ? null : menus.all().stream().filter(r -> r.menu() == menu).findFirst().orElse(null);
		return row == null ? Parts.value(look, "Read from", "§f" + from.text()) : box("Read from", menus.button(row, System.currentTimeMillis()));
	}

	private static FlowLayout box(String name, UIComponent box) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(BOX_ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label("§7" + name));
		row.child(Parts.space());
		return row.child(box);
	}

	// a later step of What to buy is worth its gain only after the ones above it
	private void coins(List<FlowLayout> parts, Row row) {
		FlowLayout coins = Parts.part(Parts.section("Coins / h"), Parts.value(look, "Now", coins(result.now())));
		int step = result.plan().stream().map(PlanStep::row).toList().indexOf(row);
		if (step > 0) {
			coins.child(Parts.value(look, "With the ones above", coins(result.plan().get(step - 1).then())));
			coins.child(Parts.value(look, "With this too", coins(result.plan().get(step).then())));
		} else {
			coins.child(Parts.value(look, "With it", coins(result.now() + row.valued().gain())));
		}
		parts.add(coins);
	}

	private static String coins(double coins) {
		return ProgressionText.GOLD + ProgressionText.price(coins);
	}

	private void gives(List<FlowLayout> parts, List<ProgressionText.Gives> all, List<ProgressionText.Extra> extras, boolean always) {
		List<ProgressionText.Gives> gives = all.stream().filter(g -> g.points() != 0).toList();
		if (gives.isEmpty() && extras.isEmpty()) return;
		FlowLayout part = Parts.part(Parts.section("Gives"));
		for (ProgressionText.Gives g : gives) {
			// the answer already has the gain of the only one
			FlowLayout row = line(ProgressionText.stat(g.stat(), g.points()), always || gives.size() > 1 ? ProgressionText.gain(g.gain()) : "");
			if (g.pointPrice() != null) ScreenParts.tip(row, List.of(ProgressionText.GOLD + ProgressionText.each(g.pointPrice()) + "§7 each"));
			part.child(row);
		}
		for (ProgressionText.Extra x : extras) {
			String name = ProgressionText.stat(x.stat(), x.points());
			part.child(line(name, font.width(name + x.rule()) + GAP <= width ? "§7" + x.rule() : ""));
		}
		parts.add(part);
	}

	private FlowLayout line(String name, String value) {
		return Parts.value(look, label(ScreenParts.clip(font, name, width - font.width(value) - GAP)), value);
	}

	// one part with the upgrade's own name says nothing new
	private void prices(List<FlowLayout> parts, List<ProgressionList.PricePart> all, String name, FlowLayout last) {
		boolean itself = all.size() == 1 && all.getFirst().count() == 1 && all.getFirst().name().equals(name);
		if (last == null && (all.isEmpty() || itself)) return;
		FlowLayout part = Parts.part(Parts.section("Price"));
		for (ProgressionList.PricePart p : all) {
			String value = p.coins() == null ? ProgressionText.NONE : ProgressionText.GOLD + (p.coins() < 0 ? "-" : "") + ProgressionText.price(Math.abs(p.coins()));
			int icon = p.id() == null ? 0 : PART_ICON + ListTable.PART_GAP;
			String text = "§f" + (p.count() == 1 ? "" : ProgressionText.points(p.count()) + " ") + p.name();
			FlowLayout left = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			left.gap(ListTable.PART_GAP);
			left.verticalAlignment(VerticalAlignment.CENTER);
			if (icon > 0) left.child(icons.sized(p.icon(), p.iconName(), PART_ICON));
			left.child(label(ScreenParts.clip(font, text, width - icon - font.width(value) - GAP)));
			part.child(Parts.value(look, left, value));
		}
		if (last != null) part.child(last);
		parts.add(part);
	}

	private void changes(List<FlowLayout> parts, List<ProgressionList.Change> changes) {
		if (changes.isEmpty()) return;
		FlowLayout part = Parts.part(Parts.section("Your numbers"));
		for (ProgressionList.Change c : changes) part.child(Parts.value(look, c.name(), "§f" + c.from() + " to " + c.to()));
		parts.add(part);
	}

	private List<FlowLayout> use(UseRow use) {
		List<FlowLayout> parts = new ArrayList<>();
		gives(parts, ProgressionText.gives(use.valued()), List.of(), true);
		Double price = use.valued().price();
		int makes = use.use().makes();
		boolean brewed = makes > 1 && price != null && !use.parts().isEmpty();
		prices(parts, use.parts(), use.name(), brewed ? Parts.value(look, "Brew of " + makes, ProgressionText.priceText(price * makes)) : null);
		changes(parts, use.changes());
		return parts;
	}

	private List<FlowLayout> perk(PerkRow perk) {
		List<FlowLayout> parts = new ArrayList<>();
		List<ProgressionText.Gives> gives = ProgressionCells.perkGives(perk);
		gives(parts, gives, List.of(), false);
		changes(parts, perk.changes());
		if (perk.max() > perk.next()) {
			String powder = perk.perk().powder();
			parts.add(Parts.part(Parts.section("To " + perk.max()),
					Parts.value(look, "Cost", ProgressionText.powder(powder, perk.toMaxCost()) + " " + ProgressionText.powderName(powder)),
					Parts.value(look, "Adds / h", perk.empty() ? ProgressionText.NONE : ProgressionText.gain(perk.toMax()))));
		}
		return parts;
	}

	private List<FlowLayout> plain(Plain plain) {
		List<FlowLayout> parts = new ArrayList<>();
		ProgressionList.Blocked blocked = result.blocked(plain.id());
		if (blocked != null) {
			String item = blocked.item();
			if (item != null) parts.add(text("Why", "§f", "The list doesn't know your " + item));
			return parts;
		}
		yours(parts, plain, plain.tier() < 0, true);
		return parts;
	}

	private FlowLayout text(String title, String colour, String text) {
		FlowLayout part = Parts.part(Parts.section(title));
		ScreenParts.wrap(font, width, colour, text).forEach(line -> part.child(label(line)));
		return part;
	}

	// a part you set yourself, or one with a level, opens to change it
	List<FlowLayout> owned(String name, List<Plain> all, Consumer<Plain> open, Consumer<Plain> have) {
		List<FlowLayout> parts = new ArrayList<>();
		boolean item = OwnedNames.isItem(name, all);
		if (item) yours(parts, all.getFirst(), false, true);
		List<Plain> on = all.subList(item ? 1 : 0, all.size());
		if (on.isEmpty()) return parts;
		FlowLayout part = Parts.part(Parts.section(item ? "On it" : "You have"));
		List<Plain> seen = on.stream().filter(p -> !changes(p)).toList();
		for (String line : OwnedNames.of("", seen)) part.child(Parts.value(look, label("§f" + ScreenParts.clip(font, line, width)), ""));
		for (Plain p : on) {
			if (!changes(p)) continue;
			FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(look.line()), HoverFlow.ROW);
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.child(label((p.marked() ? "§e" : "§f") + ScreenParts.clip(font, p.name(), width - GAP - font.width(">"))));
			row.child(Parts.space());
			row.child(label("§7>"));
			row.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) Guard.run("upgrades owned part", () -> open.accept(p));
				else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) Guard.run("upgrades have it", () -> have.accept(p));
				else return false;
				return true;
			});
			part.child(row);
		}
		parts.add(part);
		return parts;
	}

	private static boolean changes(Plain p) {
		return p.marked() || p.upgrade().on().typed() != null;
	}
}
