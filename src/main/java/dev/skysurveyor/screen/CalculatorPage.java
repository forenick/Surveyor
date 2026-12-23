package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GuideHelp;
import dev.skysurveyor.calc.GuideProgress;
import dev.skysurveyor.calc.MathSheet;
import dev.skysurveyor.calc.PastShafts;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.StatsRange;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// the Calculator of the new screen: the picked cell is its answer, on the other views what the green ones make
final class CalculatorPage implements Page {
	private static final int UNDER_TITLE = 6;
	private static final int NOTICE_GAP = 3;
	private static final int CHECKS_TOP = 6;

	private enum View {
		SHAFTS("Shafts"), NUMBERS("Your numbers"), PAST("Past shafts");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private static View view = View.SHAFTS;

	private final PageHost host;
	private final GuideChecks checks;
	private final GuideBoxes boxes;
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private YourNumbers yours;
	private ShaftModel.Guide worth;
	private boolean grey;
	private int shown = -1;
	private int shownChecks = -1;
	private boolean resetArmed;
	private boolean keepArmed; // every rebuild disarms the reset, except the one its own first click makes
	private String picked;
	private int pickedLapis;
	private boolean keysShown;
	private boolean campfireShown;
	private int panelRoom;

	CalculatorPage(PageHost host) {
		this.host = host;
		checks = new GuideChecks(host);
		boxes = new GuideBoxes(host);
	}

	@Override
	public void beforeBuild() {
		boxes.saveTyped();
		boxes.beforeBuild();
		if (!keepArmed) resetArmed = false;
		keepArmed = false;
		yours = Surveyor.GUIDE.numbers();
		worth = Surveyor.GUIDE.guide();
		shown = Surveyor.GUIDE.version();
		shownChecks = Surveyor.GUIDE.checksVersion();
		grey = Surveyor.GUIDE.failed() || yours == null || !yours.own();
		checks.refresh(grey || worth == null);
		if (!checks.previewing()) return;
		yours = checks.numbers();
		worth = checks.guide();
	}

	private ShaftModel.Row row() {
		if (view != View.SHAFTS || worth == null || checks.previewing()) return null;
		for (ShaftModel.Row row : worth.rows()) if (row.gem().code().equals(picked)) return row;
		ShaftModel.Row usual = GuidePanel.usual(worth);
		if (usual == null) return null;
		picked = usual.gem().code();
		pickedLapis = GuidePanel.usualLapis(usual);
		return usual;
	}

	private GuideSide side(Metrics look) {
		return new GuideSide(yours, worth, grey, boxes, look);
	}

	@Override
	public Answer answer() {
		ShaftModel.Row row = row();
		if (row != null) {
			String gem = ShaftNames.defaults().colorCode(row.gem().code()) + row.gem().name();
			if (row.perFine() == null) return CalculatorAnswer.noPrice(gem, pickedLapis);
			ShaftModel.Shaft shaft = row.lapis().get(pickedLapis);
			GuideSide side = side(null);
			return CalculatorAnswer.cell(gem, pickedLapis, shaft.gain(), worth.band(shaft), grey, side.why(row, pickedLapis) != null).tips(List.of(), side.gainTip(row, pickedLapis));
		}
		Answer answer = CalculatorAnswer.hourly(worth == null ? null : worth.perHour(worth.greenOnly()), Surveyor.GUIDE.cachedMade());
		if (checks.previewing()) answer = answer.strip("§e" + checks.title(), answer.stripUnder());
		GuideSide.Tile made = GuideSide.made();
		return answer.tips(worth == null ? List.of() : side(null).green().tip(), made == null ? List.of() : made.tip());
	}

	@Override
	public void bar(ViewBar bar) {
		bar.views(Arrays.stream(View.values()).map(v -> v.label).toList(), view.ordinal(), at -> show(View.values()[at]));
		bar.right(ranges());
	}

	private ButtonComponent ranges() {
		List<StatsRange> ranges = List.of(StatsRange.values());
		List<String> names = ranges.stream().map(StatsRange::displayName).toList();
		StatsRange on = Surveyor.SETTINGS.get().calculator().range();
		ButtonComponent button = ViewBar.dropdown(font, host, "range", on.displayName(), List.of(on.displayName()), () -> {
			FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			int wide = Dropdown.width(0, font, names);
			for (StatsRange range : ranges) {
				FlowLayout item = Dropdown.item(Sizing.fixed(wide), Dropdown.ITEM, Dropdown.itemText(range.displayName(), range == on, false), () -> pick(range));
				tip(item, List.of("§f" + range.displayName(), "§7" + range.description()));
				list.child(item);
			}
			return new ViewBar.Choices(list, ranges.size(), wide);
		});
		tip(button, GuidePanel.rangeTip());
		return button;
	}

	private void pick(StatsRange range) {
		host.dropdown().close();
		Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().withRange(range)));
		checks.close();
		host.rebuild(true);
	}

	private void show(View to) {
		view = to;
		boxes.leave();
		host.rebuild(true);
	}

	private void pick(String code, int lapis) {
		picked = code;
		pickedLapis = lapis;
		boxes.leave();
		host.rebuild(true);
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		panelRoom = look.wide() ? look.card() - 2 * AnswerView.PAD : width;
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		String missing = missing();
		if (missing != null) {
			notices(out, look.cellPad(), width);
			out.child(message(missing));
			return out;
		}
		int room = width - KeptScroll.GUTTER;
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		rows.padding(Insets.right(KeptScroll.GUTTER));
		int pad = look.cellPad();
		FlowLayout titles;
		switch (view) {
			case SHAFTS -> {
				CalculatorTable list = new CalculatorTable(look, worth, grey, checks, icons, room);
				shafts(rows, list, look.wide(), room);
				pad = list.pad();
				titles = list.titles();
			}
			case NUMBERS -> {
				CalculatorNumbers list = new CalculatorNumbers(host, boxes, yours, look, room);
				list.rows(rows);
				titles = list.titles();
			}
			default -> {
				CalculatorPast list = new CalculatorPast(font, look, Surveyor.GUIDE.cachedPast().lines(), icons, room);
				list.rows(rows);
				titles = list.titles();
			}
		}
		notices(out, pad, width);
		out.child(titles);
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag("calculator " + (checks.previewing() ? "preview" : view.label));
		out.child(scroll);
		return out;
	}

	private String missing() {
		if (yours == null) return Surveyor.GUIDE.failed() ? GuidePanel.FAILED : "§7Working out your numbers";
		PastShafts.Check past = Surveyor.GUIDE.cachedPast();
		return switch (view) {
			case SHAFTS -> worth == null ? "§7Waiting for Bazaar prices" : null;
			case NUMBERS -> null;
			case PAST -> past.lines().isEmpty() ? "§7No mined shafts yet" : null;
		};
	}

	private void shafts(FlowLayout rows, CalculatorTable table, boolean wide, int room) {
		keysShown = table.keys();
		campfireShown = table.campfire();
		ShaftModel.Row row = row();
		table.rows(rows, row == null ? null : row.gem().code(), pickedLapis, this::pick);
		rows.child(table.legend(host));
		int inner = room - 2 * table.pad();
		FlowLayout under = UIContainers.verticalFlow(Sizing.fixed(inner), Sizing.content());
		under.margins(Insets.of(CHECKS_TOP, 0, table.pad(), 0));
		if (!checks.previewing()) checks.rows(inner).forEach(under::child);
		else if (!wide) checks.changes().forEach(under::child);
		if (!under.children().isEmpty()) rows.child(under);
	}

	private void notices(FlowLayout out, int pad, int width) {
		int room = width - 2 * pad;
		GuideProgress progress = Surveyor.GUIDE.cachedProgress();
		UIComponent line = Surveyor.GUIDE.failed() && yours != null ? label(GuidePanel.FAILED) : progress.shows() ? GuidePanel.progressLine(progress, room) : null;
		if (line != null) {
			line.margins(Insets.of(NOTICE_GAP, NOTICE_GAP, pad, 0));
			out.child(line);
		}
		// the answer says what is left out
		if (checks.previewing()) return;
		FlowLayout check = checks.notice(false, view == View.SHAFTS, room);
		if (check == null) return;
		check.margins(Insets.left(pad));
		out.child(check);
	}

	private static UIComponent message(String text) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		box.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
		box.child(label(text));
		return box;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		if (yours == null) return List.of();
		GuideSide side = side(look);
		ShaftModel.Row row = row();
		List<FlowLayout> parts = new ArrayList<>();
		if (row == null) {
			FlowLayout now = Parts.part(Parts.section("Now"));
			side.now(view == View.NUMBERS && look.wide() ? () -> show(View.PAST) : null).forEach(now::child);
			parts.add(now);
			if (worth != null) parts.add(side.mineFrom());
			return parts;
		}
		FlowLayout gain = Parts.part(Parts.section("Gain"));
		if (row.perFine() != null) side.sum(gain, row, pickedLapis);
		if (!keysShown) side.keys(gain, row);
		if (gain.children().size() > 1) parts.add(gain);
		FlowLayout shaft = Parts.part();
		side.shaft(shaft, row, campfireShown);
		parts.add(shaft);
		FlowLayout layouts = Parts.part();
		side.layouts(layouts, row);
		if (!layouts.children().isEmpty()) parts.add(layouts);
		return parts;
	}

	@Override
	public UIComponent foot(int width, int room) {
		ShaftModel.Row row = row();
		return row == null ? null : ShaftPicture.of(row.gem().name(), Parts.readable(ShaftNames.defaults().minedColor(row.gem().name())), width, room);
	}

	@Override
	public int detailColumns() {
		return 2;
	}

	@Override
	public List<ButtonComponent> buttons() {
		ShaftModel.Row row = row();
		if (row != null) {
			MathSheet.Pick pick = new MathSheet.Pick(row.gem().code(), 0, pickedLapis);
			ButtonComponent math = Parts.button("Math", () -> Minecraft.getInstance().gui.setScreen(new MathScreen(host.screen(), pick)));
			tip(math, List.of("§fEvery sum behind this cell"));
			return List.of(math);
		}
		if (view != View.NUMBERS || yours == null || !GuidePanel.anyTyped(yours) && !checks.anyLeftOut()) return List.of();
		ButtonComponent reset = Parts.button(resetArmed ? "§cReally?" : "Reset all", this::resetAll);
		tip(reset, GuidePanel.resetTip(resetArmed, checks.anyLeftOut()));
		return List.of(reset);
	}

	private void resetAll() {
		if (resetArmed) {
			// a box still open would save its text again on the rebuild
			boxes.clear();
			Surveyor.SETTINGS.change(s -> s.withCalculator(s.calculator().reset()));
		} else {
			resetArmed = true;
			keepArmed = true;
		}
		host.rebuild(true);
	}

	// a preview shows its changes in the table, so on a narrow screen it can't take the table's place
	@Override
	public List<ButtonComponent> stripButtons() {
		return checks.previewing() ? previewButtons() : List.of();
	}

	private List<ButtonComponent> previewButtons() {
		return List.of(Parts.button("Leave out", checks::takeOut), Parts.button(GuideChecks.BACK, checks::goBack));
	}

	@Override
	public Panel panel() {
		if (!checks.open() || checks.previewing() && !host.wide()) return null;
		if (checks.previewing()) return new Panel("§f" + checks.title(), "", body -> fill(body, checks.changes()), previewButtons());
		return new Panel("§f" + checks.title(), "", body -> fill(body, checks.leftOut(panelRoom)), List.of(Parts.button(GuideChecks.BACK, checks::goBack)));
	}

	private static void fill(FlowLayout body, List<FlowLayout> rows) {
		body.padding(Insets.top(UNDER_TITLE));
		rows.forEach(body::child);
	}

	@Override
	public List<Help> help() {
		return GuideHelp.brief(Surveyor.SETTINGS.get().calculator().legacy()).stream().map(block -> new Help(block.title(), "§7" + String.join("\n", block.lines()))).toList();
	}

	@Override
	public boolean stepBack() {
		if (boxes.enter()) return true;
		if (!checks.open()) return false;
		checks.goBack();
		return true;
	}

	@Override
	public boolean key(KeyEvent key) {
		return key.isConfirmation() && boxes.enter();
	}

	@Override
	public void tick() {
		boxes.poll();
		Surveyor.GUIDE.refresh();
	}

	@Override
	public boolean stale() {
		return Surveyor.GUIDE.version() != shown || Surveyor.GUIDE.checksVersion() != shownChecks;
	}

	@Override
	public void refocus(FocusHandler focus) {
		boxes.refocus(focus);
	}

	@Override
	public void leave() {
		boxes.saveTyped();
		boxes.leave();
		checks.close();
	}
}
