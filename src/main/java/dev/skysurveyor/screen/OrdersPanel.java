package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.ItemPrice;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.BazaarOrders;
import dev.skysurveyor.sell.BazaarOrders.Offer;
import dev.skysurveyor.sell.PanelLayout;
import dev.skysurveyor.sell.SackText;
import dev.skysurveyor.sell.SellAdvice.Tip;
import dev.skysurveyor.sell.SellPlan;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.TextUtil;

// beside Hypixel's Manage Orders menu, only to read: a click on it does what it did without the panel
public final class OrdersPanel {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GOLD = 0xFFFFAA00;
	private static final int GREEN = 0xFF55FF55;
	private static final int RED = 0xFFFF5555;
	private static final int HEAD = 24;
	private static final int LINE = 12;
	private static final int FOOT_GAP = 5;
	private static final int ICON = 20;
	private static final int GAP = 6;
	private static final long RECHECK_MS = 250;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();

	// the lowest sell offer by item name, set by the game test
	public static volatile Function<String, Double> lowest;

	private static List<Tip> tip;

	private final AbstractContainerScreen<?> screen;
	private Read read;
	private boolean refreshed;

	// stacks = the menu's own items, in the order the offers' slots count in
	private record Read(long at, BazaarOrders orders, List<ItemStack> stacks) {
	}

	// one per open menu: a static screen would keep the whole world in memory after it closes
	private OrdersPanel(AbstractContainerScreen<?> screen) {
		this.screen = screen;
	}

	// Fabric drops a screen's events on every init, so this runs again after each one
	public static void onInit(Screen screen) {
		AbstractContainerScreen<?> container = GameText.container(screen);
		if (container == null || !BazaarOrders.isMenu(PATTERNS, TextUtil.toLegacy(screen.getTitle()))) return;
		OrdersPanel panel = new OrdersPanel(container);
		ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, delta) -> {
			tip = null;
			Guard.run("orders panel", () -> panel.draw(graphics, mouseX, mouseY));
		});
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Guard.run("orders panel tip", () -> {
			if (tip != null) PanelTip.draw(graphics, tip, mouseX, mouseY);
		}));
	}

	private void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		MoneySettings money = Surveyor.MONEY.settings();
		if (!money.ordersPanel() || lowest == null && !Surveyor.EFFECTS.onSkyblock()) return;
		refreshPrices();
		Read now = read(money);
		if (now.orders() == null || now.orders().isEmpty()) return;
		AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
		int rows = now.orders().offers().size();
		int foot = footLines(now.orders()) * LINE;
		if (foot > 0) foot += FOOT_GAP;
		int room = (a.skysurveyor$getImageHeight() - HEAD - foot - PanelLayout.PAD_Y) / PanelLayout.ROW;
		int shown = Math.min(rows, room);
		int height = HEAD + shown * PanelLayout.ROW + foot + PanelLayout.PAD_Y;
		PanelLayout.Box box = PanelLayout.beside(a.skysurveyor$getLeftPos(), a.skysurveyor$getTopPos(), a.skysurveyor$getImageWidth(), height, screen.width);
		if (box != null) new Paint(g, Minecraft.getInstance().font, box, mouseX, mouseY).paint(now, shown);
	}

	private static int footLines(BazaarOrders orders) {
		if (orders.offers().isEmpty()) return 0;
		return (orders.toClaim() > 0 ? 1 : 0) + (orders.inBuyOrders() > 0 ? 1 : 0);
	}

	private void refreshPrices() {
		if (refreshed) return;
		refreshed = true;
		if (lowest == null && System.currentTimeMillis() - Surveyor.MONEY.book().bazaarAt() > LiveMoney.BAZAAR_MAX_AGE) Surveyor.MONEY.refresh();
	}

	private Read read(MoneySettings money) {
		long now = System.currentTimeMillis();
		if (read != null && now - read.at() < RECHECK_MS) return read;
		List<SackText.Slot> slots = new ArrayList<>();
		List<ItemStack> stacks = new ArrayList<>();
		for (Slot slot : screen.getMenu().slots) {
			ItemStack stack = slot.getItem();
			if (slot.container instanceof Inventory || stack.isEmpty()) continue;
			slots.add(new SackText.Slot(TextUtil.toLegacy(stack.getHoverName()), GameText.lore(stack)));
			stacks.add(stack);
		}
		double tax = SellPlan.tax(Surveyor.SACKS.book().sellSacks(), money.taxFactor());
		read = new Read(now, BazaarOrders.read(PATTERNS, slots, tax), stacks);
		return read;
	}

	private static Double lowest(String item) {
		if (lowest != null) return lowest.apply(item);
		PriceBook book = Surveyor.MONEY.book();
		String id = System.currentTimeMillis() - book.bazaarAt() > LiveMoney.BAZAAR_MAX_AGE ? null : Surveyor.MONEY.ids().id(item);
		ItemPrice price = id == null ? null : book.get(id);
		return price == null ? null : price.sellOffer();
	}

	private record Paint(GuiGraphicsExtractor g, Font font, PanelLayout.Box box, int mouseX, int mouseY) {
		private int pad() {
			return box.w() < PanelLayout.WIDE ? 4 : 6;
		}

		private int left() {
			return box.x() + pad();
		}

		private int right() {
			return box.x() + box.w() - pad();
		}

		private boolean over(int y, int h) {
			return new PanelLayout.Box(box.x(), y, box.w(), h).contains(mouseX, mouseY);
		}

		void paint(Read read, int room) {
			BazaarOrders orders = read.orders();
			Parts.panelOnHud(g, box.x(), box.y(), box.w(), box.h());
			boolean onlyBuying = orders.offers().isEmpty();
			head(onlyBuying ? "Buy orders" : "If it all sells", onlyBuying ? orders.inBuyOrders() : orders.ifAllSells());
			if (over(box.y(), HEAD)) tip = onlyBuying ? buyTip(orders) : List.of(new Tip("After tax", null));
			int y = box.y() + HEAD;
			List<Offer> offers = orders.offers();
			int rows = offers.size() > room ? room - 1 : room;
			for (Offer offer : offers.subList(0, rows)) {
				row(offer, read.stacks().get(offer.slot()), y);
				y += PanelLayout.ROW;
			}
			if (rows < offers.size()) {
				more(offers.subList(rows, offers.size()), y);
				y += PanelLayout.ROW;
			}
			if (onlyBuying) return;
			y += FOOT_GAP;
			if (orders.toClaim() > 0) {
				line("To claim", orders.toClaim(), GREEN, y);
				y += LINE;
			}
			if (orders.inBuyOrders() > 0) {
				line("Buy orders", orders.inBuyOrders(), GOLD, y);
				if (over(y - 2, LINE)) tip = buyTip(orders);
			}
		}

		private void head(String title, double coins) {
			g.text(font, title, left(), box.y() + 8, WHITE, true);
			String total = "§6" + Coins.format(coins);
			int room = right() - left() - font.width(title) - GAP;
			BigText.draw(g, font, total, right() - BigText.width(font, total, room), box.y() + 4, room);
		}

		private void row(Offer offer, ItemStack stack, int y) {
			Double low = lowest(offer.item());
			boolean undercut = offer.undercut(low);
			strip(y);
			if (over(y, PanelLayout.ROW)) tip = offerTip(offer, low, undercut);
			g.item(stack, left(), y + 1);
			if (offer.left() > 0) g.itemDecorations(font, stack, left(), y + 1, Coins.whole(offer.left()));
			String coins = Coins.format(offer.coins());
			int end = right() - font.width(coins);
			g.text(font, coins, end, y + 5, offer.left() > 0 ? GOLD : GREEN, true);
			end -= GAP;
			int nameX = left() + ICON;
			String name = ItemNames.current().styled(offer.item()).replace(" Gemstone", "");
			if (undercut) end = undercut(end, font.width(name), y);
			g.text(font, ScreenParts.clip(font, name, end - nameX), nameX, y + 5, WHITE, true);
		}

		// where the room for the name ends
		private int undercut(int end, int nameWidth, int y) {
			String mark = nameWidth + GAP + font.width("Undercut") <= end - left() - ICON ? "Undercut" : "!";
			int x = end - font.width(mark);
			g.text(font, mark, x, y + 5, RED, true);
			return x - GAP;
		}

		private void more(List<Offer> rest, int y) {
			strip(y);
			double sum = 0;
			boolean undercut = false;
			List<Tip> lines = new ArrayList<>();
			for (Offer offer : rest) {
				boolean under = offer.undercut(lowest(offer.item()));
				undercut |= under;
				sum += offer.coins();
				lines.add(new Tip(ItemNames.current().styled(offer.item()), (under ? "§cUndercut  " : "") + "§6" + Coins.format(offer.coins())));
			}
			String text = rest.size() + " more";
			g.text(font, "§7" + text, left() + ICON, y + 5, WHITE, true);
			String coins = Coins.format(sum);
			int end = right() - font.width(coins);
			g.text(font, coins, end, y + 5, GOLD, true);
			if (undercut) undercut(end - GAP, font.width(text), y);
			if (over(y, PanelLayout.ROW)) tip = lines;
		}

		private void strip(int y) {
			int inset = pad() / 2;
			Parts.row(g, box.x() + inset, y, box.w() - 2 * inset, PanelLayout.ROW);
			if (over(y, PanelLayout.ROW)) g.fill(box.x() + inset, y, box.x() + box.w() - inset, y + PanelLayout.ROW, HoverFlow.ROW);
		}

		private void line(String label, double coins, int colour, int y) {
			g.text(font, "§7" + label, left(), y, WHITE, true);
			String value = Coins.format(coins);
			g.text(font, value, right() - font.width(value), y, colour, true);
		}

		private static List<Tip> offerTip(Offer offer, Double low, boolean undercut) {
			List<Tip> lines = new ArrayList<>();
			lines.add(new Tip(ItemNames.current().styled(offer.item()), null));
			if (offer.left() > 0) {
				lines.add(new Tip("§7Left to sell", Format.number(offer.left())));
				lines.add(new Tip("§7Your price", "§6" + price(offer.each())));
				if (undercut) lines.add(new Tip("§7Lowest offer", "§c" + price(low)));
			}
			if (offer.toClaim() > 0) lines.add(new Tip("§7To claim", "§a" + Coins.format(offer.toClaim())));
			return lines;
		}

		private static List<Tip> buyTip(BazaarOrders orders) {
			List<Tip> lines = new ArrayList<>();
			if (orders.buying() > 0) lines.add(new Tip("§7Not bought yet", "§6" + Coins.format(orders.buying())));
			if (orders.bought() > 0) lines.add(new Tip("§7Items to claim", "§6" + Coins.format(orders.bought())));
			return lines;
		}

		// offers differ by 0.1, so the tenth has to show
		private static String price(double coins) {
			return String.format(Locale.ROOT, "%,.1f", coins);
		}
	}
}
