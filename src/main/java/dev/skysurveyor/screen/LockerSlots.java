package dev.skysurveyor.screen;

import java.util.List;
import java.util.function.Consumer;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.locker.Locker;
import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.locker.Place;
import dev.skysurveyor.settings.Settings;

// the column on the left: every place with what the player in the preview has there
final class LockerSlots {
	private static final int PAD = 2;
	private static final int TEXT_GAP = 6;
	private static final int EMPTY = 0x50000000;
	private static final int EMPTY_EDGE = 0x24FFFFFF;
	private static final int OPEN = 0x24FFFFFF;

	private LockerSlots() {
	}

	static FlowLayout of(Locker locker, Settings settings, LockerSizes sizes, Font font, Component own, Consumer<Place> open) {
		FlowLayout column = UIContainers.verticalFlow(Sizing.fixed(sizes.slots()), Sizing.content());
		column.gap(LockerSizes.GAP);
		for (Place place : Place.values()) {
			Row row = new Row(place, locker, settings, sizes, font, own);
			row.id(place.name());
			ScreenParts.clickable(row, "locker place", () -> open.accept(place));
			column.child(row);
		}
		return column;
	}

	private static final class Row extends BaseUIComponent {
		private final Place place;
		private final LockerItem item;
		private final Settings settings;
		private final Locker locker;
		private final LockerSizes sizes;
		private final Font font;
		private final Component own;
		private final String name;

		Row(Place place, Locker locker, Settings settings, LockerSizes sizes, Font font, Component own) {
			this.place = place;
			this.locker = locker;
			item = locker.shown(place, settings);
			this.settings = settings;
			this.sizes = sizes;
			this.font = font;
			this.own = own;
			String text = item == null ? "None" : item.text();
			name = ScreenParts.clip(font, text, sizes.slots() - sizes.slotPicture() - 2 * PAD - TEXT_GAP);
			sizing(Sizing.fixed(sizes.slots()), Sizing.fixed(sizes.slotPicture() + 2 * PAD));
			cursorStyle(CursorStyle.HAND);
			if (!sizes.names()) tooltip(List.of(Component.literal(place.text), Component.literal("§7" + text)));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			// typing in the search box doesn't build the rows again
			boolean open = !locker.isSearching() && place == locker.place();
			if (open) graphics.fill(x, y, x + width, y + height, OPEN);
			else if (hovered) graphics.fill(x, y, x + width, y + height, HoverFlow.ROW);
			int size = sizes.slotPicture();
			int left = x + PAD;
			int top = y + PAD;
			if (item == null) {
				graphics.fill(left, top, left + size, top + size, EMPTY);
				graphics.drawRectOutline(left, top, size, size, EMPTY_EDGE);
			} else {
				LockerPaint.back(graphics, item.rarity(), false, left, top, size, size);
				LockerPaint.slot(graphics, font, item, own, settings.wear().gem(), left, top, size);
				if (!Locker.isOwned(item, settings)) LockerPaint.lock(graphics, left + size - LockerPaint.LOCK_WIDE - 1, top + 1);
			}
			if (!sizes.names()) return;
			int text = left + size + TEXT_GAP;
			int middle = y + height / 2;
			graphics.text(font, (open ? ScreenLook.on() : "§7") + place.text, text, middle - font.lineHeight, 0xFFFFFFFF, true);
			graphics.text(font, (item == null ? "§8" : "§f") + name, text, middle + 1, 0xFFFFFFFF, true);
		}
	}
}
