package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.calc.FreezeClock;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.GuideHelp;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.calc.Layouts;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.calc.LiveGuide;
import dev.skysurveyor.calc.Mark;
import dev.skysurveyor.calc.MathSheet;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.PastShafts;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.settings.CalculatorSettings.KeyLoot;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class GuidePanel {
	static final String DASH = "§8-";
	static final String FAILED = "§cCouldn't work out your numbers, the log says why";
	private static final int GAP = 5;
	private static final int PAD = GuideSide.PAD;
	private static final int PART_GAP = 3;
	private static final int ROW = 13;
	private static final int LINE = 9;
	private static final int BOX_MIN = 46;
	private static final int ICON = 5;
	private static final int ICON_SLOT = ICON + 4;
	private static final int SIDE_SHARE = 28;
	private static final int SIDE_MAX = 270;
	private static final int SIDE_FROM = 720;
	private static final int OVERLAY_SHARE = 47;
	private static final int COLUMN_MIN = 190;
	private static final int COLUMN_GAP = 16;
	private static final int BUTTON_GAP = 4;
	private static final String GEMS = "gems";
	private static final String SPAWNS = "spawns";
	private static final String UNDO = "§8Click the " + Mark.SET.colourName() + " mark to undo";
	private static final String[] BOX_SAMPLES = {"888.8k", "8m 88s", "88:88", "88.8%"};
	private static final int MISS_MIN = 30;
	private static final int TIP_WIDTH = 220;
	private static final int HELP_MIN = 200;
	private static final int HELP_GAP = 12;
	private static final double PAST_OFF = 0.10;
	private static final int LEFT_OUT = 0xFFFF5555;
	private static final Identifier RESET_ALL_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/reset_red_icon.png");

	private enum View {
		SHAFTS("Shafts"), NUMBERS("Your numbers"), PAST("Past shafts");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private static View view = View.SHAFTS;
	private static boolean helpOpen;

	private final JournalScreen screen;
	private final GuideChecks checks;
	private final GuideBoxes boxes;
	private int shown = -1;
	private int shownChecks = -1;
	private boolean grey;
	private boolean resetArmed;
	private boolean keepArmed;
	private String picked;
	private int pickedLapis;
	private boolean overlay;

	GuidePanel(JournalScreen screen) {
		this.screen = screen;
		checks = new GuideChecks(screen);
		boxes = new GuideBoxes(screen);
	}

	YourNumbers numbers() {
		return Surveyor.GUIDE.numbers();
	}

	private static int minedShafts() {
		return Surveyor.SETTINGS.get().calculator().minedShafts().count();
	}

	ShaftModel.Guide guide() {
		return Surveyor.GUIDE.guide();
	}

	boolean stale() {
		return Surveyor.GUIDE.version() != shown || Surveyor.GUIDE.checksVersion() != shownChecks;
	}

	void build(FlowLayout content, int width) {
		boxes.beforeBuild();
		shown = Surveyor.GUIDE.version();
		shownChecks = Surveyor.GUIDE.checksVersion();
		if (!keepArmed) resetArmed = false;
		keepArmed = false;
		YourNumbers yours = numbers();
		boolean failed = Surveyor.GUIDE.failed();
		grey = failed || yours == null || !yours.own();
		ShaftModel.Guide worth = guide();
		checks.refresh(grey || worth == null);
		if (checks.previewing()) {
			yours = checks.numbers();
			worth = checks.guide();
		}
		int inner = width - 2 * JournalScreen.PADDING;
		boolean side = width >= SIDE_FROM;
		int sideWidth = Math.min(SIDE_MAX, side ? width * SIDE_SHARE / 100 : inner * OVERLAY_SHARE / 100);
		int mainWidth = side ? inner - sideWidth - GAP : inner;
		int room = mainWidth - 2 * PAD;
		boolean shafts = view == View.SHAFTS && !helpOpen && worth != null;
		if (side || !shafts || checks.open()) overlay = false;
		ShaftModel.Row pick = shafts && !checks.previewing() ? pick(worth) : null;
		GuideTable table = shafts ? new GuideTable(worth, grey, checks, room - KeptScroll.GUTTER) : null;
		GuideSide parts = yours == null ? null : new GuideSide(yours, worth, grey, boxes);

		GuideSide.Under main = new GuideSide.Under(Sizing.fixed(mainWidth), Sizing.fill(100));
		main.surface(PANEL);
		main.padding(Insets.of(PAD));
		FlowLayout bar = views(grey ? null : table, room);
		bar.margins(Insets.bottom(PART_GAP));
		main.child(bar);
		int used = 2 * PAD + PageBar.SQUARE + PART_GAP + notices(main, failed && yours != null, side, room);
		FlowLayout page = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		page.padding(Insets.right(KeptScroll.GUTTER));
		int pageWidth = room - KeptScroll.GUTTER;
		if (helpOpen) page.child(helpPage(pageWidth));
		else if (yours == null) page.child(label(failed ? FAILED : "§7Working out your numbers"));
		else switch (view) {
			case SHAFTS -> {
				List<FlowLayout> under = side ? List.of() : checks.previewing() ? checks.changes() : summary(parts, columnWidth(pageWidth));
				if (table == null) {
					page.child(label("§7Waiting for Bazaar prices"));
				} else {
					main.child(table.heading());
					used += GuideTable.HEADING + underHeight(under, pageWidth);
					int height = Math.clamp((contentHeight() - used) / worth.rows().size(), GuideTable.ROW_MIN, GuideTable.ROW_MAX);
					table.rows(page, height, pick != null && !checks.open() && (side || overlay) ? pick.gem().code() : null, pickedLapis, this::pick);
				}
				under(page, under, pageWidth);
			}
			case NUMBERS -> segments(page, yours, pageWidth);
			case PAST -> pastShafts(page);
		}
		KeptScroll scroll = screen.scroll(Sizing.fill(100), Sizing.expand(), page);
		scroll.tag("guide " + (helpOpen ? PageBar.HELP : view.label));
		main.child(scroll);

		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(GAP);
		body.child(main);
		FlowLayout right = right(parts, worth, table, pick, side, sideWidth);
		if (right != null) {
			if (!side) {
				right.positioning(Positioning.relative(100, 0));
				main.over(right);
			}
			body.child(right);
		}
		content.child(body);
	}

	private int notices(FlowLayout main, boolean failed, boolean side, int room) {
		int used = 0;
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		UIComponent line = failed ? label(FAILED) : progress.shows() ? progressLine(progress, room) : null;
		if (line != null) {
			line.margins(Insets.vertical(PART_GAP));
			main.child(line);
			used = (failed ? 1 : Math.ceilDiv(font().width(progress.line()), room - ICON - 4)) * LINE + 2 * PART_GAP;
		}
		FlowLayout check = checks.notice(!side, view == View.SHAFTS && !helpOpen, room);
		if (check == null) return used;
		main.child(check);
		return used + GuideChecks.BUTTON;
	}

	private static int contentHeight() {
		return Minecraft.getInstance().getWindow().getGuiScaledHeight() - JournalScreen.CONTENT_TOP - JournalScreen.PADDING;
	}

	private FlowLayout right(GuideSide parts, ShaftModel.Guide worth, GuideTable table, ShaftModel.Row pick, boolean side, int width) {
		if (checks.open() && (side || !checks.previewing())) {
			FlowLayout body = GuideSide.body();
			checks.open(body, width - 2 * PAD - KeptScroll.GUTTER);
			return GuideSide.frame(screen, null, body, width, !side, "guide left out", null);
		}
		if (!side && !overlay) return null;
		FlowLayout body = GuideSide.body();
		FlowLayout top = null;
		String tag = "guide side";
		if (side && parts != null) for (FlowLayout row : summary(parts, width - 2 * PAD - KeptScroll.GUTTER)) body.child(row);
		if (pick != null) {
			if (side) {
				body.child(GuideSide.divider());
				body.child(parts.pickedTitle(pick, pickedLapis, null));
			} else {
				top = parts.pickedTitle(pick, pickedLapis, () -> {
					closeOverlay();
					screen.rebuild(true);
				});
				tag = "guide picked " + pick.gem().code();
			}
			parts.picked(body, pick, pickedLapis, table.keys(), table.campfire());
		} else if (worth != null && parts != null) {
			body.child(parts.mineFrom());
		}
		MathSheet.Pick math = pick == null ? null : new MathSheet.Pick(pick.gem().code(), 0, pickedLapis);
		return GuideSide.frame(screen, top, body, width, !side, tag, math == null ? null : GuideSide.math(() -> Minecraft.getInstance().gui.setScreen(new MathScreen(screen, math))));
	}

	private List<FlowLayout> summary(GuideSide parts, int width) {
		List<FlowLayout> rows = parts.summary(() -> show(View.PAST));
		rows.addAll(checks.rows(width));
		return rows;
	}

	private static int columns(int width) {
		return width >= 2 * COLUMN_MIN + COLUMN_GAP ? 2 : 1;
	}

	private static int columnWidth(int width) {
		int count = columns(width);
		return (width - (count - 1) * COLUMN_GAP) / count;
	}

	private static int underHeight(List<FlowLayout> rows, int width) {
		return rows.isEmpty() ? 0 : GuideSide.DIVIDER + Math.ceilDiv(rows.size(), columns(width)) * GuideSide.ROW;
	}

	private static void under(FlowLayout page, List<FlowLayout> rows, int width) {
		if (rows.isEmpty()) return;
		page.child(GuideSide.divider());
		int each = Math.ceilDiv(rows.size(), columns(width));
		FlowLayout columns = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		columns.gap(COLUMN_GAP);
		for (int from = 0; from < rows.size(); from += each) {
			FlowLayout column = UIContainers.verticalFlow(Sizing.fixed(columnWidth(width)), Sizing.content());
			for (FlowLayout row : rows.subList(from, Math.min(rows.size(), from + each))) column.child(row);
			columns.child(column);
		}
		page.child(columns);
	}

	private ShaftModel.Row pick(ShaftModel.Guide worth) {
		for (ShaftModel.Row row : worth.rows()) {
			if (row.gem().code().equals(picked)) return row;
		}
		ShaftModel.Row most = null;
		for (ShaftModel.Row row : worth.rows()) {
			if (most == null || most.perFine() == null && row.perFine() != null || row.perFine() != null && row.chance() > most.chance()) most = row;
		}
		if (most == null) return null;
		picked = most.gem().code();
		pickedLapis = most.mineFrom() == null ? 2 : most.mineFrom();
		return most;
	}

	private void pick(String code, int lapis) {
		picked = code;
		pickedLapis = lapis;
		overlay = true;
		checks.close();
		boxes.leave();
		screen.rebuild(true);
	}

	private void show(View to) {
		view = to;
		helpOpen = false;
		overlay = false;
		boxes.leave();
		screen.rebuild(true);
	}

	private void closeOverlay() {
		overlay = false;
		boxes.leave();
	}

	private FlowLayout views(GuideTable table, int room) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(PageBar.SQUARE));
		bar.gap(BUTTON_GAP);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		int used = 0;
		for (View v : View.values()) {
			ButtonComponent button = PackButton.sized((v == view && !helpOpen ? "§e" : "§f") + v.label, PageBar.BUTTON_PAD, b -> Guard.run("guide view", () -> show(v)));
			used += button.horizontalSizing().get().value + BUTTON_GAP;
			bar.child(button);
		}
		if (table == null || used + BUTTON_GAP + table.legendWidth() + PAD > room) return bar;
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		FlowLayout legend = table.legend();
		legend.margins(Insets.right(PAD));
		bar.child(legend);
		return bar;
	}

	void ranges(PageBar bar) {
		int mined = minedShafts();
		bar.word(PageBar.RANGE, List.of("§f" + PageBar.RANGE, "§7Which sessions your spawn numbers come from", "§7Recent sessions follow how you play now,",
				"§7more sessions give steadier numbers", mined > 0 ? "§8Mining numbers use your newest " + mined + " mined shafts" : "§8Mining numbers use it too",
				"§8Change that in Settings, Journal", "§8Corpse odds always use every shaft"));
		bar.ranges(LiveGuide.range(), range -> {
			LiveGuide.range(range);
			checks.close();
			screen.rebuild(true);
		});
	}

	void buttons(PageBar bar) {
		YourNumbers yours = checks.previewing() ? checks.numbers() : numbers();
		if (yours != null && (anyTyped(yours) || checks.anyLeftOut())) bar.right(resetAll());
	}

	ButtonComponent help() {
		return PageBar.help(() -> helpOpen, b -> {
			helpOpen = !helpOpen;
			boxes.leave();
			screen.rebuild(true);
		});
	}

	static FlowLayout failedRow() {
		FlowLayout row = JournalScreen.panelWith(label(FAILED), Sizing.fill(100), Sizing.content());
		row.padding(Insets.of(4, 4, 6, 6));
		return row;
	}

	static FlowLayout progressRow(GuideProgress progress, int inner) {
		FlowLayout row = progressLine(progress, inner - 12);
		row.surface(PANEL);
		row.padding(Insets.of(4, 4, 6, 6));
		return row;
	}

	private static FlowLayout progressLine(GuideProgress progress, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(4);
		UIComponent icon = icon(Source.START);
		icon.margins(Insets.top(2));
		row.child(icon);
		row.child(helpText(progress.line(), width - ICON - 4));
		tip(row, progress.hover());
		return row;
	}

	private static FlowLayout helpPage(int space) {
		int columns = Math.max(1, Math.min(3, (space + HELP_GAP) / (HELP_MIN + HELP_GAP)));
		int columnWidth = (space - (columns - 1) * HELP_GAP) / columns;
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(HELP_GAP);
		row.padding(Insets.of(3, 0, 0, 0));
		List<FlowLayout> flows = new ArrayList<>();
		for (int i = 0; i < columns; i++) {
			FlowLayout flow = UIContainers.verticalFlow(Sizing.fixed(columnWidth), Sizing.content());
			flow.gap(8);
			flows.add(flow);
			row.child(flow);
		}
		List<GuideHelp.Block> blocks = GuideHelp.blocks(minedShafts());
		for (int i = 0; i < blocks.size(); i++) {
			GuideHelp.Block block = blocks.get(i);
			FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			box.gap(3);
			box.child(label("§f" + block.title()));
			for (GuideHelp.Line line : block.lines()) {
				if (line.icon() == null) {
					box.child(helpText("§7" + line.text(), columnWidth));
					continue;
				}
				FlowLayout iconLine = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
				iconLine.gap(4);
				UIComponent icon = icon(line.icon());
				icon.margins(Insets.top(2));
				iconLine.child(icon);
				iconLine.child(helpText(line.icon().mark().line() + "§7: " + line.text(), columnWidth - ICON - 4));
				box.child(iconLine);
			}
			flows.get(i % columns).child(box);
		}
		return row;
	}

	private static LabelComponent helpText(String text, int width) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(width));
		return label;
	}

	private static boolean anyTyped(YourNumbers yours) {
		return yours.numbers().entrySet().stream().anyMatch(e -> e.getKey().place() != NumberId.Place.SETTINGS && e.getValue().source() == Source.SET)
				|| yours.layouts().values().stream().anyMatch(l -> l.efficiency().source() == Source.SET || l.route().source() == Source.SET);
	}

	private IconButton resetAll() {
		IconButton reset = new IconButton(Component.literal("§cReset all"), RESET_ALL_ICON, 8, 8, b -> {
			if (!resetArmed) {
				resetArmed = true;
				keepArmed = true;
				screen.rebuild(true);
				return;
			}
			boxes.clear();
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().reset()));
			screen.rebuild(true);
		});
		reset.height(PageBar.SQUARE);
		if (resetArmed) reset.setMessage(Component.literal("§cReally?"));
		List<String> tip = new ArrayList<>(resetArmed ? List.of("§fReally reset all?", "§7Click again to undo every number you typed", "§7This can't be undone")
				: List.of("§fReset all", "§7Undo every number you typed", "§8Click a number's " + Mark.SET.colourName() + " mark to undo only that"));
		if (checks.anyLeftOut()) tip.add(2, "§7and put back what you left out");
		tip(reset, tip);
		return reset;
	}

	private void segments(FlowLayout page, YourNumbers yours, int width) {
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			part.gap(1);
			if (segment != NumberId.Segment.values()[0]) part.margins(Insets.top(6));
			part.child(label("§7" + segment.displayName()));
			part.child(JournalScreen.divider());
			int index = 0;
			for (NumberId id : NumberId.values()) {
				if (id.segment() == segment && onPage(id, yours)) part.child(numberRow(id, yours, width, index++));
			}
			page.child(part);
		}
	}

	private static void pastShafts(FlowLayout page) {
		PastShafts.Check check = Surveyor.GUIDE.cachedPast();
		ShaftNames names = ShaftNames.defaults();
		page.gap(1);
		if (check.lines().isEmpty()) {
			page.child(label("§8No mined shafts yet"));
			return;
		}
		double off = check.medianOff();
		int count = check.lines().size();
		LabelComponent middle = label((count == 1 ? "§7Your shaft made §f" : "§7Your middle shaft made §f") + Format.percent(Math.abs(off))
				+ (off >= 0 ? " more" : " less") + " §7than the list said" + (count == 1 ? "" : " §8(" + count + " shafts)"));
		middle.margins(Insets.of(2, 2, 0, 0));
		tip(middle, List.of("§fPast shafts", "§7Your newest " + PastShafts.NEWEST + " mined shafts: what the list", "§7says for that layout and corpse count, against",
				"§7what you made. Gems and other drops at today's", "§7prices, corpse loot left out", "§7Shafts with a campfire are left out too",
				"§8Your numbers come from the newest of these, so on", "§8average they match. Look at how far single shafts are off"));
		page.child(middle);
		int index = 0;
		for (PastShafts.Line line : check.lines()) {
			FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.gap(8);
			row.padding(Insets.horizontal(2));
			if (index % 2 == 1) row.surface(Surface.flat(0x08FFFFFF));
			String name = line.entry().shaftId() == null ? "Mineshaft" : names.shaftName(line.entry().shaftId());
			LabelComponent title = label(names.colorCode(line.entry().shaftType()) + name + " §8" + line.looted() + " looted, "
					+ Format.ago(System.currentTimeMillis() - line.entry().enteredAt()));
			title.horizontalSizing(Sizing.expand());
			row.child(title);
			row.child(label("§7List §f" + Coins.format(line.predicted())));
			row.child(label("§7Made §6" + Coins.format(line.made())));
			LabelComponent diff = label((Math.abs(line.off()) > PAST_OFF ? "§e" : "§7") + (line.off() >= 0 ? "+" : "-") + Format.percent(Math.abs(line.off())));
			diff.horizontalSizing(Sizing.fixed(Math.max(MISS_MIN, font().width("-88%") + 4)));
			row.child(diff);
			page.child(row);
			index++;
		}
	}

	private static boolean onPage(NumberId id, YourNumbers yours) {
		return id.onPage(yours.num(id).source() == Source.SET);
	}

	private FlowLayout numberRow(NumberId id, YourNumbers yours, int width, int index) {
		Num num = yours.num(id);
		List<String> tip = rowTip(id, num, yours);
		if (!num.older() && Learner.followsRange(id, num.source(), minedShafts())) tip.add("§8Follows the range at the top");
		String name = id.displayName();
		if (id == NumberId.SPAWN_GEM) {
			ShaftNames names = ShaftNames.defaults();
			String gem = yours.spawnGem();
			boolean picked = Surveyor.SETTINGS.get().calculator().spawnGem() != null;
			int at = tip.indexOf("");
			tip.add(at++, gem == null ? "§8No spawn gem mined in this range"
					: "§7" + id.format(num.value()) + " of your shafts are " + names.colorCode(gem) + names.name(gem));
			tip.add(at, picked ? "§eSpawn gem picked by you, pick Tracked to undo" : "§8Click the gem to pick your own");
			return numberRow(id, yours, width, index, tip, gemButton(gem));
		}
		if (id == NumberId.SPAWN) return numberRow(id, yours, width, index, tip, spawnButton());
		return row(name, id.format(num.value()), num, id.typeable() ? id : null, Fiesta.typedKey(id, yours.fiesta().now()), yours.open(id) != null,
				width, index, tip);
	}

	private FlowLayout numberRow(NumberId id, YourNumbers yours, int width, int index, List<String> tip, ButtonComponent button) {
		Num num = yours.num(id);
		FlowLayout row = row(id.displayName(), id.format(num.value()), num, id.typeable() ? id : null, Fiesta.typedKey(id, yours.fiesta().now()), false,
				width - button.horizontalSizing().get().value - 4, index, tip);
		row.child(1, button);
		return row;
	}

	private static AverageSpawn averageSpawn() {
		return Surveyor.SETTINGS.get().calculator().averageSpawn();
	}

	private ButtonComponent spawnButton() {
		List<String> labels = Stream.of(AverageSpawn.values()).map(AverageSpawn::displayName).toList();
		return rowButton(SPAWNS, "§f" + averageSpawn().displayName(), labels, this::spawnList);
	}

	private UIComponent spawnList(UIComponent button) {
		AverageSpawn picked = averageSpawn();
		Map<AverageSpawn, String> items = new EnumMap<>(AverageSpawn.class);
		for (AverageSpawn how : AverageSpawn.values()) items.put(how, Dropdown.itemText(how.displayName(), how == picked, how == AverageSpawn.AVERAGE));
		int listWidth = Dropdown.width(button.width(), font(), List.copyOf(items.values()));
		FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		items.forEach((how, text) -> list.child(Dropdown.item(Sizing.fixed(listWidth), Dropdown.ITEM, text, () -> {
			screen.dropdown.close();
			if (how != picked) Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withAverageSpawn(how)));
			screen.rebuild(true);
		})));
		return Dropdown.under(list, items.size(), listWidth, Dropdown.Anchor.of(button), screen.height, JournalScreen.PADDING);
	}

	private ButtonComponent rowButton(String list, String text, List<String> labels, java.util.function.Function<UIComponent, UIComponent> open) {
		ButtonComponent button = PackButton.button(Component.literal(text + Dropdown.ARROW), b -> screen.dropdown.toggle(list, b, () -> open.apply(b)));
		button.horizontalSizing(Sizing.fixed(Dropdown.buttonWidth(font(), labels, 10)));
		button.verticalSizing(Sizing.fixed(ROW - 1));
		return button;
	}

	private ButtonComponent gemButton(String gem) {
		ShaftNames names = ShaftNames.defaults();
		List<String> labels = new ArrayList<>(List.of("Tracked"));
		for (GameData.Gem g : GameData.defaults().gems()) labels.add(names.name(g.code()));
		String text = gem == null ? "§fTracked" : names.colorCode(gem) + names.name(gem);
		return rowButton(GEMS, text, labels, this::gemList);
	}

	private UIComponent gemList(UIComponent button) {
		ShaftNames names = ShaftNames.defaults();
		Font font = Minecraft.getInstance().font;
		String picked = Surveyor.SETTINGS.get().calculator().spawnGem();
		List<String[]> items = new ArrayList<>();
		items.add(new String[]{null, Dropdown.itemText("Tracked", picked == null, true)});
		List<GameData.Gem> spawn = GameData.defaults().spawnGems();
		for (GameData.Gem g : GameData.defaults().gems()) {
			if (!spawn.contains(g) && !g.code().equals(picked)) continue;
			items.add(new String[]{g.code(), Dropdown.itemText(names.name(g.code()), g.code().equals(picked), false, names.colorCode(g.code()))});
		}
		int listWidth = Dropdown.width(button.width(), font, items.stream().map(item -> item[1]).toList());
		FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		for (String[] item : items) {
			String code = item[0];
			list.child(Dropdown.item(Sizing.fixed(listWidth), Dropdown.ITEM, item[1], () -> {
				screen.dropdown.close();
				if (!java.util.Objects.equals(code, picked)) Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withSpawnGem(code)));
				screen.rebuild(true);
			}));
		}
		return Dropdown.under(list, items.size(), listWidth, Dropdown.Anchor.of(button), screen.height, JournalScreen.PADDING);
	}

	private FlowLayout row(String name, String text, Num num, NumberId parseAs, String key, boolean doubt, int width, int index, List<String> tip) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(4);
		row.padding(Insets.horizontal(2));
		if (index % 2 == 1) row.surface(Surface.flat(0x08FFFFFF));
		int box = box();
		LabelComponent title = label(clip(name, width - box - ICON_SLOT - 14));
		title.horizontalSizing(Sizing.expand());
		row.child(title);
		GuideBoxes.Spot spot = parseAs == null ? null : new GuideBoxes.Spot(key, parseAs::parse, parseAs.hint());
		if (spot == null) {
			LabelComponent value = label("§7" + text);
			value.horizontalSizing(Sizing.fixed(box));
			row.child(value);
		} else if (boxes.open(spot)) {
			TextBoxComponent field = boxes.field(spot, text, num, box);
			row.child(doubt && !boxes.unread(spot) ? doubt(field, text) : field);
		} else {
			LabelComponent value = label((num.source() == Source.SET ? "§e" : "§f") + text + (doubt ? " §8?" : ""));
			value.margins(Insets.left(4));
			value.horizontalSizing(Sizing.fixed(box - 4));
			ScreenParts.clickable(value, "guide edit", () -> boxes.edit(spot));
			row.child(value);
		}
		if (spot != null) boxes.undo(row, spot, num);
		UIComponent mark = iconSlot(num);
		row.child(mark);
		tip(row, spot == null ? tip : boxes.tip(spot, tip));
		if (spot != null && num.source() == Source.SET) {
			ScreenParts.clickable(mark, "guide undo", () -> boxes.reset(spot));
			ScreenParts.applyTooltip(mark, List.of(Component.literal("§fClick to undo")));
		}
		return row;
	}

	private static UIComponent doubt(TextBoxComponent field, String text) {
		FlowLayout wrap = new FlowLayout(Sizing.content(), Sizing.content(), FlowLayout.Algorithm.HORIZONTAL) {
			@Override
			public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
				super.draw(graphics, mouseX, mouseY, partialTicks, delta);
				if (field.isFocused() || !field.getValue().equals(text)) return;
				graphics.text(font(), "?", field.x() + 4 + font().width(text) + 3, field.y() + (field.height() - 8) / 2, 0xFF555555, true);
			}
		};
		wrap.child(field);
		return wrap;
	}

	private static int box() {
		int widest = 0;
		for (String sample : BOX_SAMPLES) widest = Math.max(widest, font().width(sample));
		return Math.max(BOX_MIN, widest + 10);
	}

	private static UIComponent iconSlot(Num num) {
		FlowLayout slot = UIContainers.horizontalFlow(Sizing.fixed(ICON_SLOT), Sizing.fixed(ROW));
		slot.horizontalAlignment(HorizontalAlignment.CENTER);
		slot.verticalAlignment(VerticalAlignment.CENTER);
		Mark mark = num.source().mark();
		slot.child(icon(mark.rects(), num.leftOut() ? LEFT_OUT : mark.argb()));
		return slot;
	}

	private static List<String> stateLines(NumberId id, YourNumbers.PerState fiesta) {
		List<String> lines = new ArrayList<>();
		Map<Fiesta.State, YourNumbers.StateNum> states = fiesta.of(id);
		if (states.values().stream().allMatch(YourNumbers.StateNum::pool)) {
			Num num = states.get(Fiesta.State.NONE).num();
			lines.add("§fEvery Fiesta state §f" + id.format(num.value()) + " §8tracked " + basis(num, true));
			lines.add("§8Older shafts don't say if the Fiesta was on");
			return lines;
		}
		for (Fiesta.State state : Fiesta.State.values()) {
			YourNumbers.StateNum stateNum = states.get(state);
			Num num = stateNum.num();
			String colour = state == fiesta.now() ? "§f" : "§7";
			String how = switch (num.source()) {
				case SET -> "set by you";
				case TRACKED -> "tracked " + basis(num, stateNum.pool() || num.older());
				case START -> "starting value";
				case CALCULATED -> "scaled from " + stateNum.fromText();
			};
			lines.add(colour + state.displayName() + " " + colour + id.format(num.value()) + " §8" + how);
		}
		return lines;
	}

	private static String ownOnce(NumberId id, Fiesta.State state) {
		String with = switch (state) {
			case NONE -> "without the Fiesta";
			case COLE -> "with the Fiesta on";
			case FLASK -> "with the Fiesta and a flask";
		};
		return (id == NumberId.COINS_PER_SPAWN ? "Your own after " + Learner.MIN_SPAWNS + " spawns " : "Your own once you mine a shaft ") + with;
	}

	private List<String> rowTip(NumberId id, Num num, YourNumbers yours) {
		YourNumbers.PerState fiesta = yours.fiesta();
		List<String> lines = new ArrayList<>();
		lines.add("§f" + id.displayName());
		lines.addAll(wrap("§7", id.description(averageSpawn())));
		if (id == NumberId.FREEZE) {
			lines.add("§7A campfire adds §f" + NumberId.CAMPFIRE.format(yours.num(NumberId.CAMPFIRE).value()) + "§7, a 2nd less:");
			lines.add("§7your Cold builds faster later on");
		}
		lines.add("");
		String value = id.format(num.value());
		if (fiesta.of(id) != null && fiesta.now() != null) {
			lines.addAll(stateLines(id, fiesta));
			YourNumbers.Mixed mix = num.mixed();
			if (mix != null && num.source() != Source.SET) {
				lines.add("§8Yours " + id.format(num.tracked()) + " " + basis(num, num.older()) + ",");
				lines.add("§8" + id.format(mix.start()) + " scaled from " + fiesta.of(id).get(fiesta.now()).fromText() + (num.basis() + mix.counts() == mix.full()
						? " fills the rest until " : " counts as " + mix.counts() + " more until ") + mix.full());
			} else if (num.source() == Source.CALCULATED && num.rejected() == null) {
				lines.add("§8" + ownOnce(id, fiesta.now()));
			}
			YourNumbers.FiestaDrops drops = fiesta.drops(id);
			if (drops != null) lines.add("§8Fiesta drops: your average over " + drops.shafts() + (drops.shafts() == 1 ? " shaft" : " shafts"));
			leftOut(lines, num, id);
			if (num.source() == Source.SET) {
				if (num.tracked() != null) lines.add(sourced(Source.TRACKED, id.format(mix != null ? mix.value(num) : num.tracked()) + " §8" + basis(num, num.older())));
				lines.add(UNDO);
			}
			return lines;
		}
		if (fiesta.of(id) != null) lines.add("§8Fiesta unknown, all your shafts together");
		if (id == NumberId.EFFICIENCY && num.source() != Source.START) {
			lines.add("§8Over every layout. Each layout has its own,");
			lines.add("§8click a shaft in the table to see it");
			Num level = yours.level();
			if (level != null && level.source() == Source.TRACKED) {
				lines.add("§8One you mined under " + Layouts.LAST_SHAFTS + " times leans on its route,");
				lines.add("§8scaled to you: " + Format.percent(level.value()) + " of the route's");
			}
		}
		YourNumbers.Mixed mix = num.mixed();
		switch (num.source()) {
			case SET -> {
				lines.add(sourced(Source.SET, value));
				if (num.tracked() != null) lines.add(sourced(Source.TRACKED, id.format(mix != null ? mix.value(num) : num.tracked()) + " §8" + basis(num, num.older())));
				lines.add(UNDO);
			}
			case TRACKED -> {
				lines.add(sourced(Source.TRACKED, value + " §8" + basis(num, num.older())));
				YourNumbers.OtherSpawn other = num.otherSpawn();
				if (other != null) lines.add("§7" + other.how().displayName() + " §f" + id.format(other.seconds()));
				if (mix != null && num.tracked() != null) {
					lines.add("§8Yours " + id.format(num.tracked()) + " " + basis(num, false) + ",");
					lines.add("§8the starting value " + id.format(mix.start()) + " fills the rest until " + mix.full());
				}
				if (id.sample() == NumberId.Sample.EVERY_SHAFT) lines.add("§8From every shaft you have, whatever the range");
				FreezeClock.Prior cold = num.cold();
				if (cold != null) {
					lines.add("§8" + (minedShafts() > 0 ? "Your newest" : "Your") + " shafts that got cold enough:");
					lines.add("§8" + cold.mix());
				} else if (num.older() || id.sample() == NumberId.Sample.MINED && minedShafts() > 0) {
					lines.add("§8Your newest mined shafts, whatever the range");
				}
			}
			case START -> {
				lines.add(sourced(Source.START, value));
				if (num.rejected() == null) lines.add("§8" + (id == NumberId.SPAWN_GEM && yours.spawnGem() != null
						? "The last block you mine makes its gem's shaft this likely" : startHint(id)));
			}
			case CALCULATED -> {
				lines.add(sourced(Source.CALCULATED, value));
				YourNumbers.Open open = yours.open(id);
				if (open != null) {
					YourNumbers.Speed speed = yours.speed();
					String low = Format.number(Math.round(speed.low()));
					lines.add("§7" + open.text());
					lines.add("§8Your speed is " + (Double.isInfinite(speed.high()) ? "over " + low : "between " + low + " and "
							+ Format.number(Math.round(speed.high()))));
					lines.add("§8Mine one " + YourNumbers.Open.gems(id) + " shaft to know");
					break;
				}
				KeyLoot keyLoot = Surveyor.SETTINGS.get().calculator().keyLoot();
				lines.add("§8" + switch (id) {
					case CAMPFIRE -> "From your freeze time";
					case KEY_LOOT -> keyLoot == KeyLoot.PRISTINE_ONLY ? "Pristine only (Settings, Journal)"
							: keyLoot == KeyLoot.COMMON ? "The wiki's common drops at your prices" : "The wiki's average at your prices";
					default -> "From your ticks on the gems you mined";
				});
				if (id == NumberId.KEY_LOOT && keyLoot != KeyLoot.PRISTINE_ONLY) {
					lines.addAll(otherKeyLoot(yours, keyLoot == KeyLoot.COMMON));
				}
				if (id == NumberId.KEY_LOOT && num.tracked() != null) {
					lines.add("§aYour own §f" + id.format(num.tracked()) + " §8" + basis(num, false));
				}
			}
		}
		leftOut(lines, num, id);
		return lines;
	}

	private static List<String> otherKeyLoot(YourNumbers yours, boolean common) {
		PriceRules rules = Surveyor.MONEY.rules();
		if (rules == null) return List.of();
		String value = NumberId.KEY_LOOT.format(LiveGuide.wiki(rules, yours.get(NumberId.EXTRA_ROLL), !common));
		return common ? List.of("§8With rare drops §f" + value) : List.of("§8Most corpses give about §f" + value, "§8Rare drops lift the average");
	}

	private static String startHint(NumberId id) {
		if (id.sample() == NumberId.Sample.TYPED_ONLY) return "Not tracked, type your own";
		return switch (id) {
			case FREEZE -> "Tracked once you freeze or leave a shaft at " + FreezeClock.MIN_EXIT_COLD + "❄ or more";
			case PRISTINE_PER_CORPSE -> "Tracked once you mine with the Pet widget in /tab";
			default -> "Tracked once you have enough shafts";
		};
	}

	static void leftOut(List<String> lines, Num num, NumberId id) {
		if (num.rejected() != null) lines.add("§c" + num.rejected().text(id));
	}

	static String sourced(Source source, String value) {
		return source.mark().line() + " §f" + value;
	}

	static String basis(Num num, boolean older) {
		if (num.basis() == 0) return "";
		return "from " + num.basis() + (older ? " older " : " ") + num.unit();
	}

	static UIComponent icon(Source source) {
		return icon(source.mark());
	}

	static UIComponent icon(Mark mark) {
		return icon(mark.rects(), mark.argb());
	}

	private static UIComponent icon(int[] rects, int argb) {
		FlowLayout icon = UIContainers.horizontalFlow(Sizing.fixed(ICON), Sizing.fixed(ICON));
		icon.surface((graphics, c) -> {
			for (int i = 0; i < rects.length; i += 3) graphics.fill(c.x() + rects[i], c.y() + rects[i + 1], c.x() + rects[i + 2], c.y() + rects[i + 1] + 1, argb);
		});
		return icon;
	}

	boolean hasFields() {
		return boxes.any();
	}

	void saveTyped() {
		boxes.saveTyped();
	}

	void rehome() {
		boxes.rehome();
	}

	void poll() {
		boxes.poll();
	}

	void refocus(FocusHandler focus) {
		boxes.refocus(focus);
	}

	boolean enter() {
		return boxes.enter();
	}

	boolean stepBack() {
		if (overlay) closeOverlay();
		else if (helpOpen) helpOpen = false;
		else if (!checks.close()) return false;
		screen.rebuild(true);
		return true;
	}

	void leaveTab() {
		checks.close();
		closeOverlay();
	}

	private static String clip(String text, int max) {
		return ScreenParts.clip(font(), text, Math.max(10, max));
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}

	static List<String> wrap(String color, String text) {
		return ScreenParts.wrap(font(), TIP_WIDTH, color, text);
	}
}
