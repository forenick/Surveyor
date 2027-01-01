package dev.skysurveyor.card;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import dev.skysurveyor.util.Guard;

public final class LiveCard {
	public record Skin(int[] argb, boolean slim) {
	}

	private static final String MAPS = "/assets/skysurveyor/textures/card/";
	private static final long WAIT_SECONDS = 3;

	private LiveCard() {
	}

	public static CompletableFuture<Skin> ownSkin() {
		return Guard.get("card skin", () -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) return skin(mc.player.getSkin(), mc.player.getUUID());
			GameProfile profile = mc.getGameProfile();
			return bounded(mc.getSkinManager().get(profile)).thenCompose(found -> Guard.get("card skin", () -> skin(found.orElseGet(() -> DefaultPlayerSkin.get(profile)), profile.id()), LiveCard::none));
		}, LiveCard::none);
	}

	// on a copy: the skin cache shares this future, a timeout would give everyone else the empty skin
	private static CompletableFuture<Optional<PlayerSkin>> bounded(CompletableFuture<Optional<PlayerSkin>> skin) {
		return skin.copy().completeOnTimeout(Optional.empty(), WAIT_SECONDS, TimeUnit.SECONDS);
	}

	public static CompletableFuture<SkinFill.Pose> pose(String name) {
		return CompletableFuture.supplyAsync(() -> Guard.get("card pose " + name, () -> {
			String base = MAPS + name;
			return new SkinFill.Pose(map(base + "-inner.png"), map(base + "-outer.png"), map(base + "-prop.png"));
		}, () -> null), Util.nonCriticalIoPool());
	}

	// a jpg, which the game's own image reader refuses
	public static CompletableFuture<SkinFill.Layer> shaft(String gem) {
		return CompletableFuture.supplyAsync(() -> Guard.get("card shaft " + gem, () -> photo(MAPS + "shaft/" + gem.toLowerCase(Locale.ROOT) + ".jpg"),
				() -> null), Util.nonCriticalIoPool());
	}

	private static CompletableFuture<Skin> skin(PlayerSkin skin, UUID id) {
		return pixels(skin.body()).thenCompose(argb -> {
			if (argb != null) return CompletableFuture.completedFuture(new Skin(argb, skin.model() == PlayerModelType.SLIM));
			PlayerSkin fallback = DefaultPlayerSkin.get(id);
			return Guard.<CompletableFuture<int[]>>get("card default skin", () -> pixels(fallback.body()), LiveCard::none)
					.thenApply(pixels -> pixels == null ? null : new Skin(pixels, fallback.model() == PlayerModelType.SLIM));
		});
	}

	private static CompletableFuture<int[]> pixels(ClientAsset.Texture body) {
		if (body instanceof ClientAsset.DownloadedTexture) {
			Path file = cacheFile(body.texturePath().getPath());
			if (file == null) return none();
			return CompletableFuture.supplyAsync(() -> Files.isRegularFile(file) ? Guard.get("card skin file", () -> skinPixels(() -> Files.newInputStream(file)), () -> null) : null,
					Util.nonCriticalIoPool());
		}
		return CompletableFuture.supplyAsync(() -> Guard.get("card skin resource", () -> {
			Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(body.texturePath());
			return resource.isEmpty() ? null : skinPixels(resource.get()::open);
		}, () -> null), Util.nonCriticalIoPool());
	}

	private static Path cacheFile(String texturePath) {
		return cacheFile(assetsDir(), texturePath);
	}

	static Path cacheFile(Path assets, String texturePath) {
		if (assets == null || !texturePath.startsWith("skins/")) return null;
		String hash = texturePath.substring("skins/".length());
		if (hash.isEmpty() || hash.contains("/") || hash.contains("..")) return null;
		return assets.resolve("skins").resolve(hash.length() > 2 ? hash.substring(0, 2) : "xx").resolve(hash);
	}

	private static Path assetsDir() {
		String[] args = FabricLoader.getInstance().getLaunchArguments(true);
		for (int i = 0; i < args.length; i++) {
			if (args[i].equals("--assetsDir") && i + 1 < args.length) return Path.of(args[i + 1]);
			if (args[i].startsWith("--assetsDir=")) return Path.of(args[i].substring("--assetsDir=".length()));
		}
		return Minecraft.getInstance().gameDirectory.toPath().resolve("assets");
	}

	private interface Opener {
		InputStream open() throws IOException;
	}

	private static int[] skinPixels(Opener opener) {
		try (InputStream in = opener.open(); NativeImage image = NativeImage.read(in)) {
			return SkinFill.skin64(image.getWidth(), image.getHeight(), image.getPixels());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static SkinFill.Layer map(String path) {
		try (InputStream in = LiveCard.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("missing " + path);
			try (NativeImage image = NativeImage.read(in)) {
				return new SkinFill.Layer(image.getWidth(), image.getHeight(), image.getPixels());
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static SkinFill.Layer photo(String path) {
		try (InputStream in = LiveCard.class.getResourceAsStream(path)) {
			if (in == null) throw new IllegalStateException("missing " + path);
			BufferedImage image = ImageIO.read(in);
			int width = image.getWidth();
			int height = image.getHeight();
			return new SkinFill.Layer(width, height, image.getRGB(0, 0, width, height, null, 0, width));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static <T> CompletableFuture<T> none() {
		return CompletableFuture.completedFuture(null);
	}
}
