package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

// corpse loot in slots, the gems of every tier together in one, counted in Fine
final class LootSlots {
	private static final int SLOT = 18;
	private static final Surface BOX = Surface.flat(0x50000000).and(Surface.outline(0x30FFFFFF));
	private final ItemIcons icons;
	private final List<StackLayout> slots = new ArrayList<>();

	LootSlots(ItemIcons icons, LootSummary loot) {
		this.icons = icons;
		if (loot.gems() != null) {
			List<Component> tip = new ArrayList<>();
			tip.add(Component.literal("§fGemstones §7" + Format.decimal(loot.gems().fine()) + " Fine"));
			for (ItemCount part : loot.gems().parts()) tip.add(name(part));
			slots.add(slot(loot.gems().parts().getFirst().item(), Math.max(1, Math.round(loot.gems().fine())), tip));
		}
		for (ItemCount item : loot.items()) slots.add(slot(item.item(), item.count(), List.of(name(item))));
	}

	static boolean any(LootSummary loot) {
		return loot.gems() != null || !loot.items().isEmpty();
	}

	static FlowLayout part(ItemIcons icons, LootSummary loot, int width, LabelComponent side) {
		return Parts.part(Parts.section("Corpse loot", side), new LootSlots(icons, loot).build(width));
	}

	private static Component name(ItemCount item) {
		return Component.literal(ItemNames.current().styled(item.item(), Format.number(item.count())));
	}

	FlowLayout build(int width) {
		int across = Math.max(1, (width - KeptScroll.GUTTER - 1) / SLOT);
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		for (int i = 0; i < slots.size(); i += across) {
			FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			row.children(slots.subList(i, Math.min(slots.size(), i + across)));
			out.child(row);
		}
		return out;
	}

	// one row for the strip, what doesn't fit is a number
	FlowLayout row(int room) {
		int across = room / SLOT;
		FlowLayout row = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		if (across >= slots.size()) return row.children(slots);
		if (across < 2) return row;
		row.children(slots.subList(0, across - 1));
		StackLayout more = UIContainers.stack(Sizing.fixed(SLOT), Sizing.fixed(SLOT));
		more.surface(BOX);
		more.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
		more.child(label("§f+" + (slots.size() - across + 1)));
		return row.child(more);
	}

	private StackLayout slot(String name, long count, List<Component> tip) {
		StackLayout slot = UIContainers.stack(Sizing.fixed(SLOT), Sizing.fixed(SLOT));
		slot.surface(BOX);
		slot.alignment(HorizontalAlignment.RIGHT, VerticalAlignment.BOTTOM);
		UIComponent item = UIComponents.item(icons.stack(name));
		item.positioning(Positioning.absolute(1, 1));
		item.tooltip(tip);
		slot.child(item);
		if (count > 1) {
			LabelComponent amount = label("§f" + (count < 1000 ? Format.number(count) : Coins.whole(count)));
			amount.tooltip(tip);
			slot.child(amount);
		}
		slot.tooltip(tip);
		return slot;
	}
}
