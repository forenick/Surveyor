package dev.skysurveyor.screen;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix3x2fStack;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.badges.BadgeList;
import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.badges.NameFinder;
import dev.skysurveyor.card.CardClipboard;
import dev.skysurveyor.card.CardFiles;
import dev.skysurveyor.card.LiveCard;
import dev.skysurveyor.card.OwnRank;
import dev.skysurveyor.card.Resample;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.card.SkinFill;
import dev.skysurveyor.mixin.ToastManagerAccessor;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

public final class CardScreen extends Screen implements ModScreen {
	// without a mined gem there is no shaft of its own to show
	private static final String ANY_SHAFT = "Jade";
	private static final int MOST_PIXELS = 3;
	private static final int STATUS_HEIGHT = 14;

	private final Screen parent;
	private final ShareCard card;
	private final CardPaint paint;
	// one per size the card can be shown at
	private final CardPaint.Picture[] figure = new CardPaint.Picture[MOST_PIXELS + 1];
	private final CardPaint.Picture[] shaft = new CardPaint.Picture[MOST_PIXELS + 1];
	private boolean loading;
	private boolean ready;
	private int readyFrames;
	private boolean captured;
	private String status;
	private Path saved;
	private Path notCopied;
	private int originX;
	private int originY;
	private int shown; // screen pixels per pixel of the card, 0 = the window is too small

	public CardScreen(Screen parent, ShareCard card, List<Component> names) {
		super(Component.literal("Card"));
		this.parent = parent;
		this.card = card;
		paint = new CardPaint(card, names);
	}

	public Screen parent() {
		return parent;
	}

	public ShareCard card() {
		return card;
	}

	public Path saved() {
		return saved;
	}

	public String status() {
		return status;
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("skysurveyor", "card/" + path);
	}

	@Override
	protected void init() {
		layout();
		if (notCopied != null) openFolderButton();
		if (loading) return;
		loading = true;
		Guard.run("card load", this::load);
	}

	private void load() {
		CompletableFuture<Void> figureLoad = LiveCard.ownSkin().thenCompose(skin -> skin == null ? CompletableFuture.<SkinFill.Layer>completedFuture(null)
				: LiveCard.pose(skin.slim() ? "wave-slim" : "wave").thenApplyAsync(pose -> pose == null ? null
						: Guard.get("card figure fill", () -> SkinFill.fill(skin.argb(), pose), () -> null), Util.backgroundExecutor()))
				.thenCompose(layer -> show(figure, "figure", layer, CardPaint.FIGURE));
		CompletableFuture<Void> shaftLoad = LiveCard.shaft(card.gem() == null ? ANY_SHAFT : card.gem())
				.thenCompose(layer -> show(shaft, "shaft", layer, CardPaint.PICTURE));
		CompletableFuture.allOf(figureLoad, shaftLoad).whenComplete((done, error) -> minecraft.execute(() -> ready = true));
	}

	private CompletableFuture<Void> show(CardPaint.Picture[] pictures, String name, SkinFill.Layer layer, int height) {
		if (layer == null) return CompletableFuture.completedFuture(null);
		return CompletableFuture.supplyAsync(() -> IntStream.rangeClosed(1, MOST_PIXELS).mapToObj(pixel -> sized(layer, height * pixel)).toList(), Util.backgroundExecutor())
				.thenAccept(sizes -> loaded("card " + name, () -> {
					// closed already, nothing would release them
					if (minecraft.gui.screen() != this) return;
					for (int pixel = 1; pixel <= MOST_PIXELS; pixel++) pictures[pixel] = upload(id(name + "_" + pixel), sizes.get(pixel - 1));
				}));
	}

	private static SkinFill.Layer sized(SkinFill.Layer layer, int height) {
		return layer.height() == height ? layer : Resample.area(layer, (int) Math.round(layer.width() * (double) height / layer.height()), height);
	}

	private void loaded(String what, Runnable apply) {
		Minecraft.getInstance().execute(() -> Guard.run(what, apply));
	}

	private static CardPaint.Picture upload(Identifier id, SkinFill.Layer layer) {
		NativeImage image = new NativeImage(layer.width(), layer.height(), false);
		for (int y = 0; y < layer.height(); y++) {
			for (int x = 0; x < layer.width(); x++) image.setPixel(x, y, layer.argb()[y * layer.width() + x]);
		}
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		return new CardPaint.Picture(id, layer.width(), layer.height());
	}

	@Override
	public void removed() {
		Guard.run("card textures", () -> {
			for (CardPaint.Picture[] pictures : List.of(figure, shaft)) {
				for (CardPaint.Picture picture : pictures) if (picture != null) Minecraft.getInstance().getTextureManager().release(picture.id());
			}
		});
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		Guard.run("card draw", () -> drawAll(graphics));
	}

	private void layout() {
		int scale = minecraft.getWindow().getGuiScale();
		int windowWidth = minecraft.getWindow().getWidth();
		int windowHeight = minecraft.getWindow().getHeight();
		int room = STATUS_HEIGHT * scale;
		int wasShown = shown;
		int wasX = originX;
		int wasY = originY;
		shown = Math.clamp(Math.min(windowWidth / CardPaint.W, (windowHeight - room) / CardPaint.H), 0, MOST_PIXELS);
		originX = (windowWidth - CardPaint.W * shown) / 2;
		originY = Math.max(0, (windowHeight - CardPaint.H * shown - room) / 2);
		if (wasShown != shown || wasX != originX || wasY != originY) readyFrames = 0;
	}

	private void drawAll(GuiGraphicsExtractor graphics) {
		layout();
		if (shown == 0) {
			String text = captured ? status : "§cWindow too small";
			if (text != null) graphics.centeredText(font, text, width / 2, height / 2 - 4, -1);
			return;
		}
		int scale = minecraft.getWindow().getGuiScale();
		int cardHeight = CardPaint.H * shown;
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(originX / (float) scale, originY / (float) scale);
		pose.scale(shown / (float) scale);
		paint.draw(graphics, shaft[shown], figure[shown], shown);
		pose.popMatrix();
		if (status != null) graphics.centeredText(font, status, width / 2, (originY + cardHeight) / scale + 4, -1);
		if (ready) readyFrames++;
	}

	@Override
	public void tick() {
		if (!Guard.run("card tick", this::captureWhenReady)) onClose();
	}

	private void captureWhenReady() {
		if (captured || shown == 0 || !ready) return;
		// the card is saved from a screenshot, so nothing may be drawn over it
		boolean debug = !minecraft.debugEntries.getCurrentlyEnabled().isEmpty();
		if (debug || toasts()) {
			readyFrames = 0;
			status = debug ? "§eHide debug info to save" : null;
			return;
		}
		status = null;
		if (readyFrames < 2) return;
		captured = true;
		capture();
	}

	private boolean toasts() {
		return Guard.get("card toasts", () -> !((ToastManagerAccessor) minecraft.gui.toastManager()).skysurveyor$getVisibleToasts().isEmpty(), () -> false);
	}

	private void capture() {
		RenderTarget target = minecraft.gameRenderer.mainRenderTarget();
		int x = originX;
		int y = originY;
		int size = shown;
		Path gameDir = minecraft.gameDirectory.toPath();
		ZonedDateTime time = ZonedDateTime.now();
		boolean asked = Guard.run("card capture", () -> Screenshot.takeScreenshot(target,
				image -> CompletableFuture.supplyAsync(() -> write(image, x, y, size, gameDir, time), Util.nonCriticalIoPool())
						.whenComplete((file, error) -> minecraft.execute(() -> saved(file, error)))));
		if (!asked) status = "§cNot saved";
	}

	private static Path write(NativeImage image, int x, int y, int size, Path gameDir, ZonedDateTime time) {
		Path file = null;
		try (image; NativeImage out = crop(image, x, y, size)) {
			file = CardFiles.reserve(DataFolder.in(gameDir).resolve("cards"), time);
			out.writeToFile(file);
			return file;
		} catch (IOException e) {
			drop(file);
			throw new UncheckedIOException(e);
		} catch (RuntimeException e) {
			drop(file);
			throw e;
		}
	}

	private static void drop(Path file) {
		if (file == null) return;
		try {
			Files.deleteIfExists(file);
		} catch (IOException ignored) {
		}
	}

	// the smallest one is doubled, so its text stays readable
	private static NativeImage crop(NativeImage image, int x0, int y0, int shown) {
		int up = shown == 1 ? 2 : 1;
		NativeImage out = new NativeImage(CardPaint.W * shown * up, CardPaint.H * shown * up, false);
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) out.setPixel(x, y, image.getPixel(x0 + x / up, y0 + y / up));
		}
		return out;
	}

	private void saved(Path file, Throwable error) {
		if (error != null) {
			Guard.run("card save", () -> {
				throw new IllegalStateException("card not saved", error);
			});
			status = "§cNot saved";
			return;
		}
		saved = file;
		copy(file);
	}

	private void copy(Path file) {
		CompletableFuture.supplyAsync(() -> CardClipboard.copy(file), Util.nonCriticalIoPool()).exceptionally(error -> false)
				.thenAccept(copied -> minecraft.execute(() -> {
					status = copied ? "§aCopied" : "§cSaved, not copied";
					if (copied) return;
					notCopied = file.getParent();
					openFolderButton();
				}));
	}

	private void openFolderButton() {
		Path folder = notCopied;
		// over the card when there is no room under it, the picture is taken by then
		int y = Math.min((originY + CardPaint.H * shown) / minecraft.getWindow().getGuiScale() + STATUS_HEIGHT + 2, height - 22);
		addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> Guard.run("card folder", () -> McCompat.openPath(folder)))
				.bounds(width / 2 - 40, y, 80, 20).build());
	}

	// only when the player is still on the page he clicked it on
	static void open(Screen parent, CompletableFuture<ShareCard> made) {
		Minecraft mc = Minecraft.getInstance();
		made.thenAccept(card -> Guard.run("card open", () -> {
			if (card != null && mc.gui.screen() == parent) mc.gui.setScreen(new CardScreen(parent, card, ownNames(mc)));
		}));
	}

	private static List<Component> ownNames(Minecraft mc) {
		String own = mc.getUser().getName();
		return Guard.get("card name", () -> names(own, Surveyor.ownRank(mc.getUser().getProfileId()),
				Surveyor.BADGES.list().byUuid(mc.getUser().getProfileId()), tabName(mc, own)), () -> List.of(Component.literal("§7" + own)));
	}

	// with the rank, and without for when that is too long
	public static List<Component> names(String name, String rank, BadgeList.Holder holder, Component plain) {
		Component tag = nameTag(name, rank, holder, plain);
		return rank == null ? List.of(tag) : List.of(tag, nameTag(name, null, holder, Component.literal("§" + OwnRank.color(rank) + name)));
	}

	public static Component nameTag(String name, String rank, BadgeList.Holder holder, Component plain) {
		MutableComponent tag = Component.empty();
		if (holder != null) tag.append(LiveBadges.badges(holder)).append(Component.literal(" "));
		if (rank != null) tag.append(Component.literal(rank + " §" + OwnRank.color(rank) + name));
		else tag.append(plain == null ? Component.literal("§7" + name) : plain);
		return tag;
	}

	private static Component tabName(Minecraft mc, String own) {
		ClientPacketListener connection = mc.getConnection();
		PlayerInfo info = connection == null ? null : connection.getPlayerInfo(mc.getUser().getProfileId());
		Component shown = info == null ? null : info.getTabListDisplayName();
		if (shown == null) return null;
		return shown.visit((style, text) -> {
			int at = text.indexOf(own);
			if (at < 0) return Optional.<Component>empty();
			String code = NameFinder.carry(text.substring(0, at));
			if (!code.isEmpty()) return Optional.<Component>of(Component.literal(code + own));
			return Optional.<Component>of(Component.literal(own).withStyle(style.getColor() == null ? Style.EMPTY : Style.EMPTY.withColor(style.getColor())));
		}, Style.EMPTY).orElse(null);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
