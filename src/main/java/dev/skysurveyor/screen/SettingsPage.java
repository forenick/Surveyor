package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.debug.Checks;
import dev.skysurveyor.debug.Checks.Check;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Setting.Toggle;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.settings.SettingsList.Category;
import dev.skysurveyor.settings.SettingsList.Section;
import dev.skysurveyor.settings.SettingsView;
import dev.skysurveyor.settings.UpdateSettings;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// the picked setting's controls are the answer. a narrow screen unfolds them under its line instead
final class SettingsPage implements Page, SettingsHost {
	private static final int BUTTON_PAD = 12;
	private static final int WIDE_SEARCH = 160;
	private static final int SEARCH = 130;
	private static final int FIRST = 4;
	private static final int INDENT = 10;
	private static final int DOT_ROOM = 8;
	private static final int CHECKS_EVERY = 40;
	private static final int PRICES_EVERY = 10;
	private static final int EDGE = 0x70FFFFFF;
	private static final Surface FOLD = (graphics, c) -> {
		int right = c.x() + c.width();
		int under = c.y() + c.height();
		graphics.fill(c.x(), c.y(), right, under, 0x58000000);
		graphics.fill(c.x(), c.y(), c.x() + 1, under, EDGE);
		graphics.fill(right - 1, c.y(), right, under, EDGE);
		graphics.fill(c.x() + 1, under - 1, right - 1, under, EDGE);
	};

	private final PageHost host;
	private final SettingsView view = new SettingsView();
	private final SettingChecks checks = new SettingChecks();
	private final Font font = Minecraft.getInstance().font;
	private final List<SettingRow> rows = new ArrayList<>();
	private Settings settings = Surveyor.SETTINGS.get();
	private List<Setting> shown = List.of();
	private String highlight;
	private UpdateSettings.Notice notice;
	private SettingControls.Unfolded unfolded = new SettingControls.Unfolded();
	private SettingControls controls;
	private Metrics look;
	private int listWidth;
	private FlowLayout side;
	private FlowLayout list;
	private KeptScroll scroll;
	private UIComponent pickedRow;
	private UIComponent fold;
	private TextBoxComponent search;
	private PackButton resetAll;
	private PriceAges ages;
	private boolean resetArmed;
	private boolean reveal;
	private boolean quiet; // typed text is being saved, whoever asked for it fills the page
	private boolean held;
	private String saveError;
	private int ticks;

	SettingsPage(PageHost host) {
		this.host = host;
	}

	// a category's id or a setting's name
	void open(String at) {
		checks.pick(null);
		view.open(at, Surveyor.SETTINGS.get());
		unfolded = new SettingControls.Unfolded();
		reveal = true;
	}

	private boolean dev() {
		return !view.searching() && view.category().id().equals(SettingsList.DEV);
	}

	private Check check() {
		return dev() ? checks.picked() : null;
	}

	// a wide screen has a panel to fill, so something is always picked there
	private Setting picked() {
		if (check() != null) return null;
		Setting picked = view.picked(settings);
		return picked != null || !host.wide() || shown.isEmpty() ? picked : shown.getFirst();
	}

	private void take() {
		settings = Surveyor.SETTINGS.get();
		shown = view.shown(settings);
		highlight = ScreenLook.on();
		notice = settings.updates().notice();
	}

	@Override
	public void beforeBuild() {
		flush();
		controls = null;
		held = false;
		host.dropdown().close();
		take();
		checks.run();
		saveError = Surveyor.SETTINGS.saveError();
	}

	@Override
	public Answer answer() {
		if (!host.wide()) return null;
		Check check = check();
		if (check != null) return new Answer("§f" + check.name(), "", "", "", "");
		Setting picked = picked();
		return new Answer("§f" + (picked == null ? "Search" : picked.name()), "", "", "", "");
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		// what was typed for the setting picked before goes with its boxes
		flush();
		controls = null;
		Check check = check();
		if (check != null) return List.of(SettingChecks.about(check));
		Setting picked = picked();
		if (picked == null) return List.of();
		controls = new SettingControls(picked, this, unfolded, this::again, width);
		return List.of(controls.box);
	}

	@Override
	public List<ButtonComponent> buttons() {
		return picked() instanceof Toggle toggle && toggle.panel() != null ? List.of(edit(toggle.panel())) : List.of();
	}

	private ButtonComponent edit(String panel) {
		return Parts.button("Edit", () -> {
			flush();
			SettingLinks.open(panel, host.screen());
		});
	}

	@Override
	public void bar(ViewBar bar) {
		search = UIComponents.textBox(Sizing.fixed(host.wide() ? WIDE_SEARCH : SEARCH));
		search.verticalSizing(Sizing.fixed(Parts.SQUARE));
		search.setMaxLength(64);
		search.text(view.query());
		search.setHint(Component.literal("Search settings").setStyle(EditBox.SEARCH_HINT_STYLE));
		bar.left(search);
		resetAll = new PackButton(Component.literal(""), b -> pressResetAll()) {
			@Override
			public Component getMessage() {
				String text = super.getMessage().getString();
				return active && isHovered() ? Component.literal("§c" + text) : super.getMessage();
			}
		};
		resetAll.verticalSizing(Sizing.fixed(Parts.SQUARE));
		updateResetAll();
		bar.right(resetAll);
	}

	private void updateResetAll() {
		boolean any = !SettingsList.allDefault(settings);
		if (!any) resetArmed = false;
		resetAll.active(any);
		String text = resetArmed ? "Really reset all?" : "Reset all";
		resetAll.setMessage(Component.literal(text));
		resetAll.horizontalSizing(Sizing.fixed(font.width(text) + BUTTON_PAD));
		ScreenParts.tip(resetAll, resetArmed ? List.of("§fEvery setting back to its default", "§7Journal, HUD, personal bests", "§7and game logs stay.",
				"§cThis can't be undone.") : List.of());
	}

	private void pressResetAll() {
		Settings before = settings;
		flush();
		if (!settings.equals(before)) changed();
		if (resetArmed) {
			resetArmed = false;
			apply(SettingsList::resetAll);
			// the title boxes keep their old text otherwise
			host.rebuild(true);
		} else {
			resetArmed = true;
		}
		updateResetAll();
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		this.look = look;
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		if (saveError != null) out.child(wrapped("§cCouldn't save your settings (config.json). The log says why").margins(Insets.vertical(2)));
		int column = 0;
		for (Category c : SettingsList.CATEGORIES) column = Math.max(column, font.width(c.name()) + (c.apart() ? DOT_ROOM : 0));
		column += 2 * look.cellPad();
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(look.pad());
		body.margins(Insets.top(2));
		side = UIContainers.verticalFlow(Sizing.fixed(column), Sizing.fill(100));
		body.child(side);
		listWidth = width - column - look.pad() - KeptScroll.GUTTER;
		list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		list.padding(Insets.right(KeptScroll.GUTTER));
		scroll = host.scroll(Sizing.fixed(listWidth + KeptScroll.GUTTER), Sizing.fill(100), list);
		scroll.tag("settings");
		body.child(scroll);
		out.child(body);
		fill();
		return out;
	}

	private void fill() {
		rows.clear();
		ages = null;
		pickedRow = null;
		fold = null;
		list.clearChildren();
		List<UIComponent> parts = new ArrayList<>();
		if (dev()) checkRows(parts);
		if (view.searching()) editHudHint(parts);
		Setting picked = picked();
		for (Section section : view.sections(settings)) {
			parts.add(section(section.name(), parts.isEmpty()));
			for (Setting setting : section.settings()) settingRow(parts, setting, setting == picked);
		}
		if (parts.isEmpty()) parts.add(wrapped("§7No settings match \"" + view.query().strip() + "\"").margins(Insets.top(FIRST)));
		if (!view.searching() && view.category().id().equals(SettingsList.MONEY)) prices(parts);
		list.children(parts);
		fillSide();
	}

	private static UIComponent section(String title, boolean first) {
		FlowLayout section = Parts.section(title);
		if (first) section.margins(Insets.of(FIRST, Parts.SECTION_UNDER, 0, 0));
		return section;
	}

	private void editHudHint(List<UIComponent> parts) {
		String typed = view.query().strip().toLowerCase(Locale.ROOT);
		if (typed.length() >= 3 && "edit hud /sv hud".contains(typed)) parts.add(wrapped("§7Edit HUD is on the left. /sv hud opens it too.").margins(Insets.top(FIRST)));
	}

	private void settingRow(List<UIComponent> parts, Setting setting, boolean on) {
		boolean child = setting.isChild() && !view.searching();
		SettingRow row = new SettingRow(setting, this, look, listWidth - (child ? INDENT : 0), () -> pick(setting), () -> toggled(setting));
		if (child) row.margins(Insets.left(INDENT));
		row.refresh(settings, on);
		rows.add(row);
		parts.add(row);
		if (!on) return;
		pickedRow = row;
		if (!host.wide()) unfold(parts, row);
	}

	private void checkRows(List<UIComponent> parts) {
		parts.add(section(checks.title(), true));
		for (UIComponent row : checks.rows(look, listWidth, this::pick, picked -> pickedRow = picked, () -> host.rebuild(true))) {
			parts.add(row);
			if (row == pickedRow && !host.wide()) unfold(parts, row);
		}
	}

	private void unfold(List<UIComponent> parts, UIComponent row) {
		int width = row.horizontalSizing().get().value;
		int inner = width - 2 * look.cellPad();
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.content());
		box.surface(FOLD);
		box.padding(Insets.of(0, look.cellPad(), look.cellPad(), look.cellPad()));
		box.margins(Insets.left(row.margins().get().left()));
		details(look, inner).forEach(box::child);
		List<ButtonComponent> buttons = buttons();
		if (!buttons.isEmpty()) box.child(Parts.buttons(buttons, inner).margins(Insets.top(look.cellPad())));
		fold = box;
		parts.add(box);
	}

	private void prices(List<UIComponent> parts) {
		parts.add(section("Prices", false));
		ages = new PriceAges();
		ages.update();
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fixed(listWidth), Sizing.fixed(look.row()));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.padding(Insets.left(look.cellPad()));
		row.surface(Parts.ROW);
		row.child(ages.row);
		parts.add(row);
	}

	private void fillSide() {
		side.clearChildren();
		for (Category c : SettingsList.CATEGORIES) {
			int hits = view.searching() ? view.hits(c) : 0;
			boolean on = !view.searching() && c == view.category();
			FlowLayout row = on ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.row())) : new HoverFlow(Sizing.fill(100), Sizing.fixed(look.row()), HoverFlow.ROW);
			row.verticalAlignment(VerticalAlignment.CENTER);
			row.padding(Insets.horizontal(look.cellPad()));
			if (on) row.surface(Surface.flat(0x24FFFFFF));
			else ScreenParts.clickable(row, "settings category", () -> open(c));
			row.child(label((on ? ScreenLook.on() : view.searching() && hits == 0 ? "§7" : "§f") + c.name()));
			row.child(Parts.space());
			if (hits > 0) row.child(label("§7" + hits));
			Checks.Status worst = checks.worst();
			if (c.apart() && !view.searching() && worst != null) row.child(SettingChecks.dot(worst));
			side.child(row);
		}
	}

	private void open(Category c) {
		flush();
		checks.pick(null);
		view.open(c);
		unfolded = new SettingControls.Unfolded();
		host.rebuild(false);
	}

	// on a narrow screen a second click folds it in again
	private void pick(Setting setting) {
		boolean again = setting == picked();
		if (again && host.wide()) return;
		checks.pick(null);
		show(again ? null : setting);
	}

	private void pick(Check check) {
		boolean again = check.equals(check());
		if (again && host.wide()) return;
		checks.pick(again ? null : check);
		show(null);
	}

	private void show(Setting setting) {
		flush();
		controls = null;
		view.pick(setting);
		unfolded = new SettingControls.Unfolded();
		if (host.wide()) {
			fill();
			host.answerChanged();
			return;
		}
		reveal = true;
		again();
	}

	// the controls of a switch that is turned show up, but on a narrow screen they would push the list away
	private void toggled(Setting setting) {
		if (host.wide()) pick(setting);
	}

	private void again() {
		host.rebuild(true);
	}

	@Override
	public List<Help> help() {
		return List.of();
	}

	@Override
	public Settings settings() {
		return settings;
	}

	@Override
	public int ticks() {
		return ticks;
	}

	@Override
	public Dropdown.Open dropdown() {
		return host.dropdown();
	}

	@Override
	public Screen screen() {
		return host.screen();
	}

	@Override
	public int margin() {
		return host.margin();
	}

	@Override
	public void keep(Function<Settings, Settings> change) {
		settings = Surveyor.SETTINGS.change(change);
	}

	@Override
	public boolean apply(Function<Settings, Settings> change) {
		Settings before = settings;
		// a click lands before the next tick, so save what was typed first
		if (!quiet) flush();
		Settings typed = settings;
		settings = Surveyor.SETTINGS.change(change);
		if (!quiet && !settings.equals(before)) changed();
		return !settings.equals(typed);
	}

	private void flush() {
		if (controls == null || quiet) return;
		quiet = true;
		try {
			controls.flush();
		} finally {
			quiet = false;
		}
	}

	private void changed() {
		if (!view.shown(settings).equals(shown) || !ScreenLook.on().equals(highlight) || settings.updates().notice() != notice) {
			host.rebuild(true);
			return;
		}
		Setting picked = picked();
		for (SettingRow row : rows) row.refresh(settings, row.setting == picked);
		if (controls != null) controls.refresh();
		updateResetAll();
	}

	@Override
	public void tick() {
		ticks++;
		if (!search.getValue().equals(view.query())) search();
		if (controls != null) controls.poll();
		if (!Surveyor.SETTINGS.get().equals(settings)) {
			settings = Surveyor.SETTINGS.get();
			changed();
		}
		if (ages != null && ticks % PRICES_EVERY == 0) ages.update();
		if (!reveal || pickedRow == null) return;
		reveal = false;
		int top = pickedRow.y() - list.y();
		UIComponent last = fold == null ? pickedRow : fold;
		int bottom = last.y() + last.height() - list.y();
		// of a part higher than the list the top is what has to show
		scroll.reveal(top, Math.min(bottom, top + scroll.height() - 2 * look.row()), look.row());
	}

	// the box that is typed in has to stay, so only the list is filled again
	private void search() {
		flush();
		view.search(search.getValue());
		take();
		fill();
		scroll.offset(0);
		host.answerChanged();
	}

	@Override
	public boolean stale() {
		return !Objects.equals(saveError, Surveyor.SETTINGS.saveError()) || dev() && ticks % CHECKS_EVERY == 0 && checks.stale();
	}

	@Override
	public boolean busy() {
		return held;
	}

	@Override
	public boolean click(MouseButtonEvent click) {
		held = true;
		if (resetArmed && !resetAll.isInBoundingBox(click.x(), click.y())) {
			resetArmed = false;
			updateResetAll();
		}
		return false;
	}

	@Override
	public boolean release(MouseButtonEvent release) {
		held = false;
		return false;
	}

	@Override
	public boolean stepBack() {
		if (!host.wide() && pickedRow != null) {
			checks.pick(null);
			show(null);
			return true;
		}
		if (!view.searching()) return false;
		view.search("");
		host.rebuild(false);
		return true;
	}

	@Override
	public void leave() {
		flush();
		controls = null;
	}
}
