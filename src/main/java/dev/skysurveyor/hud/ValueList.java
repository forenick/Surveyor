package dev.skysurveyor.hud;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.hud.EditorParts.Chip;
import dev.skysurveyor.hud.EditorParts.HoverRow;
import dev.skysurveyor.screen.Metrics;
import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.hud.EditorParts.CHOICE;
import static dev.skysurveyor.hud.EditorParts.COLOR_NAMES;
import static dev.skysurveyor.hud.EditorParts.MENU_SWATCH;
import static dev.skysurveyor.hud.EditorParts.RANGE_TEXT;
import static dev.skysurveyor.screen.ScreenParts.label;

final class ValueList {
	private static final int FORMAT_TEXT = 0x808080;
	private static final Identifier SEARCH_ICON = EditorParts.icon("search_icon");
	private static final int FORMAT_OFF = 0x333333;
	private static final int GAP = 3;

	private final EditorPanel host;
	private final AdvancedPage page;
	private FlowLayout panel;
	private FlowLayout content;
	private FlowLayout mineGroup;
	private String mineSource;
	private final List<Chip> formatChips = new ArrayList<>();
	private final List<UIComponent> tipped = new ArrayList<>();
	private boolean formatsOff;

	ValueList(EditorPanel host, AdvancedPage page) {
		this.host = host;
		this.page = page;
	}

	boolean contains(double x, double y) {
		return panel != null && panel.isInBoundingBox(x, y);
	}

	void build() {
		int w = host.listWidth();
		int inner = w - 8;
		panel = UIContainers.verticalFlow(Sizing.fixed(w),
				Sizing.fixed(host.screen().height - 2 * Metrics.of(host.screen().width, host.screen().height).margin()));
		panel.surface(Parts.PANEL_ON_HUD);
		panel.padding(Insets.of(4));
		panel.gap(2);
		// or a click on a heading or a gap goes to the box under the panel
		panel.mouseDown().subscribe((click, doubled) -> true);
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.child(label("§fValues"));
		panel.child(head);

		FlowLayout keys = UIContainers.ltrTextFlow(Sizing.fill(100), Sizing.content());
		keys.gap(1);
		for (String k : new String[] {">", ">=", "<", "<=", "=", "!="}) keys.child(key(k, " " + k + " ", "Compare, for colour rules"));
		for (String k : new String[] {"+", "-", "*", "/"}) keys.child(key(k, " " + k + " ", "Maths, inside { }"));
		keys.child(key("(", "(", "Maths, inside { }"));
		keys.child(key(")", ")", "Maths, inside { }"));
		panel.child(keys);

		FlowLayout swatches = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		swatches.gap(1);
		int size = Math.min(MENU_SWATCH, (inner - 15) / 16);
		for (int i = 0; i < 16; i++) {
			String code = String.valueOf(HudColor.CODES.charAt(i));
			FlowLayout swatch = UIContainers.horizontalFlow(Sizing.fixed(size), Sizing.fixed(size));
			swatch.surface(Surface.flat(0xFF000000 | HudColor.RGB[i]).and(Surface.outline(0xFF000000)));
			swatch.cursorStyle(CursorStyle.HAND);
			host.tip(swatch, COLOR_NAMES[i] + " (&" + code + ")");
			swatch.mouseDown().subscribe((click, doubled) -> {
				page.typeRaw("&" + code);
				return true;
			});
			swatches.child(swatch);
		}
		panel.child(swatches);

		FlowLayout styles = UIContainers.ltrTextFlow(Sizing.fill(100), Sizing.content());
		styles.gap(1);
		String[][] codes = {{"&l", "Bold"}, {"&o", "Italic"}, {"&n", "Underline"}, {"&m", "Strikethrough"},
				{"&r", "Box label colour"}, {"&v", "Box value colour"}};
		for (String[] code : codes) styles.child(key(code[0], code[0], code[1] + ", until the next colour"));
		panel.child(styles);

		TextBoxComponent search = host.textField(host.listSearch(), 32, typed -> {
			host.listSearch(typed);
			fill();
		});
		search.verticalSizing(Sizing.fixed(CHOICE));
		search.setHint(Component.literal("Search"));
		host.tip(search, "Search values by name");
		FlowLayout searchRow = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		searchRow.gap(3);
		searchRow.verticalAlignment(VerticalAlignment.CENTER);
		searchRow.child(UIComponents.texture(SEARCH_ICON, 0, 0, 8, 8, 8, 8));
		searchRow.child(search);
		panel.child(searchRow);

		content = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		content.padding(Insets.right(3));
		ScrollContainer<FlowLayout> scroll = UIContainers.verticalScroll(Sizing.fill(100), Sizing.expand(), content);
		scroll.scrollbar(ScrollContainer.Scrollbar.flat(Color.ofArgb(0x80FFFFFF)));
		scroll.scrollbarThiccness(2);
		panel.child(scroll);
		fill();
		host.screen().root().child(panel);
	}

	private Chip key(String text, String typed, String tooltip) {
		Chip key = new Chip(text, 0xFFFFFF, () -> page.typeRaw(typed));
		key.surface(Surface.flat(0xFF3A3A3A).and(Surface.outline(0xFF000000)));
		key.padding(Insets.of(1, 1, 3, 3));
		host.tip(key, tooltip);
		return key;
	}

	private int inner() {
		return host.listWidth() - 8 - 3;
	}

	private String now(HudValue value, HudValue.Range range, String target) {
		return QuickValues.now(value, range, target, host.data(), true);
	}

	private void tip(UIComponent c, String text) {
		host.tip(c, text);
		tipped.add(c);
	}

	private void fill() {
		if (content == null) return;
		// removed rows keep their bounds, so without this their tips would still show
		tipped.forEach(host::untip);
		tipped.clear();
		if (mineGroup != null) mineGroup.children().forEach(host::untip);
		content.clearChildren();
		formatChips.clear();
		mineGroup = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		mineSource = null;
		content.child(mineGroup);
		int inner = inner();
		for (HudValue.Group group : HudValue.Group.values()) {
			List<HudValue> shown = ValueListing.tags(group, host.listSearch());
			if (shown.isEmpty()) continue;
			content.child(Parts.section(group.displayName()));
			for (HudValue value : shown) {
				HoverRow row = new HoverRow();
				QuickValues.row(row, host.font(), "§f{" + value.tag() + "}", "§7" + now(value, value.defaultRange(), null), inner);
				tip(row, QuickValues.tip(value, "{" + value.tag() + "}", false));
				row.mouseDown().subscribe((click, doubled) -> {
					page.typeValue(value.tag());
					return true;
				});
				content.child(row);
				if (!value.targets().isEmpty()) {
					FlowLayout options = optionRow();
					for (String target : value.targets()) {
						Chip chip = new Chip(":" + target, RANGE_TEXT, () -> page.typeOption(value, target));
						tip(chip, "{" + value.tag() + ":" + target + "}: " + value.targetName(target) + ". Now "
								+ now(value, value.defaultRange(), target));
						options.child(chip);
					}
					content.child(options);
				}
				if (value.ranges().size() > 1) {
					FlowLayout options = optionRow();
					for (HudValue.Range range : value.ranges()) {
						Chip chip = new Chip(":" + range.tagName(), RANGE_TEXT, () -> page.typeOption(value, range.tagName()));
						tip(chip, "{" + value.tag() + ":" + range.tagName() + "}: " + range.description()
								+ ". Now " + now(value, range, null));
						options.child(chip);
					}
					content.child(options);
				}
				List<String> formats = HudFormat.names(value.kind());
				if (value.hasFormatChoice() && !formats.isEmpty()) {
					FlowLayout options = optionRow();
					for (int i = 0; i < formats.size(); i++) {
						String format = formats.get(i);
						Chip chip = new Chip(":" + format, FORMAT_TEXT, () -> {
							if (!host.typingRules()) page.typeOption(value, format);
						});
						tip(chip, "{" + value.tag() + ":" + format + "} shows as "
								+ HudFormat.example(value.kind(), i, HudBoxText.suffix(value, value.defaultRange()))
								+ ". Formats don't matter in rules.");
						formatChips.add(chip);
						options.child(chip);
					}
					content.child(options);
				}
			}
		}
		formatsOff = false;
	}

	private static FlowLayout optionRow() {
		FlowLayout row = UIContainers.ltrTextFlow(Sizing.fill(100), Sizing.content());
		row.margins(Insets.of(0, 1, 6, 0));
		row.gap(3);
		return row;
	}

	void refresh(boolean typingRules, String text) {
		if (formatsOff != typingRules) {
			formatsOff = typingRules;
			for (Chip chip : formatChips) chip.color(typingRules ? FORMAT_OFF : FORMAT_TEXT);
		}
		if (mineGroup != null && !text.equals(mineSource)) fillMine(text);
	}

	private void fillMine(String text) {
		mineSource = text;
		mineGroup.children().forEach(host::untip);
		mineGroup.clearChildren();
		List<String> tags = HudBoxText.numberTags(text);
		if (tags.isEmpty()) return;
		mineGroup.child(Parts.section("In this line"));
		int inner = inner();
		for (String tag : tags) {
			HoverRow row = new HoverRow();
			row.child(label(host.clip("§f{" + tag + "}", inner)));
			host.tip(row, "Click to type it, for example to start a rule for it");
			row.mouseDown().subscribe((click, doubled) -> {
				page.typeValue(tag);
				return true;
			});
			mineGroup.child(row);
		}
	}

	void fit(UIComponent beside, int margin) {
		int right = beside.x() + beside.width() + GAP;
		int x = right + panel.width() <= host.screen().width ? right : Math.max(0, beside.x() - GAP - panel.width());
		if (x != panel.x() || margin != panel.y()) panel.positioning(Positioning.absolute(x, margin));
	}

	void remove() {
		host.screen().dropFocusIn(panel);
		host.screen().root().removeChild(panel);
	}
}
