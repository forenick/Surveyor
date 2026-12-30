package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Util;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.HotmPlan;
import dev.skysurveyor.progression.HotmPlan.Changes;
import dev.skysurveyor.progression.HotmPlan.Step;
import dev.skysurveyor.progression.HotmText;
import dev.skysurveyor.progression.HotmWorth;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.LiveHotmPlans.View;
import dev.skysurveyor.progression.ProgressionText;

import static dev.skysurveyor.screen.ScreenParts.label;

// the HOTM planner: the chest where the game opens it, the plan right of it
final class HotmPage implements Page {
	private static final String SAVED = "Saved trees";
	private static final int CARD = 226;
	private static final int EDGE = 4; // rows are this much wider than the text over them
	private static final int STEP = 14;
	private static final int GAP = 6;
	private static final int OPEN = 190;
	private static final int SMALL = 120;

	private enum Shown {
		PLAN, SAVES, HELP
	}

	private final PageHost host;
	private final LiveHotmPlans plans = Surveyor.HOTM_PLANS;
	private final ProgressionMenus menus = new ProgressionMenus(() -> SurveyorScreen.openOn(NavPage.HOTM));
	private final HotmBoard board;
	private final HotmSaves saves;
	private final Font font = Minecraft.getInstance().font;
	private final Map<UIComponent, String> steps = new HashMap<>();
	private Shown shown = Shown.PLAN;
	private int version;
	private CompletableFuture<Boolean> seeThrough;
	private Metrics look;
	private int inner;
	private HotmChest chest;
	private TextBoxComponent name;
	private boolean typing;

	HotmPage(PageHost host) {
		this.host = host;
		board = new HotmBoard(plans, () -> host.rebuild(true));
		saves = new HotmSaves(plans, () -> host.rebuild(true), () -> show(Shown.PLAN));
	}

	@Override
	public void beforeBuild() {
		saves.keepTyped();
		typing = name != null && name.isFocused();
		name = null;
		saves.close();
		plans.refresh();
		version = plans.version();
		steps.clear();
		menus.reset();
		if (plans.plan() == null) shown = Shown.PLAN;
	}

	@Override
	public boolean bare() {
		return true;
	}

	@Override
	public Answer answer() {
		return null;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		return List.of();
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		this.look = look;
		int left = host.screen().width - look.margin() - width;
		Frame frame = new Frame();
		if (plans.plan() == null) {
			chest = null;
			menus.read(Surveyor.PROGRESSION.gear(), System.currentTimeMillis());
			FlowLayout open = open();
			open.inflate(Size.of(OPEN, height));
			frame.child(open.positioning(Positioning.absolute((host.screen().width - OPEN) / 2 - left, (height - open.fullSize().height()) / 2)));
			return frame;
		}
		if (seeThrough == null) seeThrough = CompletableFuture.supplyAsync(HotmChest::packSeesThrough, Util.ioPool()).exceptionally(e -> false);
		chest = new HotmChest(plans.kind().title());
		chest.seeThrough(() -> seeThrough.getNow(false));
		chest.tipsLeft();
		board.on(chest);
		int high = board.fit(host.screen().height);
		int x = (host.screen().width - HotmChest.WIDTH) / 2 - left;
		int y = Math.clamp((host.screen().height - HotmBoard.GAME_HEIGHT) / 2 - look.margin(), 0, Math.max(0, height - high));
		chest.verticalSizing(Sizing.fixed(high));
		frame.child(chest.positioning(Positioning.absolute(x, y)));
		int beside = x + HotmChest.WIDTH + look.gap();
		FlowLayout side = side(Math.min(CARD, width - beside), height);
		frame.child(side.positioning(Positioning.absolute(beside, (height - side.verticalSizing().get().value) / 2)));
		return frame;
	}

	private FlowLayout open() {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(OPEN), Sizing.content());
		box.surface(Parts.PANEL);
		box.padding(Insets.of(look.pad()));
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(PackButton.HEIGHT));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(label("§f" + plans.kind().title())).child(Parts.space());
		box.child(row);
		if (menus.loading()) return box;
		row.child(menus.openHotm());
		String why = !Surveyor.EFFECTS.onSkyblock() ? "Join SkyBlock, then open /hotm once to plan your perks"
				: plans.unclear() ? "Your perks don't add up. Open it and scroll through every tier, or update Surveyor." : "Open it once to plan your perks";
		return box.child(ScreenParts.wrapped("§7" + why).margins(Insets.top(4)));
	}

	// as high as what is in it, the list in the middle scrolls when that is more than the screen
	private FlowLayout side(int width, int height) {
		int pad = look.folds() ? 7 : AnswerView.PAD;
		inner = width - 2 * pad;
		FlowLayout top = part();
		FlowLayout middle = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		FlowLayout foot = part();
		switch (shown) {
			case PLAN -> plan(top, middle, foot);
			case SAVES -> saves(top, middle, foot);
			case HELP -> help(top, middle, foot);
		}
		FlowLayout side = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fixed(0));
		side.surface(Parts.PANEL);
		side.padding(Insets.of(pad, pad, pad - EDGE, pad - EDGE));
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), middle);
		scroll.tag("hotm " + shown);
		scroll.makeRoomForBar();
		int high = 2 * pad;
		for (FlowLayout part : List.of(top, middle, foot)) {
			// a part has no height before it was laid out once
			part.inflate(Size.of(inner + 2 * EDGE, height));
			high += part.fullSize().height();
		}
		side.verticalSizing(Sizing.fixed(Math.min(height, high)));
		side.child(top).child(scroll).child(foot);
		return side;
	}

	private static FlowLayout part() {
		FlowLayout part = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		part.padding(Insets.horizontal(EDGE));
		return part;
	}

	private void plan(FlowLayout top, FlowLayout middle, FlowLayout foot) {
		View view = plans.view() != null ? plans.view() : board.view(plans.plan());
		HotmPlan plan = view.plan();
		Changes changes = view.changes();
		String colour = plan.tokens() > plan.now().tokens() ? "§c" : "§7";
		String name = "§f" + ProgressionText.tree(view.tree());
		String tokens = colour + plan.tokens() + "/" + plan.now().tokens();
		if (font.width(name + tokens + " tokens") + GAP <= inner) tokens += " tokens";
		top.child(Parts.pair(ScreenParts.clip(font, name, inner - font.width(tokens) - GAP), tokens));
		HotmWorth.Gain adds = changes.done() ? null : view.worth().adds();
		answer(top, adds == null || Math.abs(adds.coins()) < 1 ? null : HotmText.gain(adds) + (adds.coins() < 0 ? "§c" : ProgressionText.GAIN) + " / h");
		powder(top, changes);
		if (!changes.done()) {
			boolean out = changes.reset();
			String reset = look.folds() ? "§cReset" : "§cNeeds a reset";
			top.child(Parts.section(out ? "Taken out" : "Next", out ? reset : "").margins(Insets.of(look.folds() ? 5 : 7, 2, 0, 0)));
			Step next = plans.view() == null || out ? null : plans.next();
			chest.next(next == null ? null : next.perk().name());
			if (out) changes.takenOut().forEach(step -> middle.child(takenOut(step)));
			else listSteps(middle, changes.order(), next);
		}
		boolean changed = !changes.done();
		if (changed) buttons(foot, List.of(menus.openToBuy(plans.kind())));
		ButtonComponent undo = Parts.button("Undo", () -> {
			plans.undo();
			host.rebuild(true);
		});
		undo.active(plans.canUndo());
		FlowLayout trees = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		trees.gap(Parts.BUTTON_GAP);
		trees.margins(Insets.top(changed ? Parts.BUTTON_GAP : AnswerView.PAD));
		ButtonComponent saved = Parts.button(fitting(SAVED, "Saved", undo.horizontalSizing().get().value), () -> show(Shown.SAVES));
		saved.horizontalSizing(Sizing.expand());
		foot.child(trees.child(saved).child(undo));
	}

	private String fitting(String text, String brief, int besideIt) {
		return font.width(text) + 2 * EDGE <= inner - besideIt - Parts.BUTTON_GAP ? text : brief;
	}

	private void answer(FlowLayout top, String big) {
		ButtonComponent best = Parts.button(fitting(board.bestText(), "Best tree", Parts.SQUARE), () -> {
			plans.best();
			host.rebuild(true);
		});
		best.active(plans.hasBetter());
		ButtonComponent help = Parts.button("?", () -> show(Shown.HELP));
		FlowLayout buttons = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		buttons.gap(Parts.BUTTON_GAP);
		buttons.child(best).child(help);
		if (big != null && !look.folds()) {
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
			row.margins(Insets.top(4));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.child(new BigText(big, inner - best.horizontalSizing().get().value - Parts.SQUARE - 2 * GAP)).child(Parts.space()).child(buttons);
			top.child(row);
			return;
		}
		if (big != null) top.child(new BigText(big, inner).margins(Insets.top(3)));
		best.horizontalSizing(Sizing.expand());
		buttons.horizontalSizing(Sizing.fill(100));
		buttons.margins(Insets.top(4));
		top.child(buttons);
	}

	private void powder(FlowLayout top, Changes changes) {
		List<String> kinds = plans.kind().powders().stream().filter(k -> changes.needs().getOrDefault(k, 0L) > 0).toList();
		if (changes.done() || kinds.isEmpty()) return;
		List<String> names = new ArrayList<>(List.of(changes.reset() ? "§7After reset" : "§7Powder"));
		List<String> needs = new ArrayList<>(List.of("§7Need"));
		List<String> have = new ArrayList<>(List.of("§7Have"));
		for (String k : kinds) {
			long need = changes.needs().get(k);
			long has = changes.have().getOrDefault(k, 0L);
			names.add("§f" + ProgressionText.powderName(k).replace(" Powder", ""));
			needs.add(ProgressionText.powder(k, need));
			have.add((has < need ? "§c" : "§f") + ScreenParts.strip(ProgressionText.powder(k, has)));
		}
		int gap = Math.clamp((inner - widest(names) - widest(needs) - widest(have)) / 2, 2, 2 * GAP);
		FlowLayout table = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		table.margins(Insets.top(GAP));
		for (int i = 0; i < names.size(); i++) {
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.line()));
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.child(label(names.get(i))).child(Parts.space()).child(right(needs.get(i), widest(needs))).child(right(have.get(i), widest(have) + gap));
			table.child(row);
		}
		top.child(table);
	}

	private int widest(List<String> texts) {
		return texts.stream().mapToInt(font::width).max().orElse(0);
	}

	private static LabelComponent right(String text, int width) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(width));
		label.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		return label;
	}

	// a new tree has up to 25 unlocks, the chest shows which
	private void listSteps(FlowLayout middle, List<Step> order, Step next) {
		List<Step> unlocks = order.stream().filter(Step::unlock).toList();
		boolean fold = unlocks.size() > 1;
		if (fold) {
			boolean on = next != null && next.unlock();
			Step first = on ? next : unlocks.getFirst();
			boolean named = on && !look.folds();
			middle.child(row(first.perk().name(), (on ? ScreenLook.on() : "§f") + "Unlock" + (named ? " " + first.perk().name() : ""),
					"§7" + unlocks.size() + (named ? " left" : " perks"), "", 0));
		}
		List<Step> shown = order.stream().filter(step -> !fold || !step.unlock()).toList();
		int costs = widest(shown.stream().map(this::cost).toList());
		for (Step step : shown) middle.child(step(step, step == next, costs));
	}

	private FlowLayout step(Step step, boolean next, int costs) {
		String levels = step.unlock() ? "" : look.folds() ? "§7" + step.to() : "§7" + step.from() + " to " + step.to();
		return row(step.perk().name(), (next ? ScreenLook.on() : "§f") + step.perk().name(), cost(step), levels, costs);
	}

	private FlowLayout takenOut(Step step) {
		return row(step.perk().name(), "§c" + step.perk().name(), step.to() == 0 ? "" : "§f" + step.from() + " §7to §f" + step.to(), "", 0);
	}

	private String cost(Step step) {
		if (step.unlock()) return "§71 token";
		String powder = step.perk().powder();
		String cost = ProgressionText.powder(powder, step.cost());
		// the colour of the number says which powder it is
		if (look.folds()) return cost;
		return cost + switch (powder) {
			case "mithril" -> " Mith";
			case "gemstone" -> " Gem";
			default -> " Glac";
		};
	}

	private FlowLayout row(String lights, String text, String value, String levels, int valueWidth) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(STEP), HoverFlow.ROW);
		row.surface(Parts.ROW.and((graphics, c) -> {
			// pointing at the perk in the chest lights its row, like the other way round
			if (lights.equals(chest.over())) graphics.fill(c.x(), c.y(), c.x() + c.width(), c.y() + c.height(), HoverFlow.ROW);
		}));
		row.padding(Insets.horizontal(EDGE));
		row.verticalAlignment(VerticalAlignment.CENTER);
		int wide = Math.max(valueWidth, font.width(value)) + (levels.isEmpty() ? 0 : GAP);
		LabelComponent perk = label(ScreenParts.clip(font, text, inner - wide - font.width(levels) - GAP - KeptScroll.GUTTER));
		perk.horizontalSizing(Sizing.expand());
		row.child(perk).child(label(levels)).child(right(value, wide));
		steps.put(row, lights);
		return row;
	}

	private void saves(FlowLayout top, FlowLayout middle, FlowLayout foot) {
		top.child(Parts.pair("§f" + SAVED, ""));
		middle.margins(Insets.top(GAP));
		Map<String, Map<String, Integer>> trees = plans.saved();
		trees.forEach((tree, levels) -> middle.child(tree(tree, levels)));
		if (saves.said() != null) foot.child(label("§c" + saves.said()).margins(Insets.top(GAP)));
		FlowLayout naming = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		naming.gap(Parts.BUTTON_GAP);
		naming.margins(Insets.of(GAP, Parts.BUTTON_GAP, 0, 0));
		name = saves.nameBox(inner < SMALL ? "Name" : "Tree name");
		name.sizing(Sizing.expand(), Sizing.fixed(PackButton.HEIGHT));
		ButtonComponent save = Parts.button("Overwrite", saves::save);
		naming.child(name).child(save);
		saves.saveButton(save);
		foot.child(naming);
		ButtonComponent copy = Parts.button(saves.copyText(look.folds() ? "Copy" : "Copy code"), saves::copy);
		copy.active(plans.picksAny());
		foot.child(Parts.buttons(List.of(copy, Parts.button(look.folds() ? "Paste" : "Paste code", saves::paste)), inner));
		foot.child(Parts.buttons(List.of(Parts.button("Done", () -> show(Shown.PLAN))), inner).margins(Insets.top(Parts.BUTTON_GAP)));
	}

	private FlowLayout tree(String tree, Map<String, Integer> levels) {
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(look.row()), HoverFlow.ROW);
		row.surface(plans.planned(levels) ? Parts.picked(true, true) : Parts.ROW);
		row.padding(Insets.horizontal(EDGE));
		row.verticalAlignment(VerticalAlignment.CENTER);
		String asks = saves.asks(tree);
		FlowLayout x = ScreenParts.closeX("§7x", Insets.horizontal(3), "hotm tree delete", () -> saves.deleteTree(tree));
		LabelComponent text = label(asks != null ? asks : "§f" + ScreenParts.clip(font, tree, inner - font.width("x") - 2 * GAP));
		text.horizontalSizing(Sizing.expand());
		ScreenParts.clickable(row, "hotm tree load", () -> saves.load(levels));
		return row.child(text).child(x);
	}

	private void help(FlowLayout top, FlowLayout middle, FlowLayout foot) {
		top.child(Parts.pair("§f" + NavPage.HOTM.label, ""));
		middle.margins(Insets.top(GAP));
		middle.padding(Insets.horizontal(EDGE));
		boolean beside = help().stream().allMatch(part -> font.width(part.title() + part.text()) + GAP <= inner);
		for (Help part : help()) {
			middle.child(Parts.value(look, "§f" + part.title(), beside ? "§7" + part.text() : ""));
			if (!beside) middle.child(ScreenParts.wrapped("§7" + part.text()).margins(Insets.bottom(2)));
		}
		buttons(foot, List.of(Parts.button("Done", () -> show(Shown.PLAN))));
	}

	private void buttons(FlowLayout foot, List<ButtonComponent> buttons) {
		foot.child(Parts.buttons(buttons, inner).margins(Insets.top(AnswerView.PAD)));
	}

	private void show(Shown next) {
		if (next == Shown.SAVES) saves.open();
		shown = next;
		host.rebuild(true);
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Click", "one level"), new Help("Shift + click", "10 levels"), new Help("Ctrl + click", "to its max"),
				new Help("Right-click", "one level off"), new Help("Shift + right-click", "takes it out"), new Help("Chest", "your other tree"), new Help("TNT", "starts over"),
				new Help("Best tree", "most coins for your powder"), new Help("Open HOTM", "green is next, yellow after that"), new Help("Grey ?", "includes a guess"));
	}

	@Override
	public boolean stepBack() {
		if (shown == Shown.PLAN) return false;
		show(Shown.PLAN);
		return true;
	}

	@Override
	public boolean key(KeyEvent key) {
		return key.isConfirmation() && saves.enter();
	}

	@Override
	public void tick() {
		plans.refresh();
		saves.poll();
	}

	@Override
	public boolean stale() {
		return plans.version() != version || menus.stale();
	}

	@Override
	public void refocus(FocusHandler focus) {
		if (typing && name != null && focus != null) focus.focus(name, UIComponent.FocusSource.KEYBOARD_CYCLE);
	}

	@Override
	public void leave() {
		saves.close();
		name = null;
		shown = Shown.PLAN;
	}

	private final class Frame extends FlowLayout {
		Frame() {
			super(Sizing.fill(100), Sizing.fill(100), Algorithm.VERTICAL);
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			if (chest != null) chest.light(board.lit(ScreenParts.pick(steps, mouseX, mouseY, c -> true)));
			super.draw(graphics, mouseX, mouseY, partialTicks, delta);
		}
	}
}
