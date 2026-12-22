package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.hud.HudFormat;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.progression.ColumnSort;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.progression.Valued;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ProgressionPanel {
	private static final int GAP = 5;
	private static final int PAD = 6;
	private static final int ROW = 22;
	private static final int SMALL_ROW = 18;
	private static final int FOLD = 16;
	private static final int ICON = 16;
	private static final int BIG_ICON = 32;
	private static final int PART_ICON = 8;
	private static final int ICON_GAP = 4;
	private static final int ROW_PAD = 2;
	private static final int COL_GAP = 12;
	private static final int COL_GAP_NARROW = 8;
	private static final int NAME_WIDE = 170;
	private static final int NAME_MIN = 90;
	private static final int SIDE_MIN = 150;
	private static final int SIDE_MAX = 270;
	private static final int SIDE_FROM = 600;
	private static final int ODD = 0x08FFFFFF;
	private static final int PICKED = 0x1CFFFFFF;
	private static final int LINE = 0x1CFFFFFF;
	private static final int GIVES_SHOWN = 5;
	private static final String DOWN = " ▼";
	private static final String UP = " ▲";
	private static final String NOT_WORTH = "Not worth it";
	private static final String NO_PRICE = "No price";
	private static final String PLAN = "What to buy";
	private static final String ALL = "All upgrades";
	private static final String BLOCKED = "Can't be valued";
	private static final String POWDER = "Powder";
	private static final String RED_MENUS = "§cRed menus §7aren't read yet";
	private static final int BUTTON_PAD = 12;
	private static final int BUTTON_GAP = 4;
	private static final String HOTM = "Heart of the Mountain";
	private static final String PERK_ICON = "Heart of the Mountain perk";
	private static final int STRIP = 23;
	private static final int STRIP_GAP = 7;
	private static final int BAR_WIDE = 180;
	private static final int BAR_MIN = 30;
	private static final int BAR_HEIGHT = 6;
	private static final int BAR_TRACK = 0x1CFFFFFF;
	private static final int BAR_FILL = 0xFFFFAA00;
	private static final int SAVED_BOX = 48;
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

	private final JournalScreen screen;
	private final ItemIcons icons = new ItemIcons();
	private enum View {
		UPGRADES("Upgrades"), USES("Consumables"), POWDER(ProgressionPanel.POWDER), NOT_SEEN("Not seen yet"), OWNED("Owned");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private static View view = View.UPGRADES;
	private static String chip;
	private static boolean all;
	private String picked;
	private int pickedTier = -1; // an upgrade can be in What to buy at two tiers, -1 = any
	private String goalId;
	private List<MenuList.Row> barMenus;
	private boolean briefMenus;
	private boolean menuPages;
	private boolean overlay;
	private static final String WORTH = "setup-worth";
	private static final Set<String> opened = new HashSet<>();

	private record WorthPick() implements Picked {
		@Override
		public String id() {
			return WORTH;
		}
	}
	private int shown = -1;
	private final Map<String, ColumnSort> sorts = new HashMap<>();
	private TextBoxComponent levelBox;
	private String levelFor;
	private String levelCommitted;
	private boolean refocusLevel;
	private TextBoxComponent savedBox;
	private String savedCommitted;
	private String goalShown = "";
	private boolean first;
	private List<Menu> passedShown = List.of();

	ProgressionPanel(JournalScreen screen) {
		this.screen = screen;
	}

	boolean stale() {
		return Surveyor.PROGRESSION_ROWS.version() != shown || !goalKey().equals(goalShown) || first && !passed().equals(passedShown);
	}

	private static List<Menu> passed() {
		return Arrays.stream(Menu.values()).filter(MenuGuideOverlay::passed).toList();
	}

	private static String goalKey() {
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal == null) return "";
		Goal.Status status = Surveyor.HUD.goal();
		return goal + " " + (status == null ? "" : String.join(" ", stripNumbers(status)));
	}

	// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
	void poll() {
		pollSaved();
		if (levelBox == null || levelFor == null) return;
		String text = levelBox.getValue().strip();
		if (text.equals(levelCommitted)) return;
		ProgressionList.Result result = Surveyor.PROGRESSION_ROWS.result();
		Integer tiers = tiers(result, levelFor);
		Integer level = parseLevel(text, tiers);
		if (level == null) return;
		levelCommitted = text;
		Surveyor.PROGRESSION.mark(levelFor, level - 1);
	}

	private void pollSaved() {
		if (savedBox == null) return;
		String text = savedBox.getValue().strip();
		if (text.equals(savedCommitted)) return;
		Double coins = parseCoins(text);
		if (coins == null) return;
		savedCommitted = text;
		Surveyor.PROGRESSION.goalSaved(coins);
	}

	static Double parseCoins(String text) {
		if (text.isEmpty()) return 0.0;
		Double coins = HudFormat.parseThreshold(HudValue.Kind.COINS, text);
		return coins == null || coins < 0 ? null : coins;
	}

	static Integer parseLevel(String text, Integer tiers) {
		if (tiers == null || text.isEmpty()) return null;
		try {
			int level = Integer.parseInt(text);
			return level < 0 || level > tiers ? null : level;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Integer tiers(ProgressionList.Result result, String id) {
		Row row = result.row(id);
		if (row != null) return row.upgrade().tiers().size();
		Plain plain = result.plain(id);
		return plain == null ? null : plain.upgrade().tiers().size();
	}

	boolean enter() {
		boolean level = levelBox != null && levelBox.isFocused();
		boolean saved = savedBox != null && savedBox.isFocused();
		if (!level && !saved) return false;
		// take what was typed this tick before the box goes
		poll();
		screen.rebuild(true);
		return true;
	}

	boolean stepBack() {
		if (!overlay) return false;
		overlay = false;
		screen.rebuild(true);
		return true;
	}

	void refocus(FocusHandler focus) {
		if (!refocusLevel || levelBox == null || focus == null) return;
		refocusLevel = false;
		focus.focus(levelBox, UIComponent.FocusSource.KEYBOARD_CYCLE);
	}

	List<String> help() {
		if (barMenus == null) return List.of(RED_MENUS);
		return List.of("§fClick §7a row for details", "§fRight-click §7an upgrade you already have", "§fScroll §7the chart to zoom", RED_MENUS);
	}

	void build(FlowLayout content, int width) {
		ProgressionRows rows = Surveyor.PROGRESSION_ROWS;
		shown = rows.version();
		goalShown = goalKey();
		first = false;
		levelBox = null;
		levelFor = null;
		savedBox = null;
		Font font = font();
		int inner = width - 2 * ScreenParts.PADDING;
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
		column.gap(GAP);
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		if (progress.shows()) column.child(GuidePanel.progressRow(progress, inner));
		Gear gear = Surveyor.PROGRESSION.gear();
		long now = System.currentTimeMillis();
		List<MenuList.Row> menuRows = gear == null ? null : menuRows(gear, now);
		if (menuRows != null && !gear.synced() && MenuList.synced(menuRows, MenuGuideOverlay::passed)) Surveyor.PROGRESSION.synced();
		first = menuRows != null && !gear.synced();
		passedShown = passed();
		barMenus = first || noMenuRead(menuRows) ? null : menuRows;
		int barRoom = PageBar.room(inner, PageBar.SQUARE);
		briefMenus = barMenus != null && menusWidth(barMenus, false, font) > barRoom;
		menuPages = !briefMenus || menusWidth(barMenus, true, font) <= barRoom;
		if (first || noMenuRead(menuRows)) {
			overlay = false;
			column.child(firstRead(menuRows, now, inner, font));
			content.child(column);
			return;
		}
		ProgressionRows.State state = rows.state();
		if (state != ProgressionRows.State.READY) {
			String text = switch (state) {
				case NO_PRICES -> "§7Waiting for Bazaar prices";
				case FAILED -> "§cCouldn't work out your numbers";
				default -> "§7Working out your numbers";
			};
			column.child(ScreenParts.panelWith(label(text), Sizing.fill(100), Sizing.content()));
			content.child(column);
			return;
		}
		ProgressionList.Result result = rows.result();
		View v = shownView(result);
		Chip on = v == View.UPGRADES ? chip(result) : null;
		List<Row> main = sorted(UPGRADES, result.prices() ? result.list() : result.noPrice(), ROW_VALUES);
		boolean side = width >= SIDE_FROM;
		int sideWidth = side ? Math.clamp(width * 28L / 100, SIDE_MIN, SIDE_MAX) : Math.min(SIDE_MAX, inner - 30);
		if (side) overlay = false;
		boolean plan = v == View.UPGRADES && on == null && !all && !result.plan().isEmpty();
		Picked pick = pick(result, v, on, main, side, plan);
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(GAP);
		int listWidth = side ? inner - sideWidth - GAP : inner;
		Goal goal = Surveyor.PROGRESSION.goal();
		FlowLayout left = UIContainers.verticalFlow(Sizing.fixed(listWidth), Sizing.fill(100));
		left.gap(GAP);
		if (goal != null) left.child(strip(goal, result, listWidth, font));
		List<SetupCost.Point> line = v == View.UPGRADES ? result.line() : List.of();
		Runnable onYou = result.breakdown().isEmpty() ? null : () -> Guard.run("progression setup worth", () -> {
			picked = WORTH;
			overlay = true;
			screen.rebuild(true);
		});
		if (!line.isEmpty()) left.child(SetupChart.of(font, line, result.worth(), listWidth, screen.height, onYou));
		FlowLayout list = list(result, v, on, main, listWidth, pick, font, goal == null ? null : goal.id(), plan);
		list.verticalSizing(Sizing.expand());
		left.child(list);
		body.child(left);
		if (side && pick != null) {
			body.child(sidePanel(pick, result, menuRows, now, Sizing.fixed(sideWidth), font, false));
		} else if (side) {
			FlowLayout empty = UIContainers.verticalFlow(Sizing.fixed(sideWidth), Sizing.fill(100));
			empty.surface(PANEL);
			body.child(empty);
		} else if (overlay && pick != null) {
			FlowLayout panel = sidePanel(pick, result, menuRows, now, Sizing.fixed(sideWidth), font, true);
			panel.positioning(Positioning.relative(100, 0));
			body.child(panel);
		}
		column.child(body);
		content.child(column);
	}

	private static Chip chip(ProgressionList.Result result) {
		if (chip == null) return null;
		for (Chip c : result.chips()) {
			if (c.key().equals(chip)) return c;
		}
		return null;
	}

	private static View shownView(ProgressionList.Result result) {
		return shows(result, view) ? view : View.UPGRADES;
	}

	private static boolean shows(ProgressionList.Result result, View v) {
		return switch (v) {
			case UPGRADES -> true;
			case USES -> !result.uses().isEmpty();
			case POWDER -> !result.perks().isEmpty();
			case NOT_SEEN -> !result.notSeen().isEmpty() || !result.perksSeen();
			case OWNED -> !result.owned().isEmpty();
		};
	}

	private static int count(ProgressionList.Result result, View v) {
		return switch (v) {
			case UPGRADES -> result.prices() ? result.list().size() + result.noPrice().size() + result.notWorth().size() : result.noPrice().size();
			case USES -> result.uses().size();
			case POWDER -> result.perks().size();
			case NOT_SEEN -> result.notSeen().size() + (result.perksSeen() ? 0 : 1);
			case OWNED -> result.owned().size();
		};
	}

	private Picked pick(ProgressionList.Result result, View v, Chip on, List<Row> main, boolean side, boolean plan) {
		if (WORTH.equals(picked) && v == View.UPGRADES && !result.breakdown().isEmpty()) return new WorthPick();
		if (picked != null) {
			if (plan) {
				Row first = null;
				for (PlanStep step : result.plan()) {
					if (!step.row().id().equals(picked)) continue;
					if (step.row().tier() == pickedTier) return step.row();
					if (first == null) first = step.row();
				}
				if (first != null) return first;
			}
			if (v == View.OWNED || v == View.NOT_SEEN) {
				Plain own = result.plain(picked);
				if (own != null) return own;
			}
			Row row = result.row(picked);
			if (row != null) return row;
			Plain plain = result.plain(picked);
			if (plain != null) return plain;
			UseRow use = result.use(picked);
			if (use != null) return use;
			PerkRow perk = result.perk(picked);
			if (perk != null) return perk;
			picked = null;
		}
		if (!side) return null;
		switch (v) {
			case USES -> {
				return uses(result).getFirst();
			}
			case POWDER -> {
				return perkGroups(result).values().iterator().next().getFirst();
			}
			case NOT_SEEN -> {
				return result.notSeen().isEmpty() ? null : notSeen(result).getFirst();
			}
			case OWNED -> {
				return result.owned().getFirst();
			}
			default -> {
			}
		}
		if (on != null) {
			List<StatRow> stat = stats(main, on);
			return stat.isEmpty() ? null : stat.getFirst().row();
		}
		if (plan) return result.plan().getFirst().row();
		return main.isEmpty() ? null : main.getFirst();
	}

	private static List<Plain> notSeen(ProgressionList.Result result) {
		List<Plain> out = new ArrayList<>(result.notSeen());
		out.sort(Comparator.comparingInt(p -> {
			Menu menu = Owned.readFrom(p.upgrade()).menu();
			return menu == null ? Menu.values().length : menu.ordinal();
		}));
		return out;
	}

	private record Col(String key, String title, List<String> values, int mock, int width) {
		Col sized(int w) {
			return new Col(key, title, values, mock, w);
		}
	}

	private FlowLayout list(ProgressionList.Result result, View v, Chip on, List<Row> main, int width, Picked pick, Font font, String goal, boolean plan) {
		goalId = goal;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width - 2 * PAD;
		int room = inner - KeptScroll.GUTTER;
		panel.child(views(result, v, inner, font));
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
					rows.child(plainRow(p, from(p), index++, p == pick, inner, font));
				}
			}
			case OWNED -> {
				for (Plain p : result.owned()) rows.child(plainRow(p, null, index++, p == pick, inner, font));
			}
			default -> upgrades(panel, rows, result, on, main, room, pick, font, plan);
		}
		rows.padding(Insets.right(KeptScroll.GUTTER));
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag(v != View.UPGRADES ? "progression " + v.name() : on != null ? "progression " + on.key() : plan ? "progression plan" : "progression");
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
		rows.child(sectionHeader(BLOCKED, result.leftOut().size()));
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

	private static String costText(UseRow u) {
		return ProgressionText.GOLD + (u.cost() == 0 ? "Free" : ProgressionText.two(u.cost()));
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
		return List.of(new Col("price", POWDER, powder, 62, 0), new Col("adds", "Adds / h", adds, 62, 0),
				new Col("per", "Per 1M powder", per, 62, 0));
	}

	private FlowLayout views(ProgressionList.Result result, View on, int inner, Font font) {
		List<View> shown = new ArrayList<>();
		for (View v : View.values()) {
			if (shows(result, v)) shown.add(v);
		}
		int names = -BUTTON_GAP;
		int wide = -BUTTON_GAP;
		for (View v : shown) {
			names += font.width(v.label) + BUTTON_PAD + BUTTON_GAP;
			wide += font.width(v.label + " " + count(result, v)) + BUTTON_PAD + BUTTON_GAP;
		}
		String now = "§7You now " + ProgressionText.GOLD + ProgressionText.price(result.now()) + "§7 / h";
		int end = KeptScroll.GUTTER + ROW_PAD;
		int nowWidth = 2 * BUTTON_GAP + font.width(now) + end;
		boolean shows = names + nowWidth <= inner;
		boolean counts = wide + (shows ? nowWidth : 0) <= inner;
		FlowLayout bar = buttonLine();
		for (View v : shown) {
			String text = (v == on ? "§e" : "§f") + v.label + (counts ? " §7" + count(result, v) : "");
			bar.child(PackButton.sized(text, BUTTON_PAD, b -> Guard.run("progression view", () -> {
				view = v;
				picked = null;
				overlay = false;
				screen.rebuild(true);
			})));
		}
		if (shows) {
			LabelComponent text = label(now);
			text.margins(Insets.right(end));
			bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			bar.child(text);
		}
		return bar;
	}

	private static String then(PlanStep step) {
		return ProgressionText.GOLD + ProgressionText.price(step.then());
	}

	private static String perkAdds(PerkRow p) {
		return p.empty() ? ProgressionText.NONE : ProgressionText.gain(p.valued().gain()) + (p.why() == null ? "" : "§7?");
	}

	private static String perkPer(PerkRow p) {
		return p.empty() || p.valued().gain() <= 0 ? ProgressionText.NONE : ProgressionText.GAIN + "+" + ProgressionText.two(p.perMillion());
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

	private static String adds(Row r) {
		return ProgressionText.gain(r.valued().gain()) + (r.why() == null ? "" : "§7?");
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
					screen.rebuild(true);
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

	private List<UseRow> uses(ProgressionList.Result result) {
		return sorted(USES, result.uses(), USE_VALUES);
	}

	private List<StatRow> stats(List<Row> main, Chip on) {
		return sorted(STAT, ProgressionList.byStat(main, on), STAT_VALUES);
	}

	private Map<String, List<PerkRow>> perkGroups(ProgressionList.Result result) {
		Map<String, List<PerkRow>> byPowder = new LinkedHashMap<>();
		for (PerkRow p : result.perks()) byPowder.computeIfAbsent(p.perk().powder(), k -> new ArrayList<>()).add(p);
		byPowder.replaceAll((powder, perks) -> sorted(PERKS, perks, PERK_VALUES));
		return byPowder;
	}

	private static Double payback(Valued v) {
		return v.payback() == null || v.payback() == 0 ? null : v.payback();
	}

	private static LabelComponent cell(String text, int width) {
		LabelComponent l = label(text);
		l.horizontalSizing(Sizing.fixed(width));
		l.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		return l;
	}

	private static Boolean hotm(Row r) {
		Gear gear = Surveyor.PROGRESSION.gear();
		return gear == null ? null : gear.hotm(r.hotm());
	}

	// at = its cells in the columns, index = its stripe, which starts over in every section
	private FlowLayout row(Row r, int at, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String mark = (Boolean.FALSE.equals(hotm(r)) ? " §cHOTM " + r.hotm() : "") + (r.unseen() ? " §8Not seen" : "") + (r.id().equals(goalId) ? " " + ProgressionText.GOLD + "Goal" : "");
		String title = title(r);
		FlowLayout row = listRow(icon(r.icon(), r.iconName(), ICON), title, mark, statLine(r.valued(), nameRoom, font), r.why(), at, cols, nameRoom, index,
				picked, font);
		hookRow(row, r.id(), r.tier(), r.isBundle() ? null : () -> Surveyor.PROGRESSION.mark(r.id(), r.tier()));
		return row;
	}

	static String title(Row r) {
		return r.isBundle() ? "§f" + Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1) + " §7" + r.name() : "§f" + r.name() + " §7" + r.where();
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
			picked = id;
			pickedTier = tier;
			overlay = true;
			screen.rebuild(true);
			return true;
		});
	}

	static String statLine(Valued v, int room, Font font) {
		List<ProgressionText.Gives> gives = new ArrayList<>();
		for (ProgressionText.Gives g : ProgressionText.gives(v)) {
			if (g.points() != 0) gives.add(g);
		}
		for (ProgressionText.Extra x : ProgressionText.extras(v)) {
			int at = -1;
			for (int i = 0; i < gives.size(); i++) {
				if (gives.get(i).stat().equals(x.stat())) at = i;
			}
			if (at < 0) gives.add(new ProgressionText.Gives(x.stat(), x.points(), 0, null));
			else gives.set(at, new ProgressionText.Gives(x.stat(), gives.get(at).points() + x.points(), gives.get(at).gain(), gives.get(at).pointPrice()));
		}
		return statLine(gives, room, font);
	}

	static String statLine(List<ProgressionText.Gives> gives, int room, Font font) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < gives.size(); i++) {
			ProgressionText.Gives g = gives.get(i);
			String next = (i == 0 ? "" : ProgressionText.statColour(gives.get(i - 1).stat()) + ", ") + ProgressionText.stat(g.stat(), g.points());
			int left = gives.size() - i - 1;
			String more = left > 0 ? ProgressionText.statColour(g.stat()) + ", §f" + left + " more" : "";
			if (font.width(out + next + more) > room) {
				int rest = gives.size() - i;
				String tail = (i == 0 ? "§f" : ProgressionText.statColour(gives.get(i - 1).stat()) + ", §f") + rest + " more";
				return out + tail;
			}
			out.append(next);
		}
		return out.toString();
	}

	private FlowLayout perkRow(PerkRow p, int at, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String title = "§f" + p.perk().name() + (p.tree() == null ? "" : " §7" + ProgressionText.tree(p.tree()));
		FlowLayout row = listRow(icon(null, PERK_ICON, ICON), title, "", statLine(perkGives(p), nameRoom, font), p.why(), at, cols, nameRoom, index, picked, font);
		hookRow(row, p.id(), -1, null);
		return row;
	}

	private static List<ProgressionText.Gives> perkGives(PerkRow p) {
		java.util.Map<String, Double> points = new java.util.LinkedHashMap<>();
		p.shown().forEach((key, x) -> points.merge(dev.skysurveyor.progression.Upgrades.name(key), x, Double::sum));
		List<ProgressionText.Gives> out = new ArrayList<>();
		points.forEach((stat, x) -> {
			double gain = 0;
			for (Valued.StatPart part : p.valued().parts()) {
				if (part.stat().equals(stat)) gain = part.gain();
			}
			out.add(new ProgressionText.Gives(stat, x, gain, null));
		});
		return out;
	}

	private FlowLayout useRow(UseRow u, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		String mark = u.running() ? " " + ProgressionText.GAIN + "Active" : "";
		FlowLayout row = listRow(icon(u.icon(), u.iconName(), ICON), "§f" + u.name(), mark, statLine(u.valued(), nameRoom, font), null, index, cols, nameRoom,
				index, picked, font);
		hookRow(row, u.id(), -1, null);
		return row;
	}

	void menus(PageBar bar) {
		if (barMenus == null) return;
		long now = System.currentTimeMillis();
		bar.word(PageBar.UPDATE, null);
		for (MenuList.Row r : barMenus) {
			String text = menuPages || r.state() != MenuList.State.PAGES ? menuText(r, briefMenus) : "§f" + menuName(r.menu(), briefMenus);
			ButtonComponent button = menuButton(r, text, now);
			if (briefMenus && !text.contains(r.menu().label)) tip(button, List.of("§f" + r.menu().label, readText(r, now)));
			bar.left(button);
		}
	}

	private static List<MenuList.Row> menuRows(Gear gear, long now) {
		List<MenuList.Row> menus = new ArrayList<>(MenuList.rows(gear, now));
		menus.removeIf(r -> !r.menu().confirmed);
		menus.sort(Comparator.comparingInt(r -> r.menu().ordinal()));
		return menus;
	}

	private static boolean noMenuRead(List<MenuList.Row> menus) {
		return menus != null && !menus.isEmpty() && menus.stream().allMatch(r -> r.state() == MenuList.State.NOT_YET);
	}

	// the only button that sends a command, MenuCommands decides when it may
	private static ButtonComponent menuButton(MenuList.Row r, String text, long now) {
		Menu menu = r.menu();
		ButtonComponent button = PackButton.clickOnly(text, BUTTON_PAD, b -> Guard.run("menu open", () -> {
			if (Surveyor.MENU_COMMANDS.open(menu)) MenuGuideOverlay.started(menu);
		}));
		button.active(Surveyor.MENU_COMMANDS.canOpen(menu));
		boolean nothing = r.state() != MenuList.State.READ && MenuGuideOverlay.passed(menu);
		if (r.state() != MenuList.State.READ && !nothing) button.renderer(PackButton.ALERT);
		tip(button, List.of(nothing ? "§7Nothing to read" : readText(r, now)));
		return button;
	}

	private static String readText(MenuList.Row r, long now) {
		return (r.state() == MenuList.State.READ ? "§7Read " : "§e") + r.read(now);
	}

	private FlowLayout firstRead(List<MenuList.Row> menus, long now, int width, Font font) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.expand());
		box.surface(PANEL);
		box.horizontalAlignment(HorizontalAlignment.CENTER);
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.gap(4);
		int wide = 0;
		for (MenuList.Row r : menus) wide = Math.max(wide, font.width(menuText(r, false)) + BUTTON_PAD);
		LabelComponent text = label(Surveyor.EFFECTS.onSkyblock() ? "§fOpen each menu once so the list knows what you own"
				: "§fJoin SkyBlock and open each menu once so the list knows what you own");
		text.margins(Insets.bottom(4));
		box.child(text);
		int half = (menus.size() + 1) / 2;
		FlowLayout columns = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		columns.gap(4);
		for (int c = 0; c < 2; c++) {
			FlowLayout column = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			column.gap(4);
			for (MenuList.Row r : menus.subList(c * half, Math.min(menus.size(), (c + 1) * half))) {
				ButtonComponent button = menuButton(r, menuText(r, false), now);
				button.horizontalSizing(Sizing.fixed(Math.max(wide, 120)));
				button.verticalSizing(Sizing.fixed(20));
				column.child(button);
			}
			columns.child(column);
		}
		box.child(columns);
		return box;
	}

	private static int menusWidth(List<MenuList.Row> menus, boolean brief, Font font) {
		int w = -PageBar.GAP;
		for (MenuList.Row r : menus) w += PageBar.GAP + font.width(menuText(r, brief)) + BUTTON_PAD;
		return w;
	}

	private static String menuText(MenuList.Row r, boolean brief) {
		String name = menuName(r.menu(), brief);
		return switch (r.state()) {
			case READ -> "§a✔ §f" + name;
			case PAGES -> "§f" + name + " " + r.seen() + "/" + r.of();
			case NOT_YET -> "§f" + name;
		};
	}

	private static String menuName(Menu menu, boolean brief) {
		if (!brief) return ProgressionText.tree(menu.label);
		return switch (menu) {
			case STATS -> "Stats";
			case ACCESSORIES -> "Accessories";
			case HOTM -> "HOTM";
			case ATTRIBUTES -> "Attributes";
			case LEVELS -> "Leveling";
			default -> menu.label;
		};
	}

	private String from(Plain p) {
		Owned.ReadFrom from = Owned.readFrom(p.upgrade());
		return from.menu() == null ? from.text() : menuName(from.menu(), briefMenus);
	}

	private FlowLayout hotmRow(int index, int inner, Font font) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(SMALL_ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(ICON_GAP);
		rowSurface(row, index, false);
		row.child(icon(null, PERK_ICON, ICON));
		String from = "§7" + menuName(Menu.HOTM, briefMenus);
		LabelComponent name = label(ScreenParts.clip(font, "§f" + HOTM + " §7" + POWDER,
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
		row.child(icon(p.icon(), p.iconName(), ICON));
		int room = inner - ICON - ICON_GAP - 2 * ROW_PAD - KeptScroll.GUTTER - (from == null ? 0 : font.width(from) + ICON_GAP);
		LabelComponent name = label(ScreenParts.clip(font, "§f" + p.name() + " §7" + p.where(), room));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		if (from != null) row.child(label("§7" + from));
		hookRow(row, p.id(), -1, () -> have(p));
		return row;
	}

	private void have(Plain p) {
		if (p.upgrade().on().typed() != null) {
			picked = p.id();
			overlay = true;
			refocusLevel = true;
			screen.rebuild(true);
			return;
		}
		if (p.marked()) Surveyor.PROGRESSION.unmark(p.id());
		else if (p.tier() < 0 && Surveyor.PROGRESSION_ROWS.result().blocked(p.id()) == null) Surveyor.PROGRESSION.mark(p.id(), 0);
	}

	private FlowLayout chips(ProgressionList.Result result, Chip on, int inner) {
		List<UIComponent> items = new ArrayList<>();
		List<Integer> widths = new ArrayList<>();
		boolean plan = !result.plan().isEmpty();
		if (plan) {
			items.add(chipButton(PLAN, on == null && !all, () -> {
				chip = null;
				all = false;
			}));
		}
		items.add(chipButton(ALL, on == null && (all || !plan), () -> {
			chip = null;
			all = true;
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
			ButtonComponent b = chipButton(c.name(), picked, () -> chip = picked ? null : c.key());
			items.add(b);
			widths.add(b.horizontalSizing().get().value);
		}
		if (items.size() < 2) return null;
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		column.gap(BUTTON_GAP);
		FlowLayout line = buttonLine();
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
				line = buttonLine();
				used = 0;
			}
			line.child(item);
			used += (used > 0 ? BUTTON_GAP : 0) + w;
		}
		column.child(line);
		return column;
	}

	private static FlowLayout buttonLine() {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		line.gap(BUTTON_GAP);
		line.verticalAlignment(VerticalAlignment.CENTER);
		return line;
	}

	private ButtonComponent chipButton(String name, boolean on, Runnable click) {
		return PackButton.choice(name, on, BUTTON_PAD, PackButton.HEIGHT, b -> Guard.run("progression chip", () -> {
			click.run();
			picked = null;
			screen.rebuild(true);
		}));
	}

	private FlowLayout strip(Goal goal, ProgressionList.Result result, int width, Font font) {
		FlowLayout strip = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(STRIP));
		strip.surface(PANEL);
		strip.padding(Insets.horizontal(PAD));
		strip.gap(STRIP_GAP);
		strip.verticalAlignment(VerticalAlignment.CENTER);
		UpgradeRow row = result.row(goal.id());
		if (row == null) row = result.plain(goal.id());
		String name = row == null ? goal.id() : row.name();
		String icon = row == null ? null : row.icon();
		String iconName = row == null ? name : row.iconName();
		Goal.Status status = Surveyor.HUD.goal();
		String[] numbers = status == null ? null : stripNumbers(status);
		String have = numbers == null ? ProgressionText.NONE : numbers[0];
		String time = numbers == null ? "" : numbers[1];
		String word = "§7Goal";
		String clear = "Clear goal";
		int kids = time.isEmpty() ? 6 : 7;
		int fixed = 2 * PAD + font.width(word) + ICON + font.width(have) + font.width(time) + 1 + font.width(clear) + BUTTON_PAD;
		int room = width - fixed - STRIP_GAP * (kids - 1);
		int bar = Math.min(BAR_WIDE, room - font.width("§f" + name) - STRIP_GAP);
		if (bar < BAR_MIN) bar = room - STRIP_GAP - 40 >= BAR_MIN ? BAR_MIN : 0;
		int nameRoom = room - (bar > 0 ? bar + STRIP_GAP : 0);
		strip.child(label(word));
		strip.child(icon(icon, iconName, ICON));
		strip.child(label(ScreenParts.clip(font, "§f" + name, nameRoom)));
		if (bar > 0) strip.child(bar(bar, status == null || status.fraction() == null ? 0 : status.fraction()));
		strip.child(label(have));
		if (!time.isEmpty()) strip.child(label(time));
		strip.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		strip.child(PackButton.sized(clear, BUTTON_PAD, b -> Guard.run("progression clear goal", () -> {
			Surveyor.PROGRESSION.clearGoal();
			screen.rebuild(true);
		})));
		return strip;
	}

	private static String[] stripNumbers(Goal.Status status) {
		if (status.price() == null) return new String[] {ProgressionText.NONE, ""};
		String have = ProgressionText.GOLD + ProgressionText.price(status.have()) + "§7 / " + ProgressionText.price(status.price());
		Long millis = status.timeLeftMillis();
		String time = status.reached() ? "§aReached" : millis == null ? "" : "§f" + ProgressionText.hours(millis / 3_600_000.0) + "§7 left";
		return new String[] {have, time};
	}

	private static FlowLayout bar(int width, double fill) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(BAR_HEIGHT));
		bar.surface((graphics, c) -> {
			graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), BAR_TRACK);
			graphics.fill(c.x(), c.y(), c.x() + (int) Math.round(c.width() * fill), c.y() + c.height(), BAR_FILL);
		});
		return bar;
	}

	private FlowLayout sidePanel(Picked pick, ProgressionList.Result result, List<MenuList.Row> menus, long now, Sizing width, Font font, boolean overlay) {
		if (pick instanceof UseRow u) return usePanel(u, width, font, overlay);
		if (pick instanceof PerkRow p) return perkPanel(p, width, font, overlay);
		if (pick instanceof WorthPick) return worthPanel(result, width, font, overlay);
		int inner = width.value - 2 * PAD;
		UpgradeRow up = (UpgradeRow) pick;
		Row row = pick instanceof Row r ? r : null;
		Plain plain = pick instanceof Plain p ? p : null;
		String id = up.id();
		int titleWidth = titleWidth(inner, overlay);
		List<String> title = new ArrayList<>(ScreenParts.wrap(font, titleWidth, row != null ? ProgressionText.rarity(row.rarity()) : "§f", up.name()));
		title.add(ScreenParts.clip(font, "§7" + up.where(), titleWidth));
		FlowLayout body = panelBody(icon(up.icon(), up.iconName(), BIG_ICON), title, titleWidth, overlay);
		if (row != null) {
			if (row.unseen() && !row.isBundle()) body.child(readFrom(up, menus, now));
			rowDetails(body, row, result, inner, font);
		}
		else if (result.blocked(id) != null) {
			String item = result.blocked(id).item();
			ScreenParts.wrap(font, inner - KeptScroll.GUTTER, "§7", item == null ? BLOCKED : "The list doesn't know your " + item).forEach(line -> body.child(label(line)));
		} else if (plain.tier() < 0) body.child(readFrom(plain, menus, now));
		FlowLayout panel = frame(body, width, overlay);
		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.horizontalAlignment(HorizontalAlignment.RIGHT);
		buttons.verticalAlignment(VerticalAlignment.CENTER);
		buttons.gap(4);
		boolean bundle = row != null && row.isBundle();
		boolean typed = !bundle && up.upgrade().on().typed() != null;
		int half = (inner - 4) / 2;
		Goal goal = Surveyor.PROGRESSION.goal();
		boolean isGoal = goal != null && goal.id().equals(id);
		ButtonComponent goalButton = !bundle && !isGoal && row != null && row.priced() && row.valued().gain() > 0
				? PackButton.button(Component.literal("Set as goal"), b -> Guard.run("progression set goal", () -> {
					Surveyor.PROGRESSION.setGoal(id, row.tier());
					screen.rebuild(true);
				}))
				: null;
		if (goalButton != null) {
			goalButton.horizontalSizing(Sizing.fixed(half));
			goalButton.verticalSizing(Sizing.fixed(20));
		}
		if (typed && goalButton != null) {
			FlowLayout over = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
			over.horizontalAlignment(HorizontalAlignment.RIGHT);
			over.child(goalButton);
			panel.child(over);
			goalButton = null;
		}
		if (goalButton != null) buttons.child(goalButton);
		if (typed) {
			buttons.child(label("§7Your level"));
			TextBoxComponent box = UIComponents.textBox(Sizing.fixed(30));
			box.verticalSizing(Sizing.fixed(16));
			box.setMaxLength(3);
			String level = level(id, now);
			box.text(level);
			levelBox = box;
			levelFor = id;
			levelCommitted = level;
			buttons.child(box);
		} else {
			boolean marked = plain != null && plain.marked();
			// no mark next to an item the list doesn't know, it would be valued from the wrong step
			boolean show = !bundle && (row != null || marked || plain.tier() < 0 && result.blocked(id) == null);
			if (show) {
				ButtonComponent have = PackButton.button(Component.literal((marked ? "§e" : "§f") + "I have this"), b -> Guard.run("progression have it", () -> {
					if (row != null) Surveyor.PROGRESSION.mark(id, row.tier());
					else have(plain);
				}));
				have.horizontalSizing(Sizing.fixed(half));
				have.verticalSizing(Sizing.fixed(20));
				buttons.child(have);
			}
		}
		panel.child(buttons);
		FlowLayout more = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		more.horizontalAlignment(HorizontalAlignment.RIGHT);
		more.gap(4);
		Gear gear = Surveyor.PROGRESSION.gear();
		Gear.Mark mark = gear == null || typed || bundle ? null : gear.mark(id);
		boolean not = mark != null && mark.tier() < 0;
		// a lower tier was seen in a menu, marking the upgrade as not owned would lose that one
		boolean lower = result.owned().stream().anyMatch(p -> p.id().equals(id));
		if (not || !typed && row != null && row.unseen() && !bundle && !lower) {
			String no = font.width("I don't have this") + BUTTON_PAD > half ? "Don't have it" : "I don't have this";
			more.child(half("§" + (not ? "e" : "f") + no, half, "progression not have it", () -> {
				if (not) Surveyor.PROGRESSION.unmark(id);
				else Surveyor.PROGRESSION.mark(id, -1);
			}));
		}
		more.child(half("Report", half, "progression report", () -> Minecraft.getInstance().gui.setScreen(new ReportScreen(screen, about(up)))));
		panel.child(more);
		return panel;
	}

	private static ButtonComponent half(String text, int width, String guard, Runnable run) {
		ButtonComponent b = PackButton.button(Component.literal(text), x -> Guard.run(guard, run));
		b.horizontalSizing(Sizing.fixed(width));
		b.verticalSizing(Sizing.fixed(20));
		return b;
	}

	private static String about(UpgradeRow up) {
		return (up.name() + " " + up.where()).strip() + ": ";
	}

	private FlowLayout readFrom(UpgradeRow plain, List<MenuList.Row> menus, long now) {
		Menu menu = Owned.readFrom(plain.upgrade()).menu();
		MenuList.Row menuRow = null;
		if (menu != null && menus != null) {
			for (MenuList.Row r : menus) {
				if (r.menu() == menu) menuRow = r;
			}
		}
		if (menuRow == null) return kv("Read from", "§f" + Owned.readFrom(plain.upgrade()).text());
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		line.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent key = label("§7Read from");
		key.horizontalSizing(Sizing.expand());
		line.child(key);
		line.child(menuButton(menuRow, menuText(menuRow, briefMenus), now));
		return line;
	}

	private FlowLayout worthPanel(ProgressionList.Result result, Sizing width, Font font, boolean overlay) {
		int inner = width.value - 2 * PAD;
		int titleWidth = titleWidth(inner, overlay);
		SetupCost.Worth worth = result.worth();
		List<String> title = List.of("§fYour setup", ProgressionText.GOLD + ProgressionText.price(worth.coins()));
		Plain top = result.breakdown().getFirst().items().getFirst().plain();
		FlowLayout body = panelBody(icon(top.icon(), top.iconName(), BIG_ICON), title, titleWidth, overlay);
		for (SetupCost.Group g : result.breakdown()) {
			boolean open = opened.contains(g.name());
			boolean parts = g.items().size() > 1;
			String share = worth.coins() > 0 ? " §8" + Math.round(100 * g.coins() / worth.coins()) + "%" : "";
			String name = parts ? (open ? "▼ " : "▶ ") + g.name() : g.name();
			FlowLayout row = kv(ScreenParts.clip(font, name, inner - KeptScroll.GUTTER - 70), ProgressionText.GOLD + ProgressionText.price(g.coins()) + share);
			if (parts) {
				row.cursorStyle(CursorStyle.POINTER);
				row.mouseDown().subscribe((event, doubleClick) -> {
					if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
					Guard.run("progression worth group", () -> {
						if (!opened.remove(g.name())) opened.add(g.name());
						screen.rebuild(true);
					});
					return true;
				});
			}
			body.child(row);
			if (!open || !parts) continue;
			for (SetupCost.Item item : g.items()) {
				FlowLayout part = kv(ScreenParts.clip(font, "  " + item.plain().name(), inner - KeptScroll.GUTTER - 50), "§8" + ProgressionText.price(item.coins()));
				body.child(part);
			}
		}
		if (worth.uncounted() > 0) body.child(label("§8" + worth.uncounted() + (worth.uncounted() == 1 ? " item" : " items") + " not counted"));
		return frame(body, width, overlay);
	}

	private FlowLayout usePanel(UseRow u, Sizing width, Font font, boolean overlay) {
		int inner = width.value - 2 * PAD;
		int titleWidth = titleWidth(inner, overlay);
		List<String> title = new ArrayList<>(ScreenParts.wrap(font, titleWidth, ProgressionText.rarity(u.rarity()), u.name()));
		if (u.running()) title.add(ProgressionText.GAIN + "Active");
		FlowLayout body = panelBody(icon(u.icon(), u.iconName(), BIG_ICON), title, titleWidth, overlay);
		Valued v = u.valued();
		body.child(kv("Price", ProgressionText.priceText(v.price())));
		if (u.use().makes() > 1 && v.price() != null && !u.parts().isEmpty())
			body.child(kv("Brew of " + u.use().makes(), ProgressionText.priceText(v.price() * u.use().makes())));
		for (ProgressionList.PricePart part : u.parts()) body.child(part(part, inner, font));
		body.child(kv("Lasts", ProgressionText.lasts(u.use().minutes())));
		body.child(kv("Cost / h", costText(u)));
		body.child(kv("Adds / h", ProgressionText.gain(v.gain())));
		body.child(kv("Net / h", ProgressionText.gain(u.net())));
		List<ProgressionText.Gives> gives = ProgressionText.gives(v).stream().filter(g -> g.points() != 0).toList();
		if (!gives.isEmpty()) {
			body.child(heading("Gives"));
			int gainWidth = 0;
			for (ProgressionText.Gives g : gives) gainWidth = Math.max(gainWidth, font.width(ProgressionText.gain(g.gain())));
			for (ProgressionText.Gives g : gives) body.child(givesRow(new ProgressionText.Gives(g.stat(), g.points(), g.gain(), null), 0, ProgressionText.gain(g.gain()), gainWidth));
		}
		changes(body, u.changes());
		return frame(body, width, overlay);
	}

	private FlowLayout perkPanel(PerkRow p, Sizing width, Font font, boolean overlay) {
		int titleWidth = titleWidth(width.value - 2 * PAD, overlay);
		List<String> title = new ArrayList<>(ScreenParts.wrap(font, titleWidth, "§f", p.perk().name()));
		if (p.tree() != null) title.add(ScreenParts.clip(font, "§7" + ProgressionText.tree(p.tree()), titleWidth));
		FlowLayout body = panelBody(icon(null, PERK_ICON, BIG_ICON), title, titleWidth, overlay);
		String powder = p.perk().powder();
		body.child(kv("Level", "§f" + p.level() + " to " + p.next()));
		body.child(kv("Cost", ProgressionText.powder(powder, p.cost()) + " " + ProgressionText.powderName(powder)));
		FlowLayout adds = kv("Adds / h", perkAdds(p));
		if (p.why() != null) tip(adds, ScreenParts.wrap(font, 200, "§7", p.why()));
		body.child(adds);
		body.child(kv("Per 1M powder", perkPer(p)));
		List<ProgressionText.Gives> gives = perkGives(p);
		if (!gives.isEmpty()) {
			body.child(heading("Gives"));
			int gainWidth = 0;
			for (ProgressionText.Gives g : gives) gainWidth = Math.max(gainWidth, font.width(ProgressionText.gain(g.gain())));
			for (ProgressionText.Gives g : gives) body.child(givesRow(g, 0, p.empty() ? ProgressionText.NONE : ProgressionText.gain(g.gain()), gainWidth));
		}
		changes(body, p.changes());
		if (p.max() > p.next()) {
			body.child(heading("To " + p.max()));
			body.child(kv("Cost", ProgressionText.powder(powder, p.toMaxCost()) + " " + ProgressionText.powderName(powder)));
			body.child(kv("Adds / h", p.empty() ? ProgressionText.NONE : ProgressionText.gain(p.toMax())));
		}
		return frame(body, width, overlay);
	}

	private static int titleWidth(int inner, boolean overlay) {
		return Math.max(20, inner - BIG_ICON - 6 - (overlay ? 12 : 0));
	}

	private FlowLayout panelBody(UIComponent icon, List<String> lines, int titleWidth, boolean overlay) {
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.gap(2);
		body.padding(Insets.right(KeptScroll.GUTTER));
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(6);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(icon);
		FlowLayout title = UIContainers.verticalFlow(Sizing.fixed(titleWidth), Sizing.content());
		title.gap(1);
		for (String line : lines) title.child(label(line));
		head.child(title);
		if (overlay) head.child(ScreenParts.closeX("§7x", Insets.of(0), "progression close", () -> {
			this.overlay = false;
			screen.rebuild(true);
		}));
		body.child(head);
		body.child(ScreenParts.divider());
		return body;
	}

	private FlowLayout frame(FlowLayout body, Sizing width, boolean overlay) {
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.fill(100));
		panel.surface(overlay ? ScreenParts.OPAQUE_PANEL : PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag("progression panel");
		panel.child(scroll);
		return panel;
	}

	private static void changes(FlowLayout body, List<ProgressionList.Change> changes) {
		if (changes.isEmpty()) return;
		body.child(heading("Your numbers"));
		for (ProgressionList.Change c : changes) body.child(kv(c.name(), "§f" + c.from() + " to " + c.to()));
	}

	private static String level(String id, long now) {
		Integer level = Owned.of(Upgrades.current(), Surveyor.PROGRESSION.gear()).level(id, now);
		return level == null ? "" : Integer.toString(level);
	}

	private void rowDetails(FlowLayout body, Row row, ProgressionList.Result result, int inner, Font font) {
		Valued v = row.valued();
		String price = ProgressionText.priceText(v.price());
		body.child(kv("Price", row.from() && v.price() != null ? "§7from " + price : price));
		for (ProgressionList.PricePart part : row.parts()) body.child(part(part, inner, font));
		FlowLayout adds = kv("Adds / h", adds(row));
		if (row.why() != null) tip(adds, ScreenParts.wrap(font, 200, "§7", row.why()));
		body.child(adds);
		body.child(kv("Pays back", ProgressionText.payback(v)));
		Boolean hotm = hotm(row);
		if (!Boolean.TRUE.equals(hotm)) body.child(kv("Needs", (hotm == null ? "§f" : "§c") + "HOTM " + row.hotm()));
		for (PlanStep step : result.plan()) {
			if (step.row() == row) body.child(kv("You then", then(step) + "§7 / h"));
		}
		if (row.sameAs() != null) {
			Row same = result.row(row.sameAs());
			String other = same == null ? row.sameAs() : (same.name() + " " + same.where()).strip();
			ScreenParts.wrap(font, inner - KeptScroll.GUTTER, "§7", "About the same: §f" + other).forEach(line -> body.child(label(line)));
		}
		List<ProgressionText.Gives> gives = new ArrayList<>(ProgressionText.gives(v).stream().filter(g -> g.points() != 0).toList());
		List<ProgressionText.Extra> extras = ProgressionText.extras(v);
		if (!gives.isEmpty() || !extras.isEmpty()) {
			body.child(heading("Gives"));
			int eachWidth = 0;
			int gainWidth = 0;
			for (ProgressionText.Gives g : gives) {
				eachWidth = Math.max(eachWidth, font.width(each(g)));
				gainWidth = Math.max(gainWidth, font.width(ProgressionText.gain(g.gain())));
			}
			int shown = gives.size() > GIVES_SHOWN + 1 ? GIVES_SHOWN : gives.size();
			for (ProgressionText.Gives g : gives.subList(0, shown)) body.child(givesRow(g, eachWidth, ProgressionText.gain(g.gain()), gainWidth));
			if (shown < gives.size()) {
				LabelComponent more = label("§f" + (gives.size() - shown) + " more");
				List<String> rest = new ArrayList<>();
				for (int i = shown; i < gives.size(); i++) {
					ProgressionText.Gives g = gives.get(i);
					rest.add(ProgressionText.stat(g.stat(), g.points()) + " " + ProgressionText.gain(g.gain()));
				}
				tip(more, rest);
				body.child(more);
			}
			for (ProgressionText.Extra x : extras) {
				FlowLayout extra = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
				LabelComponent stat = label(ProgressionText.stat(x.stat(), x.points()));
				stat.horizontalSizing(Sizing.expand());
				extra.child(stat);
				extra.child(label("§7" + x.rule()));
				body.child(extra);
			}
		}
		changes(body, row.changes());
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal != null && goal.id().equals(row.id())) savedRow(body, goal);
	}

	private void savedRow(FlowLayout body, Goal goal) {
		body.child(ScreenParts.divider());
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(6);
		row.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent name = label("§7Saved already");
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		TextBoxComponent box = UIComponents.textBox(Sizing.fixed(SAVED_BOX));
		box.verticalSizing(Sizing.fixed(16));
		box.setMaxLength(14);
		String text = goal.saved() > 0 ? HudFormat.thresholdText(HudValue.Kind.COINS, goal.saved()) : "";
		box.text(text);
		savedBox = box;
		savedCommitted = text;
		row.child(box);
		body.child(row);
	}

	private static String each(ProgressionText.Gives g) {
		return g.pointPrice() == null ? "" : ProgressionText.GOLD + ProgressionText.each(g.pointPrice()) + "§7 each";
	}

	private static FlowLayout givesRow(ProgressionText.Gives g, int eachWidth, String gain, int gainWidth) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(10);
		LabelComponent stat = label(ProgressionText.stat(g.stat(), g.points()));
		stat.horizontalSizing(Sizing.expand());
		row.child(stat);
		row.child(cell(each(g), eachWidth));
		row.child(cell(gain, gainWidth));
		return row;
	}

	private FlowLayout part(ProgressionList.PricePart part, int inner, Font font) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(3);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.left(4));
		String value = part.coins() == null ? ProgressionText.NONE : "§f" + (part.coins() < 0 ? "-" : "") + ProgressionText.price(Math.abs(part.coins()));
		String count = part.count() == 1 ? "" : ProgressionText.points(part.count()) + " ";
		String text = "§7" + count + part.name();
		int room = inner - KeptScroll.GUTTER - 4 - PART_ICON - 3 - font.width(value) - 6;
		boolean coins = part.id() == null;
		if (!coins) row.child(icon(part.icon(), part.iconName(), PART_ICON));
		LabelComponent name = label(ScreenParts.clip(font, text, room));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(label(value));
		return row;
	}

	private static FlowLayout heading(String text) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(4);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.margins(Insets.top(4));
		row.child(label("§7" + text));
		row.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(LINE)).fill(true));
		return row;
	}

	private static FlowLayout kv(String key, String value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(6);
		LabelComponent name = label("§7" + key);
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(label(value));
		return row;
	}

	private UIComponent icon(String id, String name, int size) {
		ItemComponent item = UIComponents.item(id == null ? icons.stack(name) : icons.byId(id, name));
		item.sizing(Sizing.fixed(size), Sizing.fixed(size));
		return item;
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
