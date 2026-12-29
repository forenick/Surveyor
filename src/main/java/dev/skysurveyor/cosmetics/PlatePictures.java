package dev.skysurveyor.cosmetics;

import java.util.Locale;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.cosmetics.art.Drawing;
import dev.skysurveyor.util.PaintedTextures;

// a sheet with every frame of a plate at one width, it takes a few tenths of a second
final class PlatePictures {
	// about 3 MB on the graphics card each
	private static final int MOST = 12;
	private static final long KEEP = 30_000;

	record Picture(Identifier texture, int width) {
	}

	private record Key(Drawing drawing, int width) {
	}

	private final PaintedTextures<Key> sheets = new PaintedTextures<>("nameplate", MOST, KEEP,
			key -> "plate_picture/" + key.drawing.name().toLowerCase(Locale.ROOT) + "_" + key.width, PlatePictures::paint);

	// null while it's being drawn
	Picture get(Drawing drawing, int width, long now) {
		int fit = Drawing.fit(width);
		Identifier texture = sheets.get(new Key(drawing, fit), now);
		return texture == null ? null : new Picture(texture, fit);
	}

	private static NativeImage paint(Key key) {
		NativeImage image = new NativeImage(Drawing.sheetWide(key.width), Drawing.sheetHigh(), false);
		try {
			key.drawing.sheet(key.width, image::setPixel);
		} catch (RuntimeException e) {
			image.close();
			throw e;
		}
		return image;
	}

	void clean(long now) {
		sheets.clean(now);
	}

	void close() {
		sheets.close();
	}
}
