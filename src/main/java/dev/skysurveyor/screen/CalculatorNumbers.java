package dev.skysurveyor.screen;

import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.calc.YourNumbers;
import dev.skysurveyor.calc.YourNumbers.Num;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// Your numbers on the Calculator page. GuideNumbers knows what a number says, this is where it stands
final class CalculatorNumbers {
	private static final int ROW = 16;
	private static final int MARK = 12;
	private static final int BUTTON_GAP = 5;
	private static final int BUTTON_PAD = 10;
	private static final String RESET = "Reset";

	private final GuideBoxes boxes;
	private final YourNumbers yours;
	private final GuideNumbers numbers;
	private final Metrics look;
	private final Font font = Minecraft.getInstance().font;
	private final int name;
	private final int value;
	private final int gap;
	private final int from;

	CalculatorNumbers(PageHost host, GuideBoxes boxes, YourNumbers yours, Metrics look, int room) {
		this.boxes = boxes;
		this.yours = yours;
		this.look = look;
		numbers = new GuideNumbers(host, boxes, yours, room);
		int widest = 0;
		int box = GuideBoxes.usual();
		for (NumberId id : NumberId.values()) {
			if (!GuideNumbers.onPage(id, yours)) continue;
			widest = Math.max(widest, font.width(id.displayName()));
			box = Math.max(box, GuideBoxes.least(id.format(yours.num(id).value())));
		}
		name = widest + 2 * look.cellPad();
		value = box;
		gap = Math.max(MARK, 2 * look.cellPad());
		from = room - name - value - gap - look.cellPad();
	}

	FlowLayout titles() {
		FlowLayout titles = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(look.heading()));
		titles.verticalAlignment(VerticalAlignment.CENTER);
		titles.surface(Parts.HEADING);
		titles.child(name("§7Number"));
		FlowLayout title = UIContainers.horizontalFlow(Sizing.fixed(value), Sizing.content());
		title.horizontalAlignment(HorizontalAlignment.RIGHT);
		title.child(label("§7Value"));
		tip(title, List.of("§fValue", "§7Click one to type your own"));
		titles.child(title);
		LabelComponent source = label("§7From");
		source.margins(Insets.left(gap));
		titles.child(source);
		return titles;
	}

	private LabelComponent name(String text) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(name - look.cellPad()));
		label.margins(Insets.left(look.cellPad()));
		return label;
	}

	void rows(FlowLayout into) {
		for (NumberId.Segment segment : NumberId.Segment.values()) {
			FlowLayout title = Parts.section(segment.displayName());
			title.margins(Insets.of(into.children().isEmpty() ? 4 : 7, 2, 0, 0));
			into.child(title);
			for (NumberId id : NumberId.values()) {
				if (id.segment() == segment && GuideNumbers.onPage(id, yours)) into.child(row(id));
			}
		}
	}

	private FlowLayout row(NumberId id) {
		Num num = yours.num(id);
		GuideBoxes.Spot spot = numbers.spot(id);
		List<String> tip = numbers.tipOf(id, num);
		FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW), HoverFlow.ROW);
		row.surface(Parts.ROW);
		row.cursorStyle(CursorStyle.NONE);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.child(name(id.displayName()));
		FlowLayout mark = UIContainers.horizontalFlow(Sizing.fixed(gap), Sizing.content());
		mark.padding(Insets.left(2));
		if (yours.open(id) != null && !boxes.unread(spot)) mark.child(label("§7?"));
		row.child(mark);
		ButtonComponent list = numbers.button(id);
		ButtonComponent reset = boxes.undoes(spot, num) ? PackButton.sized(RESET, BUTTON_PAD, GuideBoxes.HEIGHT, b -> boxes.undo(spot, num)) : null;
		String words = numbers.words(id, num, boxes.unread(spot), from - width(list) - width(reset));
		if (!words.isEmpty()) {
			LabelComponent source = label(words);
			source.margins(Insets.right(BUTTON_GAP));
			row.child(source);
		}
		tip(row, boxes.tip(spot, tip));
		row.child(1, boxes.filled(spot, id.format(num.value()), num, value, false, tip));
		if (list != null) {
			list.margins(Insets.right(BUTTON_GAP));
			row.child(3, list);
		}
		if (reset != null) row.child(reset);
		boxes.undo(row, spot, num);
		return row;
	}

	private static int width(ButtonComponent button) {
		return button == null ? 0 : button.horizontalSizing().get().value + BUTTON_GAP;
	}
}
