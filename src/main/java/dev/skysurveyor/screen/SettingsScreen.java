package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.debug.Checks;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.Setting.Choice;
import dev.skysurveyor.settings.Setting.Option;
import dev.skysurveyor.settings.SettingText;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.settings.SettingsList.Category;
import dev.skysurveyor.settings.SettingsList.Preview;
import dev.skysurveyor.settings.SettingsList.Section;
import dev.skysurveyor.sound.AlertSound;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

public final class SettingsScreen extends OwoScreen implements SettingsHost {
	private static final int ROW_FILL = 0x0CFFFFFF;
	private static final int ROW_HOVER = 0x18FFFFFF;
	private static final Surface SIDE_HOVER = Surface.flat(0x18FFFFFF);
	private static final Surface SIDE_SELECTED = Surface.flat(0x26FFFFFF);
	private static final int PADDING = 8;
	private static final int GAP = 4;
	private static final int BAR_PADDING = 4;
	private static final int BAR_GAP = 4;
	private static final int SIDE_PADDING = 3;
	private static final int MAIN_PADDING = 7;
	private static final int SCROLLBAR = 3;
	private static final int HELP_PADDING = 7;
	private static final int BUTTON = 16;
	private static final int ROW_TOP = 3;
	private static final int ROW_LEFT = 6;
	private static final int ROW_RIGHT = 5;
	private static final int ROW_GAP = 6;
	private static final int INDENT = 10;
	private static final int SWATCH = 12;
	private static final int SLIDER = 90;
	private static final int PICKER_WIDTH = 150;
	private static final int MIN_TEXT = 140;
	private static final int STACK_WIDTH = 480;
	private static final int PANE_WIDTH = 640;
	private static final int TIP_WIDTH = 200;
	private static final String EDIT = "Edit";
	private static final int EDIT_PAD = 12;
	private static final Identifier SEARCH_ICON = icon("search_icon");
	private static final Identifier RESET_ICON = icon("reset_icon");
	private static final Identifier RESET_ALL_ICON = icon("reset_red_icon");
	private static final Identifier SPEAKER_ICON = icon("speaker_icon");
	private static final Identifier SPEAKER_OFF_ICON = icon("speaker_off_icon");

	private final Screen parent;
	private Settings settings = Surveyor.SETTINGS.get();
	private String query = "";
	private String category = SettingsList.MONEY;
	private FlowLayout root;
	private FlowLayout side;
	private FlowLayout body;
	private FlowLayout main;
	private KeptScroll mainScroll;
	private FlowLayout help;
	private KeptScroll helpScroll;
	private TextBoxComponent search;
	private IconButton resetAll;
	private static final int OPTION_INDENT = 6;
	private static final int OPTION_RULE = 0xFF555555;
	private boolean resetArmed;
	private final Dropdown.Open dropdown = new Dropdown.Open();
	private boolean infoOpen;
	private boolean codesOpen;
	private final Map<UIComponent, List<FormattedCharSequence>> listTips = new IdentityHashMap<>();
	private PriceAges ages;
	private LabelComponent saveNote;
	private String saveText;
	private final List<Row> rows = new ArrayList<>();
	private final AlertTitles titles = new AlertTitles(this);
	private FlowLayout previewBox;
	private Object helpFor;
	private final Map<Setting, Row> built = new IdentityHashMap<>(); // rows are kept until a resize, a category or search only puts them back
	private List<Setting> shown = List.of();
	private final List<TextBoxComponent> homeFields = new ArrayList<>();
	private final Map<UIComponent, List<FormattedCharSequence>> tips = new IdentityHashMap<>();
	private String sideKey;
	private Row hovered;
	private Setting hot;
	private final Map<UIComponent, Checks.Check> checkRows = new LinkedHashMap<>();
	private Checks.Check hotCheck;
	private boolean checksOpen;
	private List<Checks.Check> shownChecks = List.of();
	private List<Checks.Check> checks;
	private int checksAt;
	private int ticks;

	public SettingsScreen(Screen parent) {
		super(Component.literal("Surveyor Settings"));
		this.parent = parent;
		Surveyor.MONEY.refresh();
	}

	private static Identifier icon(String name) {
		return Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/" + name + ".png");
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	protected void onRemoved() {
		flushTyped();
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		dropdown.attach(root, width, height);
		root.surface(Surface.VANILLA_TRANSLUCENT);
		root.padding(Insets.of(PADDING));
		// no gap on the root: owo counts overlays in it too and the page jumps, so the parts have margins
		rebuild();
	}

	@Override
	protected void refill(boolean resized) {
		if (resized) rebuild();
	}

	@Override
	protected void onTick() {
		String typed = search.getValue();
		if (!typed.equals(query)) {
			query = typed;
			hot = null;
			hotCheck = null;
			fillBody();
		}
		for (Row row : List.copyOf(rows)) row.poll();
		titles.poll();
		Settings now = Surveyor.SETTINGS.get();
		if (!now.equals(settings)) {
			settings = now;
			changed();
		}
		if (++ticks % 10 == 0) updatePrices();
		if (ticks % 40 == 0 && !searching() && category.equals(SettingsList.DEV) && dropdown.key() == null
				&& !statuses(checksNow()).equals(statuses(shownChecks))) {
			fillBody();
		}
		updateSaveNote();
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		homeFields.forEach(ScreenParts::rehome);
		homeFields.clear();
		trackHover(mouseX, mouseY);
		super.onDraw(graphics, mouseX, mouseY, delta);
		drawTip(graphics, mouseX, mouseY);
	}

	private void rebuild() {
		flushTyped();
		built.clear();
		rows.clear();
		hot = null;
		hotCheck = null;
		hovered = null;
		sideKey = null;
		dropdown.close();
		root.clearChildren();
		root.child(topBar());
		body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		body.gap(GAP);
		body.margins(Insets.vertical(GAP));
		side = UIContainers.verticalFlow(Sizing.fixed(sideWidth()), Sizing.fill(100));
		side.surface(ScreenParts.PANEL);
		side.padding(Insets.of(SIDE_PADDING));
		side.gap(1);
		main = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		main.gap(2);
		mainScroll = new KeptScroll(Sizing.expand(), Sizing.fill(100), main);
		mainScroll.surface(ScreenParts.PANEL);
		mainScroll.padding(Insets.of(MAIN_PADDING));
		mainScroll.scrollbarThiccness(SCROLLBAR);
		body.child(side);
		body.child(mainScroll);
		help = null;
		helpScroll = null;
		if (pane()) {
			help = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			help.gap(3);
			helpScroll = new KeptScroll(Sizing.fixed(helpWidth()), Sizing.fill(100), help);
			helpScroll.surface(ScreenParts.PANEL);
			helpScroll.padding(Insets.of(HELP_PADDING - 1, HELP_PADDING, HELP_PADDING, HELP_PADDING));
			body.child(helpScroll);
		}
		root.child(body);
		FlowLayout footer = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		footer.gap(16);
		saveNote = label("");
		saveText = null;
		updateSaveNote();
		footer.child(saveNote);
		root.child(footer);
		fillBody();
	}

	private FlowLayout topBar() {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		bar.surface(ScreenParts.PANEL);
		bar.padding(Insets.of(BAR_PADDING));
		bar.gap(BAR_GAP);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout title = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		title.gap(3);
		title.verticalAlignment(VerticalAlignment.CENTER);
		title.margins(Insets.left(2));
		title.child(ItemSprite.COMMAND_BLOCK.component());
		title.child(label(width <= STACK_WIDTH ? "§fSettings" : "§fSurveyor §7Settings"));
		bar.child(title);
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.content()));
		resetAll = new IconButton(Component.literal("Reset all"), RESET_ALL_ICON, 8, 8, b -> pressResetAll());
		resetAll.height(BUTTON);
		resetAll.margins(Insets.right(6));
		updateResetAll();
		bar.child(resetAll);
		IconButton editHud = IconButton.item(Component.literal("Edit HUD"), ItemSprite.ARMOR_STAND, b -> {
			flushTyped();
			minecraft.gui.setScreen(new EditHudScreen(this, Surveyor.HUD));
		});
		editHud.height(BUTTON);
		editHud.margins(Insets.right(6));
		bar.child(editHud);
		bar.child(UIComponents.texture(SEARCH_ICON, 0, 0, 8, 8, 8, 8));
		String typed = search == null ? "" : search.getValue();
		search = UIComponents.textBox(Sizing.fixed(width <= 480 ? 100 : width <= 640 ? 130 : 160));
		search.verticalSizing(Sizing.fixed(BUTTON));
		search.setMaxLength(64);
		search.text(typed);
		search.setHint(Component.literal("Search settings").setStyle(EditBox.SEARCH_HINT_STYLE));
		homeFields.add(search);
		bar.child(search);
		ButtonComponent back = PackButton.button(Component.literal("Done"), b -> onClose());
		back.horizontalSizing(Sizing.fixed(font.width("Done") + 20));
		back.margins(Insets.left(2));
		bar.child(back);
		return bar;
	}

	private int sideWidth() {
		return width <= 640 ? 112 : 124;
	}

	private boolean pane() {
		return width > PANE_WIDTH;
	}

	private int helpWidth() {
		return Math.clamp(width * 26 / 100, 200, 340);
	}

	private int helpInner() {
		return helpWidth() - 2 * HELP_PADDING - SCROLLBAR;
	}

	private int mainInner() {
		int used = 2 * PADDING + sideWidth() + GAP + 2 * MAIN_PADDING + SCROLLBAR + 2;
		if (pane()) used += helpWidth() + GAP;
		return width - used;
	}

	private boolean searching() {
		return !query.isBlank();
	}

	private void fillBody() {
		flushTyped();
		dropdown.close();
		rows.clear();
		ages = null;
		hovered = null;
		main.clearChildren();
		List<UIComponent> list = new ArrayList<>();
		if (searching()) fillSearch(list);
		else fillCategory(list, category(category));
		main.children(list);
		rows.forEach(Row::place);
		shown = rows.stream().map(r -> r.setting).toList();
		fillSide();
		refreshRows();
		updatePrices();
		fillHelp();
	}

	private static Category category(String id) {
		return SettingsList.CATEGORIES.stream().filter(c -> c.id().equals(id)).findFirst().orElse(SettingsList.CATEGORIES.getFirst());
	}

	private void fillSide() {
		Checks.Status worst = Checks.worst(checksNow());
		StringBuilder key = new StringBuilder(category).append('|').append(query).append('|').append(worst);
		for (Category c : SettingsList.CATEGORIES) {
			if (searching()) key.append('|').append(c.matching(query).settings().size());
		}
		if (key.toString().equals(sideKey)) return;
		sideKey = key.toString();
		side.clearChildren();
		List<UIComponent> entries = new ArrayList<>();
		boolean lined = false;
		for (Category c : SettingsList.CATEGORIES) {
			if (c.apart() && !lined) {
				lined = true;
				entries.add(UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand()));
				FlowLayout line = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
				line.surface(Surface.flat(0x1CFFFFFF));
				line.margins(Insets.of(3, 3, 2, 2));
				entries.add(line);
			}
			int hits = searching() ? c.matching(query).settings().size() : 0;
			boolean on = !searching() && c.id().equals(category);
			FlowLayout row = clickRow(18, on, () -> {
				category = c.id();
				query = "";
				search.setValue("");
				hot = null;
				hotCheck = null;
				fillBody();
				mainScroll.offset(0);
			});
			row.padding(Insets.horizontal(4));
			row.gap(4);
			row.child(ItemSprite.item(c.icon()).component());
			boolean dim = searching() ? hits == 0 : c.apart() && !on;
			String number = searching() && hits > 0 ? "§7" + hits : "";
			int room = sideWidth() - 2 * SIDE_PADDING - 8 - ItemSprite.SIZE - 4 - 4 - (number.isEmpty() ? 0 : 4 + font.width(number));
			row.child(label((on ? "§e" : dim ? "§8" : "§f") + ScreenParts.clip(font, c.name(), room)));
			row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			if (!number.isEmpty()) row.child(label(number));
			if (!searching() && worst != null && c.id().equals(SettingsList.DEV)) row.child(dot(worst));
			entries.add(row);
		}
		side.children(entries);
	}

	private FlowLayout clickRow(int height, boolean selected, Runnable click) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(height));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.surface(selected ? SIDE_SELECTED : Surface.BLANK);
		if (selected) return row;
		row.cursorStyle(CursorStyle.HAND);
		row.mouseEnter().subscribe(() -> row.surface(SIDE_HOVER));
		row.mouseLeave().subscribe(() -> row.surface(Surface.BLANK));
		row.mouseDown().subscribe((event, doubleClick) -> {
			click.run();
			return true;
		});
		return row;
	}

	private void fillSearch(List<UIComponent> list) {
		boolean any = false;
		String typed = query.strip().toLowerCase(Locale.ROOT);
		if (typed.length() >= 3 && "edit hud /sv hud".contains(typed)) {
			list.add(wrapped("§7Edit HUD is the button next to search. /sv hud opens it too."));
			any = true;
		}
		for (Category c : SettingsList.CATEGORIES) {
			Category hits = c.matching(query);
			if (hits.sections().isEmpty()) continue;
			LabelComponent head = label("§e" + c.name());
			head.margins(Insets.of(any ? 10 : 2, 1, 0, 0));
			list.add(head);
			for (Setting setting : hits.settings()) addRow(list, setting, false);
			any = true;
		}
		if (!any) list.add(wrapped("§8No settings match \"" + query.strip() + "\""));
	}

	private void fillCategory(List<UIComponent> list, Category c) {
		if (!pane()) {
			LabelComponent intro = label("§7" + c.description());
			intro.horizontalSizing(Sizing.fixed(mainInner()));
			intro.margins(Insets.bottom(2));
			list.add(intro);
		}
		boolean first = true;
		if (c.id().equals(SettingsList.DEV)) {
			checks(list);
			first = false;
		}
		for (Section section : c.sections()) {
			list.add(sectionHead(section.name(), first));
			first = false;
			for (Setting setting : section.settings()) {
				if (!setting.folded(settings)) addRow(list, setting, setting.isChild());
			}
		}
		if (c.id().equals(SettingsList.MONEY)) prices(list);
	}

	private void checks(List<UIComponent> list) {
		checkRows.clear();
		List<Checks.Check> all = checksNow();
		shownChecks = all;
		long open = all.stream().filter(ch -> ch.status() == Checks.Status.BAD || ch.status() == Checks.Status.WARN).count();
		list.add(sectionHead("Checks" + (open > 0 ? "  §7" + open + " to look at" : ""), true));
		List<Checks.Check> folded = new ArrayList<>();
		for (Checks.Check check : all) {
			if (check.status() == Checks.Status.OK || check.status() == Checks.Status.WAIT) folded.add(check);
			else list.add(checkRow(check, false));
		}
		if (folded.isEmpty()) return;
		if (checksOpen) {
			for (Checks.Check check : folded) list.add(checkRow(check, true));
			list.add(foldRow("§7Show less", false));
		} else {
			String names = String.join(", ", folded.stream().map(Checks.Check::name).toList());
			list.add(foldRow("§f" + Checks.count(folded) + (narrow() ? "" : "  §7" + names), true));
		}
	}

	// owo doesn't wrap tooltips
	private List<String> wrap(List<String> lines) {
		List<String> out = new ArrayList<>();
		for (String line : lines) {
			String colour = line.startsWith("§") && line.length() > 1 ? line.substring(0, 2) : "";
			out.addAll(ScreenParts.wrap(font, TIP_WIDTH, colour, line.substring(colour.length())));
		}
		return out;
	}

	private static List<String> statuses(List<Checks.Check> checks) {
		return checks.stream().map(c -> c.id() + " " + c.status()).toList();
	}

	private List<Checks.Check> checksNow() {
		if (checks == null || checksAt != ticks) {
			checks = Checks.sorted(Surveyor.CHECKS.run());
			checksAt = ticks;
		}
		return checks;
	}

	private boolean narrow() {
		return width <= 480;
	}

	private FlowLayout checkRow(Checks.Check check, boolean thin) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fixed(mainInner()), Sizing.content());
		row.surface(Surface.flat(ROW_FILL));
		row.padding(Insets.of(ROW_TOP, ROW_TOP, ROW_LEFT, ROW_RIGHT));
		row.gap(6);
		row.margins(Insets.top(2));
		row.verticalAlignment(thin ? VerticalAlignment.CENTER : VerticalAlignment.TOP);
		FlowLayout dot = dot(check.status());
		if (!thin) dot.margins(Insets.top(2));
		row.child(dot);
		int textWidth = mainInner() - ROW_LEFT - ROW_RIGHT - 4 - 6;
		FlowLayout text = UIContainers.verticalFlow(Sizing.fixed(textWidth), Sizing.content());
		if (thin) {
			text.child(label(ScreenParts.clip(font, "§f" + check.name() + "  §7" + check.line(), textWidth)));
		} else {
			text.child(label("§f" + check.name()));
			LabelComponent line = label("§7" + check.line());
			line.horizontalSizing(Sizing.fixed(textWidth));
			text.child(line);
			if (check.fix() != null) {
				LabelComponent fix = label("§f" + check.fix());
				fix.horizontalSizing(Sizing.fixed(textWidth));
				text.child(fix);
			}
		}
		row.child(text);
		List<String> tip = new ArrayList<>(List.of("§f" + check.name(), "§7Now: " + check.line()));
		if (check.help() != null) tip.add("§7" + check.help());
		if (check.fix() != null) tip.add("§f" + check.fix());
		if (!pane()) ScreenParts.tip(row, wrap(tip));
		checkRows.put(row, check);
		return row;
	}

	private FlowLayout foldRow(String text, boolean open) {
		FlowLayout row = clickRow(16, false, () -> {
			checksOpen = open;
			fillBody();
		});
		row.horizontalSizing(Sizing.fixed(mainInner()));
		row.padding(Insets.horizontal(ROW_LEFT));
		row.margins(Insets.top(2));
		row.gap(6);
		if (open) row.child(dot(Checks.Status.OK));
		row.child(label(ScreenParts.clip(font, text, mainInner() - ROW_LEFT - ROW_RIGHT - 12)));
		return row;
	}

	private static FlowLayout dot(Checks.Status status) {
		FlowLayout dot = UIContainers.horizontalFlow(Sizing.fixed(4), Sizing.fixed(4));
		dot.surface(Surface.flat(status.dot()));
		return dot;
	}

	private void checkHelp(List<UIComponent> parts, Checks.Check check) {
		parts.add(helpLine("§f" + check.name()));
		if (check.help() != null) parts.add(helpLine("§7" + check.help()));
		if (check.fix() != null) {
			LabelComponent head = helpLine("§fWhat to do");
			head.margins(Insets.top(3));
			parts.add(head);
			parts.add(helpLine("§7" + check.fix()));
		}
		LabelComponent now = helpLine("§8Now: " + check.line());
		now.margins(Insets.top(2));
		parts.add(now);
	}

	private void addRow(List<UIComponent> list, Setting setting, boolean indented) {
		Row row = built.computeIfAbsent(setting, Row::new);
		row.indented = indented;
		list.add(row.box);
		rows.add(row);
	}

	private FlowLayout sectionHead(String name, boolean first) {
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(4);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.margins(Insets.of(first ? 2 : 9, 1, 0, 0));
		head.child(label("§f" + name));
		head.child(UIComponents.box(Sizing.expand(), Sizing.fixed(1)).color(Color.ofArgb(0x1CFFFFFF)).fill(true));
		return head;
	}

	private void prices(List<UIComponent> list) {
		list.add(sectionHead("Prices", false));
		FlowLayout box = UIContainers.verticalFlow(Sizing.fixed(mainInner()), Sizing.content());
		box.surface(Surface.flat(ROW_FILL));
		box.padding(Insets.of(ROW_TOP, ROW_TOP, ROW_LEFT, ROW_RIGHT));
		box.gap(1);
		box.margins(Insets.top(2));
		ages = new PriceAges();
		box.child(ages.row);
		list.add(box);
	}

	private void fillHelp() {
		if (help == null) return;
		titles.save();
		help.clearChildren();
		titles.clear();
		previewBox = null;
		Object now = hot != null ? hot : hotCheck != null ? hotCheck : category;
		if (!Objects.equals(now, helpFor)) {
			infoOpen = false;
			codesOpen = false;
		}
		List<UIComponent> parts = new ArrayList<>();
		if (hot != null) settingHelp(parts, hot);
		else if (hotCheck != null) checkHelp(parts, hotCheck);
		else categoryHelp(parts);
		help.children(parts);
		if (!Objects.equals(now, helpFor)) helpScroll.offset(0);
		helpFor = now;
	}

	private void fillPreview() {
		if (previewBox == null || hot == null) return;
		Preview preview = SettingsList.preview(hot);
		previewBox.clearChildren();
		if (preview != null) previewBox.children(SettingsPreviews.of(preview, settings, font, helpInner(), hot.name()));
	}

	private void categoryHelp(List<UIComponent> parts) {
		Category c = category(category);
		parts.add(helpLine(searching() ? "§fSearch" : "§f" + c.name()));
		if (!searching()) parts.add(helpLine("§7" + c.description()));
	}

	private void settingHelp(List<UIComponent> parts, Setting setting) {
		String info = SettingsList.info(setting);
		parts.add(headWithInfo("§f" + setting.name(), info != null));
		parts.add(helpLine("§7" + setting.description()));
		if (info != null && infoOpen) parts.add(helpLine("§7" + info));
		if (setting instanceof Action action && SettingsList.PER_ITEM.equals(action.id())) parts.addAll(SettingLinks.perItem(settings.money(), font, helpInner()));
		if (setting instanceof Choice<?> choice) options(parts, choice);
		String unused = setting.unused(settings);
		if (unused != null) parts.add(helpLine("§8" + unused + "."));
		Preview preview = SettingsList.preview(setting);
		if (preview != null) {
			previewBox = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			previewBox.gap(3);
			previewBox.children(SettingsPreviews.of(preview, settings, font, helpInner(), setting.name()));
			parts.add(previewBox);
		}
		List<AlertText> texts = AlertText.of(setting.name());
		if (!texts.isEmpty()) titleEditor(parts, texts);
	}

	private void titleEditor(List<UIComponent> parts, List<AlertText> texts) {
		FlowLayout head = headWithInfo("§fTitle text", true, codesOpen, open -> codesOpen = open);
		head.margins(Insets.top(8));
		parts.add(head);
		if (codesOpen) parts.add(helpLine(AlertTitles.help(texts)));
		for (AlertText text : texts) {
			for (boolean line : new boolean[]{false, true}) {
				parts.add(helpLine(AlertTitles.name(text, line)));
				TextBoxComponent box = titles.box(text, line, helpInner());
				homeFields.add(box);
				parts.add(box);
			}
		}
		if (titles.changed(texts)) {
			LabelComponent reset = helpLine("§eReset text");
			reset.cursorStyle(CursorStyle.HAND);
			reset.mouseDown().subscribe((event, doubleClick) -> {
				titles.reset(texts);
				fillHelp();
				return true;
			});
			parts.add(reset);
		}
	}

	private <T> void options(List<UIComponent> parts, Choice<T> choice) {
		T value = choice.get().apply(settings);
		FlowLayout group = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
		group.margins(Insets.of(5, 1, 1, 0));
		group.padding(Insets.left(OPTION_INDENT));
		group.gap(3);
		group.surface((graphics, c) -> graphics.fill(c.x(), c.y(), c.x() + 1, c.y() + c.height(), OPTION_RULE));
		for (Option<T> option : choice.options()) {
			FlowLayout block = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			block.child(helpLine((option.value().equals(value) ? "§e" : "§f") + option.label(), OPTION_INDENT));
			block.child(helpLine("§7" + option.tip(), OPTION_INDENT));
			group.child(block);
		}
		parts.add(group);
	}

	private LabelComponent helpLine(String text) {
		return helpLine(text, 0);
	}

	private FlowLayout headWithInfo(String text, boolean info) {
		return headWithInfo(text, info, infoOpen, open -> infoOpen = open);
	}

	private FlowLayout headWithInfo(String text, boolean info, boolean open, Consumer<Boolean> toggled) {
		FlowLayout head = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		head.gap(4);
		head.verticalAlignment(VerticalAlignment.CENTER);
		LabelComponent name = label(text);
		name.horizontalSizing(Sizing.fixed(Math.min(font.width(text) + 2, helpInner() - Info.SIZE - 4)));
		head.child(name);
		if (info) head.child(Info.icon(open, () -> {
			toggled.accept(!open);
			fillHelp();
		}).holder);
		return head;
	}

	private LabelComponent helpLine(String text, int indent) {
		LabelComponent line = label(text);
		line.horizontalSizing(Sizing.fixed(helpInner() - indent));
		return line;
	}

	private void updateResetAll() {
		boolean any = !SettingsList.allDefault(settings);
		if (!any) resetArmed = false;
		resetAll.active(any);
		resetAll.icon(any ? RESET_ALL_ICON : RESET_ICON);
		String text = !any ? "§8Reset all" : resetArmed ? "§cReally reset all?" : "§cReset all";
		if (!text.equals(resetAll.getMessage().getString())) resetAll.text(Component.literal(text));
		tip(resetAll, resetArmed ? "§fReally reset all?\n§7Click again: every Surveyor setting goes back to its default.\n§7Your journal, HUD, personal bests and game logs stay. This can't be undone"
				: "§fReset every setting to its default. Asks first.");
	}

	private void pressResetAll() {
		flushTyped();
		if (!resetArmed) {
			resetArmed = true;
			updateResetAll();
			return;
		}
		resetArmed = false;
		Surveyor.SETTINGS.change(SettingsList::resetAll);
		updateResetAll();
	}

	@Override
	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		if (resetArmed && !resetAll.isInBoundingBox(click.x(), click.y())) {
			resetArmed = false;
			updateResetAll();
		}
		if (dropdown.click(click.x(), click.y())) return true;
		return super.onClick(click, doubled);
	}

	@Override
	protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
		dropdown.scroll(mouseX, mouseY);
		return super.onScroll(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	protected boolean onKey(KeyEvent key) {
		if (key.isEscape() && dropdown.close()) return true;
		return super.onKey(key);
	}

	private void trackHover(int mouseX, int mouseY) {
		Row over = null;
		if (dropdown.over(mouseX, mouseY)) over = (Row) dropdown.key();
		else if (mainScroll.isInBoundingBox(mouseX, mouseY)) {
			for (Row row : rows) {
				if (row.box.hasParent() && row.box.isInBoundingBox(mouseX, mouseY)) {
					over = row;
					break;
				}
			}
		}
		hovered = over;
		if (help == null || titles.typing()) return;
		Checks.Check check = null;
		if (over == null && mainScroll.isInBoundingBox(mouseX, mouseY)) {
			for (Map.Entry<UIComponent, Checks.Check> row : checkRows.entrySet()) {
				if (row.getKey().hasParent() && row.getKey().isInBoundingBox(mouseX, mouseY)) check = row.getValue();
			}
		}
		if (check != null && check != hotCheck) {
			hotCheck = check;
			hot = null;
			fillHelp();
			return;
		}
		if (check == null && over != null) hotCheck = null;
		Setting want = hot;
		if (over != null) want = over.setting;
		else if (!(mouseX >= mainScroll.x() && mouseY >= body.y() && mouseY < body.y() + body.height())) want = null;
		if (want != hot) {
			hot = want;
			fillHelp();
		}
	}

	private void updatePrices() {
		if (ages != null) ages.update();
	}

	private void updateSaveNote() {
		String text = Surveyor.SETTINGS.saveError() == null ? "" : "§cCouldn't save your settings (config.json). The log says why";
		if (!text.equals(saveText)) saveNote.text(Component.literal(saveText = text));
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
		return dropdown;
	}

	@Override
	public Screen screen() {
		return this;
	}

	@Override
	public int margin() {
		return PADDING;
	}

	@Override
	public void keep(Function<Settings, Settings> change) {
		settings = Surveyor.SETTINGS.change(change);
		updateResetAll();
	}

	@Override
	public boolean apply(Function<Settings, Settings> change) {
		// a click lands before the next tick, so save what was typed first
		flushTyped();
		Settings next = Surveyor.SETTINGS.change(change);
		if (next.equals(settings)) return false;
		settings = next;
		changed();
		return true;
	}

	private void changed() {
		checks = null;
		updateResetAll();
		if (!searching() && !category(category).shown(settings).equals(shown)) {
			fillBody();
			return;
		}
		refreshRows();
		fillSide();
		// filling the pane again would replace the box that's being typed in
		if (titles.typing()) fillPreview();
		else fillHelp();
	}

	private void flushTyped() {
		for (Row row : List.copyOf(rows)) row.flush();
		titles.save();
	}

	private void refreshRows() {
		for (Row row : rows) row.refresh();
	}

	private void tip(UIComponent c, String text) {
		tips.put(c, font.split(Component.literal(text), TIP_WIDTH));
	}

	// removed parts keep their old bounds, so hasParent decides
	private void drawTip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		List<FormattedCharSequence> lines = null;
		if (dropdown.over(mouseX, mouseY)) lines = ScreenParts.pick(listTips, mouseX, mouseY, UIComponent::hasParent);
		else if (resetAll.isInBoundingBox(mouseX, mouseY)) lines = tips.get(resetAll);
		else if (mainScroll.isInBoundingBox(mouseX, mouseY) || helpScroll != null && helpScroll.isInBoundingBox(mouseX, mouseY)) {
			Map<UIComponent, List<FormattedCharSequence>> all = new IdentityHashMap<>(tips);
			for (Row row : rows) all.putAll(row.tips);
			lines = ScreenParts.pick(all, mouseX, mouseY, UIComponent::hasParent);
		}
		if (lines != null) graphics.setTooltipForNextFrame(font, lines, ScreenParts.FIT, mouseX, mouseY, true);
	}

	private int controlWidth(Setting setting) {
		return switch (setting) {
			case Choice<?> choice -> ChoiceList.buttonWidth(font, choice) + (ChoiceList.colours(choice) ? SWATCH + 2 : 0);
			case Setting.Number number when number.slider() -> SLIDER;
			case Setting.Number number -> NumberField.width(font, number) + 3 + font.width(number.unit());
			case Setting.Toggle toggle -> Switch.width(font, true) + (toggle.swatch() == null ? 0 : SWATCH + 4)
					+ (toggle.beside() == null ? 0 : font.width(toggle.beside().name()) + 4 + NumberField.width(font, toggle.beside()) + 4
							+ (toggle.beside().unit().isEmpty() ? 0 : font.width(toggle.beside().unit()) + 6))
					+ (AlertSound.ofSetting(toggle.name()) == null ? 0 : BUTTON + 2)
					+ (toggle.panel() == null ? 0 : font.width(EDIT) + EDIT_PAD + 2)
					+ (toggle.pick() == null ? 0 : ChoiceList.buttonWidth(font, toggle.pick()) + 2);
			case Action action -> font.width(action.button()) + actionPad(action);
		};
	}

	private static int actionPad(Action action) {
		return SettingsList.PER_ITEM.equals(action.id()) ? EDIT_PAD : 20;
	}

	private void run(Action action) {
		flushTyped();
		SettingLinks.run(action, this);
	}

	public void openSounds(String setting) {
		for (Row row : rows) {
			if (row.setting.name().equals(setting) && row.sound != null) row.toggleSounds();
		}
	}

	private final class Row {
		private final Setting setting;
		private final FlowLayout box;
		private final Map<UIComponent, List<FormattedCharSequence>> tips = new IdentityHashMap<>();
		private boolean indented;
		private int indent;
		private final FlowLayout text;
		private final FlowLayout nameRow;
		private final LabelComponent line;
		private String lineText;
		private final FlowLayout extra;
		private final IconButton reset;
		private ButtonComponent dropButton;
		private FlowLayout choiceSwatch;
		private DiscreteSliderComponent slider;
		private Switch toggle;
		private FlowLayout swatch;
		private final SoundPopup sound;
		private IconButton speaker;
		private FlowLayout pickerBox;
		private LabelComponent pickerHex;
		private ColourPick colour;
		private NumberField field;
		private NumberField sideField;

		Row(Setting setting) {
			this.setting = setting;
			AlertSound alert = AlertSound.ofSetting(setting.name());
			sound = alert == null ? null : new SoundPopup(alert, SettingsScreen.this, this);
			int content = mainInner() - ROW_LEFT - ROW_RIGHT - (setting.isChild() ? INDENT : 0);
			// labels measure a pixel wider than font.width
			int controlWidth = controlWidth(setting) + 2;
			boolean beside = width > STACK_WIDTH && content - controlWidth - ROW_GAP >= MIN_TEXT;
			int textWidth = beside ? content - controlWidth - ROW_GAP : content;

			box = beside ? UIContainers.horizontalFlow(Sizing.fixed(mainInner()), Sizing.content())
					: UIContainers.verticalFlow(Sizing.fixed(mainInner()), Sizing.content());
			box.padding(Insets.of(ROW_TOP, ROW_TOP, ROW_LEFT, ROW_RIGHT));
			box.gap(beside ? 0 : 3);
			box.verticalAlignment(VerticalAlignment.CENTER);
			box.surface((graphics, c) -> {
				int left = c.x() + indent;
				graphics.fill(left, c.y(), c.x() + c.width(), c.y() + c.height(), hovered == this || hot == setting ? ROW_HOVER : ROW_FILL);
			});

			text = UIContainers.verticalFlow(Sizing.fixed(textWidth), Sizing.content());
			text.gap(1);
			nameRow = UIContainers.horizontalFlow(Sizing.content(), Sizing.fixed(12));
			nameRow.gap(3);
			nameRow.verticalAlignment(VerticalAlignment.CENTER);
			text.child(nameRow);
			line = label(lineText = "");
			line.horizontalSizing(Sizing.fixed(textWidth));
			text.child(line);
			extra = UIContainers.verticalFlow(Sizing.fixed(textWidth), Sizing.content());
			text.child(extra);
			if (setting instanceof Setting.Toggle t && t.swatch() != null) {
				pickerBox = UIContainers.verticalFlow(Sizing.fixed(textWidth), Sizing.content());
				pickerBox.gap(2);
				text.child(pickerBox);
			}
			box.child(text);
			// content sized, owo clips to a fixed parent and cuts the box's edge
			FlowLayout control = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			control.gap(2);
			control.verticalAlignment(VerticalAlignment.CENTER);
			if (beside) {
				control.horizontalAlignment(HorizontalAlignment.RIGHT);
				control.margins(Insets.left(ROW_GAP));
				box.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			}
			control(control);
			box.child(control);

			reset = new IconButton(Component.empty(), RESET_ICON, 8, 8, b -> apply(setting::reset));
			reset.horizontalSizing(Sizing.fixed(12));
			reset.verticalSizing(Sizing.fixed(12));
			tips.put(reset, split("§fReset to " + setting.defaultText()));
			if (!pane()) tips.put(text, rowTip());
		}

		void place() {
			int next = indented ? INDENT : 0;
			if (next == indent) return;
			indent = next;
			box.padding(Insets.of(ROW_TOP, ROW_TOP, ROW_LEFT + indent, ROW_RIGHT));
		}

		private List<FormattedCharSequence> split(String text) {
			return font.split(Component.literal(text), TIP_WIDTH);
		}

		private List<FormattedCharSequence> rowTip() {
			StringBuilder tip = new StringBuilder("§f" + setting.name() + "\n§7" + setting.description());
			if (setting instanceof Choice<?> choice) {
				tip.append("\n");
				for (Option<?> option : choice.options()) tip.append("\n §f").append(option.label()).append("§7: ").append(option.tip());
			}
			if (!(setting instanceof Action)) tip.append("\n§8Default: ").append(setting.defaultText());
			return split(tip.toString());
		}

		private void control(FlowLayout control) {
			switch (setting) {
				case Choice<?> choice -> {
					dropButton = PackButton.button(Component.literal(""), b -> dropdown.toggle(this, b, () -> dropdownList(b)));
					dropButton.horizontalSizing(Sizing.fixed(ChoiceList.buttonWidth(font, choice)));
					dropButton.verticalSizing(Sizing.fixed(BUTTON));
					if (ChoiceList.colours(choice)) {
						choiceSwatch = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
						choiceSwatch.cursorStyle(CursorStyle.HAND);
						choiceSwatch.margins(Insets.right(2));
						choiceSwatch.mouseDown().subscribe((event, doubleClick) -> {
							dropdown.toggle(this, dropButton, () -> dropdownList(dropButton));
							return true;
						});
						control.child(choiceSwatch);
					}
					control.child(dropButton);
				}
				case Setting.Number number when number.slider() -> {
					slider = UIComponents.discreteSlider(Sizing.fixed(SLIDER), number.min(), number.max());
					slider.verticalSizing(Sizing.fixed(BUTTON));
					slider.snap(true);
					slider.setFromDiscreteValue(number.get().applyAsDouble(settings));
					slider.message(text -> Component.literal(text + number.unit()));
					slider.slideEnd().subscribe(() -> {
						double v = Math.round(slider.discreteValue() / number.step()) * number.step();
						apply(s -> number.set().apply(s, v));
					});
					tips.put(slider, split("§f" + setting.name() + "\n§8Default: " + number.defaultText()));
					control.child(slider);
				}
				case Setting.Number number -> {
					field = new NumberField(number, SettingsScreen.this, NumberField.width(font, number), this::refresh);
					homeFields.add(field.box);
					tips.put(field.box, split("§f" + setting.name() + "\n§8Default: " + number.defaultText()));
					control.child(field.box);
					if (!number.unit().isEmpty()) {
						LabelComponent unit = label("§f" + number.unit());
						unit.margins(Insets.left(1));
						control.child(unit);
					}
				}
				case Setting.Toggle t -> {
					if (t.beside() != null) {
						Setting.Number number = t.beside();
						LabelComponent name = label("§7" + number.name());
						name.margins(Insets.right(2));
						control.child(name);
						sideField = new NumberField(number, SettingsScreen.this, NumberField.width(font, number), this::refresh);
						homeFields.add(sideField.box);
						tips.put(sideField.box, split("§f" + number.name() + "\n§7" + number.description() + "\n§8Default: " + number.defaultText()));
						control.child(sideField.box);
						if (!number.unit().isEmpty()) {
							LabelComponent unit = label("§f" + number.unit());
							unit.margins(Insets.of(0, 0, 1, 5));
							control.child(unit);
						}
					}
					if (t.swatch() != null) {
						colour = new ColourPick(t.swatch(), SettingsScreen.this, this::paintSwatch);
						swatch = UIContainers.horizontalFlow(Sizing.fixed(SWATCH), Sizing.fixed(SWATCH));
						swatch.cursorStyle(CursorStyle.HAND);
						swatch.margins(Insets.right(2));
						swatch.mouseDown().subscribe((event, doubleClick) -> {
							togglePicker();
							return true;
						});
						control.child(swatch);
					}
					if (sound != null) {
						speaker = new IconButton(Component.empty(), SPEAKER_ICON, 8, 8, b -> toggleSounds());
						speaker.horizontalSizing(Sizing.fixed(BUTTON));
						speaker.verticalSizing(Sizing.fixed(BUTTON));
						control.child(speaker);
					}
					if (t.panel() != null) {
						ButtonComponent edit = PackButton.sized(EDIT, EDIT_PAD, b -> {
							flushTyped();
							SettingLinks.open(t.panel(), SettingsScreen.this);
						});
						edit.margins(Insets.right(2));
						control.child(edit);
					}
					if (t.pick() != null) {
						dropButton = PackButton.button(Component.literal(""), b -> dropdown.toggle(this, b, () -> dropdownList(b)));
						dropButton.horizontalSizing(Sizing.fixed(ChoiceList.buttonWidth(font, t.pick())));
						dropButton.verticalSizing(Sizing.fixed(BUTTON));
						dropButton.margins(Insets.right(2));
						tips.put(dropButton, split("§f" + t.pick().name() + "\n§8Default: " + t.pick().defaultText()));
						control.child(dropButton);
					}
					toggle = new Switch(t.get().test(settings), true, on -> apply(s -> t.set().apply(s, on)));
					tips.put(toggle, split("§f" + setting.name() + "\n§8Default: " + (t.get().test(Settings.DEFAULTS) ? "On" : "Off")));
					control.child(toggle);
				}
				case Action action -> control.child(PackButton.sized(action.button(), actionPad(action), b -> run(action)));
			}
		}

		FlowLayout dropdownList(ButtonComponent anchor) {
			Choice<?> choice = setting instanceof Setting.Toggle t ? t.pick() : (Choice<?>) setting;
			listTips.clear();
			return ChoiceList.under(anchor, choice, SettingsScreen.this, font, (item, option) -> {
				if (!pane()) listTips.put(item, split("§f" + option.label() + "\n§7" + option.tip()));
			});
		}

		private void toggleSounds() {
			listTips.clear();
			sound.toggle(speaker);
		}

		private void togglePicker() {
			if (colour.isOpen()) {
				colour.close();
				pickerBox.clearChildren();
				return;
			}
			pickerBox.child(colour.open(Math.min(PICKER_WIDTH, pickerBox.width() > 0 ? pickerBox.width() : PICKER_WIDTH)));
			pickerHex = label("");
			pickerBox.child(pickerHex);
			colour.refresh();
		}

		private void paintSwatch(int rgb) {
			swatch.surface(ColourPick.square(rgb));
			Setting.Swatch of = ((Setting.Toggle) setting).swatch();
			tips.put(swatch, split("§f" + of.name() + " §7" + Format.hex(rgb) + "\n§7Click to pick\n§8Default: "
					+ Format.hex(of.get().applyAsInt(Settings.DEFAULTS))));
			if (pickerHex != null) pickerHex.text(Component.literal("§7" + of.name() + " §f" + Format.hex(rgb)));
		}

		void poll() {
			if (colour != null) colour.poll();
			if (sideField != null) sideField.poll();
			if (field != null) field.poll();
		}

		void flush() {
			if (colour != null) colour.flush();
			if (sideField != null) sideField.flush();
			if (field != null) field.flush();
		}

		void refresh() {
			String unused = setting.unused(settings);
			boolean changed = !setting.isDefault(settings);
			nameRow.clearChildren();
			nameRow.child(label((unused == null ? "§f" : "§8") + setting.name()));
			if (changed) nameRow.child(reset);
			String text = (unused != null ? "§8" : "§7") + setting.line(settings);
			if (!text.equals(lineText)) line.text(Component.literal(lineText = text));
			extra.clearChildren();
			boolean active = unused == null;
			switch (setting) {
				case Choice<?> choice -> {
					refreshChoice(choice);
					dropButton.active(active);
				}
				case Setting.Number number when number.slider() -> {
					slider.active(active);
					double value = number.get().applyAsDouble(settings);
					if (Math.abs(slider.discreteValue() - value) > 1e-9) slider.setFromDiscreteValue(value);
				}
				case Setting.Number number -> {
					String wrong = field.refresh(active);
					if (wrong != null) error(wrong + number.unit());
				}
				case Setting.Toggle t -> {
					toggle.on(t.get().test(settings));
					toggle.active(active);
					if (sideField != null) {
						String wrong = sideField.refresh(active);
						if (wrong != null) error(wrong);
					}
					if (t.pick() != null) {
						refreshChoice(t.pick());
						dropButton.active(active && t.get().test(settings));
					}
					if (speaker != null) {
						boolean silent = sound.silent();
						speaker.icon(silent ? SPEAKER_OFF_ICON : SPEAKER_ICON);
						speaker.active(active && t.get().test(settings));
						tips.put(speaker, split("§fSound: " + sound.name() + (silent ? "" : ", " + settings.sounds().volume(AlertSound.ofSetting(setting.name())) + "%")));
						if (!t.get().test(settings) && dropdown.isOpen(this)) dropdown.close();
					}
					if (colour != null) colour.refresh();
				}
				case Action action -> {
				}
			}
		}

		private void error(String text) {
			LabelComponent error = label(text);
			error.horizontalSizing(Sizing.fill(100));
			extra.child(error);
		}

		private <T> void refreshChoice(Choice<T> choice) {
			T value = choice.get().apply(settings);
			String message = "§f" + SettingText.picked(choice, settings) + Dropdown.ARROW;
			if (!message.equals(dropButton.getMessage().getString())) dropButton.setMessage(Component.literal(message));
			if (choiceSwatch != null) {
				Integer rgb = choice.options().stream().filter(o -> o.value().equals(value)).map(Option::rgb).findFirst().orElse(null);
				choiceSwatch.surface(rgb == null ? Surface.BLANK : ColourPick.square(rgb));
			}
		}
	}
}
