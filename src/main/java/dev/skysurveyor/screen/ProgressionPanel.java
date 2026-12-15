package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuCommands;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.StatRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.Valued;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// the progression tab (design s15, mockup progression-v2)
final class ProgressionPanel {
	// display choices, from the mockup at scale 2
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
	// mockup widths, used while the names keep this much room
	private static final int NAME_WIDE = 170;
	// narrower = drop a column
	private static final int NAME_MIN = 90;
	private static final int SIDE_MIN = 150;
	private static final int SIDE_MAX = 270;
	// narrower = the panel opens over the list (scale 4)
	private static final int SIDE_FROM = 600;
	private static final int ODD = 0x08FFFFFF;
	private static final int PICKED = 0x1CFFFFFF;
	private static final int LINE = 0x1CFFFFFF;
	private static final int GIVES_SHOWN = 5;
	private static final String DOWN = " ▼";
	private static final String UP = " ▲";
	private static final String NOT_WORTH = "Not worth it";
	private static final String NO_PRICE = "No price";
	// the buy order + every upgrade on its own, the two list buttons
	private static final String PLAN = "What to buy";
	private static final String ALL = "All upgrades";
	// ur item there isnt in the file, the row says which
	private static final String BLOCKED = "Can't be valued";
	private static final String POWDER = "Powder";
	// every button on the tab: the small real one the Stats + Calculator tabs use, yellow text = the one shown
	// (nick 12-15: three button looks on one tab). text width + this, 16 high
	private static final int BUTTON_PAD = 12;
	private static final int BUTTON_GAP = 4;
	// hotm not read yet: a row in Not seen yet
	private static final String HOTM = "Heart of the Mountain";
	// the menus icon for a perk u can level
	private static final String PERK_ICON = "Heart of the Mountain perk";
	// goal strip, mockup scene 3
	private static final int STRIP = 23;
	private static final int STRIP_GAP = 7;
	private static final int BAR_WIDE = 180;
	private static final int BAR_MIN = 30;
	private static final int BAR_HEIGHT = 6;
	private static final int BAR_TRACK = 0x1CFFFFFF;
	private static final int BAR_FILL = 0xFFFFAA00;
	private static final int SAVED_BOX = 48;

	private final JournalScreen screen;
	private final ItemIcons icons = new ItemIcons();
	// the lists pages (nick 12-15: no folds, upgrades apart from owned + not seen)
	private enum View {
		UPGRADES("Upgrades"), USES("Consumables"), POWDER(ProgressionPanel.POWDER), NOT_SEEN("Not seen yet"), OWNED("Owned");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	// kept while the game runs, like the calculators help
	private static View view = View.UPGRADES;
	private static String chip;
	// false = the buy order, the view the tab opens on
	private static boolean all;
	// upgrade id, null = top row when the panel has room
	private String picked;
	// the goals id while the list builds, null = none
	private String goalId;
	// the menu buttons show their short names, rows say the same
	private boolean briefMenus;
	// scale 4: the panel over the list
	private boolean overlay;
	private int shown = -1;
	private TextBoxComponent levelBox;
	private String levelFor;
	private String levelCommitted;
	private boolean refocusLevel;
	private TextBoxComponent savedBox;
	private String savedCommitted;
	// what the strip showed, it rebuilds when this moves
	private String goalShown = "";

	ProgressionPanel(JournalScreen screen) {
		this.screen = screen;
	}

	boolean stale() {
		return Surveyor.PROGRESSION_ROWS.version() != shown || !goalKey().equals(goalShown);
	}

	// the goal and the numbers its strip shows
	private static String goalKey() {
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal == null) return "";
		Goal.Status status = Surveyor.HUD.goal();
		return goal + " " + (status == null ? "" : String.join(" ", stripNumbers(status)));
	}

	// caxton cancels onValueChange, poll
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

	// 2.5M, 2,500,000 or empty (0). null = cant read it
	static Double parseCoins(String text) {
		if (text.isEmpty()) return 0.0;
		Double coins = HudFormat.parseThreshold(HudValue.Kind.COINS, text);
		return coins == null || coins < 0 ? null : coins;
	}

	// 0 to the top level, null = cant read it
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

	// enter lets go of the level box
	boolean enter() {
		boolean level = levelBox != null && levelBox.isFocused();
		boolean saved = savedBox != null && savedBox.isFocused();
		if (!level && !saved) return false;
		// take what was typed this tick before the box goes
		poll();
		screen.rebuild(true);
		return true;
	}

	// esc: the panel over the list first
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

	List<String> footer() {
		ProgressionRows rows = Surveyor.PROGRESSION_ROWS;
		if (rows.state() != ProgressionRows.State.READY) return List.of();
		return List.of("§7You now " + ProgressionText.GOLD + ProgressionText.price(rows.result().now()) + "§7 / h");
	}

	void build(FlowLayout content, int width) {
		ProgressionRows rows = Surveyor.PROGRESSION_ROWS;
		shown = rows.version();
		goalShown = goalKey();
		levelBox = null;
		levelFor = null;
		savedBox = null;
		Font font = font();
		int inner = width - 2 * JournalScreen.PADDING;
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
		column.gap(GAP);
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		// on starting values, said like the calculator tab
		if (progress.shows()) column.child(GuidePanel.progressRow(progress, inner));
		ProgressionRows.State state = rows.state();
		if (state != ProgressionRows.State.READY) {
			String text = switch (state) {
				case NO_PRICES -> "§7Waiting for Bazaar prices";
				case FAILED -> "§cCouldn't work out your numbers";
				default -> "§7Working out your numbers";
			};
			column.child(JournalScreen.panelWith(label(text), Sizing.fill(100), Sizing.content()));
			content.child(column);
			return;
		}
		ProgressionList.Result result = rows.result();
		View v = shownView(result);
		// stat chips only on the upgrades
		Chip on = v == View.UPGRADES ? chip(result) : null;
		List<Row> main = result.prices() ? result.list() : result.noPrice();
		// no menu read yet: the list would be all not seen, so the menus come first
		boolean unread = noMenuRead();
		boolean side = !unread && width >= SIDE_FROM;
		int sideWidth = side ? Math.clamp(width * 28L / 100, SIDE_MIN, SIDE_MAX) : Math.min(SIDE_MAX, inner - 30);
		if (side) overlay = false;
		// picked: what the panel shows. wide = the top row by default
		boolean plan = v == View.UPGRADES && on == null && !all && !result.plan().isEmpty();
		Object pick = unread ? null : pick(result, v, on, main, side, plan);
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(GAP);
		int listWidth = side ? inner - sideWidth - GAP : inner;
		Goal goal = Surveyor.PROGRESSION.goal();
		// the strips sit over the list only, the panel keeps its height
		FlowLayout left = UIContainers.verticalFlow(Sizing.fixed(listWidth), Sizing.fill(100));
		left.gap(GAP);
		if (unread) {
			left.child(firstRead(listWidth, font));
		} else {
			FlowLayout menus = menus(listWidth, font);
			if (menus != null) left.child(menus);
			if (goal != null) left.child(strip(goal, result, listWidth, font));
			FlowLayout list = list(result, v, on, main, listWidth, pick, font, goal == null ? null : goal.id(), plan);
			list.verticalSizing(Sizing.expand());
			left.child(list);
		}
		body.child(left);
		if (side && pick != null) {
			body.child(sidePanel(pick, result, Sizing.fixed(sideWidth), font, false));
		} else if (side) {
			FlowLayout empty = UIContainers.verticalFlow(Sizing.fixed(sideWidth), Sizing.fill(100));
			empty.surface(PANEL);
			body.child(empty);
		} else if (overlay && pick != null) {
			FlowLayout panel = sidePanel(pick, result, Sizing.fixed(sideWidth), font, true);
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

	// a page w/ nothing on it isnt in the bar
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

	// a Row, Plain, UseRow or PerkRow, null = nothing
	private Object pick(ProgressionList.Result result, View v, Chip on, List<Row> main, boolean side, boolean plan) {
		if (picked != null) {
			// the buy orders own rows: valued on top of the buys b4
			if (plan) {
				for (PlanStep step : result.plan()) {
					if (step.row().id().equals(picked)) return step.row();
				}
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
				return result.uses().getFirst();
			}
			case POWDER -> {
				return result.perks().getFirst();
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
			List<StatRow> stat = ProgressionList.byStat(main, on);
			return stat.isEmpty() ? null : stat.getFirst().row();
		}
		if (plan) return result.plan().getFirst().row();
		return main.isEmpty() ? null : main.getFirst();
	}

	// by the menu that reads them, in the order of the Update from buttons. no menu last
	private static List<Plain> notSeen(ProgressionList.Result result) {
		List<Plain> out = new ArrayList<>(result.notSeen());
		out.sort(Comparator.comparingInt(p -> {
			Menu menu = Owned.readFrom(p.upgrade()).menu();
			return menu == null ? Menu.values().length : menu.ordinal();
		}));
		return out;
	}

	private String pickedId(Object pick) {
		if (pick instanceof Row r) return r.id();
		if (pick instanceof Plain p) return p.id();
		if (pick instanceof UseRow u) return u.id();
		if (pick instanceof PerkRow p) return p.id();
		return null;
	}

	// list

	// key = what the cells hold: price, adds, pays, then, points, each
	private record Col(String key, String title, List<String> values, int mock, int width) {
		Col sized(int w) {
			return new Col(key, title, values, mock, w);
		}
	}

	// goal = its id, null = none. plan = the buy order shows, else every row valued from now
	private FlowLayout list(ProgressionList.Result result, View v, Chip on, List<Row> main, int width, Object pick, Font font, String goal, boolean plan) {
		goalId = goal;
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		panel.surface(PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width - 2 * PAD;
		int room = inner - KeptScroll.GUTTER;
		panel.child(views(result, v, inner, font));
		String pickedId = pickedId(pick);
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		int index = 0;
		switch (v) {
			case USES -> {
				List<Col> cols = fit(useCols(result.uses()), room, font);
				int nameRoom = nameRoom(cols, room);
				panel.child(header(cols, nameRoom, "Consumable"));
				for (UseRow u : result.uses()) rows.child(useRow(u, under(useCells(u), cols), cols, nameRoom, index++, u.id().equals(pickedId), font));
			}
			case POWDER -> {
				List<Col> cols = fit(perkCols(result.perks()), room, font);
				int nameRoom = nameRoom(cols, room);
				panel.child(header(cols, nameRoom, "Perk"));
				// 1M of one powder isnt 1M of another: a list each, the best ones powder first
				Map<String, List<PerkRow>> byPowder = new LinkedHashMap<>();
				for (PerkRow p : result.perks()) byPowder.computeIfAbsent(p.perk().powder(), k -> new ArrayList<>()).add(p);
				for (Map.Entry<String, List<PerkRow>> e : byPowder.entrySet()) {
					if (byPowder.size() > 1) {
						rows.child(sectionHeader(ProgressionText.powderColour(e.getKey()) + ProgressionText.powderName(e.getKey()), e.getValue().size()));
					}
					index = 0;
					for (PerkRow p : e.getValue()) rows.child(perkRow(p, under(perkCells(p), cols), cols, nameRoom, index++, p.id().equals(pickedId), font));
				}
			}
			case NOT_SEEN -> {
				if (!result.perksSeen()) rows.child(hotmRow(index++, inner, font));
				for (Plain p : notSeen(result)) {
					rows.child(plainRow(p, from(p), index++, p.id().equals(pickedId), inner, font));
				}
			}
			case OWNED -> {
				for (Plain p : result.owned()) rows.child(plainRow(p, null, index++, p.id().equals(pickedId), inner, font));
			}
			default -> upgrades(panel, rows, result, on, main, room, pickedId, font, plan);
		}
		rows.padding(Insets.right(KeptScroll.GUTTER));
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), rows);
		// own scroll per view, a short stat list kept the all lists offset
		scroll.tag(v != View.UPGRADES ? "progression " + v.name() : on != null ? "progression " + on.key() : plan ? "progression plan" : "progression");
		panel.child(scroll);
		return panel;
	}

	// the buy order, all, or by stat. all ends w/ no price + not worth it, open
	private void upgrades(FlowLayout panel, FlowLayout rows, ProgressionList.Result result, Chip on, List<Row> main, int room, String pickedId, Font font,
			boolean plan) {
		FlowLayout chips = chips(result, on, room + KeptScroll.GUTTER);
		if (chips != null) panel.child(chips);
		int index = 0;
		if (on != null) {
			List<StatRow> statRows = ProgressionList.byStat(main, on);
			List<Col> cols = fit(statCols(on, statRows), room, font);
			int nameRoom = nameRoom(cols, room);
			panel.child(header(cols, nameRoom, "Upgrade"));
			for (StatRow st : statRows) {
				rows.child(row(st.row(), cells(st.row(), cols, st, null), cols, nameRoom, index++, st.row().id().equals(pickedId), font));
			}
			return;
		}
		List<Row> shownRows = new ArrayList<>();
		List<PlanStep> steps = plan ? result.plan() : List.of();
		if (plan) steps.forEach(step -> shownRows.add(step.row()));
		else shownRows.addAll(main);
		List<Row> noPrice = !plan && result.prices() ? result.noPrice() : List.of();
		List<Row> notWorth = plan ? List.of() : result.notWorth();
		shownRows.addAll(noPrice);
		shownRows.addAll(notWorth);
		List<Col> cols = fit(allCols(shownRows, steps, plan), room, font);
		int nameRoom = nameRoom(cols, room);
		panel.child(header(cols, nameRoom, "Upgrade"));
		if (plan) {
			for (PlanStep step : result.plan()) {
				Row r = step.row();
				rows.child(row(r, cells(r, cols, null, step), cols, nameRoom, index++, r.id().equals(pickedId), font));
			}
		} else {
			for (Row r : main) rows.child(row(r, cells(r, cols, null, null), cols, nameRoom, index++, r.id().equals(pickedId), font));
		}
		if (index == 0) rows.child(emptyRow("§7Nothing left to buy"));
		section(rows, NO_PRICE, noPrice, cols, nameRoom, pickedId, font);
		section(rows, NOT_WORTH, notWorth, cols, nameRoom, pickedId, font);
		if (plan || result.leftOut().isEmpty()) return;
		rows.child(sectionHeader(BLOCKED, result.leftOut().size()));
		index = 0;
		for (ProgressionList.Blocked b : result.leftOut()) {
			rows.child(plainRow(b.row(), b.item(), index++, b.row().id().equals(pickedId), room + KeptScroll.GUTTER, font));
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
			price.add(ProgressionText.priceText(r.valued().price()));
			adds.add(adds(r));
			pays.add(ProgressionText.payback(r.valued()));
		}
		for (PlanStep step : steps) then.add(then(step));
		List<Col> out = new ArrayList<>();
		out.add(new Col("price", "Price", price, 62, 0));
		out.add(new Col("adds", "Adds / h", adds, 62, 0));
		// the buy order is in its own order, the list shortest first
		out.add(new Col("pays", plan ? "Pays back" : "Pays back" + UP, pays, 62, 0));
		if (plan) out.add(new Col("then", "You then", then, 62, 0));
		return out;
	}

	// the most net / h first
	private static List<Col> useCols(List<UseRow> uses) {
		List<List<String>> cells = new ArrayList<>(List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
		for (UseRow u : uses) {
			List<String> c = useCells(u);
			for (int i = 0; i < 4; i++) cells.get(i).add(c.get(i));
		}
		return List.of(new Col("price", "Cost / h", cells.get(0), 62, 0), new Col("adds", "Adds / h", cells.get(1), 62, 0),
				new Col("pays", "Net / h" + DOWN, cells.get(2), 62, 0), new Col("then", "Lasts", cells.get(3), 62, 0));
	}

	// the most per 1M powder first
	private static List<Col> perkCols(List<PerkRow> perks) {
		List<List<String>> cells = new ArrayList<>(List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
		for (PerkRow p : perks) {
			List<String> c = perkCells(p);
			for (int i = 0; i < 3; i++) cells.get(i).add(c.get(i));
		}
		return List.of(new Col("price", POWDER, cells.get(0), 62, 0), new Col("adds", "Adds / h", cells.get(1), 62, 0),
				new Col("pays", "Per 1M powder" + DOWN, cells.get(2), 62, 0));
	}

	// one button per page, counts grey. names alone when the counts dont fit
	private FlowLayout views(ProgressionList.Result result, View on, int inner, Font font) {
		List<View> shown = new ArrayList<>();
		for (View v : View.values()) {
			if (shows(result, v)) shown.add(v);
		}
		int wide = -BUTTON_GAP;
		for (View v : shown) wide += font.width(v.label + " " + count(result, v)) + BUTTON_PAD + BUTTON_GAP;
		boolean counts = wide <= inner;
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
		return bar;
	}

	// coins / h once its bought, w/ the buys b4 it
	private static String then(PlanStep step) {
		return ProgressionText.GOLD + ProgressionText.price(step.then());
	}

	// powder for the next level, adds / h, per 1M powder. a perk that adds nothing where its tree is on: -
	private static List<String> perkCells(PerkRow p) {
		String adds = p.empty() ? ProgressionText.NONE : ProgressionText.gain(p.valued().gain()) + (p.why() == null ? "" : "§7?");
		String per = p.empty() || p.valued().gain() <= 0 ? ProgressionText.NONE : ProgressionText.GAIN + "+" + ProgressionText.two(p.perMillion());
		return List.of(ProgressionText.powder(p.perk().powder(), p.cost()), adds, per, "");
	}

	// cost / h, adds / h, net / h, lasts
	private static List<String> useCells(UseRow u) {
		return List.of(ProgressionText.GOLD + ProgressionText.two(u.cost()), ProgressionText.gain(u.valued().gain()), ProgressionText.gain(u.net()),
				ProgressionText.lasts(u.use().minutes()));
	}

	// a consumable or perk rows four under its columns
	private static List<String> under(List<String> four, List<Col> cols) {
		List<String> out = new ArrayList<>();
		for (Col c : cols) {
			out.add(switch (c.key()) {
				case "price" -> four.get(0);
				case "adds" -> four.get(1);
				case "pays" -> four.get(2);
				default -> four.get(3);
			});
		}
		return out;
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
		return List.of(new Col("points", on.name(), points, 62, 0), new Col("each", "Per point" + UP, per, 76, 0),
				new Col("adds", "Adds / h", adds, 62, 0), new Col("pays", "Pays back", pays, 62, 0));
	}

	// mockup widths when the names keep room, else as wide as the text, then the 4th and the first go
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

	// mockup widths get the wide gap
	private static int gapFor(List<Col> cols) {
		for (Col c : cols) {
			if (c.width() < c.mock()) return COL_GAP_NARROW;
		}
		return COL_GAP;
	}

	// s = a by-stat row, step = a buy order row, both null = the list
	private static List<String> cells(Row r, List<Col> cols, StatRow s, PlanStep step) {
		List<String> out = new ArrayList<>();
		for (Col c : cols) {
			out.add(switch (c.key()) {
				case "price" -> ProgressionText.priceText(r.valued().price());
				case "adds" -> s != null ? ProgressionText.gain(s.gain()) : adds(r);
				case "pays" -> ProgressionText.payback(r.valued());
				case "then" -> step == null ? "" : then(step);
				case "each" -> s.perPoint() == null ? ProgressionText.NONE : ProgressionText.GOLD + ProgressionText.each(s.perPoint());
				default -> c.values().isEmpty() ? "" : statPoints(c, s);
			});
		}
		return out;
	}

	private static String statPoints(Col c, StatRow s) {
		// same colour as the column was built w/
		String first = c.values().getFirst();
		String colour = first.length() >= 2 && first.charAt(0) == '§' ? first.substring(0, 2) : "§f";
		return colour + "+" + ProgressionText.points(s.points());
	}

	// a ? when the gain rests on a guess
	private static String adds(Row r) {
		return ProgressionText.gain(r.valued().gain()) + (r.why() == null ? "" : "§7?");
	}

	private static FlowLayout header(List<Col> cols, int nameRoom, String title) {
		FlowLayout header = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(12));
		header.verticalAlignment(VerticalAlignment.CENTER);
		// rows sit left of the scroll bar
		header.padding(Insets.of(0, 0, ROW_PAD, ROW_PAD + KeptScroll.GUTTER));
		header.gap(gapFor(cols));
		LabelComponent name = label("§7" + title);
		name.horizontalSizing(Sizing.fixed(ICON + ICON_GAP + nameRoom));
		header.child(name);
		for (Col c : cols) header.child(cell("§7" + c.title(), c.width()));
		return header;
	}

	private static LabelComponent cell(String text, int width) {
		LabelComponent l = label(text);
		l.horizontalSizing(Sizing.fixed(width));
		l.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		return l;
	}

	private FlowLayout row(Row r, List<String> cells, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		int gap = gapFor(cols);
		row.gap(gap);
		if (picked) row.surface(Surface.flat(PICKED));
		else if (index % 2 == 1) row.surface(Surface.flat(ODD));
		FlowLayout name = UIContainers.horizontalFlow(Sizing.fixed(ICON + ICON_GAP + nameRoom), Sizing.fill(100));
		name.verticalAlignment(VerticalAlignment.CENTER);
		name.gap(ICON_GAP);
		name.child(icon(r.icon(), r.iconName(), ICON));
		FlowLayout lines = UIContainers.verticalFlow(Sizing.fixed(Math.max(10, nameRoom)), Sizing.content());
		lines.gap(1);
		// the goal mark never gets cut
		String mark = r.id().equals(goalId) ? " " + ProgressionText.GOLD + "Goal" : "";
		// a bundle: where it gets u first, its parts get cut on a narrow screen
		String title = r.isBundle() ? "§f" + Character.toUpperCase(r.where().charAt(0)) + r.where().substring(1) + " §7" + r.name()
				: "§f" + r.name() + " §7" + r.where();
		lines.child(label(ScreenParts.clip(font, title, nameRoom - font.width(mark)) + mark));
		lines.child(label(statLine(r.valued(), nameRoom, font)));
		name.child(lines);
		row.child(name);
		for (int i = 0; i < cols.size(); i++) {
			LabelComponent c = cell(cells.get(i), cols.get(i).width());
			if (r.why() != null && cols.get(i).key().equals("adds")) tip(c, ScreenParts.wrap(font, 200, "§7", r.why()));
			row.child(c);
		}
		// a bundle is a few upgrades, nothing to say u have
		hookRow(row, r.id(), r.isBundle() ? null : () -> Surveyor.PROGRESSION.mark(r.id(), r.tier()));
		return row;
	}

	// left = pick, right = have it
	private void hookRow(FlowLayout row, String id, Runnable have) {
		row.cursorStyle(CursorStyle.HAND);
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == 1) {
				// consumables: no have it
				if (have == null) return false;
				Guard.run("progression have it", have);
				return true;
			}
			if (event.button() != 0) return false;
			picked = id;
			overlay = true;
			screen.rebuild(true);
			return true;
		});
	}

	// as many stats as fit, then "N more"
	static String statLine(Valued v, int room, Font font) {
		List<ProgressionText.Gives> gives = new ArrayList<>();
		for (ProgressionText.Gives g : ProgressionText.gives(v)) {
			if (g.points() != 0) gives.add(g);
		}
		// what a step rule adds: on the stats own points, or after them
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

	private FlowLayout perkRow(PerkRow p, List<String> cells, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(gapFor(cols));
		if (picked) row.surface(Surface.flat(PICKED));
		else if (index % 2 == 1) row.surface(Surface.flat(ODD));
		FlowLayout name = UIContainers.horizontalFlow(Sizing.fixed(ICON + ICON_GAP + nameRoom), Sizing.fill(100));
		name.verticalAlignment(VerticalAlignment.CENTER);
		name.gap(ICON_GAP);
		name.child(icon(null, PERK_ICON, ICON));
		FlowLayout lines = UIContainers.verticalFlow(Sizing.fixed(Math.max(10, nameRoom)), Sizing.content());
		lines.gap(1);
		lines.child(label(ScreenParts.clip(font, "§f" + p.perk().name() + (p.tree() == null ? "" : " §7" + ProgressionText.tree(p.tree())), nameRoom)));
		lines.child(label(statLine(perkGives(p), nameRoom, font)));
		name.child(lines);
		row.child(name);
		for (int i = 0; i < cols.size(); i++) {
			LabelComponent c = cell(cells.get(i), cols.get(i).width());
			if (p.why() != null && cols.get(i).key().equals("adds")) tip(c, ScreenParts.wrap(font, 200, "§7", p.why()));
			row.child(c);
		}
		hookRow(row, p.id(), null);
		return row;
	}

	// what the next level gives as the menu says it, w/ each stats part of the gain where its tree is on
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

	private FlowLayout useRow(UseRow u, List<String> cells, List<Col> cols, int nameRoom, int index, boolean picked, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(gapFor(cols));
		if (picked) row.surface(Surface.flat(PICKED));
		else if (index % 2 == 1) row.surface(Surface.flat(ODD));
		FlowLayout name = UIContainers.horizontalFlow(Sizing.fixed(ICON + ICON_GAP + nameRoom), Sizing.fill(100));
		name.verticalAlignment(VerticalAlignment.CENTER);
		name.gap(ICON_GAP);
		name.child(icon(u.icon(), u.iconName(), ICON));
		FlowLayout lines = UIContainers.verticalFlow(Sizing.fixed(Math.max(10, nameRoom)), Sizing.content());
		lines.gap(1);
		// running never gets cut, like the goal mark
		String mark = u.running() ? " " + ProgressionText.GAIN + "Active" : "";
		lines.child(label(ScreenParts.clip(font, "§f" + u.name(), nameRoom - font.width(mark)) + mark));
		lines.child(label(statLine(u.valued(), nameRoom, font)));
		name.child(lines);
		row.child(name);
		for (int i = 0; i < cols.size(); i++) row.child(cell(cells.get(i), cols.get(i).width()));
		hookRow(row, u.id(), null);
		return row;
	}

	// the menus the tab reads, always in sight (nick 12-14: no fold, players have to see what to update)
	// a button opens the menu. red = never read or pages left, the hover says when. null = gear not loaded yet
	private FlowLayout menus(int width, Font font) {
		Gear gear = Surveyor.PROGRESSION.gear();
		if (gear == null) return null;
		long now = System.currentTimeMillis();
		FlowLayout strip = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		strip.surface(PANEL);
		strip.padding(Insets.of(3, 3, PAD, PAD));
		strip.gap(3);
		int inner = width - 2 * PAD;
		String word = "§7Update from";
		List<MenuList.Row> menus = menuRows(gear, now);
		// the short names when the full ones need a 2nd line
		boolean brief = font.width(word) + menusWidth(menus, false, font) > inner;
		briefMenus = brief;
		FlowLayout line = buttonLine();
		line.child(label(word));
		int used = font.width(word);
		for (MenuList.Row r : menus) {
			Menu menu = r.menu();
			String text = menuText(r, brief);
			int w = font.width(text) + BUTTON_PAD;
			if (used + BUTTON_GAP + w > inner) {
				strip.child(line);
				line = buttonLine();
				used = -BUTTON_GAP;
			}
			ButtonComponent button = menuButton(r, text, now);
			// the full name only where the button cut it
			if (brief && !text.contains(menu.label)) tip(button, List.of("§f" + menu.label, readText(r, now)));
			line.child(button);
			used += BUTTON_GAP + w;
		}
		strip.child(line);
		return strip;
	}

	// a button never moves
	private static List<MenuList.Row> menuRows(Gear gear, long now) {
		List<MenuList.Row> menus = new ArrayList<>(MenuList.rows(gear, now));
		menus.removeIf(r -> !r.menu().confirmed);
		menus.sort(Comparator.comparingInt(r -> r.menu().ordinal()));
		return menus;
	}

	// fresh install, or every read older than 30 days
	private static boolean noMenuRead() {
		Gear gear = Surveyor.PROGRESSION.gear();
		if (gear == null) return false;
		List<MenuList.Row> menus = menuRows(gear, System.currentTimeMillis());
		return !menus.isEmpty() && menus.stream().allMatch(r -> r.state() == MenuList.State.NOT_YET);
	}

	// the one send in the mod, MenuCommands says who may call it
	private static ButtonComponent menuButton(MenuList.Row r, String text, long now) {
		Menu menu = r.menu();
		ButtonComponent button = PackButton.sized(text, BUTTON_PAD, b -> Guard.run("menu open", () -> {
			// a click only: enter or space on a focused button is a key press
			if (Minecraft.getInstance().getLastInputType().isKeyboard()) return;
			if (MenuCommands.open(menu)) MenuGuideOverlay.started(menu);
		}));
		button.active(MenuCommands.canOpen(menu));
		if (r.state() != MenuList.State.READ) button.renderer(PackButton.ALERT);
		tip(button, List.of(readText(r, now)));
		return button;
	}

	private static String readText(MenuList.Row r, long now) {
		return (r.state() == MenuList.State.READ ? "§7Read " : "§e") + r.read(now);
	}

	// in place of the list until a menu was read
	private FlowLayout firstRead(int width, Font font) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.expand());
		box.surface(PANEL);
		box.horizontalAlignment(HorizontalAlignment.CENTER);
		box.verticalAlignment(VerticalAlignment.CENTER);
		box.gap(4);
		Gear gear = Surveyor.PROGRESSION.gear();
		long now = System.currentTimeMillis();
		List<MenuList.Row> menus = menuRows(gear, now);
		int wide = 0;
		for (MenuList.Row r : menus) wide = Math.max(wide, font.width(menuText(r, false)) + BUTTON_PAD);
		LabelComponent text = label("§fOpen each menu once so the list knows what you own");
		text.margins(Insets.bottom(4));
		box.child(text);
		// 2 columns, fits scale 4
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
		int w = 0;
		for (MenuList.Row r : menus) w += BUTTON_GAP + font.width(menuText(r, brief)) + BUTTON_PAD;
		return w;
	}

	// a tick = read. left to read: the button is red, the pages say how far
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

	// the name its button has
	private String from(Plain p) {
		Owned.ReadFrom from = Owned.readFrom(p.upgrade());
		return from.menu() == null ? from.text() : menuName(from.menu(), briefMenus);
	}

	// nothing to pick, the menus strip says where to look
	private FlowLayout hotmRow(int index, int inner, Font font) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(SMALL_ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(ICON_GAP);
		if (index % 2 == 1) row.surface(Surface.flat(ODD));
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

	// a heading in the list, always open
	private void section(FlowLayout rows, String name, List<Row> list, List<Col> cols, int nameRoom, String pickedId, Font font) {
		if (list.isEmpty()) return;
		rows.child(sectionHeader(name, list.size()));
		int index = 0;
		for (Row r : list) rows.child(row(r, cells(r, cols, null, null), cols, nameRoom, index++, r.id().equals(pickedId), font));
	}

	// from = where a not seen row is read, or the item a blocked one sits next to. null = none
	private FlowLayout plainRow(Plain p, String from, int index, boolean picked, int inner, Font font) {
		HoverFlow row = new HoverFlow(Sizing.fill(100), Sizing.fixed(SMALL_ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.horizontal(ROW_PAD));
		row.gap(ICON_GAP);
		if (picked) row.surface(Surface.flat(PICKED));
		else if (index % 2 == 1) row.surface(Surface.flat(ODD));
		row.child(icon(p.icon(), p.iconName(), ICON));
		int room = inner - ICON - ICON_GAP - 2 * ROW_PAD - KeptScroll.GUTTER - (from == null ? 0 : font.width(from) + ICON_GAP);
		LabelComponent name = label(ScreenParts.clip(font, "§f" + p.name() + " §7" + p.where(), room));
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		if (from != null) row.child(label("§7" + from));
		hookRow(row, p.id(), () -> have(p));
		return row;
	}

	// right-click on a not seen or owned row. typed: pick it, the level box does it
	private void have(Plain p) {
		if (p.upgrade().on().typed() != null) {
			picked = p.id();
			overlay = true;
			refocusLevel = true;
			screen.rebuild(true);
			return;
		}
		if (p.marked()) Surveyor.PROGRESSION.unmark(p.id());
		// not seen: the first one. a blocked row takes no mark
		else if (p.tier() < 0 && Surveyor.PROGRESSION_ROWS.result().blocked(p.id()) == null) Surveyor.PROGRESSION.mark(p.id(), 0);
	}

	// chips

	// the buy order, every upgrade on its own, then the list by one stat: its cheapest points first. null = only one way to show it
	// not "buy order": thats the bazaars word, the upgrade prices setting uses it (nick 12-15)
	private FlowLayout chips(ProgressionList.Result result, Chip on, int inner) {
		List<UIComponent> items = new ArrayList<>();
		List<Integer> widths = new ArrayList<>();
		// no buy order (no prices yet, or nothing pays back): the list is all there is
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
			// the word + its stat buttons go on a line of their own when they dont all fit after the list buttons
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
		return PackButton.sized((on ? "§e" : "§f") + name, BUTTON_PAD, b -> Guard.run("progression chip", () -> {
			click.run();
			picked = null;
			screen.rebuild(true);
		}));
	}

	// goal strip

	private FlowLayout strip(Goal goal, ProgressionList.Result result, int width, Font font) {
		FlowLayout strip = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.fixed(STRIP));
		strip.surface(PANEL);
		strip.padding(Insets.horizontal(PAD));
		strip.gap(STRIP_GAP);
		strip.verticalAlignment(VerticalAlignment.CENTER);
		Row row = result.row(goal.id());
		Plain plain = row == null ? result.plain(goal.id()) : null;
		String name = row != null ? row.name() : plain != null ? plain.name() : goal.id();
		String icon = row != null ? row.icon() : plain != null ? plain.icon() : null;
		String iconName = row != null ? row.iconName() : plain != null ? plain.iconName() : name;
		Goal.Status status = Surveyor.HUD.goal();
		String[] numbers = status == null ? null : stripNumbers(status);
		String have = numbers == null ? ProgressionText.NONE : numbers[0];
		String time = numbers == null ? "" : numbers[1];
		String word = "§7Goal";
		String clear = "Clear goal";
		// word, icon, name, numbers, time, spacer (1 wide), link; the bar adds one more gap
		int kids = time.isEmpty() ? 6 : 7;
		int fixed = 2 * PAD + font.width(word) + ICON + font.width(have) + font.width(time) + 1 + font.width(clear) + BUTTON_PAD;
		int room = width - fixed - STRIP_GAP * (kids - 1);
		// the name first, then the bar gets what's left, then the name gets cut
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

	// 9.2M / 16.5M, then 23m left or Reached. "-" parts w/o a price or a rate yet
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

	// right panel

	private FlowLayout sidePanel(Object pick, ProgressionList.Result result, Sizing width, Font font, boolean overlay) {
		if (pick instanceof UseRow u) return usePanel(u, width, font, overlay);
		if (pick instanceof PerkRow p) return perkPanel(p, width, font, overlay);
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.fill(100));
		// over the list: no see-through
		panel.surface(overlay ? Surface.flat(0xFF141414).and(Surface.outline(0x30FFFFFF)) : PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width.value - 2 * PAD;
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.gap(2);
		Row row = pick instanceof Row r ? r : null;
		Plain plain = pick instanceof Plain p ? p : null;
		String id = row != null ? row.id() : plain.id();
		String name = row != null ? row.name() : plain.name();
		String where = row != null ? row.where() : plain.where();
		String icon = row != null ? row.icon() : plain.icon();
		String iconName = row != null ? row.iconName() : plain.iconName();
		String rarity = row != null ? ProgressionText.rarity(row.rarity()) : "§f";
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(6);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(icon(icon, iconName, BIG_ICON));
		FlowLayout title = UIContainers.verticalFlow(Sizing.fixed(Math.max(20, inner - BIG_ICON - 6 - (overlay ? 12 : 0))), Sizing.content());
		title.gap(1);
		ScreenParts.wrap(font, title.horizontalSizing().get().value, rarity, name).forEach(line -> title.child(label(line)));
		title.child(label(ScreenParts.clip(font, "§7" + where, title.horizontalSizing().get().value)));
		head.child(title);
		if (overlay) head.child(ScreenParts.closeX("§7x", Insets.of(0), "progression close", () -> {
			this.overlay = false;
			screen.rebuild(true);
		}));
		body.child(head);
		body.child(JournalScreen.divider());
		if (row != null) rowDetails(body, row, result, inner, font);
		else if (result.blocked(id) != null) {
			String item = result.blocked(id).item();
			ScreenParts.wrap(font, inner - KeptScroll.GUTTER, "§7", item == null ? BLOCKED : "The list doesn't know your " + item).forEach(line -> body.child(label(line)));
		} else if (plain.tier() < 0) body.child(readFrom(plain));
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), withGutter(body));
		scroll.tag("progression panel");
		panel.child(scroll);
		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		buttons.horizontalAlignment(HorizontalAlignment.RIGHT);
		buttons.verticalAlignment(VerticalAlignment.CENTER);
		buttons.gap(4);
		// a bundle: a few upgrades, no goal, level or have it of its own
		boolean bundle = row != null && row.isBundle();
		boolean typed = !bundle && (row != null ? row.upgrade() : plain.upgrade()).on().typed() != null;
		int half = (inner - 4) / 2;
		Goal goal = Surveyor.PROGRESSION.goal();
		boolean isGoal = goal != null && goal.id().equals(id);
		// a price and a gain. the goal itself: the strip clears it
		ButtonComponent goalButton = !bundle && !isGoal && row != null && row.priced() && row.valued().gain() > 0
				? PackButton.button(Component.literal("Set as goal"), b -> {
					Surveyor.PROGRESSION.setGoal(id, row.tier());
					screen.rebuild(true);
				})
				: null;
		if (goalButton != null) {
			goalButton.horizontalSizing(Sizing.fixed(half));
			goalButton.verticalSizing(Sizing.fixed(20));
		}
		if (typed && goalButton != null) {
			// the level box takes the row, the goal goes over it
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
			String level = level(row, plain);
			box.text(level);
			levelBox = box;
			levelFor = id;
			levelCommitted = level;
			buttons.child(box);
		} else {
			boolean marked = plain != null && plain.marked();
			// seen in a menu: nothing to say
			// next to an item the file doesnt know: a mark would value it from the wrong step
			boolean show = !bundle && (row != null || marked || plain.tier() < 0 && result.blocked(id) == null);
			if (show) {
				ButtonComponent have = PackButton.button(Component.literal((marked ? "§e" : "§f") + "I have this"), b -> {
					if (row != null) Surveyor.PROGRESSION.mark(id, row.tier());
					else have(plain);
				});
				have.horizontalSizing(Sizing.fixed(half));
				have.verticalSizing(Sizing.fixed(20));
				buttons.child(have);
			}
		}
		panel.child(buttons);
		return panel;
	}

	// where a not seen row is read: its Update from button, so its one click from here
	private FlowLayout readFrom(Plain plain) {
		Menu menu = Owned.readFrom(plain.upgrade()).menu();
		Gear gear = Surveyor.PROGRESSION.gear();
		MenuList.Row menuRow = null;
		long now = System.currentTimeMillis();
		if (menu != null && gear != null) {
			for (MenuList.Row r : menuRows(gear, now)) {
				if (r.menu() == menu) menuRow = r;
			}
		}
		if (menuRow == null) return kv("Read from", "§f" + from(plain));
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		line.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent key = label("§7Read from");
		key.horizontalSizing(Sizing.expand());
		line.child(key);
		line.child(menuButton(menuRow, menuText(menuRow, briefMenus), now));
		return line;
	}

	// a consumable: per use and per hour, no goal or have it (design 8.2)
	private FlowLayout usePanel(UseRow u, Sizing width, Font font, boolean overlay) {
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.fill(100));
		panel.surface(overlay ? Surface.flat(0xFF141414).and(Surface.outline(0x30FFFFFF)) : PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width.value - 2 * PAD;
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.gap(2);
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(6);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(icon(u.icon(), u.iconName(), BIG_ICON));
		FlowLayout title = UIContainers.verticalFlow(Sizing.fixed(Math.max(20, inner - BIG_ICON - 6 - (overlay ? 12 : 0))), Sizing.content());
		title.gap(1);
		int titleWidth = title.horizontalSizing().get().value;
		ScreenParts.wrap(font, titleWidth, ProgressionText.rarity(u.rarity()), u.name()).forEach(line -> title.child(label(line)));
		if (u.running()) title.child(label(ProgressionText.GAIN + "Active"));
		head.child(title);
		if (overlay) head.child(ScreenParts.closeX("§7x", Insets.of(0), "progression close", () -> {
			this.overlay = false;
			screen.rebuild(true);
		}));
		body.child(head);
		body.child(JournalScreen.divider());
		Valued v = u.valued();
		body.child(kv("Price", ProgressionText.priceText(v.price())));
		for (ProgressionList.PricePart part : u.parts()) body.child(part(part, inner, font));
		body.child(kv("Lasts", ProgressionText.lasts(u.use().minutes())));
		body.child(kv("Cost / h", ProgressionText.GOLD + ProgressionText.two(u.cost())));
		body.child(kv("Adds / h", ProgressionText.gain(v.gain())));
		body.child(kv("Net / h", ProgressionText.gain(u.net())));
		List<ProgressionText.Gives> gives = ProgressionText.gives(v).stream().filter(g -> g.points() != 0).toList();
		if (!gives.isEmpty()) {
			body.child(heading("Gives"));
			int gainWidth = 0;
			for (ProgressionText.Gives g : gives) gainWidth = Math.max(gainWidth, font.width(ProgressionText.gain(g.gain())));
			// no point price, a use isnt bought per point
			for (ProgressionText.Gives g : gives) body.child(givesRow(new ProgressionText.Gives(g.stat(), g.points(), g.gain(), null), 0, gainWidth));
		}
		if (!u.changes().isEmpty()) {
			body.child(heading("Your numbers"));
			for (ProgressionList.Change c : u.changes()) body.child(kv(c.name(), "§f" + c.from() + " to " + c.to()));
		}
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), withGutter(body));
		scroll.tag("progression panel");
		panel.child(scroll);
		return panel;
	}

	// a hotm perk: the next level, its powder, to max. no price, goal or have it (design 8.3)
	private FlowLayout perkPanel(PerkRow p, Sizing width, Font font, boolean overlay) {
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.fill(100));
		panel.surface(overlay ? Surface.flat(0xFF141414).and(Surface.outline(0x30FFFFFF)) : PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		int inner = width.value - 2 * PAD;
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		body.gap(2);
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(6);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(icon(null, PERK_ICON, BIG_ICON));
		FlowLayout title = UIContainers.verticalFlow(Sizing.fixed(Math.max(20, inner - BIG_ICON - 6 - (overlay ? 12 : 0))), Sizing.content());
		title.gap(1);
		int titleWidth = title.horizontalSizing().get().value;
		ScreenParts.wrap(font, titleWidth, "§f", p.perk().name()).forEach(line -> title.child(label(line)));
		if (p.tree() != null) title.child(label(ScreenParts.clip(font, "§7" + ProgressionText.tree(p.tree()), titleWidth)));
		head.child(title);
		if (overlay) head.child(ScreenParts.closeX("§7x", Insets.of(0), "progression close", () -> {
			this.overlay = false;
			screen.rebuild(true);
		}));
		body.child(head);
		body.child(JournalScreen.divider());
		String powder = p.perk().powder();
		body.child(kv("Level", "§f" + p.level() + " to " + p.next()));
		body.child(kv("Cost", ProgressionText.powder(powder, p.cost()) + " " + ProgressionText.powderName(powder)));
		List<String> cells = perkCells(p);
		LabelComponent addsValue = valueLabel(cells.get(1));
		FlowLayout adds = kv("Adds / h", addsValue);
		if (p.why() != null) tip(adds, ScreenParts.wrap(font, 200, "§7", p.why()));
		body.child(adds);
		body.child(kv("Per 1M powder", cells.get(2)));
		List<ProgressionText.Gives> gives = perkGives(p);
		if (!gives.isEmpty()) {
			body.child(heading("Gives"));
			int gainWidth = 0;
			for (ProgressionText.Gives g : gives) gainWidth = Math.max(gainWidth, font.width(ProgressionText.gain(g.gain())));
			for (ProgressionText.Gives g : gives) {
				FlowLayout row = givesRow(g, 0, gainWidth);
				// adds nothing where its tree is on: no +0
				if (p.empty()) {
					row.removeChild(row.children().getLast());
					row.child(cell(ProgressionText.NONE, gainWidth));
				}
				body.child(row);
			}
		}
		if (!p.changes().isEmpty()) {
			body.child(heading("Your numbers"));
			for (ProgressionList.Change c : p.changes()) body.child(kv(c.name(), "§f" + c.from() + " to " + c.to()));
		}
		// a level alone is small, the whole way up too
		if (p.max() > p.next()) {
			body.child(heading("To " + p.max()));
			body.child(kv("Cost", ProgressionText.powder(powder, p.toMaxCost()) + " " + ProgressionText.powderName(powder)));
			body.child(kv("Adds / h", p.empty() ? ProgressionText.NONE : ProgressionText.gain(p.toMax())));
		}
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), withGutter(body));
		scroll.tag("progression panel");
		panel.child(scroll);
		return panel;
	}

	private static FlowLayout withGutter(FlowLayout body) {
		body.padding(Insets.right(KeptScroll.GUTTER));
		return body;
	}

	// the box shows ur level now, empty = not known
	private static String level(Row row, Plain plain) {
		if (row != null) return row.marked() || row.tier() > 0 ? Integer.toString(row.tier()) : "";
		if (plain.tier() < 0) return "";
		return Integer.toString(plain.tier() + 1);
	}

	private void rowDetails(FlowLayout body, Row row, ProgressionList.Result result, int inner, Font font) {
		Valued v = row.valued();
		// pet w/o a lvl 100 listing (design s7)
		String price = ProgressionText.priceText(v.price());
		body.child(kv("Price", row.from() && v.price() != null ? "§7from " + price : price));
		for (ProgressionList.PricePart part : row.parts()) body.child(part(part, inner, font));
		LabelComponent addsValue = valueLabel(adds(row));
		FlowLayout adds = kv("Adds / h", addsValue);
		if (row.why() != null) tip(adds, ScreenParts.wrap(font, 200, "§7", row.why()));
		body.child(adds);
		body.child(kv("Pays back", ProgressionText.payback(v)));
		for (PlanStep step : result.plan()) {
			if (step.row() == row) body.child(kv("You then", then(step) + "§7 / h"));
		}
		if (row.sameAs() != null) {
			Row same = result.row(row.sameAs());
			String other = same == null ? row.sameAs() : same.name() + " " + same.where();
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
			for (int i = 0; i < shown; i++) body.child(givesRow(gives.get(i), eachWidth, gainWidth));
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
			// what a step rule adds, its coins are in the stat that got it there
			for (ProgressionText.Extra x : extras) {
				FlowLayout extra = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
				LabelComponent stat = label(ProgressionText.stat(x.stat(), x.points()));
				stat.horizontalSizing(Sizing.expand());
				extra.child(stat);
				extra.child(label("§7" + x.rule()));
				body.child(extra);
			}
		}
		if (!row.changes().isEmpty()) {
			body.child(heading("Your numbers"));
			for (ProgressionList.Change c : row.changes()) body.child(kv(c.name(), "§f" + c.from() + " to " + c.to()));
		}
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal != null && goal.id().equals(row.id())) savedRow(body, goal);
	}

	// coins u had when u set it, empty by default (design s9)
	private void savedRow(FlowLayout body, Goal goal) {
		body.child(JournalScreen.divider());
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

	private static FlowLayout givesRow(ProgressionText.Gives g, int eachWidth, int gainWidth) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(10);
		LabelComponent stat = label(ProgressionText.stat(g.stat(), g.points()));
		stat.horizontalSizing(Sizing.expand());
		row.child(stat);
		row.child(cell(each(g), eachWidth));
		row.child(cell(ProgressionText.gain(g.gain()), gainWidth));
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
		return kv(key, valueLabel(value));
	}

	private static LabelComponent valueLabel(String value) {
		return label(value);
	}

	private static FlowLayout kv(String key, LabelComponent value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(6);
		// key wraps, value never does
		LabelComponent name = label("§7" + key);
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(value);
		return row;
	}

	// icons

	private UIComponent icon(String id, String name, int size) {
		ItemComponent item = UIComponents.item(id == null ? icons.stack(name) : icons.byId(id, name));
		item.sizing(Sizing.fixed(size), Sizing.fixed(size));
		return item;
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
