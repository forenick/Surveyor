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
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.ProfilePublicKey;

import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.badges.Plates;
import dev.skysurveyor.cosmetics.art.Drawing;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Net;
import dev.skysurveyor.util.Threads;

public final class LiveCosmetics {
	private static final int KEY_SECONDS = 20;

	private final LiveSettings settings;
	private final LiveBadges badges;
	private final Net net;
	private final CosmeticsSync sync;
	private final ExecutorService worker = Threads.single("Surveyor cosmetics");
	private final AtomicBoolean busy = new AtomicBoolean();
	private final PlatePictures pictures = new PlatePictures();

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
		}, new CosmeticsApi(net, LiveCosmetics::loginKey, this::isOnline), LiveCosmetics::self);
		badges.plates(new NamePlates());
	}

	private boolean isOnline() {
		return CosmeticSettings.NAMES && settings.get().cosmetics().isOnline();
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
		pictures.clean(Util.getMillis());
		if (isOnline() && sync.due(System.currentTimeMillis())) run(() -> sync.round(System.currentTimeMillis()));
	}

	public void delete() {
		// waits its turn behind a save that is still going
		worker.execute(() -> work(() -> sync.delete(System.currentTimeMillis())));
	}

	public void close() {
		pictures.close();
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
	public String lookStatus() {
		return switch (sync.state()) {
			case SAVING -> "§7Saving...";
			case SAVED -> "§aOthers see it within 10 minutes";
			case LATER -> "§cServer not reached, trying again soon";
			case LOCKED -> "§cYou don't have this one yet, others don't see it";
			case REFUSED -> "§cThe server refused this";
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

	private Look shown(UUID player) {
		if (!isOnline()) return Look.NONE;
		// your own from the settings and not the list, so a new pick shows at once
		return self().equals(player) ? settings.get().cosmetics().look() : sync.looks().look(player);
	}

	private record Version(LookList looks, Look own) {
	}

	private final class NamePlates implements Plates {
		@Override
		public Object version() {
			return isOnline() ? new Version(sync.looks(), settings.get().cosmetics().look()) : null;
		}

		@Override
		public Around behind(String name, Component drawn, Style style, boolean chat) {
			boolean own = name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
			Plate plate = shown(own ? self() : badges.known().owner(name, sync.looks().named(name))).plate();
			if (plate == Plate.NONE) return null;
			int width = Minecraft.getInstance().font.width(drawn);
			// the game would break the line in the middle of the plate
			if (chat && width + 2 * PlateText.LINE_ROOM > chatWidth()) return null;
			return new Around(PlateText.line(plate, width, style), PlateText.afterLine(plate));
		}
	}

	private static double chatWidth() {
		Options options = Minecraft.getInstance().options;
		return ChatComponent.getWidth(options.chatWidth().get()) / options.chatScale().get();
	}

	public void mark(AvatarRenderState state, UUID player, String name) {
		Look look = shown(player);
		if (!look.equals(Look.NONE)) badges.known().learn(player, name);
		NametagLook.set(state, look);
	}

	// the game never shows your own name. another mod that does set one already, and then that one stays
	public void ownTag(Entity entity, AvatarRenderState state, float partialTick) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!settings.get().cosmetics().isOwnTag() || entity != minecraft.player || entity != minecraft.getCameraEntity() || entity.isInvisible()
				|| minecraft.gui.hud.isHidden() || minecraft.options.getCameraType().isFirstPerson() || state.nameTag != null) return;
		state.nameTag = badges.decorateNametag(entity.getDisplayName(), entity.getUUID(), minecraft.player.getGameProfile().name());
		state.nameTagAttachment = entity.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, entity.getYRot(partialTick));
	}

	public void draw(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		NametagLook.draw(state, pose, collector, camera, pictures);
	}

	// x and y are where the name starts
	public void drawPlate(GuiGraphicsExtractor graphics, Plate plate, int width, int x, int y) {
		PlatePictures.Picture picture = plate.drawing == null ? null : pictures.get(plate.drawing, width - 1 + 2 * PlateText.TAG_ROOM, Util.getMillis());
		if (picture == null) {
			graphics.text(Minecraft.getInstance().font, PlateText.tag(plate, width), x, y, 0xFFFFFFFF, false);
			return;
		}
		int frame = Drawing.frame(Util.getMillis());
		int wide = Drawing.wide(picture.width());
		graphics.blit(RenderPipelines.GUI_TEXTURED, picture.texture(), x + (width - 1 - wide) / 2, y - 1 - Drawing.ABOVE, Drawing.left(picture.width(), frame), Drawing.top(frame),
				wide, Drawing.HIGH, wide * Drawing.DETAIL, Drawing.HIGH * Drawing.DETAIL, Drawing.sheetWide(picture.width()), Drawing.sheetHigh(), -1);
	}
}
