package dev.skysurveyor.util;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Function;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

// pictures painted when they're asked for, on a thread of their own, and dropped when nobody looks at them
public final class PaintedTextures<K> {
	// what was on screen a moment ago can't make place for another
	private static final long IN_USE = 1000;

	private static final class Kept {
		Identifier texture;
		long usedAt;
	}

	private final String name;
	private final int most;
	private final long keep;
	private final Function<K, String> path;
	private final Function<K, NativeImage> paint;
	private final Map<K, Kept> kept = new HashMap<>();
	private final ExecutorService painter;

	// path is the picture's own and in lowercase, the game keeps its textures by it
	public PaintedTextures(String name, int most, long keep, Function<K, String> path, Function<K, NativeImage> paint) {
		this.name = name;
		this.most = most;
		this.keep = keep;
		this.path = path;
		this.paint = paint;
		painter = Threads.single("Surveyor " + name);
	}

	// null while it's being painted
	public Identifier get(K key, long now) {
		Kept found = kept.get(key);
		if (found == null) {
			if (kept.size() >= most && !dropOldest(now)) return null;
			found = new Kept();
			kept.put(key, found);
			start(key, found);
		}
		found.usedAt = now;
		return found.texture;
	}

	private void start(K key, Kept entry) {
		try {
			painter.execute(() -> Guard.run(name + " painted", () -> {
				NativeImage image = paint.apply(key);
				Minecraft.getInstance().execute(() -> Guard.run(name + " loaded", () -> load(key, entry, image)));
			}));
		} catch (RejectedExecutionException e) {
			// the game is closing
		}
	}

	private void load(K key, Kept entry, NativeImage image) {
		if (kept.get(key) != entry) {
			image.close();
			return;
		}
		DynamicTexture texture = new DynamicTexture(() -> "Surveyor " + name, image);
		// the picture is on the graphics card now, this lets go of the copy in memory
		texture.setPixels(new NativeImage(1, 1, true));
		Identifier id = texture(key);
		Minecraft.getInstance().getTextureManager().register(id, texture);
		entry.texture = id;
	}

	private Identifier texture(K key) {
		return Identifier.fromNamespaceAndPath("skysurveyor", path.apply(key));
	}

	private boolean dropOldest(long now) {
		K oldest = kept.keySet().stream().min(Comparator.comparingLong(key -> kept.get(key).usedAt)).orElseThrow();
		if (now - kept.get(oldest).usedAt < IN_USE) return false;
		release(kept.remove(oldest));
		return true;
	}

	private static void release(Kept gone) {
		if (gone.texture != null) Minecraft.getInstance().getTextureManager().release(gone.texture);
	}

	public void clean(long now) {
		kept.values().removeIf(entry -> {
			if (now - entry.usedAt <= keep) return false;
			release(entry);
			return true;
		});
	}

	public void close() {
		painter.shutdownNow();
	}
}
