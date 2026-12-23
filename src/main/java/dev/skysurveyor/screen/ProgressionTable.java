package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.ColumnSort;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_GAP;
import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ProgressionCells.ICON;
import static dev.skysurveyor.screen.ProgressionCells.ICON_GAP;
import static dev.skysurveyor.screen.ProgressionCells.LINE;
import static dev.skysurveyor.screen.ProgressionCells.PAD;
import static dev.skysurveyor.screen.ProgressionCells.PERK_ICON;
import static dev.skysurveyor.screen.ProgressionCells.ROW_PAD;
import static dev.skysurveyor.screen.ProgressionCells.adds;
import static dev.skysurveyor.screen.ProgressionCells.cell;
import static dev.skysurveyor.screen.ProgressionCells.costText;
import static dev.skysurveyor.screen.ProgressionCells.hotm;
import static dev.skysurveyor.screen.ProgressionCells.payback;
import static dev.skysurveyor.screen.ProgressionCells.perkAdds;
import static dev.skysurveyor.screen.ProgressionCells.perkGives;
import static dev.skysurveyor.screen.ProgressionCells.perkPer;
import static dev.skysurveyor.screen.ProgressionCells.statLine;
import static dev.skysurveyor.screen.ProgressionCells.then;
import static dev.skysurveyor.screen.ProgressionCells.title;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ProgressionTable {
	private static final int ROW = 22;
	private static final int SMALL_ROW = 18;
	private static final int FOLD = 16;
	private static final int COL_GAP = 12;
	private static final int COL_GAP_NARROW = 8;
	private static final int NAME_WIDE = 170;
	private static final int NAME_MIN = 90;
	private static final int ODD = 0x08FFFFFF;
	private static final int PICKED = 0x1CFFFFFF;
	private static final String DOWN = " ▼";
	private static final String UP = " ▲";
	private static final String NOT_WORTH = "Not worth it";
	private static final String NO_PRICE = "No price";
	private static final String PLAN = "What to buy";
	private static final String ALL = "All upgrades";
	private static final String HOTM = "Heart of the Mountain";
	private static final String UPGRADES = "upgrades";
	private static final String STAT = "stat";
	private static final String USES = "uses";
	private static final String PERKS = "perks";
	private static final Map<String, ColumnSort> FIRST_SORTS = Map.of(UPGRADES, new ColumnSort("pays", true), STAT, new ColumnSort("each", true), USES,
			new ColumnSort("net", false), PERKS, new ColumnSort("per", false));
	private static final Set<String> LOW_FIRST = Set.of("price", "pays", "each");
	private static final Map<String, Function<Row, Double>> ROW_VALUES = Map.of("price", r -> r.valued().price(), "adds", r -> r.valued().gain(), "pays",
			r -> payback(r.valued()));
	private static final Map<String, Function<StatRow, Double>> STAT_VALUES = Map.of("points", StatRow::points, "each", StatRow::perPoint, "adds",
			StatRow::gain, "pays", s -> payback(s.row().valued()));
	private static final Map<String, Function<UseRow, Double>> USE_VALUES = Map.of("price", UseRow::cost, "adds", u -> u.valued().gain(), "net",
			UseRow::net, "lasts", u -> u.use().minutes());
	private static final Map<String, Function<PerkRow, Double>> PERK_VALUES = Map.of("price", PerkRow::cost, "adds",
			p -> p.empty() ? null : p.valued().gain(), "per", p -> p.empty() || p.valued().gain() <= 0 ? null : p.perMillion());

	private record Col(String key, String title, List<String> values, int mock, int width) {
		Col sized(int w) {
			return new Col(key, title, values, mock, w);
		}
	}

	private final ProgressionPanel tab;
	private String goalId;
	private final Map<String, ColumnSort> sorts = new HashMap<>();

	ProgressionTable(ProgressionPanel tab) {
		this.tab = tab;
	}

	List<Row> main(ProgressionList.Result result) {
		return sorted(UPGRADES, result.prices() ? result.list() : result.noPrice(), ROW_VALUES);
	}

	static List<Plain> notSeen(ProgressionList.Result result) {
		List<Plain> out = new ArrayList<>(result.notSeen());
		out.sort(Comparator.comparingInt(p -> {
			Menu menu = Owned.readFrom(p.upgrade()).menu();
			return menu == null ? Menu.values().length : menu.ordinal();
		}));
		return out;
	}

	FlowLayout list(ProgressionList.Result result, ProgressionPanel.View v, Chip on, List<Row> main, int width, Picked pick, Font font, String goal, boolean plan) {
		goalId = goal;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width - 2 * PAD;
		int room = inner - KeptScroll.GUTTER;
		panel.child(tab.views(result, v, inner, font));
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		int index = 0;
		switch (v) {
			case USES -> {
				List<UseRow> uses = uses(result);
				List<Col> cols = fit(arrow(useCols(uses), USES), room, font);
				int nameRoom = nameRoom(cols, room);
				panel.child(header(cols, nameRoom, "Consumable", USES));
				for (UseRow u : uses) rows.child(useRow(u, cols, nameRoom, index++, u == pick, font));
			}
			case POWDER -> {
				Map<String, List<PerkRow>> byPowder = perkGroups(result);
				List<Col> cols = fit(arrow(perkCols(byPowder.values().stream().flatMap(List::stream).toList()), PERKS), room, font);
				int nameRoom = nameRoom(cols, room);
				panel.child(header(cols, nameRoom, "Perk", PERKS));
				int at = 0;
				for (Map.Entry<String, List<PerkRow>> e : byPowder.entrySet()) {
					if (byPowder.size() > 1) {
						rows.child(sectionHeader(ProgressionText.powderColour(e.getKey()) + ProgressionText.powderName(e.getKey()), e.getValue().size()));
					}
					index = 0;
					for (PerkRow p : e.getValue()) rows.child(perkRow(p, at++, cols, nameRoom, index++, p == pick, font));
				}
			}
			case NOT_SEEN -> {
				if (!result.perksSeen()) rows.child(hotmRow(index++, inner, font));
				for (Plain p : notSeen(result)) {
					rows.child(plainRow(p, tab.menus.from(p), index++, p == pick, inner, font));
				}
			}
			case OWNED -> {
				for (Plain p : result.owned()) rows.child(plainRow(p, null, index++, p == pick, inner, font));
			}
			default -> upgrades(panel, rows, result, on, main, room, pick, font, plan);
		}
		rows.padding(Insets.right(KeptScroll.GUTTER));
		KeptScroll scroll = tab.screen.scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag(v != ProgressionPanel.View.UPGRADES ? "progression " + v.name() : on != null ? "progression " + on.key() : plan ? "progression plan" : "progression");
		panel.child(scroll);
		return panel;
	}

	private void upgrades(FlowLayout panel, FlowLayout rows, ProgressionList.Result result, Chip on, List<Row> main, int room, Picked pick, Font font,
			boolean plan) {
		FlowLayout chips = chips(result, on, room + KeptScroll.GUTTER);
		if (chips != null) panel.child(chips);
		int index = 0;
		if (on != null) {
			List<StatRow> statRows = stats(main, on);
			List<Col> cols = fit(arrow(statCols(on, statRows), STAT), room, font);
			int nameRoom = nameRoom(cols, room);
			panel.child(header(cols, nameRoom, "Upgrade", STAT));
			for (StatRow st : statRows) {
				rows.child(row(st.row(), index, cols, nameRoom, index++, st.row() == pick, font));
			}
			return;
		}
		List<Row> shownRows = new ArrayList<>();
		List<PlanStep> steps = plan ? result.plan() : List.of();
		if (plan) steps.forEach(step -> shownRows.add(step.row()));
		else shownRows.addAll(main);
		List<Row> noPrice = !plan && result.prices() ? sorted(UPGRADES, result.noPrice(), ROW_VALUES) : List.of();
		List<Row> notWorth = plan ? List.of() : sorted(UPGRADES, result.notWorth(), ROW_VALUES);
		shownRows.addAll(noPrice);
		shownRows.addAll(notWorth);
		List<Col> cols = fit(plan ? allCols(shownRows, steps, true) : arrow(allCols(shownRows, steps, false), UPGRADES), room, font);
		int nameRoom = nameRoom(cols, room);
		panel.child(header(cols, nameRoom, "Upgrade", plan ? null : UPGRADES));
		for (Row r : plan ? shownRows : main) rows.child(row(r, index, cols, nameRoom, index++, r == pick, font));
		if (index == 0) rows.child(emptyRow("§7Nothing left to buy"));
		section(rows, NO_PRICE, noPrice, index, cols, nameRoom, pick, font);
		section(rows, NOT_WORTH, notWorth, index + noPrice.size(), cols, nameRoom, pick, font);
		if (plan || result.leftOut().isEmpty()) return;
		rows.child(sectionHeader(ProgressionCells.BLOCKED, result.leftOut().size()));
		index = 0;
		for (ProgressionList.Blocked b : result.leftOut()) {
			rows.child(plainRow(b.row(), b.item(), index++, b.row() == pick, room + KeptScroll.GUTTER, font));
		}
	}

	private static FlowLayout emptyRow(String text) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.child(label(text));
		return row;
	}

	private static List<Col> allCols(List<Row> rows, List<PlanStep> steps, boolean plan) {
		List<String> price = new ArrayList<>();
		List<String> adds = new ArrayList<>();
		List<String> pays = new ArrayList<>();
		List<String> then = new ArrayList<>();
		for (Row r : rows) {
			price.add((r.from() && r.priced() ? "§7from " : "") + ProgressionText.priceText(r.valued().price()));
			adds.add(adds(r));
			pays.add(ProgressionText.payback(r.valued()));
		}
		for (PlanStep step : steps) then.add(then(step));
		List<Col> out = new ArrayList<>();
		out.add(new Col("price", "Price", price, 62, 0));
		out.add(new Col("adds", "Adds / h", adds, 62, 0));
		out.add(new Col("pays", "Pays back", pays, 62, 0));
		if (plan) out.add(new Col("then", "You then", then, 62, 0));
		return out;
	}

	private static List<Col> useCols(List<UseRow> uses) {
		List<String> cost = new ArrayList<>();
		List<String> adds = new ArrayList<>();
		List<String> net = new ArrayList<>();
		List<String> lasts = new ArrayList<>();
		for (UseRow u : uses) {
			cost.add(costText(u));
			adds.add(ProgressionText.gain(u.valued().gain()));
			net.add(ProgressionText.gain(u.net()));
			lasts.add(ProgressionText.lasts(u.use().minutes()));
		}
		return List.of(new Col("price", "Cost / h", cost, 62, 0), new Col("adds", "Adds / h", adds, 62, 0),
				new Col("net", "Net / h", net, 62, 0), new Col("lasts", "Lasts", lasts, 62, 0));
	}

	private static List<Col> perkCols(List<PerkRow> perks) {
		List<String> powder = new ArrayList<>();
		List<String> adds = new ArrayList<>();
		List<String> per = new ArrayList<>();
		for (PerkRow p : perks) {
			powder.add(ProgressionText.powder(p.perk().powder(), p.cost()));
			adds.add(perkAdds(p));
			per.add(perkPer(p));
		}
		return List.of(new Col("price", ProgressionPanel.POWDER, powder, 62, 0), new Col("adds", "Adds / h", adds, 62, 0),
				new Col("per", "Per 1M powder", per, 62, 0));
	}

	private static List<Col> statCols(Chip on, List<StatRow> rows) {
		List<String> points = new ArrayList<>();
		List<String> per = new ArrayList<>();
		List<String> adds = new ArrayList<>();
		List<String> pays = new ArrayList<>();
		String colour = ProgressionText.chipColour(on);
		for (StatRow s : rows) {
			points.add(colour + "+" + ProgressionText.points(s.points()));
			per.add(s.perPoint() == null ? ProgressionText.NONE : ProgressionText.GOLD + ProgressionText.each(s.perPoint()));
			adds.add(ProgressionText.gain(s.gain()));
			pays.add(ProgressionText.payback(s.row().valued()));
		}
		return List.of(new Col("points", on.name(), points, 62, 0), new Col("each", "Per point", per, 76, 0),
				new Col("adds", "Adds / h", adds, 62, 0), new Col("pays", "Pays back", pays, 62, 0));
	}

	private static List<Col> fit(List<Col> cols, int inner, Font font) {
		List<Col> wide = new ArrayList<>();
		List<Col> tight = new ArrayList<>();
		for (Col c : cols) {
			int w = font.width(c.title());
			for (String v : c.values()) w = Math.max(w, font.width(v));
			tight.add(c.sized(w));
			wide.add(c.sized(Math.max(w, c.mock())));
		}
		if (nameRoom(wide, inner) >= NAME_WIDE) return wide;
		List<Col> out = new ArrayList<>(tight);
		if (out.size() > 3 && nameRoom(out, inner) < NAME_MIN) out.remove(3);
		if (nameRoom(out, inner) < NAME_MIN) out.remove(0);
		return out;
	}

	private static int nameRoom(List<Col> cols, int inner) {
		int gap = gapFor(cols);
		int used = 2 * ROW_PAD + ICON + ICON_GAP;
		for (Col c : cols) used += c.width() + gap;
		return inner - used;
	}

	private static int gapFor(List<Col> cols) {
		for (Col c : cols) {
			if (c.width() < c.mock()) return COL_GAP_NARROW;
		}
		return COL_GAP;
	}

	private FlowLayout header(List<Col> cols, int nameRoom, String title, String list) {
		FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
		header.verticalAlignment(VerticalAlignment.CENTER);
		header.padding(Insets.of(0, 0, ROW_PAD, ROW_PAD + KeptScroll.GUTTER));
		header.gap(gapFor(cols));
		LabelComponent name = label("§7" + title);
		name.horizontalSizing(Sizing.fixed(ICON + ICON_GAP + nameRoom));
		header.child(name);
		for (Col c : cols) {
			LabelComponent text = cell("§7" + c.title(), c.width());
			if (list == null) {
				header.child(text);
				continue;
			}
			FlowLayout click = new HoverFlow(Sizing.fixed(c.width()), Sizing.fill(100), HoverFlow.ROW);
			click.verticalAlignment(VerticalAlignment.CENTER);
			click.child(text);
			click.mouseDown().subscribe((event, doubleClick) -> {
				if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
				Guard.run("progression sort", () -> {
					sorts.put(list, sort(list).click(c.key(), LOW_FIRST.contains(c.key())));
					tab.screen.rebuild(true);
				});
				return true;
			});
			header.child(click);
		}
		return header;
	}

	private ColumnSort sort(String list) {
		return sorts.getOrDefault(list, FIRST_SORTS.get(list));
	}

	private <T> List<T> sorted(String list, List<T> rows, Map<String, Function<T, Double>> values) {
		ColumnSort sort = sort(list);
		return sort.equals(FIRST_SORTS.get(list)) ? rows : sort.sort(rows, values.get(sort.key()));
	}

	private List<Col> arrow(List<Col> cols, String list) {
		ColumnSort sort = sort(list);
		List<Col> out = new ArrayList<>();
		for (Col c : cols) out.add(c.key().equals(sort.key()) ? new Col(c.key(), c.title() + (sort.up() ? UP : DOWN), c.values(), c.mock(), c.width()) : c);
		return out;
	}

	List<UseRow> uses(ProgressionList.Result result) {
		return sorted(USES, result.uses(), USE_VALUES);
	}

	List<StatRow> stats(List<Row> main, Chip on) {
		return sorted(STAT, ProgressionList.byStat(main, on), STAT_VALUES);
	}

	Map<String, List<PerkRow>> perkGroups(ProgressionList.Result result) {
		Map<String, List<PerkRow>> byPowder = new LinkedHashMap<>();
		for (PerkRow p : result.perks()) byPowder.computeIfAbsent(p.perk().powder(), k -> new ArrayList<>()).add(p);
		byPowder.replaceAll((powder, perks) -> sorted(PERKS, perks, PERK_VALUES));
		return byPowder;
	}

	// at = its cells in the columns, index = its stripe, which starts over in every section
	private FlowLayout row(Row r, int at, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String mark = (Boolean.FALSE.equals(hotm(r)) ? " §cHOTM " + r.hotm() : "") + (r.unseen() ? " §8Not seen" : "") + (r.id().equals(goalId) ? " " + ProgressionText.GOLD + "Goal" : "");
		String title = title(r);
		FlowLayout row = listRow(tab.icon(r.icon(), r.iconName(), ICON), title, mark, statLine(r.valued(), nameRoom, font), r.why(), at, cols, nameRoom, index,
				picked, font);
		hookRow(row, r.id(), r.tier(), r.isBundle() ? null : () -> Surveyor.PROGRESSION.mark(r.id(), r.tier()));
		return row;
	}

	private static FlowLayout listRow(UIComponent icon, String title, String mark, String stats, String why, int at, List<Col> cols, int nameRoom, int index,
			boolean picked, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(gapFor(cols));
		rowSurface(row, index, picked);
		FlowLayout name = UIContainers.horizontalFlow(Sizing.fixed(ICON + ICON_GAP + nameRoom), Sizing.fill(100));
		name.verticalAlignment(VerticalAlignment.CENTER);
		name.gap(ICON_GAP);
		name.child(icon);
		FlowLayout lines = UIContainers.verticalFlow(Sizing.fixed(Math.max(10, nameRoom)), Sizing.content());
		lines.gap(1);
		lines.child(label(ScreenParts.clip(font, title, nameRoom - font.width(mark)) + mark));
		lines.child(label(stats));
		name.child(lines);
		row.child(name);
		for (Col col : cols) {
			LabelComponent c = cell(col.values().get(at), col.width());
			if (why != null && col.key().equals("adds")) tip(c, ScreenParts.wrap(font, 200, "§7", why));
			row.child(c);
		}
		return row;
	}

	private static void rowSurface(FlowLayout row, int index, boolean picked) {
		if (picked) row.surface(Surface.flat(PICKED));
		else if (index % 2 == 1) row.surface(Surface.flat(ODD));
	}

	private void hookRow(FlowLayout row, String id, int tier, Runnable have) {
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
				if (have == null) return false;
				Guard.run("progression have it", have);
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
			tab.pick(id, tier);
			return true;
		});
	}

	private FlowLayout perkRow(PerkRow p, int at, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String title = "§f" + p.perk().name() + (p.tree() == null ? "" : " §7" + ProgressionText.tree(p.tree()));
		FlowLayout row = listRow(tab.icon(null, PERK_ICON, ICON), title, "", statLine(perkGives(p), nameRoom, font), p.why(), at, cols, nameRoom, index, picked, font);
		hookRow(row, p.id(), -1, null);
		return row;
	}

	private FlowLayout useRow(UseRow u, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String mark = u.running() ? " " + ProgressionText.GAIN + "Active" : "";
		FlowLayout row = listRow(tab.icon(u.icon(), u.iconName(), ICON), "§f" + u.name(), mark, statLine(u.valued(), nameRoom, font), null, index, cols, nameRoom,
				index, picked, font);
		hookRow(row, u.id(), -1, null);
		return row;
	}

	private FlowLayout hotmRow(int index, int inner, Font font) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(SMALL_ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(ICON_GAP);
		rowSurface(row, index, false);
		row.child(tab.icon(null, PERK_ICON, ICON));
		String from = "§7" + tab.menus.hotmName();
		LabelComponent name = label(ScreenParts.clip(font, "§f" + HOTM + " §7" + ProgressionPanel.POWDER,
				inner - ICON - 2 * ICON_GAP - 2 * ROW_PAD - KeptScroll.GUTTER - font.width(from)));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(label(from));
		return row;
	}

	private static FlowLayout sectionHeader(String name, int count) {
		FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(FOLD));
		header.verticalAlignment(VerticalAlignment.CENTER);
		header.padding(Insets.horizontal(ROW_PAD));
		header.surface((graphics, c) -> graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + 1, LINE));
		header.child(label("§7" + name + " §8" + count));
		return header;
	}

	private void section(FlowLayout rows, String name, List<Row> list, int at, List<Col> cols, int nameRoom, Picked pick, Font font) {
		if (list.isEmpty()) return;
		rows.child(sectionHeader(name, list.size()));
		int index = 0;
		for (Row r : list) rows.child(row(r, at++, cols, nameRoom, index++, r == pick, font));
	}

	private FlowLayout plainRow(Plain p, String from, int index, boolean picked, int inner, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(SMALL_ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(ICON_GAP);
		rowSurface(row, index, picked);
		row.child(tab.icon(p.icon(), p.iconName(), ICON));
		int room = inner - ICON - ICON_GAP - 2 * ROW_PAD - KeptScroll.GUTTER - (from == null ? 0 : font.width(from) + ICON_GAP);
		LabelComponent name = label(ScreenParts.clip(font, "§f" + p.name() + " §7" + p.where(), room));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		if (from != null) row.child(label("§7" + from));
		hookRow(row, p.id(), -1, () -> tab.have(p));
		return row;
	}

	private FlowLayout chips(ProgressionList.Result result, Chip on, int inner) {
		List<UIComponent> items = new ArrayList<>();
		List<Integer> widths = new ArrayList<>();
		boolean plan = !result.plan().isEmpty();
		if (plan) {
			items.add(chipButton(PLAN, on == null && !ProgressionPanel.all, () -> {
				ProgressionPanel.chip = null;
				ProgressionPanel.all = false;
			}));
		}
		items.add(chipButton(ALL, on == null && (ProgressionPanel.all || !plan), () -> {
			ProgressionPanel.chip = null;
			ProgressionPanel.all = true;
		}));
		for (UIComponent c : items) widths.add(c.horizontalSizing().get().value);
		if (!result.chips().isEmpty()) {
			String word = "§7Cheapest";
			LabelComponent cheapest = label(word);
			items.add(cheapest);
			widths.add(Minecraft.getInstance().font.width(word));
		}
		for (Chip c : result.chips()) {
			boolean picked = on != null && on.key().equals(c.key());
			ButtonComponent b = chipButton(c.name(), picked, () -> ProgressionPanel.chip = picked ? null : c.key());
			items.add(b);
			widths.add(b.horizontalSizing().get().value);
		}
		if (items.size() < 2) return null;
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		column.gap(BUTTON_GAP);
		FlowLayout line = ProgressionPanel.buttonLine();
		int used = 0;
		for (int i = 0; i < items.size(); i++) {
			UIComponent item = items.get(i);
			int w = widths.get(i);
			int need = w;
			if (item instanceof LabelComponent) {
				int group = -BUTTON_GAP;
				for (int k = i; k < widths.size(); k++) group += BUTTON_GAP + widths.get(k);
				need = group <= inner ? group : w + BUTTON_GAP + widths.get(Math.min(i + 1, widths.size() - 1));
			}
			if (used > 0 && used + BUTTON_GAP + need > inner) {
				column.child(line);
				line = ProgressionPanel.buttonLine();
				used = 0;
			}
			line.child(item);
			used += (used > 0 ? BUTTON_GAP : 0) + w;
		}
		column.child(line);
		return column;
	}

	private ButtonComponent chipButton(String name, boolean on, Runnable click) {
		return PackButton.choice(name, on, BUTTON_PAD, PackButton.HEIGHT, b -> Guard.run("progression chip", () -> {
			click.run();
			tab.unpick();
		}));
	}
}
