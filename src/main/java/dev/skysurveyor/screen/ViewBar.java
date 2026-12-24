package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.journal.StatsRange;

// the one row above a list. a page's views fold into a list when there's no room for their buttons
final class ViewBar {
	private static final int BUTTON_PAD = 12;
	private final Font font;
	private final PageHost host;
	private final List<UIComponent> first = new ArrayList<>();
	private final List<UIComponent> left = new ArrayList<>();
	private final List<UIComponent> right = new ArrayList<>();
	private List<String> views = List.of();
	private int view;
	private IntConsumer pick;

	ViewBar(Font font, PageHost host) {
		this.font = font;
		this.host = host;
	}

	ViewBar views(List<String> names, int on, IntConsumer pick) {
		views = names;
		view = on;
		this.pick = pick;
		return this;
	}

	ViewBar left(UIComponent part) {
		left.add(part);
		return this;
	}

	// left of the views too
	ViewBar first(UIComponent part) {
		first.add(part);
		return this;
	}

	ViewBar right(UIComponent part) {
		right.add(part);
		return this;
	}

	boolean empty() {
		return views.isEmpty() && left.isEmpty() && right.isEmpty();
	}

	FlowLayout build(Metrics look, int width) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(Parts.SQUARE));
		row.gap(Parts.BUTTON_GAP);
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.margins(Insets.of(look.pad(), look.pad() / 2, 0, 0));
		first.forEach(row::child);
		List<ButtonComponent> buttons = new ArrayList<>();
		for (int i = 0; i < views.size(); i++) {
			int at = i;
			buttons.add(Parts.button(views.get(i), i == view, () -> pick.accept(at)));
		}
		if (width(buttons) + width(first) + width(left) + width(right) <= width) buttons.forEach(row::child);
		else if (!views.isEmpty()) row.child(list());
		left.forEach(row::child);
		row.child(Parts.space());
		right.forEach(row::child);
		return row;
	}

	private ButtonComponent list() {
		String on = views.get(view);
		return dropdown(font, host, "views", on, List.of(on), () -> {
			FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			int wide = Dropdown.width(0, font, views);
			for (int i = 0; i < views.size(); i++) {
				int at = i;
				list.child(Dropdown.item(Sizing.fixed(wide), Dropdown.ITEM, Dropdown.itemText(views.get(i), i == view, false), () -> {
					host.dropdown().close();
					pick.accept(at);
				}));
			}
			return new Choices(list, views.size(), wide);
		});
	}

	record Choices(FlowLayout list, int items, int width) {
	}

	static ButtonComponent dropdown(Font font, PageHost host, String key, String text, List<String> labels, Supplier<Choices> choices) {
		PackButton[] self = new PackButton[1];
		self[0] = Parts.button(text + Dropdown.ARROW, () -> {
			Dropdown.Anchor anchor = Dropdown.Anchor.of(self[0]);
			host.dropdown().toggle(key, self[0], () -> {
				Choices open = choices.get();
				return Dropdown.under(open.list(), open.items(), open.width(), anchor, host.screen().height, host.margin());
			});
		});
		self[0].litWhile(() -> host.dropdown().isOpen(key));
		self[0].horizontalSizing(Sizing.fixed(Dropdown.buttonWidth(font, labels, BUTTON_PAD)));
		return self[0];
	}

	// Picked is there while sessions are picked, and picks null
	static ButtonComponent ranges(Font font, PageHost host, StatsRange on, int picked, Consumer<StatsRange> pick) {
		List<StatsRange> ranges = new ArrayList<>(List.of(StatsRange.values()));
		if (picked > 0) ranges.add(null);
		List<String> names = ranges.stream().map(range -> rangeName(range, picked)).toList();
		String shown = rangeName(on, picked);
		return dropdown(font, host, "range", shown, List.of(shown), () -> {
			FlowLayout list = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			int wide = Dropdown.width(0, font, names);
			for (int i = 0; i < names.size(); i++) {
				StatsRange range = ranges.get(i);
				FlowLayout item = Dropdown.item(Sizing.fixed(wide), Dropdown.ITEM, Dropdown.itemText(names.get(i), range == on, false), () -> {
					host.dropdown().close();
					pick.accept(range);
				});
				ScreenParts.tip(item, List.of("§f" + names.get(i), "§7" + (range == null ? "The sessions you picked on Sessions" : range.description())));
				list.child(item);
			}
			return new Choices(list, names.size(), wide);
		});
	}

	static String rangeName(StatsRange range, int picked) {
		return range == null ? "Picked (" + picked + ")" : range.displayName();
	}

	private static int width(List<? extends UIComponent> parts) {
		int wide = 0;
		for (UIComponent part : parts) wide += part.horizontalSizing().get().value + Parts.BUTTON_GAP;
		return wide;
	}
}
