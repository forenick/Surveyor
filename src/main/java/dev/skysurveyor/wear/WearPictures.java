package dev.skysurveyor.wear;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.resources.Identifier;

import dev.skysurveyor.util.PaintedTextures;
import dev.skysurveyor.wear.ShapePicture.Model;
import dev.skysurveyor.wear.ShapePicture.Pixels;

final class WearPictures {
	private static final int MOST = 200;
	private static final long KEEP = 60_000;
	// these are nothing without the head they sit on or stick through
	private static final Set<Wearable> ON_A_HEAD = EnumSet.of(Wearable.SPLITTING_HEADACHE, Wearable.DWARVEN_HERITAGE, Wearable.SMELTER_GOGGLES,
			Wearable.BRAIN_FREEZE, Wearable.LITTLEFOOTS_COUSIN);
	private static final Set<Wearable> LONG = EnumSet.of(Wearable.FOSSIL_TAIL, Wearable.LONG_SCARF, Wearable.LONG_VIEW);
	private static final float FRONT = 28;
	private static final float BACK = 205;
	private static final float SIDE = 230;
	private static final float LEVEL = 14;
	private static final float FROM_ABOVE = 32;
	private static final Model HEAD = head();

	private record Key(Wearable wearable, String picture, int width, int height) {
	}

	private final PaintedTextures<Key> pictures = new PaintedTextures<>("cosmetic", MOST, KEEP, key -> "cosmetic_picture/" + key.picture + "_" + key.width + "x" + key.height,
			WearPictures::paint);

	// in real pixels of the screen. null while it's being painted
	Identifier get(Wearable wearable, Gem gem, int width, int height, long now) {
		return pictures.get(new Key(wearable, wearable.picture(gem), width, height), now);
	}

	private static NativeImage paint(Key key) {
		int[] argb = still(key.wearable, key.picture, key.width, key.height);
		NativeImage image = new NativeImage(key.width, key.height, false);
		for (int i = 0; i < argb.length; i++) image.setPixel(i % key.width, i / key.width, argb[i]);
		return image;
	}

	static int[] still(Wearable wearable, String picture, int width, int height) {
		Shape shape = Shapes.read(wearable);
		List<Model> models = new ArrayList<>();
		if (ON_A_HEAD.contains(wearable)) models.add(HEAD);
		models.add(new Model(shape, pixels(picture), shape.glows ? pixels(picture + "_glow") : null));
		float yaw = wearable.slot != Slot.BACK ? FRONT : LONG.contains(wearable) ? SIDE : BACK;
		return ShapePicture.of(models, yaw, wearable.slot == Slot.GROUND ? FROM_ABOVE : LEVEL, width, height);
	}

	private static Pixels pixels(String picture) {
		try (InputStream in = WearPictures.class.getResourceAsStream("/assets/skysurveyor/textures/cosmetic/" + picture + ".png");
				NativeImage image = NativeImage.read(in)) {
			return new Pixels(image.getWidth(), image.getHeight(), image.getPixels());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	// a shop dummy's: plain, with two eyes so you see where its front is
	private static Model head() {
		String side = "[8,0,0]";
		Shape shape = Shape.parse("{\"width\":16,\"height\":8,\"scale\":1,\"parts\":[{\"name\":\"head\",\"pivot\":[0,0,0],"
				+ "\"turn\":[0,0,0],\"parent\":-1,\"moves\":[],\"boxes\":[[-4,0,-4,8,8,8,8,8,8,0,0,0,0,0,0,[[0,0,0]," + String.join(",", side, side, side, side, side) + "]]]}]}");
		int[] argb = new int[16 * 8];
		for (int i = 0; i < argb.length; i++) argb[i] = i / 16 == 4 && (i % 16 == 1 || i % 16 == 2 || i % 16 == 5 || i % 16 == 6) ? 0xFF3A3A40 : 0xFFA9A6A2;
		return new Model(shape, new Pixels(16, 8, argb), null);
	}

	void clean(long now) {
		pictures.clean(now);
	}

	void close() {
		pictures.close();
	}
}
