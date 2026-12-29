package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.LiveSackBook;
import dev.skysurveyor.sell.PanelLayout;
import dev.skysurveyor.sell.SackBook;
import dev.skysurveyor.sell.SackText;
import dev.skysurveyor.sell.SellAdvice;
import dev.skysurveyor.sell.SellGo;
import dev.skysurveyor.sell.SellPlan;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;
import dev.skysurveyor.util.TextUtil;

// beside Hypixel's sell menus. only the Open button and a click on a gem row send, through MenuCommands
public final class SellPanel {
	private static final int BACKGROUND = 0xF0131313;
	private static final int BORDER = 0xFF3B3B3B;
	private static final int HOVER = 0x1CFFFFFF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int OFF = 0xFFA0A0A0;
	private static final int FOCUS = 0x26FFFFFF;
	private static final int DIM = 0xA6131313;
	private static final int GREEN = 0xFF55FF55;
	private static final Map<Integer, Boolean> marks = new HashMap<>();
	private static final int TIP_GAP = 12;
	private static final long RECHECK_MS = 250;
	private static final long CLOSE_MS = 120_000;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final SackText TEXT = new SackText(PATTERNS);
	private static final SellPlan PLAN = new SellPlan();

	public static volatile Supplier<Market> market;

	private static boolean open;
	private static long seenAt;
	private static ItemIcons icons;
	private static ItemStack rest;
	private static Shown shown;
	private static Screen checked;
	private static Screen refreshed;
	private static long checkedAt;
	private static Place place;
	private static Key cachedKey;
	private static View cached;
	private static Edges edges;
	private static Found found;
	private static List<SellAdvice.Tip> tip;
	private static List<SellGo.Go> links = List.of();

	private record Shown(Screen screen, PanelLayout layout, SellGo.Go go, List<SellGo.Go> links) {
	}

	private record Place(SellGo.Where where, String recipe) {
		boolean shop() {
			return where == SellGo.Where.SHOP;
		}

		boolean bazaar() {
			return where == SellGo.Where.BAZAAR;
		}
	}

	private record Look(Row focus, boolean shop, SellAdvice.Step step, String foot, SellGo.Go go) {
	}

	private record Key(int sacks, int prices, MoneySettings money, SellPlan.Ways ways, int free, Supplier<Market> market) {
	}

	private record View(Plan plan, SellAdvice.Step next, Market market, double tax, boolean priced) {
	}

	private record Edges(Screen screen, int state, View view, long at, Map<Integer, SellAdvice.Shop> slots) {
	}

	private record Found(Screen screen, int state, Object what, long at, List<Slot> slots) {
	}

	private SellPanel() {
	}

	public static Boolean mark(Slot slot) {
		return marks.get(slot.index);
	}

	public static boolean isOpen() {
		return open;
	}

	// Fabric drops a screen's events on every init, so this runs again after each one
	public static void onInit(Screen screen) {
		if (!(screen instanceof AbstractContainerScreen<?> container) || screen instanceof InventoryScreen
				|| screen instanceof CreativeModeInventoryScreen) {
			return;
		}
		// after the background, so the items and the game's own tooltip draw over the edges and the panel
		ScreenEvents.afterBackground(screen).register((s, graphics, mouseX, mouseY, delta) -> {
			marks.clear();
			shown = null;
			tip = null;
			Guard.run("sell panel", () -> draw(container, graphics, mouseX, mouseY));
		});
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> Guard.run("sell panel tip", () -> rowTip(s, graphics, mouseX, mouseY)));
		// a click on the panel would reach Hypixel as a click outside the chest, which drops what the cursor holds
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> Guard.get("sell panel click", () -> click(s, event.x(), event.y(), event.button()), () -> true));
		ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> Guard.get("sell panel release", () -> !inside(s, event.x(), event.y()) || dragged(container), () -> true));
		ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> Guard.get("sell panel drag", () -> !inside(s, event.x(), event.y()), () -> true));
		ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, h, v) -> Guard.get("sell panel scroll", () -> !inside(s, x, y), () -> true));
	}

	// items spread over slots and let go here: the game has to finish that, or its next click does
	// its list keeps the last drag's slots, so only with a drag still going, or this drops the item
	private static boolean dragged(AbstractContainerScreen<?> screen) {
		AbstractContainerScreenAccessor drag = (AbstractContainerScreenAccessor) screen;
		return drag.skysurveyor$isQuickCrafting() && !drag.skysurveyor$getQuickCraftSlots().isEmpty();
	}

	private static boolean inside(Screen screen, double x, double y) {
		Shown now = shown;
		return now != null && now.screen() == screen && now.layout().contains(x, y);
	}

	private static boolean click(Screen screen, double x, double y, int button) {
		if (!inside(screen, x, y)) return true;
		Shown now = shown;
		if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
		String hit = now.layout().hit(x, y);
		int row = now.layout().row(x, y);
		SellGo.Go go = "go".equals(hit) ? now.go() : row >= 0 && row < now.links().size() ? now.links().get(row) : null;
		if (go != null) {
			Surveyor.MENU_COMMANDS.open(go);
			return false;
		}
		if (hit == null || hit.isEmpty()) return false;
		if (hit.equals("toggle")) {
			open = !open;
			return false;
		}
		Surveyor.SETTINGS.change(s -> {
			MoneySettings money = s.money();
			return s.withMoney(switch (hit) {
				case "npc" -> money.withSellTo(!money.npcOn(), money.offerOn());
				case "offer" -> money.withSellTo(money.npcOn(), !money.offerOn());
				default -> money;
			});
		});
		return false;
	}

	private static Place place(AbstractContainerScreen<?> screen) {
		long now = System.currentTimeMillis();
		if (screen == checked && now - checkedAt < RECHECK_MS) return place;
		List<SackText.Slot> slots = LiveSackBook.slots(screen);
		checked = screen;
		checkedAt = now;
		String title = TextUtil.toLegacy(screen.getTitle());
		String recipe = null;
		SellGo.Where where = null;
		if (TEXT.bazaar(slots)) where = SellGo.Where.BAZAAR;
		else if ((recipe = TEXT.recipe(title, slots)) != null) where = SellGo.Where.RECIPE;
		else if (TEXT.shop(slots)) where = SellGo.Where.SHOP;
		else if (TEXT.gemSack(title)) where = SellGo.Where.GEM_SACK;
		else if (slots.stream().anyMatch(slot -> TEXT.sackItem(slot.name()))) where = SellGo.Where.SACKS;
		place = where == null ? null : new Place(where, recipe);
		return place;
	}

	private static int freeSlots() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return 0;
		int free = 0;
		for (ItemStack stack : mc.player.getInventory().getNonEquipmentItems()) if (stack.isEmpty()) free++;
		return free;
	}

	private static SellPlan.Ways ways(MoneySettings money) {
		ShaftModel.Guide guide = Surveyor.GUIDE.cachedGuide();
		return SellPlan.Ways.of(money, guide == null ? null : guide.leaving());
	}

	private static View view(MoneySettings money) {
		SackBook book = Surveyor.SACKS.book();
		Supplier<Market> fixed = market;
		Key key = new Key(book.changes(), Surveyor.MONEY.priceChanges(), money, ways(money), freeSlots(), fixed);
		if (key.equals(cachedKey)) return cached;
		PriceBook prices = Surveyor.MONEY.book();
		Market now = fixed != null ? fixed.get() : prices.hasBazaar() || money.isIronman() ? Market.of(prices, Surveyor.MONEY.ids()) : null;
		boolean priced = now != null;
		if (priced && fixed == null) now = now.without(book.soldAfter(prices.bazaarAt()));
		if (now == null) now = new Market(id -> null, id -> null, id -> null, id -> null);
		double tax = SellPlan.tax(book.sellSacks(), money.taxFactor());
		boolean fresh = fixed == null && SellPlan.fresh(book.sellSacksAt(), prices.bazaarAt());
		Plan plan = PLAN.plan(book.sackCounts(), book.inventory(), book.started(), book.sellSacks(), book.atLore(), fresh, now, tax, key.ways(),
				money.rules());
		Map<String, Long> offers = book.toClaim() ? new HashMap<>(book.offers()) : new HashMap<>();
		offers.keySet().removeIf(item -> SellAdvice.topId(item) == null);
		SellAdvice.Step next = SellAdvice.next(plan, book::inventory, key.free(), book.counted(), offers, item -> Boolean.TRUE.equals(book.ignored(item)),
				book.round());
		cachedKey = key;
		cached = new View(plan, next, now, tax, priced);
		return cached;
	}

	private static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		MoneySettings money = Surveyor.MONEY.settings();
		if (!money.sellPlan()) return;
		Place at = place(screen);
		if (at == null || money.isIronman() && !at.shop()) return;
		long now = System.currentTimeMillis();
		if (now - seenAt > CLOSE_MS) open = false;
		seenAt = now;
		AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
		Font font = Minecraft.getInstance().font;
		if ((!open || money.isIronman()) && !closed(screen, a, graphics, money, mouseX, mouseY)) return;
		if (screen != refreshed && !money.isIronman()) {
			refreshed = screen;
			if (market == null && now - Surveyor.MONEY.book().bazaarAt() > LiveMoney.BAZAAR_MAX_AGE) Surveyor.MONEY.refresh();
		}
		View view = view(money);
		Look look;
		if (at.shop()) {
			look = shop(screen, a, graphics, view, money);
			if (money.isIronman()) return;
		} else {
			look = marked(screen, a, graphics, at, view);
			if (at.recipe() != null) look = recipe(screen, a, graphics, at, view, look);
		}
		PanelLayout layout = layout(screen, a, font, look.go() != null, !view.priced() || look.step().kind() == SellAdvice.Kind.DONE);
		if (layout == null) return;
		links = List.of();
		paint(graphics, font, layout, view, money, look, mouseX, mouseY);
		shown = new Shown(screen, layout, look.go(), links);
	}

	// only the button. Ironman keeps this one, there it turns the shop edges on and off
	private static boolean closed(Screen screen, AbstractContainerScreenAccessor a, GuiGraphicsExtractor graphics, MoneySettings money, int mouseX, int mouseY) {
		PanelLayout button = layout(screen, a, Minecraft.getInstance().font, false, false);
		if (button == null) return false;
		toggle(graphics, button.toggle(), open || !money.isIronman(), mouseX, mouseY);
		if (button.contains(mouseX, mouseY)) tip = List.of(new SellAdvice.Tip("Sell plan", null));
		shown = new Shown(screen, button, null, List.of());
		return open;
	}

	private static SellGo.Go go(View view, Place at) {
		return view.priced() ? SellGo.go(view.plan(), view.next(), at.where(), at.recipe()) : null;
	}

	// a green edge on the menu button the next step needs
	private static Look marked(AbstractContainerScreen<?> screen, AbstractContainerScreenAccessor a, GuiGraphicsExtractor graphics, Place at, View view) {
		SellGo.Mark mark = view.priced() ? SellGo.mark(view.next(), at.where()) : null;
		if (mark == null) return new Look(null, false, view.next(), null, go(view, at));
		List<Slot> buttons = find(screen, mark, name -> marked(mark, name));
		for (Slot slot : buttons) edge(graphics, a, slot, true);
		// this menu doesn't have the button, so Open goes to one that does
		SellGo.Go go = !buttons.isEmpty() ? go(view, at) : SellGo.go(view.plan(), view.next(), null, null);
		return new Look(null, false, view.next(), mark == SellGo.Mark.GEM_SACK && !buttons.isEmpty() ? "Right-click a Gemstone Sack" : null, go);
	}

	private static Look recipe(AbstractContainerScreen<?> screen, AbstractContainerScreenAccessor a, GuiGraphicsExtractor graphics, Place at, View view,
			Look look) {
		SellAdvice.Recipe recipe = SellAdvice.recipe(view.plan(), at.recipe(), freeSlots());
		if (recipe == null) return look;
		boolean crafting = crafting(view.next());
		if (recipe.edge() && crafting) {
			for (Slot slot : find(screen, at.recipe(), TEXT::supercraft)) edge(graphics, a, slot, true);
		}
		return new Look(recipe.row(), false, view.next(), crafting ? recipe.text() : null, look.go());
	}

	private static Look shop(AbstractContainerScreen<?> screen, AbstractContainerScreenAccessor a, GuiGraphicsExtractor graphics, View view, MoneySettings money) {
		long green = 0;
		Map<Integer, SellAdvice.Shop> edges = shopEdges(screen, view, money);
		for (Slot slot : screen.getMenu().slots) {
			SellAdvice.Shop edge = edges.get(slot.index);
			if (edge == null || slot.getItem().isEmpty()) continue;
			edge(graphics, a, slot, edge.sell());
			marks.put(slot.index, edge.sell());
			if (edge.sell()) green += slot.getItem().getCount();
		}
		SellGo.Go go = view.priced() ? SellGo.go(view.plan(), view.next(), SellGo.Where.SHOP, null) : null;
		return green > 0 ? new Look(null, true, SellAdvice.shopStep(green), null, null) : new Look(null, true, view.next(), null, go);
	}

	private static PanelLayout layout(Screen screen, AbstractContainerScreenAccessor a, Font font, boolean go, boolean small) {
		return PanelLayout.of(a.skysurveyor$getLeftPos(), a.skysurveyor$getTopPos(), a.skysurveyor$getImageWidth(), a.skysurveyor$getImageHeight(),
				screen.width, !open || Surveyor.MONEY.settings().isIronman(), buttonWidth(font, "NPC"), buttonWidth(font, "Offer"), go, small);
	}

	private static void toggle(GuiGraphicsExtractor g, PanelLayout.Box b, boolean on, int mouseX, int mouseY) {
		sprite(g, b, on, mouseX, mouseY);
		ItemSprite.SPYGLASS.draw(g, b.x() + 2, b.y() + 2, 16);
	}

	private static boolean crafting(SellAdvice.Step step) {
		return switch (step.kind()) {
			case SUPERCRAFT, CRAFT_IN_SACKS, FREE_SLOTS -> true;
			default -> false;
		};
	}

	private static boolean marked(SellGo.Mark mark, String name) {
		return switch (mark) {
			case GEM_SACK -> TEXT.sackItem(name);
			case SELL_INVENTORY -> TEXT.button(name) == SackText.Button.SELL_INVENTORY;
			case SELL_SACKS -> TEXT.button(name) == SackText.Button.SELL_SACKS;
			case MANAGE_ORDERS -> TEXT.manageOrders(name);
		};
	}

	private static void edge(GuiGraphicsExtractor g, AbstractContainerScreenAccessor a, Slot slot, boolean good) {
		int x = a.skysurveyor$getLeftPos() + slot.x;
		int y = a.skysurveyor$getTopPos() + slot.y;
		g.fill(x, y, x + 16, y + 16, good ? 0x3355FF55 : 0x33FF5555);
		g.outline(x - 1, y - 1, 18, 18, good ? GREEN : 0xFFFF5555);
	}

	// reading every item's name took up to 0.14 ms a frame
	private static List<Slot> find(AbstractContainerScreen<?> screen, Object what, Predicate<String> named) {
		long now = System.currentTimeMillis();
		if (found != null && found.screen() == screen && found.state() == screen.getMenu().getStateId() && found.what().equals(what) && now - found.at() < RECHECK_MS) return found.slots();
		List<Slot> slots = screen.getMenu().slots.stream()
				.filter(slot -> !(slot.container instanceof Inventory) && !slot.getItem().isEmpty() && named.test(TextUtil.toLegacy(slot.getItem().getHoverName())))
				.toList();
		found = new Found(screen, screen.getMenu().getStateId(), what, now, slots);
		return slots;
	}

	private static Map<Integer, SellAdvice.Shop> shopEdges(AbstractContainerScreen<?> screen, View view, MoneySettings money) {
		long now = System.currentTimeMillis();
		if (edges != null && edges.screen() == screen && edges.state() == screen.getMenu().getStateId() && edges.view() == view && now - edges.at() < RECHECK_MS) return edges.slots();
		Map<Integer, String> names = new HashMap<>();
		Map<String, Long> counts = new HashMap<>();
		for (Slot slot : screen.getMenu().slots) {
			if (!(slot.container instanceof Inventory) || slot.getItem().isEmpty()) continue;
			String name = SackText.item(TextUtil.toLegacy(slot.getItem().getHoverName()));
			names.put(slot.index, name);
			counts.merge(name, (long) slot.getItem().getCount(), Long::sum);
		}
		Map<String, SellAdvice.Shop> shops = new HashMap<>();
		Map<String, SackBook.Count> sacks = Surveyor.SACKS.book().sacks();
		counts.forEach((item, count) -> {
			boolean planned = SellAdvice.id(item) != null || sacks.containsKey(item);
			SellAdvice.Shop shop = SellAdvice.shop(view.plan(), item, count, view.tax(), view.market(),
					SellAdvice.ways(item, ways(money), money.rules(), view.market()));
			if (shop != null && (planned || shop.sell() && !money.isIronman())) shops.put(item, shop);
		});
		names.values().retainAll(shops.keySet());
		Map<Integer, SellAdvice.Shop> slots = new HashMap<>();
		names.forEach((slot, name) -> slots.put(slot, shops.get(name)));
		edges = new Edges(screen, screen.getMenu().getStateId(), view, now, slots);
		return slots;
	}

	private static int buttonWidth(Font font, String text) {
		return font.width(text) + 8;
	}

	private static void paint(GuiGraphicsExtractor g, Font font, PanelLayout layout, View view, MoneySettings money, Look look, int mouseX, int mouseY) {
		PanelLayout.Box box = layout.panel();
		int x = box.x();
		int right = box.x() + box.w() - layout.pad();
		g.fill(x, box.y(), x + box.w(), box.y() + box.h(), BACKGROUND);
		g.outline(x, box.y(), box.w(), box.h(), BORDER);
		PanelLayout.Box toggle = layout.toggle();
		boolean buttonLeft = toggle.x() == x;
		toggle(g, toggle, true, mouseX, mouseY);
		int headY = box.y() + (toggle.h() - 8) / 2;
		Plan plan = view.plan();
		String total = Math.round(plan.total()) > 0 ? Coins.format(plan.total()) : "";
		g.text(font, total, (buttonLeft ? right : toggle.x() - layout.pad()) - font.width(total), headY, 0xFFFFAA00, true);
		g.text(font, layout.narrow() ? "Plan" : "Sell plan", buttonLeft ? x + toggle.w() + layout.pad() : x + layout.pad(), headY, WHITE, true);
		if (Math.round(plan.gain()) > 0) {
			String sub = "§a" + Coins.signed(plan.gain()) + (layout.narrow() ? "" : " §7over Sell Sacks Now");
			g.text(font, sub, x + layout.pad(), layout.subY(), WHITE, true);
		}
		button(g, font, layout.npc(), "NPC", money.npcOn(), mouseX, mouseY);
		button(g, font, layout.offer(), "Offer", money.offerOn(), mouseX, mouseY);
		if (!view.priced()) {
			g.text(font, fit(font, "§7No Bazaar prices yet", box.w() - 2 * layout.pad()), x + layout.pad(), layout.rowsY() + 5, WHITE, true);
			return;
		}
		if (look.step().kind() == SellAdvice.Kind.DONE) {
			g.text(font, "§7" + look.step().text(), x + layout.pad(), layout.rowsY() + 5, WHITE, true);
			return;
		}
		rows(g, font, layout, plan, look, mouseX, mouseY);
		foot(g, font, layout, look, mouseX, mouseY);
	}

	private static void button(GuiGraphicsExtractor g, Font font, PanelLayout.Box b, String text, boolean on, int mouseX, int mouseY) {
		sprite(g, b, on, mouseX, mouseY);
		g.text(font, text, b.x() + (b.w() - font.width(text) + 1) / 2, b.y() + (b.h() - 8) / 2, on ? WHITE : OFF, true);
	}

	private static void sprite(GuiGraphicsExtractor g, PanelLayout.Box b, boolean on, int mouseX, int mouseY) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, PackButton.SPRITES.get(on, b.contains(mouseX, mouseY)), b.x(), b.y(), b.w(), b.h());
	}

	private static void rows(GuiGraphicsExtractor g, Font font, PanelLayout layout, Plan plan, Look look, int mouseX, int mouseY) {
		if (icons == null) icons = new ItemIcons();
		List<Row> rows = plan.rows();
		int room = layout.rows();
		if (room <= 0) return;
		int gems = rows.size() + 1 > room ? Math.max(0, room - 2) : rows.size();
		int x = layout.panel().x();
		int w = layout.panel().w();
		int left = x + layout.pad() + 1;
		int gainRight = x + w - layout.pad() - 1;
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
		Columns columns = new Columns(left, nameX, nameRoom, wayRight, gainRight, millions);
		int y = layout.rowsY();
		List<SellGo.Go> rowLinks = new ArrayList<>();
		for (int i = 0; i < gems; i++, y += PanelLayout.ROW) {
			SellGo.Go link = look.shop() ? null : SellGo.row(rows.get(i));
			rowLinks.add(link);
			row(g, font, layout, columns, rows.get(i), y, look, link, over(layout, y, mouseX, mouseY));
		}
		if (gems < rows.size() && room >= 2) {
			if (over(layout, y, mouseX, mouseY)) {
				g.fill(x + 1, y, x + w - 1, y + PanelLayout.ROW, HOVER);
				tip = SellAdvice.moreTip(rows.subList(gems, rows.size()));
			}
			g.text(font, "§7" + (rows.size() - gems) + " more", nameX, y + 5, WHITE, true);
			String gain = gain(more, millions);
			g.text(font, gain, gainRight - font.width(gain), y + 5, GREEN, true);
			y += PanelLayout.ROW;
		}
		links = rowLinks;
		if (rest == null) rest = new ItemStack(Items.CAULDRON);
		g.item(rest, left, y + 1);
		g.text(font, "§7Sell Sacks Now", left + 20, y + 5, WHITE, true);
		String sacks = Coins.format(plan.sacksAfter());
		g.text(font, sacks, gainRight - font.width(sacks), y + 5, 0xFFAAAAAA, true);
	}

	private record Columns(int icon, int name, int nameRoom, int wayRight, int gainRight, boolean millions) {
	}

	private static boolean over(PanelLayout layout, int y, int mouseX, int mouseY) {
		PanelLayout.Box panel = layout.panel();
		return mouseX >= panel.x() && mouseX < panel.x() + panel.w() && mouseY >= y && mouseY < y + PanelLayout.ROW;
	}

	private static void row(GuiGraphicsExtractor g, Font font, PanelLayout layout, Columns at, Row row, int y, Look look, SellGo.Go link, boolean over) {
		int x = layout.panel().x();
		int right = x + layout.panel().w();
		if (row == look.focus() || over) g.fill(x + 1, y, right - 1, y + PanelLayout.ROW, row == look.focus() ? FOCUS : HOVER);
		if (over) {
			tip = new ArrayList<>(SellAdvice.rowTip(row));
			if (link != null) {
				tip.add(SellAdvice.Tip.GAP);
				tip.add(new SellAdvice.Tip("§eClick to view recipe!", null));
			}
		}
		ItemStack stack = icons.stack(row.best().item());
		g.item(stack, at.icon(), y + 1);
		g.itemDecorations(font, stack, at.icon(), y + 1, Coins.whole(row.best().count()));
		String way = way(row.best().way());
		g.text(font, way, at.wayRight() - font.width(way), y + 5, WHITE, true);
		String gain = gain(row.gain(), at.millions());
		g.text(font, gain, at.gainRight() - font.width(gain), y + 5, GREEN, true);
		g.text(font, fit(font, name(row, layout.narrow()), at.nameRoom()), at.name(), y + 5, WHITE, true);
		if (look.shop() && row.best().way() != SellPlan.Way.NPC) g.fill(x + 1, y, right - 1, y + PanelLayout.ROW, DIM);
	}

	private static void foot(GuiGraphicsExtractor g, Font font, PanelLayout layout, Look look, int mouseX, int mouseY) {
		int x = layout.panel().x() + layout.pad();
		int width = layout.panel().w() - 2 * layout.pad();
		g.fill(x, layout.footY(), x + width, layout.footY() + 1, HOVER);
		PanelLayout.Box big = layout.go();
		if (look.go() != null && big != null) {
			button(g, font, big, label(font, look.go(), big.w() - 8), true, mouseX, mouseY);
			g.outline(big.x() - 1, big.y() - 1, big.w() + 2, big.h() + 2, GREEN);
		}
		SellAdvice.Step next = look.step();
		String step = look.foot() != null ? "§e" + look.foot()
				: next.kind() == SellAdvice.Kind.SELL_HERE ? "§eSell the §a" + next.count() + " green§e here" : "§e" + next.text();
		String line = "§7Next: " + step;
		if (font.width(line) > width) line = step;
		if (font.width(line) > width) line = "§e" + (look.foot() == null ? next.shortText() : look.foot().split(", then ")[0]);
		if (font.width(line) > width) line = line.replace("Enchanted ", "");
		g.text(font, fit(font, line, width), x, layout.footY() + 4, WHITE, true);
	}

	private static String label(Font font, SellGo.Go go, int width) {
		for (String text : List.of("Open " + go.place(), go.place(), go.gem())) {
			if (!text.isEmpty() && font.width(text) <= width) return text;
		}
		return fit(font, go.place(), width);
	}

	private static void rowTip(Screen screen, GuiGraphicsExtractor g, int mouseX, int mouseY) {
		List<SellAdvice.Tip> lines = tip;
		if (lines == null || !inside(screen, mouseX, mouseY)) return;
		Font font = Minecraft.getInstance().font;
		int labels = 0;
		int values = 0;
		for (SellAdvice.Tip line : lines) {
			if (line.right() == null) continue;
			labels = Math.max(labels, font.width(line.left()));
			values = Math.max(values, font.width(line.right()));
		}
		int columns = labels + values + TIP_GAP;
		List<ClientTooltipComponent> parts = new ArrayList<>();
		for (SellAdvice.Tip line : lines) parts.add(new TipLine(line, columns));
		g.nextStratum();
		McCompat.tooltip(g, font, parts, mouseX, mouseY, DefaultTooltipPositioner.INSTANCE);
	}

	private record TipLine(SellAdvice.Tip tip, int columns) implements ClientTooltipComponent {
		@Override
		public int getHeight(Font font) {
			return tip.gap() ? 4 : 10;
		}

		@Override
		public int getWidth(Font font) {
			return tip.right() == null ? font.width(tip.left()) : columns;
		}

		@Override
		public void extractText(GuiGraphicsExtractor g, Font font, int x, int y) {
			if (tip.gap()) return;
			g.text(font, tip.left(), x, y, WHITE, true);
			if (tip.right() != null) g.text(font, tip.right(), x + columns - font.width(tip.right()), y, WHITE, true);
		}
	}

	private static String name(Row row, boolean narrow) {
		ItemNames names = ItemNames.current();
		if (!row.tiered()) return narrow ? names.styled(row.gem()).replace("Enchanted ", "") : names.styled(row.gem());
		String item = row.best().item();
		String plain = SellAdvice.shortName(item);
		if (!narrow) return SellAdvice.shortName(names.styled(item));
		int space = plain.indexOf(' ');
		return "§" + names.color(item) + (space < 0 ? plain : plain.substring(space + 1));
	}

	private static String gain(double coins, boolean millions) {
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

	public static void tooltip(ItemStack stack, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		MoneySettings money = Surveyor.MONEY.settings();
		if (stack.isEmpty() || !open || !money.sellPlan() || !(mc.gui.screen() instanceof AbstractContainerScreen<?> screen) || screen instanceof InventoryScreen
				|| screen instanceof CreativeModeInventoryScreen) {
			return;
		}
		Slot slot = null;
		for (Slot s : screen.getMenu().slots) if (s.getItem() == stack) slot = s;
		Place at = slot == null ? null : place(screen);
		if (at == null) return;
		boolean mine = slot.container instanceof Inventory;
		if (at.shop() && mine) {
			SellAdvice.Shop shop = shopEdges(screen, view(money), money).get(slot.index);
			if (shop != null) add(lines, shop.line());
		} else if (at.bazaar() && !mine && !money.isIronman()) {
			SackText.Button button = TEXT.button(TextUtil.toLegacy(stack.getHoverName()));
			SellAdvice.Line line = button == null ? null : warning(button, LiveSackBook.lore(stack), money);
			if (line != null) add(lines, line);
		}
	}

	private static SellAdvice.Line warning(SackText.Button button, List<String> lore, MoneySettings money) {
		View view = view(money);
		SellPlan.Ways ways = ways(money);
		Predicate<String> npcFor = item -> SellAdvice.ways(item, ways, money.rules(), view.market()).npc();
		return switch (button) {
			case SELL_SACKS -> SellAdvice.sacksLine(view.plan(), view.next(), Surveyor.SACKS.book()::inventory);
			case SELL_INVENTORY -> SellAdvice.npcLine(SellAdvice.inventoryLoss(TEXT.sellLore(lore), money.taxFactor(), view.market().npc(), npcFor));
			case SELL_INSTANTLY -> SellAdvice.npcLine(SellAdvice.instantlyLoss(TEXT.instantly(lore), view.tax(), view.market().orders(), view.market().npc(), npcFor));
		};
	}

	private static void add(List<Component> lines, SellAdvice.Line line) {
		lines.add(Component.empty());
		lines.add(Component.literal((line.good() ? "§a" : "§c") + "Sell plan: " + line.text()));
	}
}
