package dev.skysurveyor.cosmetics;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.cosmetics.art.Drawing;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Threads;

// a sheet with every frame of a plate at one width, on a thread of its own: it takes a few tenths of a second
final class PlatePictures {
	// about 6 MB on the graphics card each
	private static final int MOST = 12;
	private static final long KEEP = 30_000;
	// what was on screen a moment ago can't make place for another
	private static final long IN_USE = 1000;

	record Picture(Identifier texture, int width) {
	}

	private record Key(Drawing drawing, int width) {
		Identifier texture() {
			return Identifier.fromNamespaceAndPath("skysurveyor", "plate_picture/" + drawing.name().toLowerCase(Locale.ROOT) + "_" + width);
		}
	}

	private static final class Kept {
		Picture picture;
		long usedAt;
	}

	private final Map<Key, Kept> kept = new HashMap<>();
	private final ExecutorService painter = Threads.single("Surveyor nameplates");

	// null while it's being drawn
	Picture get(Drawing drawing, int width, long now) {
		Key key = new Key(drawing, Drawing.fit(width));
		Kept found = kept.get(key);
		if (found == null) {
			if (kept.size() >= MOST && !dropOldest(now)) return null;
			found = new Kept();
			kept.put(key, found);
			paint(key, found);
		}
		found.usedAt = now;
		return found.picture;
	}

	private void paint(Key key, Kept entry) {
		try {
			painter.execute(() -> Guard.run("nameplate drawn", () -> {
				NativeImage image = new NativeImage(Drawing.sheetWide(key.width), Drawing.sheetHigh(), false);
				try {
					key.drawing.sheet(key.width, image::setPixel);
				} catch (RuntimeException e) {
					image.close();
					throw e;
				}
				Minecraft.getInstance().execute(() -> Guard.run("nameplate loaded", () -> load(key, entry, image)));
			}));
		} catch (RejectedExecutionException e) {
			// the game is closing
		}
	}

	private void load(Key key, Kept entry, NativeImage image) {
		if (kept.get(key) != entry) {
			image.close();
			return;
		}
		DynamicTexture texture = new DynamicTexture(() -> "Surveyor nameplate", image);
		// the picture is on the graphics card now, this lets go of the copy in memory
		texture.setPixels(new NativeImage(1, 1, true));
		Minecraft.getInstance().getTextureManager().register(key.texture(), texture);
		entry.picture = new Picture(key.texture(), key.width);
	}

	private boolean dropOldest(long now) {
		Key oldest = kept.keySet().stream().min(Comparator.comparingLong(key -> kept.get(key).usedAt)).orElseThrow();
		if (now - kept.get(oldest).usedAt < IN_USE) return false;
		drop(oldest);
		return true;
	}

	private void drop(Key key) {
		if (kept.remove(key).picture != null) Minecraft.getInstance().getTextureManager().release(key.texture());
	}

	void clean(long now) {
		for (Key key : kept.keySet().toArray(new Key[0])) {
			if (now - kept.get(key).usedAt > KEEP) drop(key);
		}
	}

	void close() {
		painter.shutdownNow();
	}
}
