package dev.skysurveyor.cosmetics;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

// a plate is text in a font of its own: letters as wide as the name, then a step back to where the name starts,
// so it goes wherever text goes
final class PlateText {
	private static final int TILE = 16;
	private static final int TAG = 0xE100;
	private static final int LINE = 0xE120;
	private static final int NEXT_TILE = 0x40;
	private static final int BACK = 0xE200;
	private static final int FORWARD = 0xE210;
	private static final int STEPS = 10;
	static final int TAG_ROOM = 5;
	static final int LINE_ROOM = 3;

	private PlateText() {
	}

	// width is what the font says, with the empty column after the last letter
	static String tag(int width, int tiles) {
		return letters(TAG, TAG_ROOM, width - 1 + 2 * TAG_ROOM, tiles);
	}

	// 9 high, a tenth row would touch the next line of chat
	// its room pushes the rest of the line aside, a space alone is too narrow in some fonts
	static String line(int width, int tiles) {
		return step(FORWARD, LINE_ROOM) + letters(LINE, LINE_ROOM, width - 1 + 2 * LINE_ROOM, tiles);
	}

	static String afterLine() {
		return step(FORWARD, LINE_ROOM);
	}

	private static String letters(int row, int room, int width, int tiles) {
		StringBuilder out = new StringBuilder();
		out.append(step(BACK, room));
		letter(out, row);
		int tile = 0;
		for (int left = width - 2; left > 0; left -= TILE) letter(out, row + tile++ % tiles * NEXT_TILE + Math.min(left, TILE));
		letter(out, row + TILE + 1);
		out.append(step(BACK, width - room));
		return out.toString();
	}

	// the game leaves a pixel open after every letter
	private static void letter(StringBuilder out, int letter) {
		out.append((char) letter);
		out.append((char) BACK);
	}

	private static String step(int way, int pixels) {
		StringBuilder out = new StringBuilder();
		for (int i = STEPS - 1; i >= 0; i--) {
			for (; pixels >= 1 << i; pixels -= 1 << i) out.append((char) (way + i));
		}
		return out.toString();
	}

	static MutableComponent tag(Plate plate, int width) {
		return text(plate, tag(width, plate.tiles), Style.EMPTY);
	}

	// keeps the hover and click of the name, or the plate would take them away
	static MutableComponent line(Plate plate, int width, Style name) {
		return text(plate, line(width, plate.tiles), name);
	}

	static MutableComponent afterLine(Plate plate) {
		return text(plate, afterLine(), Style.EMPTY);
	}

	private static MutableComponent text(Plate plate, String letters, Style name) {
		return Component.literal(letters).setStyle(name.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("skysurveyor", "plate/" + plate.id)))
				.withColor(0xFFFFFF).withShadowColor(0).withBold(false).withItalic(false).withUnderlined(false).withStrikethrough(false).withObfuscated(false));
	}
}
