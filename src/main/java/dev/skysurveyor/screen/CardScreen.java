package dev.skysurveyor.screen;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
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
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.mixin.ToastManagerAccessor;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

public final class CardScreen extends Screen implements ModScreen {
	public static final int W = 1200;
	public static final int H = 616;
	private static final int M = 16;
	private static final int G = 10;
	private static final int LW = 330;
	private static final int RX = M + LW + G;
	private static final int RW = W - RX - M;
	private static final int FIG_H = 470;
	private static final int TOP_H = 232;
	private static final int TABLE_Y = M + TOP_H + G;
	private static final int[] COLUMNS = {202, 108, 96, 116, 72, 60, 96, 54};
	private static final String[] TITLES = {"Shaft", "Spawn", "Inside", "Corpses", "Mined", "Eff.", "Coins", "Cold"};
	private static final boolean[] RIGHT = {false, false, true, false, true, true, true, false};
	private static final int BACK = 0xFF1C1D21;
	private static final int PANEL = 0x80000000;
	private static final int EDGE = 0x29FFFFFF;
	private static final int LINE = 0x14FFFFFF;
	private static final int ZEBRA = 0x09FFFFFF;
	private static final int TAG = 0x40000000;
	private static final int FASTER = 0xCC55FF55;
	private static final int SLOWER = 0xCC777777;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
	private static final ItemSprite ROCKET = ItemSprite.item("firework_rocket");
	private static final ItemSprite HONEY = ItemSprite.item("honey_bottle");
	private static final Identifier FIGURE = id("figure");
	private static final Identifier FLASK_BIG = id("flask_24");
	private static final Identifier FLASK_SMALL = id("flask_18");
	private static final Identifier MARK = id("mark");

	private record Texture(Identifier id, int width, int height) {
	}

	private final Screen parent;
	private final ShareCard card;
	private final Component name;
	private final ZoneId zone = ZoneId.systemDefault();
	private Texture figure;
	private Texture flaskBig;
	private Texture flaskSmall;
	private Texture mark;
	private boolean loading;
	private boolean ready;
	private int readyFrames;
	private boolean captured;
	private String status;
	private Path saved;
	private Path notCopied;
	private int originX;
	private int originY;
	private int shown; // 2 = full size, 1 = half, 0 = the window is too small

	public CardScreen(Screen parent, ShareCard card, Component name) {
		super(Component.literal("Card"));
		this.parent = parent;
		this.card = card;
		this.name = name;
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
		boolean flask = card.cells().stream().anyMatch(cell -> cell.id().equals("flask")) || card.rows().stream().anyMatch(ShareCard.Row::flask);
		Guard.run("card load", () -> load(flask));
	}

	private void load(boolean flask) {
		CompletableFuture<Void> figureLoad = LiveCard.ownSkin().thenCompose(skin -> skin == null ? CompletableFuture.<SkinFill.Layer>completedFuture(null)
				: LiveCard.pose(skin.slim() ? "hero-slim" : "hero", true).thenApplyAsync(pose -> pose == null ? null : figure(skin, pose), Util.backgroundExecutor()))
				.exceptionally(error -> null).thenAccept(layer -> loaded("card figure", () -> figure = upload(FIGURE, layer)));
		CompletableFuture<Void> flaskLoad = !flask ? CompletableFuture.completedFuture(null)
				: LiveCard.flaskSkin().thenCombine(LiveCard.pose("headicon", false), (skin, pose) -> skin == null || pose == null ? null
				: Guard.get("card flask fill", () -> Resample.square(SkinFill.fill(skin, pose)), () -> null)).exceptionally(error -> null)
				.thenAccept(head -> loaded("card flask", () -> {
					if (head == null) return;
					flaskBig = upload(FLASK_BIG, Resample.area(head, 24, 24));
					flaskSmall = upload(FLASK_SMALL, Resample.area(head, 18, 18));
				}));
		CompletableFuture<Void> markLoad = LiveCard.resource("/assets/skysurveyor/icon.png").exceptionally(error -> null)
				.thenAccept(icon -> loaded("card mark", () -> mark = icon == null ? null : upload(MARK, Resample.area(icon, 16, 16))));
		CompletableFuture.allOf(figureLoad, flaskLoad, markLoad).whenComplete((done, error) -> minecraft.execute(() -> ready = true));
	}

	private static SkinFill.Layer figure(LiveCard.Skin skin, SkinFill.Pose pose) {
		return Guard.get("card figure fill", () -> {
			SkinFill.Layer full = SkinFill.fill(skin.argb(), pose);
			return Resample.area(full, (int) Math.round(full.width() * (double) FIG_H / full.height()), FIG_H);
		}, () -> null);
	}

	private void loaded(String what, Runnable apply) {
		Minecraft.getInstance().execute(() -> Guard.run(what, apply));
	}

	private Texture upload(Identifier id, SkinFill.Layer layer) {
		if (layer == null) return null;
		NativeImage image = new NativeImage(layer.width(), layer.height(), false);
		for (int y = 0; y < layer.height(); y++) {
			for (int x = 0; x < layer.width(); x++) image.setPixel(x, y, layer.argb()[y * layer.width() + x]);
		}
		Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, image));
		return new Texture(id, layer.width(), layer.height());
	}

	@Override
	public void removed() {
		Guard.run("card textures", () -> {
			for (Identifier id : new Identifier[] {FIGURE, FLASK_BIG, FLASK_SMALL, MARK}) Minecraft.getInstance().getTextureManager().release(id);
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
		int room = 40 * scale;
		int wasShown = shown;
		int wasX = originX;
		int wasY = originY;
		if (windowWidth >= W && windowHeight >= H + room) shown = 2;
		else if (windowWidth >= W / 2 && windowHeight >= H / 2 + room) shown = 1;
		else shown = 0;
		originX = (windowWidth - W * shown / 2) / 2;
		originY = Math.max(0, (windowHeight - H * shown / 2 - room) / 2);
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
		int cardHeight = H * shown / 2;
		Matrix3x2fStack pose = graphics.pose();
		pose.pushMatrix();
		pose.translate(originX / (float) scale, originY / (float) scale);
		pose.scale(shown / 2f / scale);
		drawCard(graphics);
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
		ZonedDateTime time = Instant.now().atZone(zone);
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

	private static NativeImage crop(NativeImage image, int x0, int y0, int shown) {
		int up = 2 / shown;
		NativeImage out = new NativeImage(W, H, false);
		for (int y = 0; y < H; y++) {
			for (int x = 0; x < W; x++) out.setPixel(x, y, image.getPixel(x0 + x / up, y0 + y / up));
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
		int y = (originY + H * shown / 2) / minecraft.getWindow().getGuiScale() + 16;
		addRenderableWidget(Button.builder(Component.literal("Open folder"), b -> Guard.run("card folder", () -> McCompat.openPath(folder)))
				.bounds(width / 2 - 40, y, 80, 20).build());
	}

	private void drawCard(GuiGraphicsExtractor g) {
		g.fill(0, 0, W, H, BACK);
		drawSkinPanel(g);
		drawTop(g);
		drawTable(g);
	}

	private void drawSkinPanel(GuiGraphicsExtractor g) {
		panel(g, M, M, LW, H - 2 * M);
		if (figure != null) {
			int x = M + (LW - figure.width()) / 2;
			blit(g, figure, x, H - M - 48 - FIG_H);
		}
		int size = font.width(name) * 3 + 8 > LW - 6 ? 16 : 24;
		int tagWidth = font.width(name) * size / 8 + 8;
		int tagX = M + LW / 2 - tagWidth / 2;
		int tagY = M + 24 + (24 - size) / 2;
		g.fill(tagX, tagY, tagX + tagWidth, tagY + size + 6, TAG);
		text(g, name, tagX + 4, tagY + 4, size);
		String surveyor = "§8Surveyor";
		int markWidth = 16 + 8 + textWidth(surveyor, 16);
		int markX = M + LW / 2 - markWidth / 2;
		int markY = H - M - 34;
		if (mark != null) blit(g, mark, markX, markY);
		text(g, surveyor, markX + 24, markY, 16);
	}

	private void drawTop(GuiGraphicsExtractor g) {
		panel(g, RX, M, RW, TOP_H);
		int x = RX + 2;
		int y = M + 2;
		String line = "§7" + DAY.format(Instant.ofEpochMilli(card.start()).atZone(zone)) + ", " + clock(card.start()) + " to " + clock(card.end()) + ", §f"
				+ Format.duration(card.timeMillis()) + (card.breakMillis() > 0 ? "§7 without breaks, §f" : "§7, §f") + card.shafts() + (card.shafts() == 1 ? " shaft" : " shafts");
		text(g, line, x + 24, y + 22, 16);
		if (card.fiesta().any()) {
			int fx = x + 24 + textWidth(line, 16) + 18;
			ROCKET.draw(g, fx, y + 22, 16);
			String fiesta = "§6Mining Fiesta" + (card.fiesta().all() ? "" : "§7 " + card.fiesta().shafts() + " of " + card.fiesta().known());
			text(g, fiesta, fx + 22, y + 22, 16);
		}
		text(g, card.coins(), x + 24, y + 56, 64);
		text(g, rate(card.perHour()), x + 380, y + 58, 32);
		if (card.allTime() != null) text(g, "§7All time " + rate(card.allTime()), x + 380, y + 102, 16);
		int stripY = y + TOP_H - 4 - 84;
		g.fill(x, stripY, x + RW - 4, stripY + 2, LINE);
		int cells = card.cells().size();
		int cellWidth = (RW - 4) / cells;
		for (int i = 0; i < cells; i++) {
			ShareCard.Cell cell = card.cells().get(i);
			int cx = x + i * cellWidth;
			if (i > 0) g.fill(cx, stripY + 2, cx + 2, stripY + 84, LINE);
			int left = cx + (i > 0 ? 2 : 0) + 20;
			int top = stripY + 2 + 15;
			text(g, "§7" + cell.label(), left, top, 16);
			if (cell.id().equals("flask")) {
				flask(g, flaskBig, left, top + 28, 24);
				text(g, cell.value(), left + 32, top + 28, 24);
			} else {
				text(g, cell.value(), left, top + 28, 24);
			}
		}
	}

	private static String rate(String coins) {
		return coins.startsWith("§8") ? coins : coins + "§6 / h";
	}

	private void drawTable(GuiGraphicsExtractor g) {
		int height = H - M - TABLE_Y;
		panel(g, RX, TABLE_Y, RW, height);
		int x = RX + 2 + 8;
		int y = TABLE_Y + 2 + 10;
		for (int c = 0; c < TITLES.length; c++) cellText(g, c, "§7" + TITLES[c], x, y + 9);
		y += 34;
		int index = 0;
		for (ShareCard.Row row : card.rows()) {
			if (index % 2 == 0) g.fill(RX + 2, y, RX + RW - 2, y + 32, ZEBRA);
			drawRow(g, row, x, y);
			y += 32;
			index++;
		}
		if (card.more() > 0) {
			if (index % 2 == 0) g.fill(RX + 2, y, RX + RW - 2, y + 32, ZEBRA);
			text(g, "§7+ " + card.more() + " more", x, y + 8, 16);
		}
	}

	private void drawRow(GuiGraphicsExtractor g, ShareCard.Row row, int x, int y) {
		int ty = y + 8;
		boolean someFiesta = row.fiesta() && !card.fiesta().all();
		// without graphics icons() only measures
		int extras = icons(null, row, someFiesta, 0, y);
		String name = ScreenParts.clip(value -> textWidth(value, 16), row.name(), COLUMNS[0] - 12 - extras);
		text(g, name, x, ty, 16);
		icons(g, row, someFiesta, x + textWidth(name, 16), y);
		int spawnX = columnX(x, 1);
		text(g, row.spawn(), spawnX, ty, 16);
		if (row.spawnMillis() != null) {
			int bar = Math.max(1, (int) Math.round(row.bar() * 28));
			g.fill(spawnX + 74, y + 13, spawnX + 74 + bar, y + 19, row.faster() ? FASTER : SLOWER);
		}
		cellText(g, 2, row.inside(), x, ty);
		cellText(g, 3, ScreenParts.clip(value -> textWidth(value, 16), row.corpses(), COLUMNS[3] - 12), x, ty);
		cellText(g, 4, row.mined(), x, ty);
		cellText(g, 5, row.efficiency(), x, ty);
		cellText(g, 6, row.coins(), x, ty);
		cellText(g, 7, row.cold(), x, ty);
	}

	private int icons(GuiGraphicsExtractor g, ShareCard.Row row, boolean someFiesta, int after, int y) {
		if (someFiesta) {
			if (g != null) ROCKET.draw(g, after + 10, y + 8, 16);
			after += 26;
		}
		if (row.flask()) {
			after += someFiesta ? 6 : 10;
			if (g != null) flask(g, flaskSmall, after, y + 7, 18);
			after += 18;
			if (row.flaskTime() != null) {
				if (g != null) text(g, row.flaskTime(), after + 6, y + 8, 16);
				after += 6 + textWidth(row.flaskTime(), 16);
			}
		}
		return after;
	}

	private static int columnX(int x, int column) {
		for (int c = 0; c < column; c++) x += COLUMNS[c];
		return x;
	}

	private void cellText(GuiGraphicsExtractor g, int column, String value, int x, int y) {
		int left = columnX(x, column);
		if (RIGHT[column]) {
			text(g, value, left + COLUMNS[column] - 14 - textWidth(value, 16), y, 16);
		} else {
			text(g, value, left + (column == 3 ? 4 : 0), y, 16);
		}
	}

	private void flask(GuiGraphicsExtractor g, Texture head, int x, int y, int size) {
		if (head != null) blit(g, head, x, y);
		else HONEY.draw(g, x, y, size);
	}

	private static void blit(GuiGraphicsExtractor g, Texture texture, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture.id(), x, y, 0, 0, texture.width(), texture.height(), texture.width(), texture.height());
	}

	private static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		g.fill(x, y, x + w, y + h, PANEL);
		g.fill(x, y, x + w, y + 2, EDGE);
		g.fill(x, y + h - 2, x + w, y + h, EDGE);
		g.fill(x, y + 2, x + 2, y + h - 2, EDGE);
		g.fill(x + w - 2, y + 2, x + w, y + h - 2, EDGE);
	}

	private void text(GuiGraphicsExtractor g, String value, int x, int y, int size) {
		scaled(g, x, y, size, () -> g.text(font, value, 0, 0, -1, true));
	}

	private void text(GuiGraphicsExtractor g, Component value, int x, int y, int size) {
		scaled(g, x, y, size, () -> g.text(font, value, 0, 0, -1, true));
	}

	private static void scaled(GuiGraphicsExtractor g, int x, int y, int size, Runnable draw) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(size / 8f);
		draw.run();
		pose.popMatrix();
	}

	private int textWidth(String value, int size) {
		return font.width(value) * size / 8;
	}

	private String clock(long millis) {
		return DayText.clock(millis, zone);
	}

	static void open(Screen parent, ShareCard card) {
		Minecraft mc = Minecraft.getInstance();
		String own = mc.getUser().getName();
		Component tag = Guard.get("card name",
				() -> nameTag(own, Surveyor.ownRank(mc.getUser().getProfileId()), Surveyor.BADGES.list().byUuid(mc.getUser().getProfileId()), tabName(mc, own)),
				() -> Component.literal("§7" + own));
		mc.gui.setScreen(new CardScreen(parent, card, tag));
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
