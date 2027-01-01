package dev.skysurveyor.screen;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

import dev.skysurveyor.card.CardShafts;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.card.ShareCard.Row;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

// the card in game pixels: the player in a shaft over his numbers on the left, the session on the right
final class CardPaint {
	static final int W = 480;
	static final int H = 320;
	static final int LEFT = 118;
	static final int FIGURE = 112;
	private static final int PAD = 14;
	private static final int LEFT_PANEL = 156;
	static final int PICTURE = H - LEFT_PANEL;
	private static final int INSIDE = W - LEFT - 2 * PAD;
	private static final int TITLE = 12;
	private static final int ROW = 11;
	private static final int SHAFT_ROW = 12;
	private static final int HEAD = 42;
	private static final int USUAL = 43;
	private static final int COLUMN_GAP = 9;
	private static final int SIDES_GAP = 16;
	private static final int MOST_ROWS = 6;
	private static final int LEAST_GAP = 6;
	private static final int SLOT = 18;
	private static final int SLOTS_ACROSS = 5;
	private static final int MOST_SLOTS = 10;
	private static final int BACK = 0xFF141414;
	private static final int EDGE = 0x30FFFFFF;
	private static final int LINE = 0x24FFFFFF;
	private static final int SLOT_BACK = 0x50000000;
	private static final int TAG = 0x80000000;
	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

	// a picture that is exactly as many pixels as it takes up on the screen
	record Picture(Identifier id, int width, int height) {
	}

	private final Font font = Minecraft.getInstance().font;
	private final ItemIcons icons = new ItemIcons();
	private final ShareCard card;
	private final List<Component> names;

	// the names from long to short
	CardPaint(ShareCard card, List<Component> names) {
		this.card = card;
		this.names = names;
	}

	void draw(GuiGraphicsExtractor g, Picture shaft, Picture figure, int pixel) {
		g.fill(0, 0, W, H, BACK);
		if (shaft != null) picture(g, shaft, 0, 0, pixel);
		panel(g, 0, PICTURE, LEFT, LEFT_PANEL);
		if (figure != null) picture(g, figure, (LEFT * pixel - figure.width()) / 2, PICTURE * pixel - figure.height(), pixel);
		nameTag(g);
		numbers(g);
		panel(g, LEFT, 0, W - LEFT, H);
		session(g);
	}

	private void nameTag(GuiGraphicsExtractor g) {
		int room = LEFT - 6;
		Component name = names.stream().filter(shorter -> font.width(shorter) <= room).findFirst().orElse(names.getLast());
		float size = Math.min(1, room / (float) font.width(name));
		int width = Math.round(font.width(name) * size) + 4;
		int x = (LEFT - width) / 2;
		int y = PICTURE - FIGURE - 14;
		g.fill(x, y, x + width, y + 10, TAG);
		scaled(g, x + 2, y + 1 + 4 * (1 - size), size, name);
	}

	private void numbers(GuiGraphicsExtractor g) {
		int width = LEFT - 2 * PAD;
		int y = PICTURE + PAD;
		text(g, "§fSession", PAD, y);
		y = rows(g, card.numbers(), PAD, y + TITLE, width);
		g.fill(PAD, y + 6, PAD + width, y + 7, LINE);
		y += 13;
		text(g, "§fCorpse loot", PAD, y);
		y += TITLE;
		List<ItemCount> loot = card.loot();
		if (loot.isEmpty()) text(g, "§7None", PAD, y + 1);
		int shown = loot.size() > MOST_SLOTS ? MOST_SLOTS - 1 : loot.size();
		for (int i = 0; i < shown; i++) {
			ItemCount item = loot.get(i);
			int x = slot(g, i, y);
			g.item(icons.stack(item.item()), x + 1, y + i / SLOTS_ACROSS * SLOT + 1);
			if (item.count() > 1) count(g, item.count() < 1000 ? Format.number(item.count()) : Coins.whole(item.count()), i, y);
		}
		if (shown == loot.size()) return;
		slot(g, shown, y);
		count(g, "+" + (loot.size() - shown), shown, y);
	}

	private static int slot(GuiGraphicsExtractor g, int index, int top) {
		int x = PAD + index % SLOTS_ACROSS * SLOT;
		int y = top + index / SLOTS_ACROSS * SLOT;
		g.fill(x, y, x + SLOT, y + SLOT, SLOT_BACK);
		outline(g, x, y, SLOT, SLOT);
		return x;
	}

	private void count(GuiGraphicsExtractor g, String count, int index, int top) {
		int right = PAD + (index % SLOTS_ACROSS + 1) * SLOT;
		text(g, "§f" + count, right - font.width(count), top + (index / SLOTS_ACROSS + 1) * SLOT - 9);
	}

	// what is left of the height goes between the sections, evenly
	private void session(GuiGraphicsExtractor g) {
		int x = LEFT + PAD;
		head(g, x, PAD);
		int table = TITLE + card.shafts().rows().size() * SHAFT_ROW;
		int from = TITLE + (card.from().size() + 1) / 2 * ROW;
		int room = H - 2 * PAD - HEAD - table - from - 3;
		int fits = Math.clamp((room - 6 * LEAST_GAP - (card.usual() == null ? TITLE : USUAL)) / ROW, 0, MOST_ROWS);
		int middle = middle(fits);
		int spare = room - middle;
		int y = PAD + HEAD;
		y = line(g, x, y, spare, 0);
		table(g, x, y);
		y = line(g, x, y + table, spare, 1);
		if (card.usual() == null) gathered(g, x, y, fits);
		else usual(g, x, y, fits);
		y = line(g, x, y + middle, spare, 2);
		text(g, "§fCoins from", x, y);
		int half = (card.from().size() + 1) / 2;
		sides(g, card.from().subList(0, half), card.from().subList(half, card.from().size()), x, y + TITLE);
	}

	private int middle(int fits) {
		if (card.usual() == null) return TITLE + Math.min(fits, Math.max(card.mined().size(), card.corpses().size())) * ROW;
		return USUAL + Math.min(fits, Math.max(card.usual().well().size(), card.usual().wrong().size())) * ROW;
	}

	private static int line(GuiGraphicsExtractor g, int x, int y, int spare, int index) {
		int above = spare * (2 * index + 1) / 6 - spare * 2 * index / 6;
		int below = spare * (2 * index + 2) / 6 - spare * (2 * index + 1) / 6;
		g.fill(x, y + above, x + INSIDE, y + above + 1, LINE);
		return y + above + 1 + below;
	}

	private void head(GuiGraphicsExtractor g, int x, int y) {
		String when = "§f" + DAY.format(Instant.ofEpochMilli(card.start()).atZone(ZoneId.systemDefault())) + ", " + Format.duration(card.timeMillis());
		text(g, when, x, y);
		String fiesta = !card.fiesta().any() ? "" : "§6Mining Fiesta" + (card.fiesta().all() ? "" : " §7" + card.fiesta().shafts() + " of " + card.fiesta().known());
		String place = card.place() == null ? "" : "§f" + card.place();
		String both = fiesta + (fiesta.isEmpty() || place.isEmpty() ? "" : "   ") + place;
		right(g, font.width(when) + COLUMN_GAP + font.width(both) <= INSIDE ? both : fiesta, x + INSIDE, y);
		scaled(g, x, y + 18, 3, Component.literal(card.coins()));
		if (card.perHour() == null) return;
		Component rate = Component.literal(card.perHour() + "§f / h");
		scaled(g, x + INSIDE - font.width(rate) * 2, y + 22, 2, rate);
	}

	private void table(GuiGraphicsExtractor g, int x, int y) {
		CardShafts shafts = card.shafts();
		List<List<String>> lines = new ArrayList<>();
		lines.add(line("§7Shaft", "§7Inside", card.typeTitles(), "§7" + shafts.minedTitle(), "§7Coins"));
		for (CardShafts.Row row : shafts.rows()) lines.add(line(row.name(), row.inside(), row.corpses(), row.mined(), row.coins()));
		if (width(lines, 0) > nameRoom(lines)) {
			// a colour and a letter, as the journal writes corpses when there is little room
			List<String> letters = card.typeTitles().stream().map(title -> title.substring(0, 3)).toList();
			lines.set(0, line("§7Shaft", "§7Inside", letters, "§7" + shafts.minedTitle(), "§7Coins"));
		}
		int room = nameRoom(lines);
		for (int row = 0; row < lines.size(); row++) {
			List<String> cells = lines.get(row);
			int ty = y + row * SHAFT_ROW + (row == 0 ? 0 : 1);
			text(g, ScreenParts.clip(font, cells.getFirst(), room), x, ty);
			int end = x + INSIDE;
			for (int column = cells.size() - 1; column > 0; column--) {
				right(g, cells.get(column), end, ty);
				end -= width(lines, column) + COLUMN_GAP;
			}
		}
	}

	private static List<String> line(String name, String inside, List<String> corpses, String mined, String coins) {
		List<String> line = new ArrayList<>(List.of(name, inside));
		line.addAll(corpses);
		line.add(mined);
		line.add(coins);
		return line;
	}

	private int nameRoom(List<List<String>> lines) {
		int room = INSIDE;
		for (int column = 1; column < lines.getFirst().size(); column++) room -= width(lines, column) + COLUMN_GAP;
		return room;
	}

	private int width(List<List<String>> lines, int column) {
		return lines.stream().mapToInt(line -> font.width(line.get(column))).max().orElse(0);
	}

	private void usual(GuiGraphicsExtractor g, int x, int y, int fits) {
		ShareCard.Usual usual = card.usual();
		text(g, "§fAgainst your usual", x, y);
		right(g, usual.difference(), x + INSIDE, y);
		List<String> kinds = usual.kinds().stream().map(kind -> "§7" + kind.name() + " " + kind.value()).toList();
		int between = (INSIDE - kinds.stream().mapToInt(font::width).sum()) / (kinds.size() - 1);
		int kx = x;
		for (String kind : kinds.subList(0, kinds.size() - 1)) {
			text(g, kind, kx, y + 14);
			kx += font.width(kind) + between;
		}
		right(g, kinds.getLast(), x + INSIDE, y + 14);
		if (fits == 0) return;
		text(g, "§aWent well", x, y + 31);
		text(g, "§cWent wrong", secondSide(x), y + 31);
		sides(g, most(usual.well(), fits), most(usual.wrong(), fits), x, y + USUAL);
	}

	private static List<Row> most(List<Row> rows, int fits) {
		return rows.subList(0, Math.min(rows.size(), fits));
	}

	private void gathered(GuiGraphicsExtractor g, int x, int y, int fits) {
		if (!card.mined().isEmpty()) text(g, "§fMined", x, y);
		if (!card.corpses().isEmpty()) text(g, "§fCorpses looted", secondSide(x), y);
		sides(g, most(card.mined(), fits), most(card.corpses(), fits), x, y + TITLE);
	}

	private static int secondSide(int x) {
		return x + (INSIDE + SIDES_GAP) / 2;
	}

	private void sides(GuiGraphicsExtractor g, List<Row> left, List<Row> right, int x, int y) {
		int width = (INSIDE - SIDES_GAP) / 2;
		rows(g, left, x, y, width);
		rows(g, right, secondSide(x), y, width);
	}

	private int rows(GuiGraphicsExtractor g, List<Row> rows, int x, int y, int width) {
		for (Row row : rows) {
			int room = width - font.width(row.value()) - 4;
			text(g, ScreenParts.clip(font, "§7" + row.name(), room), x, y + 1);
			right(g, row.value(), x + width, y + 1);
			y += ROW;
		}
		return y;
	}

	private static void panel(GuiGraphicsExtractor g, int x, int y, int width, int height) {
		g.fill(x, y, x + width, y + height, BACK);
		outline(g, x, y, width, height);
	}

	private static void outline(GuiGraphicsExtractor g, int x, int y, int width, int height) {
		g.fill(x, y, x + width, y + 1, EDGE);
		g.fill(x, y + height - 1, x + width, y + height, EDGE);
		g.fill(x, y + 1, x + 1, y + height - 1, EDGE);
		g.fill(x + width - 1, y + 1, x + width, y + height - 1, EDGE);
	}

	private void text(GuiGraphicsExtractor g, String value, int x, int y) {
		g.text(font, Parts.readable(Component.literal(value)), x, y, -1, true);
	}

	private void right(GuiGraphicsExtractor g, String value, int right, int y) {
		text(g, value, right - font.width(value), y);
	}

	private void scaled(GuiGraphicsExtractor g, float x, float y, float size, Component value) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.translate(x, y);
		pose.scale(size);
		g.text(font, value, 0, 0, -1, true);
		pose.popMatrix();
	}

	// x and y in the picture's own pixels
	private static void picture(GuiGraphicsExtractor g, Picture picture, int x, int y, int pixel) {
		Matrix3x2fStack pose = g.pose();
		pose.pushMatrix();
		pose.scale(1f / pixel);
		g.blit(RenderPipelines.GUI_TEXTURED, picture.id(), x, y, 0, 0, picture.width(), picture.height(), picture.width(), picture.height());
		pose.popMatrix();
	}
}
