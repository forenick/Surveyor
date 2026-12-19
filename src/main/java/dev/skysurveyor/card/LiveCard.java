package dev.skysurveyor.card;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import dev.skysurveyor.data.SkyblockHeads;
import dev.skysurveyor.util.Guard;

public final class LiveCard {
	public record Skin(int[] argb, boolean slim) {
	}

	private static final String FLASK = "FIESTA_FLASK";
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

	public static CompletableFuture<int[]> flaskSkin() {
		return Guard.get("card flask skin", () -> {
			SkyblockHeads.Skin texture = SkyblockHeads.defaults().get(FLASK);
			if (texture == null) return CompletableFuture.<int[]>completedFuture(null);
			PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", texture.value(), texture.signature())));
			GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(FLASK.getBytes(StandardCharsets.UTF_8)), "Surveyor", properties);
			return bounded(Minecraft.getInstance().getSkinManager().get(profile)).thenCompose(found -> Guard.get("card flask skin",
					() -> found.map(skin -> pixels(skin.body())).orElseGet(() -> CompletableFuture.completedFuture(null)), () -> CompletableFuture.completedFuture(null)));
		}, () -> CompletableFuture.completedFuture(null));
	}

	// skin cache shares this future
	private static CompletableFuture<Optional<PlayerSkin>> bounded(CompletableFuture<Optional<PlayerSkin>> skin) {
		return skin.copy().completeOnTimeout(Optional.empty(), WAIT_SECONDS, TimeUnit.SECONDS);
	}

	public static CompletableFuture<SkinFill.Pose> pose(String name, boolean prop) {
		return CompletableFuture.supplyAsync(() -> Guard.get("card pose " + name, () -> {
			String base = MAPS + name;
			return new SkinFill.Pose(map(base + "-inner.png"), map(base + "-outer.png"), prop ? map(base + "-prop.png") : null);
		}, () -> null), Util.nonCriticalIoPool());
	}

	public static CompletableFuture<SkinFill.Layer> resource(String path) {
		return CompletableFuture.supplyAsync(() -> Guard.get("card image " + path, () -> map(path), () -> null), Util.nonCriticalIoPool());
	}

	private static CompletableFuture<Skin> skin(PlayerSkin skin, UUID id) {
		return pixels(skin.body()).thenCompose(argb -> {
			if (argb != null) return CompletableFuture.completedFuture(new Skin(argb, skin.model() == PlayerModelType.SLIM));
			PlayerSkin fallback = DefaultPlayerSkin.get(id);
			return Guard.<CompletableFuture<int[]>>get("card default skin", () -> pixels(fallback.body()), () -> CompletableFuture.completedFuture(null))
					.thenApply(pixels -> pixels == null ? null : new Skin(pixels, fallback.model() == PlayerModelType.SLIM));
		});
	}

	private static CompletableFuture<int[]> pixels(ClientAsset.Texture body) {
		if (body instanceof ClientAsset.DownloadedTexture) {
			Path file = cacheFile(body.texturePath().getPath());
			if (file == null) return CompletableFuture.completedFuture(null);
			return CompletableFuture.supplyAsync(() -> Files.isRegularFile(file) ? Guard.get("card skin file", () -> skinPixels(() -> Files.newInputStream(file)), () -> null) : null,
					Util.nonCriticalIoPool());
		}
		Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(body.texturePath());
		if (resource.isEmpty()) return CompletableFuture.completedFuture(null);
		return CompletableFuture.supplyAsync(() -> Guard.get("card skin resource", () -> skinPixels(resource.get()::open), () -> null), Util.nonCriticalIoPool());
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

	private static CompletableFuture<Skin> none() {
		return CompletableFuture.completedFuture(null);
	}
}
