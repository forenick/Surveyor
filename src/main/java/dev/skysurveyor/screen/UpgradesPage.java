package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Chip;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionRows;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;
import dev.skysurveyor.progression.Upgrades;
import dev.skysurveyor.screen.ProgressionPanel.View;

import static dev.skysurveyor.screen.ScreenParts.label;

// what to buy next: the picked row is the answer, the setup cost chart sits under it
final class UpgradesPage implements Page, UpgradeList.Host {
	private static final int CHART = 48;
	private static final int MENU_ROW = 20;
	private static final int MENU_GAP = 6;
	private static final int PANEL_TOP = 7;
	private static final int TIP = 200;
	private static final String BUY_ORDER = "What to buy";
	private static final String ALL = "All upgrades";
	private static final String CHEAPEST = "Cheapest ";

	private record Filter(String label, String chip, boolean all) {
	}

	private static View view = View.UPGRADES;
	private static Filter filter = new Filter(BUY_ORDER, null, false);

	private final PageHost host;
	private final ProgressionMenus menus = new ProgressionMenus(() -> SurveyorScreen.on(NavPage.UPGRADES));
	private final ProgressionBoxes boxes = new ProgressionBoxes();
	private final UpgradeSorts sorts = new UpgradeSorts();
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private String picked;
	private int pickedTier = -1;
	private String item; // the owned item whose parts are shown
	private boolean menusOpen;
	private boolean worthOpen;
	private int shown = -1;
	private String goalShown = "";

	private boolean ready;
	private boolean known; // false until a menu was read
	private ProgressionList.Result result = ProgressionList.Result.EMPTY;
	private View on = View.UPGRADES;
	private Chip chip;
	private boolean plan;
	private List<Row> main = List.of();
	private Map<String, List<Plain>> owned = Map.of();
	private Picked pick;

	UpgradesPage(PageHost host) {
		this.host = host;
	}

	@Override
	public void beforeBuild() {
		boxes.poll();
		boxes.reset();
		ProgressionRows rows = Surveyor.PROGRESSION_ROWS;
		shown = rows.version();
		goalShown = GoalStrip.key();
		menus.reset();
		known = menus.read(Surveyor.PROGRESSION.gear(), System.currentTimeMillis(), Integer.MAX_VALUE, font);
		ready = known && rows.state() == ProgressionRows.State.READY;
		if (!known) menusOpen = false;
		result = ready ? rows.result() : ProgressionList.Result.EMPTY;
		on = ProgressionPanel.shows(result, view) ? view : View.UPGRADES;
		chip = result.chips().stream().filter(c -> on == View.UPGRADES && c.key().equals(filter.chip())).findFirst().orElse(null);
		plan = on == View.UPGRADES && chip == null && !filter.all() && !result.plan().isEmpty();
		main = sorts.main(result);
		owned = on == View.OWNED ? SetupCost.together(result.owned(), u -> ProgressionList.piece(Upgrades.current(), u)) : Map.of();
		if (result.breakdown().isEmpty()) worthOpen = false;
		pick();
	}

	private void pick() {
		if (!ready) {
			pick = null;
			return;
		}
		if (on == View.OWNED) {
			if (!owned.containsKey(item)) item = owned.keySet().iterator().next();
			pick = owned.get(item).stream().filter(p -> p.id().equals(picked)).findFirst().orElse(null);
			return;
		}
		pick = picked == null ? null : UpgradePick.find(result, on, plan, picked, pickedTier);
		if (pick != null) return;
		pick = UpgradePick.first(result, on, chip, main, plan, sorts);
		picked = null;
	}

	@Override
	public Answer answer() {
		if (!known) return null;
		if (on == View.OWNED && pick == null) return UpgradeAnswer.owned(item, owned.get(item).getFirst());
		return switch (pick) {
			case Row row -> why(UpgradeAnswer.row(row), row.why());
			case UseRow use -> UpgradeAnswer.use(use);
			case PerkRow perk -> why(UpgradeAnswer.perk(perk), perk.why());
			case Plain plain -> UpgradeAnswer.plain(plain, result.blocked(plain.id()) != null ? ProgressionCells.BLOCKED : plain.tier() >= 0 ? "Owned" : "Not seen yet");
			case null, default -> new Answer("§f" + NavPage.UPGRADES.label, "", "", "", "");
		};
	}

	private Answer why(Answer answer, String why) {
		return why == null ? answer : answer.tips(ScreenParts.wrap(font, TIP, "§7", why), List.of());
	}

	@Override
	public void bar(ViewBar bar) {
		if (!known) return;
		List<View> views = new ArrayList<>(List.of(View.values()));
		views.removeIf(v -> v == View.HOTM_PLAN || !ready && v != View.UPGRADES || !ProgressionPanel.shows(result, v));
		bar.views(views.stream().map(v -> v.label).toList(), views.indexOf(on), at -> show(views.get(at)));
		if (ready && on == View.UPGRADES) bar.right(filters());
		List<MenuList.Row> all = menus.all();
		int read = all.size() - MenuList.left(all);
		ButtonComponent button = Parts.button("Menus " + read + (host.look().folds() ? "/" : " of ") + all.size(), menusOpen, () -> {
			menusOpen = !menusOpen;
			worthOpen = false;
			host.rebuild(true);
		});
		if (!menusOpen && all.stream().anyMatch(ProgressionMenus::unread)) button.renderer(PackButton.ALERT);
		bar.right(button);
	}

	private void show(View to) {
		view = to;
		picked = null;
		menusOpen = false;
		worthOpen = false;
		host.rebuild(false);
	}

	private ButtonComponent filters() {
		List<Filter> all = new ArrayList<>();
		if (!result.plan().isEmpty()) all.add(new Filter(BUY_ORDER, null, false));
		all.add(new Filter(ALL, null, true));
		for (Chip c : result.chips()) all.add(new Filter(CHEAPEST + c.name(), c.key(), false));
		Filter now = chip != null ? new Filter(CHEAPEST + chip.name(), chip.key(), false) : plan ? all.getFirst() : new Filter(ALL, null, true);
		List<String> names = all.stream().map(Filter::label).toList();
		return ViewBar.dropdown(font, host, "filter", now.label(), List.of(now.label()), () -> {
			FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			int wide = Dropdown.width(0, font, names);
			for (Filter f : all) {
				list.child(Dropdown.item(Sizing.fixed(wide), Dropdown.ITEM, Dropdown.itemText(f.label(), f.equals(now), false), () -> {
					host.dropdown().close();
					filter = f;
					picked = null;
					host.rebuild(false);
				}));
			}
			return new ViewBar.Choices(list, all.size(), wide);
		});
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		if (progress.shows()) {
			UIComponent line = GuidePanel.progressLine(progress, width - 2 * look.cellPad());
			line.margins(Insets.of(3, 3, look.cellPad(), 0));
			out.child(line);
		}
		if (!known) return out.child(menus.firstRead(System.currentTimeMillis(), width, font).surface(Surface.BLANK));
		if (!ready) {
			return out.child(CalculatorPage.message(switch (Surveyor.PROGRESSION_ROWS.state()) {
				case NO_PRICES -> "§7Waiting for Bazaar prices";
				case FAILED -> "§cCouldn't work out your numbers";
				default -> "§7Working out your numbers";
			}));
		}
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal != null) {
			FlowLayout strip = GoalStrip.of(goal, result, width, font, icons::sized, () -> host.rebuild(true));
			strip.surface(Parts.ROW);
			strip.margins(Insets.top(look.pad() / 2));
			ScreenParts.clickable(strip, "upgrades goal", () -> pick(goal.id(), goal.tier()));
			out.child(strip);
		}
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		rows.padding(Insets.right(KeptScroll.GUTTER));
		UpgradeList list = new UpgradeList(look, font, icons, sorts, this, width - KeptScroll.GUTTER, goal == null ? null : goal.id(), pick);
		out.child(switch (on) {
			case USES -> list.uses(rows, result);
			case POWDER -> list.perks(rows, result);
			case NOT_SEEN -> list.notSeen(rows, result, menus);
			case OWNED -> list.owned(rows, owned, item);
			default -> chip != null ? list.stat(rows, main, chip) : list.upgrades(rows, result, main, plan);
		});
		if (rows.children().isEmpty()) return out.child(CalculatorPage.message("§7Nothing left to buy"));
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag("upgrades " + on + " " + (chip != null ? chip.key() : plan));
		return out.child(scroll);
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		if (!ready) return List.of();
		UpgradeDetails details = new UpgradeDetails(look, font, icons, width, result, menus, boxes);
		if (on == View.OWNED && pick == null) return details.owned(item, owned.get(item), this::open, this::have);
		List<FlowLayout> parts = new ArrayList<>(pick == null ? List.of() : details.of(pick));
		if (on != View.UPGRADES || result.line().isEmpty()) return parts;
		Runnable onYou = result.breakdown().isEmpty() ? null : () -> {
			worthOpen = true;
			menusOpen = false;
			host.rebuild(true);
		};
		// the bar of a long answer takes its room from the right
		FlowLayout chart = SetupChart.plain(font, result.line(), result.worth(), width - KeptScroll.GUTTER - 1, CHART, onYou);
		parts.add(Parts.part(Parts.section("By setup cost"), chart));
		return parts;
	}

	@Override
	public int detailColumns() {
		return on == View.OWNED ? 1 : Page.super.detailColumns();
	}

	@Override
	public List<ButtonComponent> buttons() {
		List<ButtonComponent> buttons = new ArrayList<>();
		if (on == View.OWNED && pick == null && ready) {
			Plain first = owned.get(item).getFirst();
			boolean marked = OwnedNames.isItem(item, owned.get(item)) && first.marked() && first.upgrade().on().typed() == null;
			if (marked) buttons.add(Parts.button(ProgressionSide.DONT_HAVE, () -> have(first)));
			return buttons;
		}
		if (on == View.OWNED && pick != null) buttons.add(Parts.button("Back", this::back));
		if (!(pick instanceof UpgradeRow up) || up instanceof Row bundle && bundle.isBundle()) return buttons;
		if (up instanceof Row row && ProgressionSide.canBeGoal(row)) {
			buttons.add(Parts.button("Set as goal", () -> {
				Surveyor.PROGRESSION.setGoal(row.id(), row.tier());
				host.rebuild(true);
			}));
		}
		if (up.upgrade().on().typed() == null) haveButtons(buttons, up);
		return buttons;
	}

	private void haveButtons(List<ButtonComponent> buttons, UpgradeRow up) {
		if (up instanceof Plain plain && plain.marked()) {
			buttons.add(Parts.button(ProgressionSide.DONT_HAVE, () -> have(plain)));
			return;
		}
		if (up instanceof Row row) buttons.add(Parts.button("I have this", () -> have(row)));
		// no mark next to an item the list doesn't know, it would be valued from the wrong step
		else if (up instanceof Plain plain && plain.tier() < 0 && result.blocked(plain.id()) == null) buttons.add(Parts.button("I have this", () -> have(plain)));
		boolean not = ProgressionSide.markedNot(up.id());
		if (not || ProgressionSide.canSayNot(up, result)) {
			buttons.add(Parts.button(ProgressionSide.DONT_HAVE, not, () -> ProgressionSide.sayNot(up.id(), not)));
		}
	}

	@Override
	public Panel panel() {
		if (worthOpen && ready) {
			String total = ProgressionText.GOLD + ProgressionText.price(result.worth().coins());
			return new Panel("§fYour setup", total, body -> {
				body.gap(3);
				body.margins(Insets.top(PANEL_TOP));
				int width = host.wide() ? host.look().card() - 2 * AnswerView.PAD : host.screen().width / 2;
				SetupWorth.rows(result, width, font, "§7", () -> host.rebuild(true)).forEach(body::child);
			}, List.of(Parts.button("Done", this::closePanels)));
		}
		if (!menusOpen) return null;
		List<MenuList.Row> all = menus.all();
		return new Panel("§fYour menus", "§7" + (all.size() - MenuList.left(all)) + " of " + all.size() + " read", body -> {
			body.margins(Insets.top(MENU_GAP));
			all.forEach(row -> body.child(menuRow(row)));
		}, List.of(Parts.button("Done", this::closePanels)));
	}

	private FlowLayout menuRow(MenuList.Row menu) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(MENU_ROW));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(MENU_GAP);
		row.child(label("§7" + ProgressionText.tree(menu.menu().label)));
		row.child(Parts.space());
		row.child(label(switch (menu.state()) {
			case READ -> "§7Read";
			case PAGES -> "§f" + menu.seen() + " of " + menu.of();
			case NOT_YET -> ProgressionMenus.unread(menu) ? "§fNot read" : "§7Nothing to read";
		}));
		return row.child(menus.open(menu));
	}

	private void closePanels() {
		menusOpen = false;
		worthOpen = false;
		host.rebuild(true);
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Pays back", "§7How long you mine until it has earned its price"),
				new Help("?", "§7Point at the number to see what's not sure about it"),
				new Help("I have this", "§7Right-click a row for the same. It moves to Owned, where you can take it back"),
				new Help("By setup cost", "§7Scroll to zoom, click the white dot for what your setup is worth"),
				new Help("Menus", "§7Red until each one is read"));
	}

	@Override
	public List<ButtonComponent> helpButtons() {
		String about = pick instanceof UpgradeRow up ? ProgressionSide.about(up) : null;
		return List.of(Parts.button("Report a wrong one", () -> Minecraft.getInstance().gui.setScreen(new ReportScreen(host.screen(), about))));
	}

	@Override
	public void pick(String id, int tier) {
		picked = id;
		pickedTier = tier;
		menusOpen = false;
		worthOpen = false;
		host.rebuild(true);
	}

	@Override
	public void pickOwned(String name) {
		item = name;
		pick(null, -1);
	}

	private void open(Plain p) {
		pick(p.id(), -1);
	}

	private void back() {
		pick(null, -1);
	}

	@Override
	public void have(Row row) {
		Surveyor.PROGRESSION.mark(row.id(), row.tier());
	}

	@Override
	public void have(Plain p) {
		if (p.upgrade().on().typed() != null) {
			boxes.focusLevel();
			pick(p.id(), -1);
			host.showDetails();
			return;
		}
		if (p.marked()) Surveyor.PROGRESSION.unmark(p.id());
		else if (p.tier() < 0 && result.blocked(p.id()) == null) Surveyor.PROGRESSION.mark(p.id(), 0);
	}

	@Override
	public void sort(String list, String column) {
		sorts.click(list, column);
		host.rebuild(true);
	}

	@Override
	public boolean stepBack() {
		if (enter()) return true;
		if (menusOpen || worthOpen) closePanels();
		else if (on == View.OWNED && pick != null) back();
		else return false;
		return true;
	}

	@Override
	public boolean key(KeyEvent key) {
		return key.isConfirmation() && enter();
	}

	private boolean enter() {
		if (!boxes.typing()) return false;
		// take what was typed this tick before the box goes
		boxes.poll();
		host.rebuild(true);
		return true;
	}

	@Override
	public void tick() {
		boxes.poll();
		Surveyor.PROGRESSION_ROWS.refresh();
	}

	@Override
	public boolean stale() {
		return Surveyor.PROGRESSION_ROWS.version() != shown || !GoalStrip.key().equals(goalShown) || menus.stale();
	}

	@Override
	public void refocus(FocusHandler focus) {
		boxes.refocus(focus);
	}

	@Override
	public void leave() {
		boxes.poll();
		boxes.reset();
		menusOpen = false;
		worthOpen = false;
	}
}
