package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.PanelLayout;
import dev.skysurveyor.sell.SackBook;
import dev.skysurveyor.sell.SackText;
import dev.skysurveyor.sell.SellAdvice;
import dev.skysurveyor.sell.SellPlan;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.TextUtil;

// draws only, never sends; clicks inside it stay with it
public final class SellPanel {
	private static final int BACKGROUND = 0xF0131313;
	private static final int BORDER = 0xFF3B3B3B;
	private static final int HOVER = 0x1CFFFFFF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int YELLOW = 0xFFFFFF55;
	private static final long RECHECK_MS = 250;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final SackText TEXT = new SackText(PATTERNS);
	private static final SellAdvice ADVICE = new SellAdvice(PATTERNS);
	private static final SellPlan PLAN = new SellPlan(PATTERNS);

	public static volatile Supplier<Market> market;

	private static ItemIcons icons;
	private static ItemStack rest;
	private static Shown shown;
	private static Screen checked;
	private static long checkedAt;
	private static boolean bazaar;
	private static Key cachedKey;
	private static View cached;

	private record Shown(Screen screen, PanelLayout layout) {
	}

	private record Key(int sacks, int prices, MoneySettings money, int free, Supplier<Market> market) {
	}

	public record View(Plan plan, SellAdvice.Step next, Market market, double tax) {
	}

	private SellPanel() {
	}

	public static void register() {
		// fabric clears these each init
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> Guard.run("sell panel init", () -> {
			if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof InventoryScreen
					|| screen instanceof CreativeModeInventoryScreen) {
				return;
			}
			// under the deferred tooltip
			ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, delta) -> {
				shown = null;
				Guard.run("sell panel", () -> draw(container, graphics, mouseX, mouseY));
			});
			ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> Guard.get("sell panel click", () -> click(s, event.x(), event.y(), event.button()), () -> true));
			ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> Guard.get("sell panel release", () -> !inside(s, event.x(), event.y()), () -> true));
			ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> Guard.get("sell panel drag", () -> !inside(s, event.x(), event.y()), () -> true));
			ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, h, v) -> Guard.get("sell panel scroll", () -> !inside(s, x, y), () -> true));
		}));
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> Guard.run("sell tooltip", () -> tooltip(stack, lines)));
	}

	static boolean inside(Screen screen, double x, double y) {
		Shown now = shown;
		return now != null && now.screen() == screen && now.layout().contains(x, y);
	}

	private static boolean click(Screen screen, double x, double y, int button) {
		if (!inside(screen, x, y)) return true;
		String hit = shown.layout().hit(x, y);
		if (button != 0 || hit == null || hit.isEmpty()) return false;
		Surveyor.SETTINGS.change(s -> {
			MoneySettings money = s.money();
			return s.withMoney(switch (hit) {
				case "fold" -> money.withSellPlanFolded(!money.isSellPlanFolded());
				case "npc" -> money.withSellTo(!money.npcOn(), money.offerOn());
				case "offer" -> money.withSellTo(money.npcOn(), !money.offerOn());
				default -> money;
			});
		});
		return false;
	}

	private static boolean on(MoneySettings money) {
		return money.sellPlanOn() && !money.isIronman();
	}

	private static boolean bazaar(AbstractContainerScreen<?> screen) {
		long now = System.currentTimeMillis();
		if (screen == checked && now - checkedAt < RECHECK_MS) return bazaar;
		List<SackText.Slot> slots = new ArrayList<>();
		for (Slot slot : screen.getMenu().slots) {
			if (slot.container instanceof Inventory || slot.getItem().isEmpty()) continue;
			slots.add(new SackText.Slot(TextUtil.toLegacy(slot.getItem().getHoverName()), List.of()));
		}
		checked = screen;
		checkedAt = now;
		bazaar = TEXT.bazaar(slots);
		return bazaar;
	}

	private static int freeSlots() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		int free = 0;
		for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) if (stack.isEmpty()) free++;
		return free;
	}

	static View view(MoneySettings money) {
		SackBook book = Surveyor.SACKS.book();
		Supplier<Market> fixed = market;
		Key key = new Key(book.changes(), Surveyor.MONEY.priceChanges(), money, freeSlots(), fixed);
		if (key.equals(cachedKey)) return cached;
		PriceBook prices = Surveyor.MONEY.book();
		Market now = fixed != null ? fixed.get() : Market.of(prices, Map.of());
		double tax = SellPlan.tax(book.sellSacks(), money.taxFactor());
		boolean fresh = fixed == null && SellPlan.fresh(book.sellSacksAt(), prices.bazaarAt());
		Plan plan = PLAN.plan(book.held(), book.sellSacks(), fresh, now, tax, SellPlan.Ways.of(money), money.rules());
		SellAdvice.Step next = SellAdvice.next(plan, book::inventory, key.free(), book.counted());
		cachedKey = key;
		cached = new View(plan, next, now, tax);
		return cached;
	}

	private static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		MoneySettings money = Surveyor.MONEY.settings();
		if (!on(money) || !bazaar(screen)) return;
		AbstractContainerScreenAccessor at = (AbstractContainerScreenAccessor) screen;
		Font font = Minecraft.getInstance().font;
		PanelLayout layout = PanelLayout.of(at.skysurveyor$getLeftPos(), at.skysurveyor$getTopPos(), at.skysurveyor$getImageWidth(),
				at.skysurveyor$getImageHeight(), screen.width, money.isSellPlanFolded(), buttonWidth(font, "NPC"), buttonWidth(font, "Offer"));
		if (layout == null) return;
		paint(graphics, font, layout, view(money), money, mouseX, mouseY);
		shown = new Shown(screen, layout);
	}

	private static int buttonWidth(Font font, String text) {
		return font.width(text) + 8;
	}

	private static void paint(GuiGraphicsExtractor g, Font font, PanelLayout layout, View view, MoneySettings money, int mouseX, int mouseY) {
		PanelLayout.Box box = layout.panel();
		int x = box.x();
		int right = box.x() + box.w() - layout.pad();
		g.fill(x, box.y(), x + box.w(), box.y() + box.h(), BACKGROUND);
		g.outline(x, box.y(), box.w(), box.h(), BORDER);
		PanelLayout.Box title = layout.title();
		if (title.contains(mouseX, mouseY)) g.fill(x + 1, title.y() + 1, x + box.w() - 1, title.y() + title.h(), HOVER);
		int headY = box.y() + PanelLayout.PAD_Y;
		ItemSprite.SPYGLASS.draw(g, x + layout.pad(), headY, 16);
		Plan plan = view.plan();
		String total = plan.total() > 0 ? Coins.format(plan.total()) : "";
		g.text(font, total, right - font.width(total), headY + 4, 0xFFFFAA00, true);
		g.text(font, layout.narrow() ? "Plan" : "Sell plan", x + layout.pad() + 20, headY + 4, WHITE, true);
		if (layout.folded()) return;
		if (Math.round(plan.gain()) > 0) {
			String sub = "§a" + Coins.signed(plan.gain()) + (layout.narrow() ? "" : " §7over Sell Sacks Now");
			g.text(font, sub, x + layout.pad(), layout.subY(), WHITE, true);
		}
		button(g, font, layout.npc(), "NPC", money.npcOn(), mouseX, mouseY);
		button(g, font, layout.offer(), "Offer", money.offerOn(), mouseX, mouseY);
		rows(g, font, layout, plan);
		foot(g, font, layout, view.next());
	}

	private static void button(GuiGraphicsExtractor g, Font font, PanelLayout.Box b, String text, boolean on, int mouseX, int mouseY) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, PackButton.SPRITES.get(true, b.contains(mouseX, mouseY)), b.x(), b.y(), b.w(), b.h());
		g.text(font, text, b.x() + (b.w() - font.width(text) + 1) / 2, b.y() + (b.h() - 8) / 2, on ? YELLOW : WHITE, true);
	}

	private static void rows(GuiGraphicsExtractor g, Font font, PanelLayout layout, Plan plan) {
		if (icons == null) icons = new ItemIcons();
		List<Row> rows = plan.rows();
		int room = layout.rows();
		if (room <= 0) return;
		int gems = rows.size() + 1 > room ? Math.max(0, room - 2) : rows.size();
		int left = layout.panel().x() + layout.pad() + 1;
		int gainRight = layout.panel().x() + layout.panel().w() - layout.pad() - 1;
		double more = 0;
		for (int i = gems; i < rows.size(); i++) more += rows.get(i).gain();
		double biggest = more;
		for (Row row : rows) biggest = Math.max(biggest, row.gain());
		boolean millions = biggest >= 999_950;
		int gainColumn = font.width(gain(more, millions));
		int wayColumn = 0;
		for (int i = 0; i < gems; i++) {
			gainColumn = Math.max(gainColumn, font.width(gain(rows.get(i).gain(), millions)));
			wayColumn = Math.max(wayColumn, font.width(way(rows.get(i).best().way())));
		}
		int gap = layout.narrow() ? 3 : 6;
		int wayRight = gainRight - gainColumn - gap;
		int nameX = left + 20;
		int nameRoom = wayRight - wayColumn - gap - nameX;
		int y = layout.rowsY();
		for (int i = 0; i < gems; i++, y += PanelLayout.ROW) {
			Row row = rows.get(i);
			ItemStack stack = icons.stack(row.best().item());
			g.item(stack, left, y + 1);
			g.itemDecorations(font, stack, left, y + 1, Coins.whole(row.best().count()));
			String way = way(row.best().way());
			g.text(font, way, wayRight - font.width(way), y + 5, WHITE, true);
			String gain = gain(row.gain(), millions);
			g.text(font, gain, gainRight - font.width(gain), y + 5, 0xFF55FF55, true);
			g.text(font, fit(font, name(row.best().item(), layout.narrow()), nameRoom), nameX, y + 5, WHITE, true);
		}
		if (gems < rows.size() && room >= 2) {
			g.text(font, "§7" + (rows.size() - gems) + " more", nameX, y + 5, WHITE, true);
			String gain = gain(more, millions);
			g.text(font, gain, gainRight - font.width(gain), y + 5, 0xFF55FF55, true);
			y += PanelLayout.ROW;
		}
		if (rest == null) rest = new ItemStack(Items.CAULDRON);
		g.item(rest, left, y + 1);
		g.text(font, "§7Sell Sacks Now", left + 20, y + 5, WHITE, true);
		String sacks = Coins.format(plan.sacksAfter());
		g.text(font, sacks, gainRight - font.width(sacks), y + 5, 0xFFAAAAAA, true);
	}

	private static void foot(GuiGraphicsExtractor g, Font font, PanelLayout layout, SellAdvice.Step next) {
		int x = layout.panel().x() + layout.pad();
		int width = layout.panel().w() - 2 * layout.pad();
		g.fill(x, layout.footY(), x + width, layout.footY() + 1, HOVER);
		String step = "§e" + next.text();
		String line = "§7Next: " + step;
		if (font.width(line) > width) line = step;
		g.text(font, fit(font, line, width), x, layout.footY() + 3, WHITE, true);
	}

	static String name(String item, boolean narrow) {
		ItemNames names = ItemNames.current();
		String plain = SellAdvice.shortName(item);
		if (!narrow) return SellAdvice.shortName(names.styled(item));
		int space = plain.indexOf(' ');
		return "§" + names.color(item) + (space < 0 ? plain : plain.substring(space + 1));
	}

	static String gain(double coins, boolean millions) {
		return millions ? "+" + Format.decimal(coins / 1e6) + "M" : Coins.signed(coins);
	}

	private static String way(SellPlan.Way way) {
		return switch (way) {
			case NPC -> "NPC";
			case INSTA -> "Insta";
			case OFFER -> "Offer";
			case SACKS -> "";
		};
	}

	private static String fit(Font font, String text, int width) {
		if (font.width(text) <= width) return text;
		String cut = text;
		while (!cut.isEmpty() && font.width(cut + "…") > width) {
			cut = cut.substring(0, cut.length() - 1);
			if (cut.endsWith("§")) cut = cut.substring(0, cut.length() - 1);
		}
		return cut + "…";
	}

	private static void tooltip(ItemStack stack, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		MoneySettings money = Surveyor.MONEY.settings();
		if (stack.isEmpty() || !on(money) || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen) || screen instanceof InventoryScreen
				|| screen instanceof CreativeModeInventoryScreen) {
			return;
		}
		boolean own = false;
		for (Slot slot : screen.getMenu().slots) own |= !(slot.container instanceof Inventory) && slot.getItem() == stack;
		if (!own || !bazaar(screen)) return;
		SackText.Button button = TEXT.button(TextUtil.toLegacy(stack.getHoverName()));
		if (button == null) return;
		ItemLore itemLore = stack.get(DataComponents.LORE);
		List<String> lore = itemLore == null ? List.of() : itemLore.lines().stream().map(TextUtil::toLegacy).toList();
		View view = view(money);
		SellAdvice.Line line = switch (button) {
			case SELL_SACKS -> SellAdvice.sacksLine(view.plan(), view.next());
			case SELL_INVENTORY -> money.npcOn() ? SellAdvice.npcLine(ADVICE.inventoryLoss(TEXT.sellLore(lore), money.taxFactor(), view.market().npc())) : null;
			case SELL_INSTANTLY -> money.npcOn()
					? SellAdvice.npcLine(ADVICE.instantlyLoss(TEXT.instantly(lore), view.tax(), view.market().orders(), view.market().npc()))
					: null;
		};
		if (line == null) return;
		lines.add(Component.empty());
		lines.add(Component.literal((line.good() ? "§a" : "§c") + "Sell plan: " + line.text()));
	}
}
