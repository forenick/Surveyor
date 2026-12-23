package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.screen.ListTable.Column;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;

// the lists of the Upgrades page
final class UpgradeList {
	interface Host {
		void pick(String id, int tier);

		void pickOwned(String name);

		void have(Plain p);

		void have(Row r);

		void sort(String list, String column);
	}

	private static final int ROW = 24;
	private static final int NAME = 100;
	private static final int TIP = 200;
	private static final int SECTION_TOP = 6;
	private static final int SECTION_UNDER = 3;
	private static final int ICON_GAP = 2;

	// also goes when the name needs its room
	private record Line(String icon, String iconName, String title, String also, String mark, BiFunction<Integer, Font, String> stats, String why, List<String> cells, boolean lit,
			Runnable click, Runnable have) {
	}

	private record Part(String title, List<Line> lines) {
	}

	private final Metrics look;
	private final Font font;
	private final ItemIcons icons;
	private final UpgradeSorts sorts;
	private final Host host;
	private final int room;
	private final String goal;
	private final Picked picked;

	UpgradeList(Metrics look, Font font, ItemIcons icons, UpgradeSorts sorts, Host host, int room, String goal, Picked picked) {
		this.look = look;
		this.font = font;
		this.icons = icons;
		this.sorts = sorts;
		this.host = host;
		this.room = room;
		this.goal = goal;
		this.picked = picked;
	}

	FlowLayout uses(FlowLayout into, ProgressionList.Result result) {
		List<Column> columns = List.of(name("Consumable"), number("price", "Cost / h", 0), number("adds", "Adds / h", 2), number("net", "Net / h", 0), number("lasts", "Lasts", 1));
		List<Line> lines = new ArrayList<>();
		for (UseRow u : sorts.uses(result)) {
			lines.add(new Line(u.icon(), u.iconName(), "§f" + u.name(), "", u.running() ? " " + ProgressionText.GAIN + "Active" : "",
					(width, f) -> ProgressionCells.statLine(u.valued(), width, f), null, List.of(ProgressionCells.costText(u), ProgressionText.gain(u.valued().gain()),
							ProgressionText.gain(u.net()), ProgressionText.lasts(u.use().minutes())), u == picked, () -> host.pick(u.id(), -1), null));
		}
		return table(into, columns, List.of(new Part(null, lines)), UpgradeSorts.USES);
	}

	FlowLayout perks(FlowLayout into, ProgressionList.Result result) {
		List<Column> columns = List.of(name("Perk"), number("price", "Powder", 0), number("adds", "Adds / h", 0), number("per", "Per 1M powder", 1));
		Map<String, List<PerkRow>> groups = sorts.perkGroups(result);
		List<Part> parts = new ArrayList<>();
		groups.forEach((powder, perks) -> {
			List<Line> lines = new ArrayList<>();
			for (PerkRow p : perks) {
				String tree = p.tree() == null ? "" : " §7" + ProgressionText.tree(p.tree());
				lines.add(new Line(null, null, "§f" + p.perk().name(), tree, "", (width, f) -> ProgressionCells.statLine(ProgressionCells.perkGives(p), width, f), p.why(),
						List.of(ProgressionText.powder(powder, p.cost()), ProgressionCells.perkAdds(p), ProgressionCells.perkPer(p)), p == picked, () -> host.pick(p.id(), -1), null));
			}
			parts.add(new Part(groups.size() > 1 ? ProgressionText.powderColour(powder) + ProgressionText.powderName(powder) : null, lines));
		});
		return table(into, columns, parts, UpgradeSorts.PERKS);
	}

	FlowLayout stat(FlowLayout into, List<Row> main, Chip on) {
		List<Column> columns = List.of(name("Upgrade"), number("points", on.name(), 1), number("each", "Per point", 0), number("adds", "Adds / h", 0), number("pays", "Pays back", 2));
		List<Line> lines = new ArrayList<>();
		for (StatRow s : sorts.stats(main, on)) {
			lines.add(line(s.row(), List.of(ProgressionText.chipColour(on) + "+" + ProgressionText.points(s.points()),
					s.perPoint() == null ? ProgressionText.NONE : ProgressionText.GOLD + ProgressionText.each(s.perPoint()), ProgressionText.gain(s.gain()),
					ProgressionText.payback(s.row().valued()))));
		}
		return table(into, columns, List.of(new Part(null, lines)), UpgradeSorts.STAT);
	}

	FlowLayout upgrades(FlowLayout into, ProgressionList.Result result, List<Row> main, boolean plan) {
		List<Column> columns = List.of(name("Upgrade"), number("price", "Price", 0), number("adds", "Adds / h", 0), number("pays", "Pays back", 1));
		List<Part> parts = new ArrayList<>();
		parts.add(new Part(null, (plan ? result.plan().stream().map(ProgressionList.PlanStep::row) : main.stream()).map(this::line).toList()));
		if (!plan) {
			if (result.prices()) parts.add(new Part("§7No price", sorts.rows(result.noPrice()).stream().map(this::line).toList()));
			parts.add(new Part("§7Not worth it", sorts.rows(result.notWorth()).stream().map(this::line).toList()));
		}
		FlowLayout titles = table(into, columns, parts, plan ? null : UpgradeSorts.UPGRADES);
		if (plan || result.leftOut().isEmpty()) return titles;
		into.child(section("§7" + ProgressionCells.BLOCKED));
		ListTable table = plainTable("", result.leftOut().stream().map(b -> b.item() == null ? "" : b.item()).toList());
		for (ProgressionList.Blocked b : result.leftOut()) into.child(plain(table, b.row(), b.item() == null ? "" : b.item()));
		return titles;
	}

	private Line line(Row r) {
		return line(r, List.of((r.from() && r.priced() ? "§7from " : "") + ProgressionText.priceText(r.valued().price()), ProgressionCells.adds(r), ProgressionText.payback(r.valued())));
	}

	private Line line(Row r, List<String> cells) {
		String[] title = ProgressionCells.title(r).split(" §7", 2);
		String also = (title[1].isBlank() ? "" : " §7" + title[1]) + (r.unseen() ? "§7, not seen" : "");
		String mark = (Boolean.FALSE.equals(ProgressionCells.hotm(r)) ? " §cHOTM " + r.hotm() : "")
				+ (r.id().equals(goal) ? " " + ProgressionText.GOLD + "Goal" : "");
		return new Line(r.icon(), r.iconName(), title[0], also, mark, (width, f) -> ProgressionCells.statLine(r.valued(), width, f), r.why(), cells, r == picked,
				() -> host.pick(r.id(), r.tier()), r.isBundle() ? null : () -> host.have(r));
	}

	FlowLayout notSeen(FlowLayout into, ProgressionList.Result result, ProgressionMenus menus) {
		List<Plain> all = UpgradeSorts.notSeen(result);
		List<String> from = new ArrayList<>(all.stream().map(p -> "§7" + menus.from(p)).toList());
		if (!result.perksSeen()) from.add("§7" + menus.hotmName());
		ListTable table = plainTable("Read from", from);
		if (!result.perksSeen()) {
			into.child(plain(table, null, ProgressionCells.PERK_ICON, "§fHeart of the Mountain §7" + ProgressionPanel.POWDER, menus.hotmName()));
		}
		for (Plain p : all) into.child(plain(table, p, menus.from(p)));
		return table.titles();
	}

	private ListTable plainTable(String second, List<String> from) {
		int wide = from.stream().mapToInt(font::width).max().orElse(0);
		return new ListTable(look, ListTable.fit(font, look, List.of(name("Upgrade"), new Column("from", second, true, 0, 0)), new int[] {NAME, wide}, room));
	}

	private FlowLayout plain(ListTable table, Plain p, String from) {
		FlowLayout row = plain(table, p.icon(), p.iconName(), "§f" + p.name() + " §7" + p.where(), from);
		if (p == picked) row.surface(Parts.picked(true, true));
		return clicks(row, () -> host.pick(p.id(), -1), () -> host.have(p));
	}

	private FlowLayout plain(ListTable table, String icon, String iconName, String title, String from) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(look.row()), HoverFlow.ROW);
		row.surface(Parts.ROW);
		Column name = name("Upgrade");
		int width = table.width(name) - 2 * look.cellPad() - ItemSprite.SIZE - ListTable.PART_GAP;
		row.child(table.cell(name, icons.sized(icon, iconName, ItemSprite.SIZE), label(ScreenParts.clip(font, title, width))));
		return row.child(table.text(new Column("from", "", true, 0, 0), "§7" + from));
	}

	FlowLayout owned(FlowLayout into, Map<String, List<Plain>> owned, String open) {
		int widest = owned.keySet().stream().mapToInt(font::width).max().orElse(0);
		Column item = new Column("item", "Item", false, 0, 0);
		Column on = new Column("on", "On it", false, 1, 0);
		int icon = ItemSprite.SIZE + ICON_GAP + ListTable.PART_GAP;
		ListTable table = new ListTable(look, ListTable.fit(font, look, List.of(item, on), new int[] {widest + icon, 0}, room));
		int width = table.width(on) - 2 * look.cellPad();
		owned.forEach((name, parts) -> {
			FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(look.row()), HoverFlow.ROW);
			row.surface(name.equals(open) ? Parts.picked(true, true) : Parts.ROW);
			UIComponent picture = icons.sized(parts.getFirst().icon(), parts.getFirst().iconName(), ItemSprite.SIZE);
			picture.margins(Insets.right(ICON_GAP));
			row.child(table.cell(item, picture, label("§f" + name)));
			row.child(table.text(on, "§7" + OwnedNames.line(OwnedNames.of(name, parts), width, font::width)));
			into.child(clicks(row, () -> host.pickOwned(name), OwnedNames.isItem(name, parts) ? () -> host.have(parts.getFirst()) : null));
		});
		return table.titles();
	}

	private static Column name(String title) {
		return new Column("name", title, false, 1, 0);
	}

	private static Column number(String key, String title, int drop) {
		return new Column(key, title, true, 0, drop);
	}

	private FlowLayout table(FlowLayout into, List<Column> columns, List<Part> parts, String list) {
		int[] content = new int[columns.size()];
		content[0] = NAME;
		for (Part part : parts) {
			for (Line line : part.lines()) {
				for (int i = 1; i < content.length; i++) content[i] = Math.max(content[i], font.width(line.cells().get(i - 1)));
			}
		}
		String by = list == null ? null : sorts.of(list).key();
		// the arrow is part of the title, so it needs room too
		for (int i = 1; i < content.length; i++) if (columns.get(i).key().equals(by)) content[i] = Math.max(content[i], font.width("▲ " + columns.get(i).title()));
		ListTable table = new ListTable(look, ListTable.fit(font, look, columns, content, room));
		Map<String, Integer> at = IntStream.range(1, columns.size()).boxed().collect(Collectors.toMap(i -> columns.get(i).key(), i -> i - 1));
		for (Part part : parts) {
			if (part.lines().isEmpty()) continue;
			if (part.title() != null) into.child(section(part.title()));
			for (Line line : part.lines()) into.child(row(table, columns, at, line));
		}
		return titles(table, list);
	}

	private FlowLayout titles(ListTable table, String list) {
		if (list == null) return table.titles();
		String by = sorts.of(list).key();
		String arrow = sorts.of(list).up() ? "▲ " : "▼ ";
		return table.titles(column -> column.key().equals(by) ? "§f" + arrow + column.title() : "§7" + column.title(), (column, cell) -> {
			if (!column.key().equals("name")) ScreenParts.clickable(cell, "upgrades sort", () -> host.sort(list, column.key()));
		});
	}

	private static UIComponent section(String title) {
		FlowLayout section = Parts.section(title);
		section.margins(Insets.of(SECTION_TOP, SECTION_UNDER, 0, 0));
		return section;
	}

	private FlowLayout row(ListTable table, List<Column> columns, Map<String, Integer> at, Line line) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.surface(line.lit() ? Parts.picked(true, true) : Parts.ROW);
		Column name = columns.getFirst();
		int width = table.width(name) - 2 * look.cellPad();
		FlowLayout lines = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		lines.gap(1);
		if (line.iconName() != null) width -= ItemSprite.SIZE + ICON_GAP + ListTable.PART_GAP;
		String title = line.title() + line.also() + line.mark();
		lines.child(label(font.width(title) <= width ? title : ScreenParts.clip(font, line.title(), width - font.width(line.mark())) + line.mark()));
		lines.child(label(line.stats().apply(width, font)));
		if (line.iconName() == null) {
			row.child(table.cell(name, lines));
		} else {
			UIComponent icon = icons.sized(line.icon(), line.iconName(), ItemSprite.SIZE);
			icon.margins(Insets.right(ICON_GAP));
			row.child(table.cell(name, icon, lines));
		}
		for (Column column : columns.subList(1, columns.size())) {
			if (!table.has(column)) continue;
			FlowLayout cell = table.text(column, line.cells().get(at.get(column.key())));
			if (line.why() != null && column.key().equals("adds")) ScreenParts.tip(cell, ScreenParts.wrap(font, TIP, "§7", line.why()));
			row.child(cell);
		}
		return clicks(row, line.click(), line.have());
	}

	// a right-click says you have it, or takes that back
	private static FlowLayout clicks(FlowLayout row, Runnable click, Runnable have) {
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) Guard.run("upgrades pick", click);
			else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && have != null) Guard.run("upgrades have it", have);
			else return false;
			return true;
		});
		return row;
	}
}
