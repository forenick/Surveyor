package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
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
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_GAP;
import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ProgressionCells.ICON;
import static dev.skysurveyor.screen.ProgressionCells.PAD;
import static dev.skysurveyor.screen.ProgressionCells.ROW_PAD;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;

final class ProgressionPanel {
	private static final int GAP = 5;
	private static final int SIDE_MIN = 150;
	private static final int SIDE_MAX = 270;
	private static final int SIDE_FROM = 600;
	static final String POWDER = "Powder";
	private static final String RED_MENUS = "§cRed menus §7aren't read yet";
	private static final int PLAN_BAR = 24;
	private static final int STRIP = 23;
	private static final int STRIP_GAP = 7;
	private static final int BAR_WIDE = 180;
	private static final int BAR_MIN = 30;
	private static final int BAR_HEIGHT = 6;
	private static final int BAR_TRACK = 0x1CFFFFFF;
	private static final int BAR_FILL = 0xFFFFAA00;

	enum View {
		UPGRADES("Upgrades"), USES("Consumables"), POWDER(ProgressionPanel.POWDER), HOTM_PLAN("HOTM plan"), NOT_SEEN("Not seen yet"), OWNED("Owned");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	final ProgressionMenus menus = new ProgressionMenus();
	private final ProgressionTable table = new ProgressionTable(this);
	private final ProgressionSide side = new ProgressionSide(this);
	private final HotmPlanPanel hotm;
	final PageHost host;
	private final ItemIcons icons = new ItemIcons();
	private static View view = View.UPGRADES;
	static String chip;
	static boolean all;
	private String picked;
	private int pickedTier = -1; // an upgrade can be in What to buy at two tiers, -1 = any
	private boolean overlay;
	private int shown = -1;
	private String goalShown = "";

	ProgressionPanel(PageHost host) {
		this.host = host;
		hotm = new HotmPlanPanel(Surveyor.HOTM_PLANS, menus::openHotm, host.dropdown());
	}

	boolean stale() {
		return Surveyor.PROGRESSION_ROWS.version() != shown || !goalKey().equals(goalShown) || menus.stale();
	}

	private static String goalKey() {
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal == null) return "";
		Goal.Status status = Surveyor.HUD.goal();
		return goal + " " + (status == null ? "" : String.join(" ", stripNumbers(status)));
	}

	boolean enter() {
		if (view == View.HOTM_PLAN && hotm.enter()) return true;
		if (!side.typing()) return false;
		// take what was typed this tick before the box goes
		side.poll();
		host.rebuild(true);
		return true;
	}

	boolean stepBack() {
		if (!overlay) return false;
		closeOverlay();
		return true;
	}

	List<String> help() {
		if (!menus.any()) return List.of(RED_MENUS);
		if (view == View.HOTM_PLAN) return HotmPlanPanel.help();
		return List.of("§fClick §7a row for details", "§fRight-click §7an upgrade you already have", "§fScroll §7the chart to zoom", RED_MENUS);
	}

	void build(FlowLayout content, int width) {
		ProgressionRows rows = Surveyor.PROGRESSION_ROWS;
		shown = rows.version();
		goalShown = goalKey();
		menus.reset();
		side.reset();
		Font font = Minecraft.getInstance().font;
		int inner = width - 2 * ScreenParts.PADDING;
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
		column.gap(GAP);
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		if (progress.shows()) column.child(GuidePanel.progressRow(progress, inner));
		Gear gear = Surveyor.PROGRESSION.gear();
		long now = System.currentTimeMillis();
		if (!menus.read(gear, now, inner, font)) {
			overlay = false;
			column.child(menus.firstRead(now, inner, font));
			content.child(column);
			return;
		}
		ProgressionRows.State state = rows.state();
		boolean noPrices = state == ProgressionRows.State.NO_PRICES;
		if (state != ProgressionRows.State.READY && !(noPrices && view == View.HOTM_PLAN)) {
			// a plan works without prices, so its button has to be there
			if (noPrices) column.child(planBar(ProgressionList.Result.EMPTY, View.UPGRADES, inner, font));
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
		if (v == View.HOTM_PLAN) {
			overlay = false;
			column.child(planBar(result, v, inner, font));
			hotm.build(column, width, host.screen().height);
			content.child(column);
			return;
		}
		column.child(listAndSide(result, v, width, now, font));
		content.child(column);
	}

	private FlowLayout listAndSide(ProgressionList.Result result, View v, int width, long now, Font font) {
		Chip on = v == View.UPGRADES ? chip(result) : null;
		List<Row> main = table.main(result);
		int inner = width - 2 * ScreenParts.PADDING;
		boolean wide = width >= SIDE_FROM;
		int sideWidth = wide ? Math.clamp(width * 28L / 100, SIDE_MIN, SIDE_MAX) : Math.min(SIDE_MAX, inner - 30);
		if (wide) overlay = false;
		boolean plan = v == View.UPGRADES && on == null && !all && !result.plan().isEmpty();
		Picked pick = pick(result, v, on, main, wide, plan);
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(GAP);
		int listWidth = wide ? inner - sideWidth - GAP : inner;
		Goal goal = Surveyor.PROGRESSION.goal();
		FlowLayout left = UIContainers.verticalFlow(Sizing.fixed(listWidth), Sizing.fill(100));
		left.gap(GAP);
		if (goal != null) left.child(strip(goal, result, listWidth, font));
		List<SetupCost.Point> line = v == View.UPGRADES ? result.line() : List.of();
		Runnable onYou = result.breakdown().isEmpty() ? null : () -> Guard.run("progression setup worth", () -> {
			picked = ProgressionSide.WORTH;
			overlay = true;
			host.rebuild(true);
		});
		if (!line.isEmpty()) left.child(SetupChart.of(font, line, result.worth(), listWidth, host.screen().height, onYou));
		FlowLayout list = table.list(result, v, on, main, listWidth, pick, font, goal == null ? null : goal.id(), plan);
		list.verticalSizing(Sizing.expand());
		left.child(list);
		body.child(left);
		if (wide && pick != null) {
			body.child(side.panel(pick, result, menus.all(), now, Sizing.fixed(sideWidth), font, false));
		} else if (wide) {
			FlowLayout empty = UIContainers.verticalFlow(Sizing.fixed(sideWidth), Sizing.fill(100));
			empty.surface(PANEL);
			body.child(empty);
		} else if (overlay && pick != null) {
			FlowLayout panel = side.panel(pick, result, menus.all(), now, Sizing.fixed(sideWidth), font, true);
			panel.positioning(Positioning.relative(100, 0));
			body.child(panel);
		}
		return body;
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
			case UPGRADES, HOTM_PLAN -> true;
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
			case HOTM_PLAN -> 0;
		};
	}

	private Picked pick(ProgressionList.Result result, View v, Chip on, List<Row> main, boolean side, boolean plan) {
		if (ProgressionSide.WORTH.equals(picked) && v == View.UPGRADES && !result.breakdown().isEmpty()) return new ProgressionSide.WorthPick();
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
				return table.uses(result).getFirst();
			}
			case POWDER -> {
				return table.perkGroups(result).values().iterator().next().getFirst();
			}
			case NOT_SEEN -> {
				return result.notSeen().isEmpty() ? null : ProgressionTable.notSeen(result).getFirst();
			}
			case OWNED -> {
				return result.owned().getFirst();
			}
			default -> {
			}
		}
		if (on != null) {
			List<StatRow> stat = table.stats(main, on);
			return stat.isEmpty() ? null : stat.getFirst().row();
		}
		if (plan) return result.plan().getFirst().row();
		return main.isEmpty() ? null : main.getFirst();
	}

	private FlowLayout planBar(ProgressionList.Result result, View on, int inner, Font font) {
		FlowLayout bar = views(result, on, inner - 2 * PAD, font);
		bar.surface(PANEL);
		bar.padding(Insets.horizontal(PAD));
		bar.verticalSizing(Sizing.fixed(PLAN_BAR));
		return bar;
	}

	private static String number(ProgressionList.Result result, View v) {
		return v == View.HOTM_PLAN ? "" : " " + count(result, v);
	}

	FlowLayout views(ProgressionList.Result result, View on, int inner, Font font) {
		boolean empty = result == ProgressionList.Result.EMPTY;
		List<View> shown = new ArrayList<>();
		for (View v : View.values()) {
			if (empty ? v == View.UPGRADES || v == View.HOTM_PLAN : shows(result, v)) shown.add(v);
		}
		int names = -BUTTON_GAP;
		int wide = -BUTTON_GAP;
		for (View v : shown) {
			names += font.width(v.label) + BUTTON_PAD + BUTTON_GAP;
			wide += font.width(v.label + number(result, v)) + BUTTON_PAD + BUTTON_GAP;
		}
		String now = "§7You now " + ProgressionText.GOLD + ProgressionText.price(result.now()) + "§7 / h";
		int end = KeptScroll.GUTTER + ROW_PAD;
		int nowWidth = 2 * BUTTON_GAP + font.width(now) + end;
		boolean shows = !empty && names + nowWidth <= inner;
		boolean counts = !empty && wide + (shows ? nowWidth : 0) <= inner;
		FlowLayout bar = buttonLine();
		for (View v : shown) {
			String text = (v == on ? "§e" : "§f") + v.label + (counts ? "§7" + number(result, v) : "");
			bar.child(PackButton.sized(text, BUTTON_PAD, b -> Guard.run("progression view", () -> {
				view = v;
				picked = null;
				overlay = false;
				host.rebuild(true);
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

	void have(Plain p) {
		if (p.upgrade().on().typed() != null) {
			picked = p.id();
			overlay = true;
			side.refocusLevel = true;
			host.rebuild(true);
			return;
		}
		if (p.marked()) Surveyor.PROGRESSION.unmark(p.id());
		else if (p.tier() < 0 && Surveyor.PROGRESSION_ROWS.result().blocked(p.id()) == null) Surveyor.PROGRESSION.mark(p.id(), 0);
	}

	static FlowLayout buttonLine() {
		FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		line.gap(BUTTON_GAP);
		line.verticalAlignment(VerticalAlignment.CENTER);
		return line;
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
			host.rebuild(true);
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

	UIComponent icon(String id, String name, int size) {
		ItemComponent item = UIComponents.item(id == null ? icons.stack(name) : icons.byId(id, name));
		item.sizing(Sizing.fixed(size), Sizing.fixed(size));
		return item;
	}

	void poll() {
		if (view == View.HOTM_PLAN) hotm.poll();
		side.poll();
	}

	void refocus(FocusHandler focus) {
		side.refocus(focus);
	}

	void menus(PageBar bar) {
		menus.menus(bar);
	}

	void pick(String id, int tier) {
		picked = id;
		pickedTier = tier;
		overlay = true;
		host.rebuild(true);
	}

	void unpick() {
		picked = null;
		host.rebuild(true);
	}

	void closeOverlay() {
		overlay = false;
		host.rebuild(true);
	}
}
