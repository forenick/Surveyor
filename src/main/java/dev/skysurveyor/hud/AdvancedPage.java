package dev.skysurveyor.hud;

import java.util.List;
import java.util.function.Function;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.hud.HudLayout.Line;
import dev.skysurveyor.screen.Parts;

import static dev.skysurveyor.hud.AdvancedText.RULES_HELP;
import static dev.skysurveyor.hud.AdvancedText.RULES_LIMIT;
import static dev.skysurveyor.hud.AdvancedText.TEXT_HINT;
import static dev.skysurveyor.hud.AdvancedText.TEXT_LIMIT;
import static dev.skysurveyor.screen.ScreenParts.label;

final class AdvancedPage {
	private final EditorPanel host;
	private final Box box;
	private final Line line;
	private FreeTextArea textArea;
	private FreeTextArea rulesArea;
	private LabelComponent textHint;
	private String textHintText;
	private FlowLayout ruleHints;
	private List<String> ruleHintLines = List.of();
	private ValueList list;
	private String hintSource;
	private boolean hintNoRoom;
	private String hintRules;
	private HudData hintData;
	private String placeholderSource;
	private HudData placeholderData;
	private String placeholderText;
	private String noRoomFor;

	AdvancedPage(EditorPanel host, Box box, Line line) {
		this.host = host;
		this.box = box;
		this.line = line;
	}

	ValueList list() {
		return list;
	}

	void build(FlowLayout panel) {
		int lineHeight = host.font().lineHeight;
		boolean listOpen = host.listOpen();
		panel.child(Parts.section("Text"));
		String start = line.advancedText(box);
		textArea = new FreeTextArea(Sizing.fill(100), Sizing.fixed(3 * lineHeight + 8), false);
		// a hand-edited text can be longer, a fixed limit would cut it and then save the cut one
		textArea.setCharacterLimit(Math.max(TEXT_LIMIT, start.length()));
		textArea.text(start);
		textArea.margins(Insets.top(2));
		String[] last = {start};
		host.field(textArea::getValue, typed -> {
			if (typed.indexOf('\n') >= 0 || typed.indexOf('\r') >= 0) {
				typed = AdvancedText.oneLine(typed);
				textArea.text(typed);
			}
			if (typed.equals(last[0])) return;
			last[0] = typed;
			line.settle(box);
			line.text = typed;
		});
		panel.child(textArea);
		textHint = label(TEXT_HINT);
		textHint.maxWidth(host.inner());
		textHintText = TEXT_HINT;
		panel.child(textHint);
		FlowLayout buttons = Parts.buttons(List.of(valuesButton(listOpen), resetButton()), host.inner());
		buttons.margins(Insets.vertical(4));
		panel.child(buttons);
		panel.child(LinePage.outside(host, line));
		if (line.hudValue().graph(line.range()) != HudValue.Graph.NONE) panel.child(LinePage.showAs(host, line));

		FlowLayout rulesHead = Parts.section("Colour rules");
		host.tip(rulesHead, RULES_HELP);
		panel.child(rulesHead);
		String rules = String.join("\n", line.advancedRules());
		rulesArea = new FreeTextArea(Sizing.fill(100), Sizing.fixed(4 * lineHeight + 8), true);
		rulesArea.setCharacterLimit(Math.max(RULES_LIMIT, rules.length()));
		rulesArea.text(rules);
		rulesArea.margins(Insets.top(2));
		host.tip(rulesArea, RULES_HELP);
		String[] lastRules = {rules};
		host.field(rulesArea::getValue, typed -> {
			typed = typed.replace("\r", "");
			if (typed.equals(lastRules[0])) return;
			lastRules[0] = typed;
			line.settle(box);
			line.colorRules = AdvancedText.ruleLines(typed);
		});
		panel.child(rulesArea);
		ButtonComponent addRule = Parts.button("+ Rule", this::addRule);
		host.tip(addRule, "A rule for the first number in the text");
		addRule.margins(Insets.top(4));
		panel.child(addRule);
		ruleHints = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		ruleHints.margins(Insets.top(2));
		panel.child(ruleHints);
		if (listOpen) {
			list = new ValueList(host, this);
			list.build();
		}
	}

	private ButtonComponent valuesButton(boolean open) {
		ButtonComponent button = host.choice("Values", open, () -> host.listOpen(!open));
		host.tip(button, "Values, maths and colours to click");
		return button;
	}

	private ButtonComponent resetButton() {
		ButtonComponent button = Parts.button("Reset", () -> {
			line.resetAdvanced(box);
			line.advanced = true;
			host.rebuild();
		});
		host.tip(button, "Back to the Easy look with the ready-made rules");
		return button;
	}

	private HudExpr.Values values() {
		return HudBoxText.values(host.data(), true);
	}

	private void addRule() {
		List<String> tags = HudBoxText.numberTags(textArea.getValue());
		if (tags.isEmpty()) return;
		String now = AdvancedText.typedNumber(tags.getFirst(), values());
		String lead = AdvancedText.ruleLead(rulesArea.getValue(), tags.getFirst());
		line.settle(box);
		line.colorRules = AdvancedText.ruleLines(lead + now + " &c");
		host.typingRules(true);
		host.rebuild();
		AdvancedPage page = host.advancedPage();
		if (page == null) return;
		page.rulesArea.select(lead.length(), lead.length() + now.length());
		host.screen().focus(page.rulesArea);
		host.swallowDrag(true);
	}

	private FreeTextArea typingArea() {
		return host.typingRules() && rulesArea != null ? rulesArea : textArea;
	}

	void typeValue(String tag) {
		typeEdit(area -> HudTyping.type(area.getValue(), area.cursor(), tag));
	}

	void typeOption(HudValue value, String option) {
		typeEdit(area -> HudTyping.option(area.getValue(), area.cursor(), value, option));
	}

	void typeRaw(String text) {
		typeEdit(area -> HudTyping.insert(area.getValue(), area.cursor(), text));
	}

	private void typeEdit(Function<FreeTextArea, HudTyping.Edit> edit) {
		host.menu().close();
		FreeTextArea area = typingArea();
		if (area == null) return;
		HudTyping.Edit typed = edit.apply(area);
		if (typed.text().length() > area.limit()) noRoomFor = area.getValue();
		else area.set(typed.text(), typed.cursor());
		host.screen().focus(area);
		host.swallowDrag(true);
	}

	void refresh(UIComponent focused) {
		if (focused == textArea) host.typingRules(false);
		else if (focused == rulesArea) host.typingRules(true);
		boolean typingRules = host.typingRules();
		String source = textArea.getValue();
		if (list != null) list.refresh(typingRules, source);
		if (noRoomFor != null && !noRoomFor.equals(source) && !noRoomFor.equals(rulesArea.getValue())) noRoomFor = null;
		boolean noRoom = noRoomFor != null;
		boolean textChanged = source != hintSource;
		if (textChanged || noRoom != hintNoRoom) {
			hintSource = source;
			hintNoRoom = noRoom;
			String hint = AdvancedText.hint(HudBoxText.problems(source), noRoom);
			if (!hint.equals(textHintText)) {
				textHintText = hint;
				textHint.text(Component.literal(hint));
			}
		}
		String rulesText = rulesArea.getValue();
		HudData data = host.data();
		if (!textChanged && rulesText == hintRules && data == hintData) return;
		hintRules = rulesText;
		hintData = data;
		List<String> hints = HudRules.hints(AdvancedText.ruleLines(rulesText), source, HudBoxText.values(data, true));
		if (!hints.equals(ruleHintLines)) {
			ruleHintLines = hints;
			ruleHints.clearChildren();
			for (String hint : hints) {
				LabelComponent label = label(hint);
				label.maxWidth(host.inner());
				ruleHints.child(label);
			}
		}
	}

	void drawPlaceholder(GuiGraphicsExtractor graphics, int top, int bottom) {
		if (!rulesArea.getValue().isEmpty()) return;
		int y = rulesArea.y() + 4;
		if (y < top || y + host.font().lineHeight > bottom) return;
		String source = textArea.getValue();
		HudData data = host.data();
		if (source != placeholderSource || data != placeholderData) {
			placeholderSource = source;
			placeholderData = data;
			placeholderText = host.clip("§8Example: " + AdvancedText.example(source, HudBoxText.values(data, true)), rulesArea.width() - 8);
		}
		graphics.text(host.font(), placeholderText, rulesArea.x() + 4, y, 0xFFFFFFFF, false);
	}
}
