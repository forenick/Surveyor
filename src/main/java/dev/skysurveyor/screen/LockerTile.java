package dev.skysurveyor.screen;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.wear.Gem;

final class LockerTile extends BaseUIComponent {
	private static final int SHADE = 0x70101114;
	private static final int NAME_BACK = 0x70000000;
	private static final int EDGE = 0x60000000;
	private static final int HOVERED = 0x90FFFFFF;
	private static final int PICKED = 0xFFFFFFFF;
	private static final int INSIDE = 0x90000000;
	private static final int MARK_ROOM = 3;
	private static final String SOON = "Soon";
	private static final int SOON_TEXT = 0xFFC8C8C8;

	// own = your own name, a nameplate is drawn around it
	record State(boolean owned, boolean worn, boolean picked, Component own, Gem gem) {
	}

	interface Click {
		void on(LockerItem item, boolean doubled);
	}

	private final LockerItem item;
	private final State state;
	private final Font font;
	private final int picture;
	private final String name;
	private final Click click;

	LockerTile(LockerItem item, State state, Font font, int width, int height, int picture, boolean named, Click click) {
		this.item = item;
		this.state = state;
		this.font = font;
		this.picture = picture;
		this.click = click;
		name = named ? ScreenParts.clip(font, item.text(), width - 4) : null;
		sizing(Sizing.fixed(width), Sizing.fixed(height));
		cursorStyle(CursorStyle.HAND);
		id(item.id());
		if (!item.text().equals(name)) tooltip(Component.literal(item.text()));
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		boolean bright = state.owned() || state.picked() || hovered;
		LockerPaint.back(graphics, item.rarity(), !state.owned() && !state.picked(), x, y, width, picture);
		LockerPaint.tile(graphics, font, item, state.own(), state.gem(), x, y, width, picture);
		if (!bright) graphics.fill(x, y, x + width, y + picture, SHADE);
		if (state.worn()) LockerPaint.worn(graphics, x + width - LockerPaint.WORN_WIDE - MARK_ROOM, y + MARK_ROOM);
		else if (item.isSoon()) graphics.text(font, SOON, x + width - font.width(SOON) - MARK_ROOM, y + MARK_ROOM, SOON_TEXT, true);
		else if (!state.owned()) LockerPaint.lock(graphics, x + width - LockerPaint.LOCK_WIDE - MARK_ROOM, y + MARK_ROOM);
		int line = LockerPaint.colour(item.rarity());
		if (!bright) line = 0x60000000 | line & 0xFFFFFF;
		if (name == null) {
			graphics.fill(x, y + picture, x + width, y + height, line);
		} else {
			graphics.fill(x, y + picture, x + width, y + height, NAME_BACK);
			graphics.fill(x, y + picture, x + width, y + picture + 1, line);
			graphics.text(font, name, x + 3, y + picture + 3, bright ? 0xFFFFFFFF : 0xFFA0A0A0, true);
		}
		int edge = state.picked() ? PICKED : state.worn() ? 0xFF000000 | ScreenLook.onRgb() : hovered ? HOVERED : EDGE;
		graphics.drawRectOutline(x, y, width, height, edge);
		if (state.picked()) graphics.drawRectOutline(x + 1, y + 1, width - 2, height - 2, INSIDE);
	}

	@Override
	public boolean onMouseDown(MouseButtonEvent event, boolean doubled) {
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.onMouseDown(event, doubled);
		Guard.run("locker pick", () -> click.on(item, doubled));
		return true;
	}
}
