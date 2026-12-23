package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideHelp;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.calc.Mark;
import dev.skysurveyor.calc.MathSheet;
import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Source;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.PADDING;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.panelWith;
import static dev.skysurveyor.screen.ScreenParts.tip;

final class GuidePanel {
	static final String DASH = "§8-";
	static final String FAILED = "§cCouldn't work out your numbers, the log says why";
	private static final int GAP = 5;
	private static final int PAD = GuideSide.PAD;
	private static final int PART_GAP = 3;
	private static final int VIEWS_GAP = 6;
	private static final int CONTENT_TOP = 68;
	private static final int ROOMY = 300;
	private static final int LINE = 9;
	private static final int ICON = 5;
	private static final int SIDE_SHARE = 28;
	private static final int SIDE_MAX = 270;
	private static final int SIDE_FROM = 720;
	private static final int OVERLAY_SHARE = 47;
	private static final int COLUMN_MIN = 190;
	private static final int COLUMN_GAP = 16;
	private static final int BUTTON_GAP = 4;
	private static final int HELP_MIN = 200;
	private static final int HELP_GAP = 16;
	private static final int HELP_PAD = 5;
	private static final Identifier RESET_ALL_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/reset_red_icon.png");
	private static final Identifier CELLS_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/cells_icon.png");
	private static final Identifier CELLS_ON_ICON = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/cells_on_icon.png");
	private static final int CELLS_BUTTON = 12;

	private enum View {
		SHAFTS("Shafts"), NUMBERS("Your numbers"), PAST("Past shafts");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private static View view = View.SHAFTS;
	private static boolean helpOpen;

	private final PageHost host;
	private final GuideChecks checks;
	private final GuideBoxes boxes;
	private int shown = -1;
	private int shownChecks = -1;
	private boolean grey;
	private boolean resetArmed;
	private boolean keepArmed; // every rebuild disarms the reset, except the one its own first click makes
	private String picked;
	private int pickedLapis;
	private boolean overlay;

	GuidePanel(PageHost host) {
		this.host = host;
		checks = new GuideChecks(host);
		boxes = new GuideBoxes(host);
	}

	YourNumbers numbers() {
		return Surveyor.GUIDE.numbers();
	}

	static int minedShafts() {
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
		int inner = width - 2 * PADDING;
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
		int under = contentHeight() >= ROOMY ? VIEWS_GAP : PART_GAP;
		FlowLayout bar = views(grey ? null : table, yours, room);
		bar.margins(Insets.bottom(under));
		main.child(bar);
		// a part added here has to count in used, the table rows share the height that's left
		int used = 2 * PAD + PageBar.SQUARE + under + notices(main, failed && yours != null, side, room, under);
		FlowLayout page = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		page.padding(Insets.right(KeptScroll.GUTTER));
		int pageWidth = room - KeptScroll.GUTTER;
		if (helpOpen) page.child(helpPage(pageWidth));
		else if (yours == null) page.child(line(failed ? FAILED : "§7Working out your numbers"));
		else switch (view) {
			case SHAFTS -> {
				List<FlowLayout> rows = side ? List.of() : checks.previewing() ? checks.changes() : summary(parts, columnWidth(pageWidth));
				if (table == null) {
					page.child(line("§7Waiting for Bazaar prices"));
				} else {
					main.child(table.heading());
					used += GuideTable.HEADING + underHeight(rows, pageWidth) + CELLS_BUTTON + PART_GAP;
					int height = table.legacy() ? GuideTable.OLD_ROW
							: Math.clamp((contentHeight() - used) / worth.rows().size(), GuideTable.ROW_MIN, GuideTable.ROW_MAX);
					table.rows(page, height, pick != null && !checks.open() && (side || overlay) ? pick.gem().code() : null, pickedLapis, this::pick);
				}
				under(page, rows, pageWidth);
			}
			case NUMBERS -> {
				GuideNumbers list = new GuideNumbers(host, boxes, yours, pageWidth);
				main.child(list.heading());
				list.rows(page);
			}
			case PAST -> {
				GuidePast list = new GuidePast(Surveyor.GUIDE.cachedPast(), pageWidth);
				if (list.isEmpty()) {
					page.child(line("§7No mined shafts yet"));
				} else {
					main.child(list.heading());
					list.rows(page);
				}
			}
		}
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), page);
		scroll.tag("guide " + (helpOpen ? PageBar.HELP : checks.previewing() ? "preview" : view.label));
		main.child(scroll);
		if (table != null && view == View.SHAFTS) main.child(cellsRow());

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

	private int notices(FlowLayout main, boolean failed, boolean side, int width, int under) {
		int used = 0;
		int room = width - GuideTable.PAD;
		FlowLayout check = checks.notice(!side, view == View.SHAFTS && !helpOpen, room);
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		UIComponent line = failed ? label(FAILED) : progress.shows() ? progressLine(progress, room) : null;
		if (line != null) {
			int below = check == null ? under : 0;
			line.margins(Insets.of(PART_GAP, PART_GAP + below, GuideTable.PAD, 0));
			main.child(line);
			used = (failed ? 1 : Math.ceilDiv(font().width(progress.line()), room - ICON - 4)) * LINE + 2 * PART_GAP + below;
		}
		if (check == null) return used;
		check.margins(Insets.of(0, under, GuideTable.PAD, 0));
		main.child(check);
		return used + GuideChecks.BUTTON + under;
	}

	private static LabelComponent line(String text) {
		LabelComponent line = label(text);
		line.margins(Insets.of(PART_GAP, PART_GAP, GuideTable.PAD, 0));
		return line;
	}

	private static int contentHeight() {
		return Minecraft.getInstance().getWindow().getGuiScaledHeight() - CONTENT_TOP - PADDING;
	}

	private FlowLayout right(GuideSide parts, ShaftModel.Guide worth, GuideTable table, ShaftModel.Row pick, boolean side, int width) {
		if (checks.open() && (side || !checks.previewing())) {
			FlowLayout body = GuideSide.body();
			checks.open(body, width - 2 * PAD - KeptScroll.GUTTER);
			return GuideSide.frame(host, null, body, width, !side, "guide left out", null);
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
					host.rebuild(true);
				});
				tag = "guide picked " + pick.gem().code();
			}
			parts.picked(body, pick, pickedLapis, table.keys(), table.campfire());
		} else if (worth != null && parts != null) {
			body.child(parts.mineFrom());
		}
		MathSheet.Pick math = pick == null ? null : new MathSheet.Pick(pick.gem().code(), 0, pickedLapis);
		return GuideSide.frame(host, top, body, width, !side, tag, math == null ? null : GuideSide.math(() -> Minecraft.getInstance().gui.setScreen(new MathScreen(host.screen(), math))));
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
		ShaftModel.Row most = usual(worth);
		if (most == null) return null;
		picked = most.gem().code();
		pickedLapis = usualLapis(most);
		return most;
	}

	static ShaftModel.Row usual(ShaftModel.Guide worth) {
		ShaftModel.Row most = null;
		for (ShaftModel.Row row : worth.rows()) {
			if (most == null || most.perFine() == null && row.perFine() != null || row.perFine() != null && row.chance() > most.chance()) most = row;
		}
		return most;
	}

	static int usualLapis(ShaftModel.Row row) {
		return row.mineFrom() == null ? 2 : row.mineFrom();
	}

	private void pick(String code, int lapis) {
		picked = code;
		pickedLapis = lapis;
		overlay = true;
		checks.close();
		boxes.leave();
		host.rebuild(true);
	}

	private void show(View to) {
		view = to;
		helpOpen = false;
		overlay = false;
		boxes.leave();
		host.rebuild(true);
	}

	private void closeOverlay() {
		overlay = false;
		boxes.leave();
	}

	private FlowLayout views(GuideTable table, YourNumbers yours, int room) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(PageBar.SQUARE));
		bar.gap(BUTTON_GAP);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		int used = 0;
		for (View v : View.values()) {
			ButtonComponent button = PackButton.choice(v.label, v == view && !helpOpen, PageBar.BUTTON_PAD, PackButton.HEIGHT, b -> Guard.run("guide view", () -> show(v)));
			used += button.horizontalSizing().get().value + BUTTON_GAP;
			bar.child(button);
		}
		if (view == View.NUMBERS && !helpOpen && yours != null && (anyTyped(yours) || checks.anyLeftOut())) {
			bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			bar.child(resetAll());
		}
		if (table == null || used + BUTTON_GAP + table.legendWidth() + PAD > room) return bar;
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		FlowLayout legend = table.legend();
		legend.margins(Insets.right(PAD));
		bar.child(legend);
		return bar;
	}

	void ranges(PageBar bar) {
		bar.word(PageBar.RANGE, rangeTip());
		bar.ranges(Surveyor.SETTINGS.get().calculator().range(), range -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(range)));
			checks.close();
			host.rebuild(true);
		});
	}

	static List<String> rangeTip() {
		int mined = minedShafts();
		return List.of("§f" + PageBar.RANGE, "§7Which sessions your spawn numbers come from", "§7Recent sessions follow how you play now,",
				"§7more sessions give steadier numbers", mined > 0 ? "§8Mining numbers use your newest " + mined + " mined shafts" : "§8Mining numbers use it too",
				"§8Change that in Settings, Journal", "§8Corpse odds always use every shaft");
	}

	ButtonComponent help() {
		return PageBar.help(() -> helpOpen, b -> {
			helpOpen = !helpOpen;
			boxes.leave();
			host.rebuild(true);
		});
	}

	static FlowLayout failedRow() {
		FlowLayout row = panelWith(label(FAILED), Sizing.fill(100), Sizing.content());
		row.padding(Insets.of(4, 4, 6, 6));
		return row;
	}

	static FlowLayout progressRow(GuideProgress progress, int inner) {
		FlowLayout row = progressLine(progress, inner - 12);
		row.surface(PANEL);
		row.padding(Insets.of(4, 4, 6, 6));
		return row;
	}

	static FlowLayout progressLine(GuideProgress progress, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(4);
		UIComponent icon = icon(Mark.START);
		icon.margins(Insets.top(2));
		row.child(icon);
		row.child(helpText(progress.line(), width - ICON - 4));
		tip(row, progress.hover());
		return row;
	}

	private static FlowLayout helpPage(int space) {
		int width = space - 2 * HELP_PAD;
		int columns = Math.clamp((width + HELP_GAP) / (HELP_MIN + HELP_GAP), 1, 2);
		int columnWidth = (width - (columns - 1) * HELP_GAP) / columns;
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(HELP_GAP);
		row.padding(Insets.of(3, 0, HELP_PAD, HELP_PAD));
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
			for (String line : block.lines()) box.child(helpText("§7" + line, columnWidth));
			flows.get(i * columns / blocks.size()).child(box);
		}
		return row;
	}

	private static LabelComponent helpText(String text, int width) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(width));
		return label;
	}

	static boolean anyTyped(YourNumbers yours) {
		return yours.numbers().entrySet().stream().anyMatch(e -> e.getKey().place() != NumberId.Place.SETTINGS && e.getValue().source() == Source.SET)
				|| yours.layouts().values().stream().anyMatch(l -> l.efficiency().source() == Source.SET || l.route().source() == Source.SET);
	}

	static ButtonComponent cellsButton(PageHost host) {
		boolean on = Surveyor.SETTINGS.get().calculator().legacy();
		IconButton button = new IconButton(Component.empty(), on ? CELLS_ON_ICON : CELLS_ICON, 8, 8, b -> Guard.run("legacy cells", () -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withLegacyCells(!on)));
			host.rebuild(true);
		}));
		button.sizing(Sizing.fixed(CELLS_BUTTON));
		tip(button, List.of(on ? "§eLegacy cells" : "§fLegacy cells"));
		return button;
	}

	private FlowLayout cellsRow() {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(CELLS_BUTTON));
		row.margins(Insets.top(PART_GAP));
		row.child(cellsButton(host));
		return row;
	}

	private IconButton resetAll() {
		IconButton reset = new IconButton(Component.literal("§cReset all"), RESET_ALL_ICON, 8, 8, b -> {
			if (!resetArmed) {
				resetArmed = true;
				keepArmed = true;
				host.rebuild(true);
				return;
			}
			// a box still open would save its text again on the rebuild
			boxes.clear();
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().reset()));
			host.rebuild(true);
		});
		reset.height(PageBar.SQUARE);
		if (resetArmed) reset.setMessage(Component.literal("§cReally?"));
		tip(reset, resetTip(resetArmed, checks.anyLeftOut()));
		return reset;
	}

	static List<String> resetTip(boolean armed, boolean leftOut) {
		List<String> tip = new ArrayList<>(armed ? List.of("§fReally reset all?", "§7Click again to undo every number you typed", "§7This can't be undone")
				: List.of("§fReset all", "§7Undo every number you typed", "§8Right-click a number to undo only that"));
		if (leftOut) tip.add(2, "§7and put back what you left out");
		return tip;
	}

	static UIComponent icon(Mark mark) {
		int[] rects = mark.rects();
		FlowLayout icon = UIContainers.horizontalFlow(Sizing.fixed(ICON), Sizing.fixed(ICON));
		icon.surface((graphics, c) -> {
			for (int i = 0; i < rects.length; i += 3) graphics.fill(c.x() + rects[i], c.y() + rects[i + 1], c.x() + rects[i + 2], c.y() + rects[i + 1] + 1, mark.argb());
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
		host.rebuild(true);
		return true;
	}

	void leaveTab() {
		checks.close();
		closeOverlay();
	}

	private static Font font() {
		return Minecraft.getInstance().font;
	}
}
