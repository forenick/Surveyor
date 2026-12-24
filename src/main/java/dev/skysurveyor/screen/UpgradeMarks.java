package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.Goal;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.progression.MenuList;
import dev.skysurveyor.progression.Owned;
import dev.skysurveyor.progression.PowderList.PerkRow;
import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionList.Picked;
import dev.skysurveyor.progression.ProgressionList.Plain;
import dev.skysurveyor.progression.ProgressionList.PlanStep;
import dev.skysurveyor.progression.ProgressionList.Row;
import dev.skysurveyor.progression.ProgressionList.UpgradeRow;
import dev.skysurveyor.progression.ProgressionList.UseRow;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;
import dev.skysurveyor.progression.Valued;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ProgressionCells.BUTTON_PAD;
import static dev.skysurveyor.screen.ProgressionCells.LINE;
import static dev.skysurveyor.screen.ProgressionCells.PAD;
import static dev.skysurveyor.screen.ProgressionCells.PERK_ICON;
import static dev.skysurveyor.screen.ProgressionCells.adds;
import static dev.skysurveyor.screen.ProgressionCells.cell;
import static dev.skysurveyor.screen.ProgressionCells.costText;
import static dev.skysurveyor.screen.ProgressionCells.hotm;
import static dev.skysurveyor.screen.ProgressionCells.perkAdds;
import static dev.skysurveyor.screen.ProgressionCells.perkGives;
import static dev.skysurveyor.screen.ProgressionCells.perkPer;
import static dev.skysurveyor.screen.ProgressionCells.then;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class ProgressionSide {
	private static final int BIG_ICON = 32;
	private static final int PART_ICON = 8;
	private static final int GIVES_SHOWN = 5;
	static final String WORTH = "setup-worth";
	static final String DONT_HAVE = "I don't have this";

	record WorthPick() implements Picked {
		@Override
		public String id() {
			return WORTH;
		}
	}

	private final ProgressionPanel tab;
	final ProgressionBoxes boxes = new ProgressionBoxes();

	ProgressionSide(ProgressionPanel tab) {
		this.tab = tab;
	}

	FlowLayout panel(Picked pick, ProgressionList.Result result, List<MenuList.Row> menus, long now, Sizing width, Font font, boolean overlay) {
		if (pick instanceof UseRow u) return usePanel(u, width, font, overlay);
		if (pick instanceof PerkRow p) return perkPanel(p, width, font, overlay);
		if (pick instanceof WorthPick) return worthPanel(result, width, font, overlay);
		UpgradeRow up = (UpgradeRow) pick;
		int inner = width.value - 2 * PAD;
		int half = (inner - 4) / 2;
		boolean bundle = up instanceof Row r && r.isBundle();
		boolean typed = !bundle && up.upgrade().on().typed() != null;
		FlowLayout panel = frame(upgradeBody(up, result, menus, now, inner, font, overlay), width, overlay);
		FlowLayout buttons = rightRow();
		buttons.verticalAlignment(VerticalAlignment.CENTER);
		buttons.gap(4);
		if (up instanceof Row row && canBeGoal(row)) {
			ButtonComponent goal = half("Set as goal", half, "progression set goal", () -> {
				Surveyor.PROGRESSION.setGoal(row.id(), row.tier());
				tab.host.rebuild(true);
			});
			if (typed) panel.child(rightRow().child(goal));
			else buttons.child(goal);
		}
		if (typed) typedLevel(buttons, up.id(), now);
		else if (!bundle) haveThis(buttons, up, result, half);
		panel.child(buttons);
		FlowLayout more = rightRow();
		more.gap(4);
		if (!typed && !bundle) dontHaveThis(more, up, result, half, font);
		more.child(half("Report", half, "progression report", () -> Minecraft.getInstance().gui.setScreen(new ReportScreen(tab.host.screen(), about(up)))));
		panel.child(more);
		return panel;
	}

	private FlowLayout upgradeBody(UpgradeRow up, ProgressionList.Result result, List<MenuList.Row> menus, long now, int inner, Font font, boolean overlay) {
		int titleWidth = titleWidth(inner, overlay);
		String colour = up instanceof Row row ? ProgressionText.rarity(row.rarity()) : "§f";
		List<String> title = new ArrayList<>(ScreenParts.wrap(font, titleWidth, colour, up.name()));
		title.add(ScreenParts.clip(font, "§7" + up.where(), titleWidth));
		FlowLayout body = panelBody(tab.icon(up.icon(), up.iconName(), BIG_ICON), title, titleWidth, overlay);
		if (up instanceof Row row) {
			if (row.unseen() && !row.isBundle()) body.child(readFrom(up, menus, now));
			rowDetails(body, row, result, inner, font);
		} else if (result.blocked(up.id()) != null) {
			String item = result.blocked(up.id()).item();
			ScreenParts.wrap(font, inner - KeptScroll.GUTTER, "§7", item == null ? ProgressionCells.BLOCKED : "The list doesn't know your " + item).forEach(line -> body.child(label(line)));
		} else if (up instanceof Plain plain && plain.tier() < 0) body.child(readFrom(up, menus, now));
		return body;
	}

	static boolean canBeGoal(Row row) {
		Goal goal = Surveyor.PROGRESSION.goal();
		boolean isGoal = goal != null && goal.id().equals(row.id());
		return !row.isBundle() && !isGoal && row.priced() && row.valued().gain() > 0;
	}

	private void typedLevel(FlowLayout buttons, String id, long now) {
		buttons.child(label("§7Your level"));
		buttons.child(boxes.level(id, now));
	}

	private void haveThis(FlowLayout buttons, UpgradeRow up, ProgressionList.Result result, int width) {
		boolean marked = up instanceof Plain plain && plain.marked();
		// no mark next to an item the list doesn't know, it would be valued from the wrong step
		if (up instanceof Plain plain && !marked && (plain.tier() >= 0 || result.blocked(up.id()) != null)) return;
		buttons.child(half((marked ? "§e" : "§f") + "I have this", width, "progression have it", () -> {
			if (up instanceof Row row) Surveyor.PROGRESSION.mark(row.id(), row.tier());
			else tab.have((Plain) up);
		}));
	}

	private static void dontHaveThis(FlowLayout buttons, UpgradeRow up, ProgressionList.Result result, int width, Font font) {
		boolean not = markedNot(up.id());
		if (!not && !canSayNot(up, result)) return;
		String no = font.width(DONT_HAVE) + BUTTON_PAD > width ? "Don't have it" : DONT_HAVE;
		buttons.child(half("§" + (not ? "e" : "f") + no, width, "progression not have it", () -> sayNot(up.id(), not)));
	}

	static boolean markedNot(String id) {
		Gear gear = Surveyor.PROGRESSION.gear();
		Gear.Mark mark = gear == null ? null : gear.mark(id);
		return mark != null && mark.tier() < 0;
	}

	static boolean canSayNot(UpgradeRow up, ProgressionList.Result result) {
		// a lower tier was seen in a menu, marking the upgrade as not owned would lose that one
		return up instanceof Row row && row.unseen() && result.owned().stream().noneMatch(p -> p.id().equals(up.id()));
	}

	static void sayNot(String id, boolean undo) {
		if (undo) Surveyor.PROGRESSION.unmark(id);
		else Surveyor.PROGRESSION.mark(id, -1);
	}

	private static FlowLayout rightRow() {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.horizontalAlignment(HorizontalAlignment.RIGHT);
		return row;
	}

	private static ButtonComponent half(String text, int width, String guard, Runnable run) {
		ButtonComponent b = PackButton.button(Component.literal(text), x -> Guard.run(guard, run));
		b.horizontalSizing(Sizing.fixed(width));
		b.verticalSizing(Sizing.fixed(20));
		return b;
	}

	static String about(UpgradeRow up) {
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
		line.child(tab.menus.button(menuRow, now));
		return line;
	}

	private FlowLayout worthPanel(ProgressionList.Result result, Sizing width, Font font, boolean overlay) {
		int inner = width.value - 2 * PAD;
		int titleWidth = titleWidth(inner, overlay);
		SetupCost.Worth worth = result.worth();
		List<String> title = List.of("§fYour setup", ProgressionText.GOLD + ProgressionText.price(worth.coins()));
		Plain top = result.breakdown().getFirst().items().getFirst().plain();
		FlowLayout body = panelBody(tab.icon(top.icon(), top.iconName(), BIG_ICON), title, titleWidth, overlay);
		SetupWorth.rows(result, inner - KeptScroll.GUTTER, font, "§8", () -> tab.host.rebuild(true)).forEach(body::child);
		return frame(body, width, overlay);
	}

	private FlowLayout usePanel(UseRow u, Sizing width, Font font, boolean overlay) {
		int inner = width.value - 2 * PAD;
		int titleWidth = titleWidth(inner, overlay);
		List<String> title = new ArrayList<>(ScreenParts.wrap(font, titleWidth, ProgressionText.rarity(u.rarity()), u.name()));
		if (u.running()) title.add(ProgressionText.GAIN + "Active");
		FlowLayout body = panelBody(tab.icon(u.icon(), u.iconName(), BIG_ICON), title, titleWidth, overlay);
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
		FlowLayout body = panelBody(tab.icon(null, PERK_ICON, BIG_ICON), title, titleWidth, overlay);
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
		if (overlay) head.child(ScreenParts.closeX("§7x", Insets.of(0), "progression close", tab::closeOverlay));
		body.child(head);
		body.child(ScreenParts.divider());
		return body;
	}

	private FlowLayout frame(FlowLayout body, Sizing width, boolean overlay) {
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.fill(100));
		panel.surface(overlay ? ScreenParts.OPAQUE_PANEL : PANEL);
		panel.padding(Insets.of(PAD));
		panel.gap(3);
		KeptScroll scroll = tab.host.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag("progression panel");
		panel.child(scroll);
		return panel;
	}

	private static void changes(FlowLayout body, List<ProgressionList.Change> changes) {
		if (changes.isEmpty()) return;
		body.child(heading("Your numbers"));
		for (ProgressionList.Change c : changes) body.child(kv(c.name(), "§f" + c.from() + " to " + c.to()));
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
		givesList(body, v, font);
		changes(body, row.changes());
		Goal goal = Surveyor.PROGRESSION.goal();
		if (goal != null && goal.id().equals(row.id())) savedRow(body, goal);
	}

	private static void givesList(FlowLayout body, Valued v, Font font) {
		List<ProgressionText.Gives> gives = ProgressionText.gives(v).stream().filter(g -> g.points() != 0).toList();
		List<ProgressionText.Extra> extras = ProgressionText.extras(v);
		if (gives.isEmpty() && extras.isEmpty()) return;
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
			tip(more, gives.subList(shown, gives.size()).stream().map(g -> ProgressionText.stat(g.stat(), g.points()) + " " + ProgressionText.gain(g.gain())).toList());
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

	private void savedRow(FlowLayout body, Goal goal) {
		body.child(ScreenParts.divider());
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(6);
		row.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent name = label("§7Saved already");
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(boxes.saved(goal));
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
		if (!coins) row.child(tab.icon(part.icon(), part.iconName(), PART_ICON));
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

	static FlowLayout kv(String key, String value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(6);
		LabelComponent name = label("§7" + key);
		name.horizontalSizing(Sizing.expand());
		row.child(name);
		row.child(label(value));
		return row;
	}
}
