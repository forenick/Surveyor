package dev.skysurveyor.cosmetics;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlateTextTest {
	private static final String ASSETS = "/assets/skysurveyor/";

	private static InputStream open(String path) {
		return PlateTextTest.class.getResourceAsStream(ASSETS + path);
	}

	// how far every letter of the plate's font moves the text, the way the game works it out
	private static Map<Integer, Integer> advances(Plate plate) throws IOException {
		Map<Integer, Integer> out = new HashMap<>();
		JsonArray providers;
		try (Reader reader = new InputStreamReader(open("font/plate/" + plate.id + ".json"), StandardCharsets.UTF_8)) {
			providers = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("providers");
		}
		for (JsonElement element : providers) {
			JsonObject provider = element.getAsJsonObject();
			if (provider.get("type").getAsString().equals("space")) {
				for (var step : provider.getAsJsonObject("advances").entrySet()) out.put(step.getKey().codePointAt(0), step.getValue().getAsInt());
				continue;
			}
			BufferedImage image;
			try (InputStream in = open("textures/" + provider.get("file").getAsString().substring("skysurveyor:".length()))) {
				image = ImageIO.read(in);
			}
			JsonArray rows = provider.getAsJsonArray("chars");
			int high = image.getHeight() / rows.size();
			for (int row = 0; row < rows.size(); row++) {
				int[] letters = rows.get(row).getAsString().codePoints().toArray();
				int wide = image.getWidth() / letters.length;
				for (int i = 0; i < letters.length; i++) out.put(letters[i], drawn(image, i * wide, row * high, wide, high) + 1);
			}
		}
		return out;
	}

	private static int drawn(BufferedImage image, int x, int y, int wide, int high) {
		for (int w = wide; w > 0; w--) {
			for (int i = 0; i < high; i++) {
				if (image.getRGB(x + w - 1, y + i) >>> 24 != 0) return w;
			}
		}
		return 0;
	}

	private static void check(Map<Integer, Integer> advances, String letters, int from, int to, int end) {
		int x = 0;
		int next = from;
		for (int letter : letters.codePoints().toArray()) {
			int advance = advances.get(letter);
			boolean picture = letter < 0xE200;
			if (picture) {
				assertEquals(next, x);
				next = x + advance - 1;
			}
			x += advance;
		}
		assertEquals(to, next);
		assertEquals(end, x);
	}

	@Test
	void aPlateFitsEveryWidthAndEndsWhereTheNameStarts() throws IOException {
		for (Plate plate : Plate.values()) {
			if (plate == Plate.NONE) continue;
			Map<Integer, Integer> advances = advances(plate);
			for (int width = 2; width <= 400; width++) {
				check(advances, PlateText.tag(width, plate.tiles), -5, width + 4, 0);
				check(advances, PlateText.line(width, plate.tiles), 0, width + 5, 3);
			}
		}
	}
}
