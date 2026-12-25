package dev.skysurveyor.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.cosmetics.LiveCosmetics;
import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Rarity;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.locker.LockerItem;
import dev.skysurveyor.wear.Gem;
import dev.skysurveyor.wear.Wearable;

// what the slots, the tiles and the player of the Locker have in common
final class LockerPaint {
	static final int LOCK_WIDE = 8;
	static final int LOCK_HIGH = 9;
	static final int WORN_WIDE = 10;
	static final int WORN_HIGH = 7;
	private static final Identifier LOCK = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/locked_icon.png");
	private static final Identifier WORN = Identifier.fromNamespaceAndPath("skysurveyor", "textures/gui/worn_icon.png");
	private static final ItemSprite NAME_TAG = ItemSprite.item("name_tag");
	private static final int DARK = 0xFF17181C;
	private static final int DARKER = 0xFF131418;
	private static final int SHADE = 0x70101114;
	private static final int TAG_BACK = 0x40000000;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int LINE = 10;
	private static final int LETTER = 8;
	// where a name starts so the left end of its plate is in a small picture
	private static final int PLATE_START = 12;
	// how far the widest plate sticks out beside the name
	private static final int PLATE_SIDE = 16;

	private LockerPaint() {
	}

	static int colour(Rarity rarity) {
		return rarity == Rarity.COMMON ? 0xFFA8A8A8 : Parts.readable(rarity.colour);
	}

	static void lock(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, LOCK, x, y, 0, 0, LOCK_WIDE, LOCK_HIGH, LOCK_WIDE, LOCK_HIGH);
	}

	static void worn(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, WORN, x, y, 0, 0, WORN_WIDE, WORN_HIGH, WORN_WIDE, WORN_HIGH);
	}

	static void back(GuiGraphicsExtractor graphics, Rarity rarity, boolean dark, int x, int y, int width, int height) {
		int colour = ARGB.opaque(colour(rarity));
		int under = dark ? DARKER : DARK;
		graphics.fillGradient(x, y, x + width, y + height, ARGB.srgbLerp(dark ? 0.05f : 0.08f, under, colour), ARGB.srgbLerp(dark ? 0.22f : 0.28f, under, colour));
	}

	static void shade(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, SHADE);
	}

	// on a tile a plate has your name on it
	static void tile(GuiGraphicsExtractor graphics, Font font, LockerItem item, Component name, Gem gem, int x, int y, int width, int height) {
		int middle = x + width / 2;
		int line = y + (height - LETTER) / 2;
		switch (item.what()) {
			case Wearable w -> Surveyor.WEAR.picture(graphics, w, gem, x, y, width, height, WHITE);
			case Plate p -> tag(graphics, font, name, new Look(Title.NONE, p), middle, line, Math.min(1, (float) width / (font.width(name) + 2 * PLATE_SIDE)));
			case Title t -> {
				Component text = Component.literal("§6" + ScreenParts.clip(font, t.text, width - 4));
				graphics.text(font, text, middle - font.width(text) / 2, line, WHITE, true);
			}
			default -> throw new IllegalArgumentException(item.id());
		}
	}

	static void slot(GuiGraphicsExtractor graphics, Font font, LockerItem item, Component name, Gem gem, int x, int y, int size) {
		switch (item.what()) {
			case Wearable w -> Surveyor.WEAR.picture(graphics, w, gem, x, y, size, size, WHITE);
			case Plate p -> {
				graphics.enableScissor(x, y, x + size, y + size);
				Surveyor.COSMETICS.drawPlate(graphics, p, font.width(name), x + PLATE_START, y + (size - LETTER) / 2);
				graphics.disableScissor();
			}
			default -> NAME_TAG.draw(graphics, x + (size - ItemSprite.SIZE) / 2, y + (size - ItemSprite.SIZE) / 2, ItemSprite.SIZE);
		}
	}

	// y = the top of the name's letters
	static void tag(GuiGraphicsExtractor graphics, Font font, Component name, Look look, int middle, int y, float scale) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(middle, y);
		graphics.pose().scale(scale, scale);
		int wide = font.width(name);
		int left = -wide / 2;
		if (look.plate() == Plate.NONE) graphics.fill(left - 1, -1, left + wide, LINE - 1, TAG_BACK);
		else Surveyor.COSMETICS.drawPlate(graphics, look.plate(), wide, left, 0);
		graphics.text(font, name, left, 0, WHITE, false);
		if (look.title() != Title.NONE) {
			Component title = LiveCosmetics.line(look.title());
			int half = font.width(title) / 2;
			int up = -LINE - look.plate().above();
			graphics.fill(-half - 1, up - 1, font.width(title) - half, up + LINE - 1, TAG_BACK);
			graphics.text(font, title, -half, up, WHITE, false);
		}
		graphics.pose().popMatrix();
	}

	static Component ownName() {
		User user = Minecraft.getInstance().getUser();
		return CardScreen.nameTag(user.getName(), Surveyor.ownRank(user.getProfileId()), Surveyor.BADGES.list().byUuid(user.getProfileId()), null);
	}
}
