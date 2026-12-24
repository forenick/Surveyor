package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.ProfilePublicKey;

import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;
import dev.skysurveyor.util.Net;
import dev.skysurveyor.util.Threads;

public final class LiveCosmetics {
	private static final RenderStateDataKey<Title> TITLE = RenderStateDataKey.create(() -> "surveyor title");
	private static final float SCALE = 0.025f;
	// the distance vanilla puts between the name and the line under it
	private static final float LINE = 9 * 1.15f * SCALE;
	private static final int KEY_SECONDS = 20;

	private final LiveSettings settings;
	private final LiveBadges badges;
	private final Net net;
	private final CosmeticsSync sync;
	private final ExecutorService worker = Threads.single("Surveyor cosmetics");
	private final AtomicBoolean busy = new AtomicBoolean();

	public LiveCosmetics(LiveSettings settings, LiveBadges badges, String version) {
		this.settings = settings;
		this.badges = badges;
		net = new Net(version);
		sync = new CosmeticsSync(new CosmeticsSync.Store() {
			@Override
			public CosmeticSettings get() {
				return settings.get().cosmetics();
			}

			@Override
			public void change(UnaryOperator<CosmeticSettings> change) throws InterruptedException {
				try {
					Minecraft.getInstance().submit(() -> Guard.run("cosmetics saved", () -> settings.change(s -> s.withCosmetics(change.apply(s.cosmetics()))))).get();
				} catch (ExecutionException e) {
					throw new IllegalStateException(e);
				}
			}
		}, new CosmeticsApi(net, LiveCosmetics::loginKey, () -> settings.get().cosmetics().isOnline()), LiveCosmetics::self);
	}

	private static UUID self() {
		return Minecraft.getInstance().getUser().getProfileId();
	}

	public void start() {
		settings.onChange("cosmetics settings", (before, after) -> {
			sync.onSettings(before.cosmetics(), after.cosmetics(), System.currentTimeMillis());
			CosmeticSettings now = after.cosmetics();
			if (now.isUnsent() && now.player() == null) settings.change(s -> s.withCosmetics(s.cosmetics().pickedBy(self())));
		});
	}

	public void onTick() {
		if (sync.due(System.currentTimeMillis())) run(() -> sync.round(System.currentTimeMillis()));
	}

	public void delete() {
		// waits its turn behind a save that is still going
		worker.execute(() -> work(() -> sync.delete(System.currentTimeMillis())));
	}

	public void close() {
		net.close();
		worker.shutdownNow();
	}

	private interface Work {
		void run() throws InterruptedException;
	}

	private void run(Work work) {
		if (!busy.compareAndSet(false, true)) return;
		worker.execute(() -> {
			try {
				work(work);
			} finally {
				busy.set(false);
			}
		});
	}

	private static void work(Work work) {
		Guard.run("cosmetics", () -> {
			try {
				work.run();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	// the game's own copy of the key belongs to the client thread
	private static LoginKey loginKey() throws IOException, InterruptedException {
		Minecraft minecraft = Minecraft.getInstance();
		try {
			return minecraft.submit(() -> minecraft.getProfileKeyPairManager().prepareKeyPair()).thenCompose(pair -> pair)
					.get(KEY_SECONDS, TimeUnit.SECONDS).map(pair -> {
						ProfilePublicKey.Data key = pair.publicKey().data();
						return new LoginKey(self(), pair.privateKey(), key.key(), key.expiresAt().toEpochMilli(), key.keySignature());
					}).orElse(null);
		} catch (ExecutionException | TimeoutException e) {
			throw new IOException("no key from the game", e);
		}
	}

	public void looks(LookList list) {
		sync.looks(list);
	}

	// null when there is nothing to say
	public String titleStatus() {
		return switch (sync.state()) {
			case SAVING -> "§7Saving...";
			case SAVED -> "§aOthers see it within 10 minutes";
			case LATER -> "§cServer not reached, trying again soon";
			case REFUSED -> "§cThe server refused this title";
			case NO_LOGIN -> "§cMinecraft account login failed";
			default -> null;
		};
	}

	public String deleteStatus() {
		return switch (sync.state()) {
			case DELETING -> "§7Deleting...";
			case DELETED -> "§aDeleted";
			case NOT_DELETED -> "§cNot deleted, try again later";
			default -> null;
		};
	}

	public static Component line(Title title) {
		return Component.literal(title.text).withStyle(ChatFormatting.GOLD);
	}

	public void mark(AvatarRenderState state, UUID player) {
		Title title = state.nameTag == null || !settings.get().cosmetics().isOnline() ? Title.NONE : sync.looks().title(player);
		state.setData(TITLE, title == Title.NONE ? null : title);
	}

	// the game never shows your own name. another mod that does set one already, and then only the title is added
	public void ownTag(Entity entity, AvatarRenderState state, float partialTick) {
		Minecraft minecraft = Minecraft.getInstance();
		CosmeticSettings now = settings.get().cosmetics();
		if (!now.isOwnTag() || entity != minecraft.player || entity != minecraft.getCameraEntity() || entity.isInvisible()
				|| minecraft.gui.hud.isHidden() || minecraft.options.getCameraType().isFirstPerson()) return;
		if (state.nameTag == null) {
			state.nameTag = badges.decorateNametag(entity.getDisplayName(), entity.getUUID(), minecraft.player.getGameProfile().name());
			state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTick));
		}
		// from the settings and not the list, so a new pick shows at once
		state.setData(TITLE, now.isOnline() && now.title() != Title.NONE ? now.title() : null);
	}

	// vanilla's submitNameTag would also draw it through walls
	public void draw(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Title title = state.getData(TITLE);
		if (title == null || state.nameTag == null || state.nameTagAttachment == null) return;
		Minecraft minecraft = Minecraft.getInstance();
		Component line = line(title);
		int lines = state.scoreText == null ? 1 : 2;
		int background = ARGB.color(minecraft.gameRenderer.gameRenderState().optionsRenderState.getBackgroundOpacity(0.25f), 0xFF000000);
		int light = state.isDiscrete ? state.lightCoords : LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 2);
		pose.pushPose();
		// Guard catches an error in here, and a pose left behind would crash the game after it
		try {
			pose.translate(state.nameTagAttachment.x, state.nameTagAttachment.y + 0.5 + lines * LINE, state.nameTagAttachment.z);
			McCompat.rotate(pose, camera.orientation);
			pose.scale(SCALE, -SCALE, SCALE);
			collector.submitText(pose, -minecraft.font.width(line) / 2f, state.showExtraEars ? -10 : 0, line.getVisualOrderText(), false, Font.DisplayMode.NORMAL,
					light, state.isDiscrete ? 0x80FFFFFF : 0xFFFFFFFF, background, 0);
		} finally {
			pose.popPose();
		}
	}
}
