package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Size;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import static dev.skysurveyor.screen.ScreenParts.clip;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.wrap;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

// draws a page's Answer: a panel on the right, or a strip on top when the screen is narrow
final class AnswerView {
	static final String SCROLL = "answer";
	static final int PAD = 10;
	private static final int STRIP_GAP = 8;
	private static final int CARD_ICON = 32;
	private static final int ICON_GAP = 6;
	private static final int COLUMN_GAP = 14;
	private static final int COLUMN = 150;
	private static final int PANEL_GAP = 7;
	private static final int PANEL_COLUMNS = 3;

	private AnswerView() {
	}

	static FlowLayout cardFrame(Metrics look) {
		FlowLayout card = UIContainers.verticalFlow(Sizing.fixed(look.card()), Sizing.fill(100));
		card.surface(Parts.PANEL);
		card.padding(Insets.of(PAD));
		return card;
	}

	static FlowLayout stripFrame(Metrics look) {
		FlowLayout strip = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.strip()));
		strip.surface(Parts.PANEL);
		strip.padding(Insets.horizontal(look.pad()));
		strip.gap(STRIP_GAP);
		strip.verticalAlignment(VerticalAlignment.CENTER);
		return strip;
	}

	static void card(FlowLayout card, Page page, PageHost host, Metrics look, int height) {
		Answer answer = page.answer();
		int width = look.card() - 2 * PAD;
		FlowLayout top = answer.icon() == null ? Parts.pair(answer.title(), answer.side()) : head(answer, width);
		Component badge = page.titleBadge();
		if (badge != null) top.child(0, new SafeLabel(badge).margins(Insets.right(ListTable.PART_GAP)));
		card.child(top);
		FlowLayout body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		if (!answer.big().isEmpty()) {
			UIComponent big = new BigText(answer.big(), width);
			big.margins(Insets.of(7, 6, 0, 0));
			tip(big, answer.bigTip());
			body.child(big);
		}
		if (!answer.line().isEmpty()) {
			FlowLayout line = Parts.pair(answer.line(), answer.lineSide());
			if (answer.better()) line.child(0, arrow());
			lineTip(line, answer);
			body.child(line);
		}
		page.details(look, width).forEach(body::child);
		foot(card, body, page.buttons(), host, width);
		// the parts have no height before they were laid out once
		card.inflate(Size.of(look.card(), height));
		body.inflate(Size.of(width, height));
		int last = card.children().size() - 1;
		int buttons = last > 1 ? card.children().get(last).fullSize().height() : 0;
		UIComponent foot = page.foot(width, height - 2 * PAD - card.children().getFirst().fullSize().height() - body.fullSize().height() - buttons - PAD);
		if (foot == null) return;
		foot.margins(Insets.top(PAD));
		card.child(2, foot);
	}

	private static FlowLayout head(Answer answer, int width) {
		FlowLayout head = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		head.gap(ICON_GAP);
		head.verticalAlignment(VerticalAlignment.CENTER);
		head.child(new ItemIcons().sized(answer.icon().id(), answer.icon().name(), CARD_ICON));
		FlowLayout lines = UIContainers.verticalFlow(Sizing.expand(), Sizing.content());
		lines.gap(1);
		int room = width - CARD_ICON - ICON_GAP;
		wrap(Minecraft.getInstance().font, room, "", answer.title()).forEach(line -> lines.child(label(line)));
		if (!answer.side().isEmpty()) lines.child(label(clip(Minecraft.getInstance().font, answer.side(), room)));
		return head.child(lines);
	}

	private static void tip(UIComponent part, List<String> lines) {
		if (!lines.isEmpty()) ScreenParts.tip(part, lines);
	}

	private static void lineTip(FlowLayout line, Answer answer) {
		if (answer.lineShift().isEmpty()) tip(line, answer.lineTip());
		else ScreenParts.withTips(line, new ShiftTip(answer.lineTip(), answer.lineShift()));
	}

	private static UIComponent arrow() {
		UIComponent arrow = new UpArrow();
		arrow.margins(Insets.right(3));
		return arrow;
	}

	static void panel(FlowLayout into, Page.Panel panel, PageHost host, int width) {
		into.child(Parts.pair(panel.title(), panel.side()));
		FlowLayout body;
		if (panel.parts() == null) {
			body = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			panel.body().accept(body);
		} else {
			body = columns(panel.parts(), PANEL_COLUMNS, width);
			body.margins(Insets.top(PANEL_GAP));
		}
		foot(into, body, panel.buttons(), host, width);
	}

	static void columns(FlowLayout into, Page page, PageHost host, Metrics look, int width) {
		foot(into, columns(each -> page.details(look, each), page.detailColumns(), width), page.buttons(), host, width);
	}

	private static FlowLayout columns(IntFunction<List<FlowLayout>> parts, int most, int width) {
		int count = Math.clamp((width + COLUMN_GAP) / (COLUMN + COLUMN_GAP), 1, most);
		int each = (width - COLUMN_GAP * (count - 1)) / count;
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(COLUMN_GAP);
		List<FlowLayout> columns = new ArrayList<>();
		int[] filled = new int[count];
		// a scroll bar takes its room from the last one
		for (int i = 0; i < count; i++) {
			columns.add(UIContainers.verticalFlow(i == count - 1 ? Sizing.expand() : Sizing.fixed(each), Sizing.content()));
			row.child(columns.get(i));
		}
		for (FlowLayout part : parts.apply(each)) {
			int shortest = 0;
			for (int i = 1; i < count; i++) if (filled[i] < filled[shortest]) shortest = i;
			if (filled[shortest] == 0) part.children().getFirst().margins(Insets.bottom(Parts.SECTION_UNDER));
			columns.get(shortest).child(part);
			filled[shortest] += part.children().size();
		}
		return row;
	}

	private static void foot(FlowLayout into, FlowLayout body, List<ButtonComponent> buttons, PageHost host, int width) {
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), body);
		scroll.tag(SCROLL);
		scroll.makeRoomForBar();
		into.child(scroll);
		if (buttons.isEmpty()) return;
		FlowLayout row = Parts.buttons(buttons, width);
		row.margins(Insets.top(PAD));
		into.child(row);
	}

	static void strip(FlowLayout strip, Answer answer, ButtonComponent fold, List<ButtonComponent> buttons, Font font, int width, IntFunction<UIComponent> part) {
		int room = width - 2 * strip.padding().get().left();
		if (fold != null) {
			strip.child(fold);
			room -= fold.horizontalSizing().get().value + STRIP_GAP;
		}
		if (answer == null) return;
		FlowLayout right = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		right.gap(Parts.BUTTON_GAP);
		for (ButtonComponent button : buttons) {
			right.child(button);
			room -= button.horizontalSizing().get().value + Parts.BUTTON_GAP;
		}
		if (answer.icon() != null) {
			strip.child(new ItemIcons().sized(answer.icon().id(), answer.icon().name(), ItemSprite.SIZE));
			room -= ItemSprite.SIZE + STRIP_GAP;
		}
		if (!answer.big().isEmpty()) {
			UIComponent big = new BigText(answer.big(), room);
			tip(big, answer.bigTip());
			strip.child(big);
			room -= 2 * font.width(answer.big()) + STRIP_GAP;
		}
		FlowLayout lines = UIContainers.verticalFlow(Sizing.expand(), Sizing.content());
		lines.gap(2);
		int text = Math.max(0, room - STRIP_GAP);
		if (!answer.stripLine().isEmpty()) {
			FlowLayout line = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			if (answer.better()) line.child(arrow());
			line.child(label(clip(font, answer.stripLine(), answer.better() ? text - UpArrow.WIDTH - 3 : text)));
			lineTip(line, answer);
			lines.child(line);
		}
		if (!answer.stripUnder().isEmpty()) lines.child(label(clip(font, answer.stripUnder(), text)));
		strip.child(lines);
		int words = Math.max(font.width(answer.stripLine()) + UpArrow.WIDTH + 3, font.width(answer.stripUnder()));
		UIComponent beside = part.apply(text - words - 2 * STRIP_GAP);
		if (beside != null) strip.child(beside);
		strip.child(right);
	}

	static Page.Panel help(String title, List<Page.Help> parts, List<ButtonComponent> more, Runnable close) {
		List<ButtonComponent> buttons = new ArrayList<>(more);
		buttons.add(Parts.button("Done", close));
		return new Page.Panel("§f" + title, "", body -> {
			for (Page.Help part : parts) {
				body.child(Parts.section(part.title()));
				body.child(wrapped("§f" + part.text()));
			}
		}, buttons);
	}
}
