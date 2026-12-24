package dev.skysurveyor.cosmetics;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

// a plate is text in a font of its own: letters as wide as the name, then a step back to where the name starts,
// so it goes wherever text goes, and no letter of the line moves
public final class PlateText {
	private static final int TILE = 16;
	private static final int TAG = 0xE100;
	private static final int LINE = 0xE120;
	private static final int BACK = 0xE200;
	private static final int STEPS = 10;
	private static final int TAG_ROOM = 5;
	private static final int LINE_ROOM = 2;

	private PlateText() {
	}

	// width is what the font says, with the empty column after the last letter
	static String tag(int width) {
		return letters(TAG, TAG_ROOM, width - 1 + 2 * TAG_ROOM);
	}

	// 9 high, a tenth row would touch the next line of chat
	static String line(int width) {
		return letters(LINE, LINE_ROOM, width + LINE_ROOM);
	}

	private static String letters(int row, int room, int width) {
		StringBuilder out = new StringBuilder();
		back(out, room);
		letter(out, row);
		for (int left = width - 2; left > 0; left -= TILE) letter(out, row + Math.min(left, TILE));
		letter(out, row + TILE + 1);
		back(out, width - room);
		return out.toString();
	}

	// the game leaves a pixel open after every letter
	private static void letter(StringBuilder out, int letter) {
		out.append((char) letter);
		back(out, 1);
	}

	private static void back(StringBuilder out, int pixels) {
		for (int i = STEPS - 1; i >= 0; i--) {
			for (; pixels >= 1 << i; pixels -= 1 << i) out.append((char) (BACK + i));
		}
	}

	public static MutableComponent tag(Plate plate, int width) {
		return text(plate, tag(width), Style.EMPTY);
	}

	// keeps the hover and click of the name, or the plate would take them away
	public static MutableComponent line(Plate plate, int width, Style name) {
		return text(plate, line(width), name);
	}

	private static MutableComponent text(Plate plate, String letters, Style name) {
		return Component.literal(letters).setStyle(name.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skysurveyor", "plate/" + plate.id)))
				.withColor(0xFFFFFF).withShadowColor(0).withBold(false).withItalic(false).withUnderlined(false).withStrikethrough(false).withObfuscated(false));
	}
}
