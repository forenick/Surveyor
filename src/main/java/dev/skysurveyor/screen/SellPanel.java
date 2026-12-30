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
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.ShaftModel;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mixin.AbstractContainerScreenAccessor;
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
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;
import dev.skysurveyor.util.TextUtil;

// beside Hypixel's sell menus. only the Open button and a click on a gem row send, through MenuCommands
public final class SellPanel {
	private static final int WHITE = 0xFFFFFFFF;
	private static final Map<Integer, Boolean> marks = new HashMap<>();
	private static final int TIP_GAP = 12;
	private static final long RECHECK_MS = 250;
	private static final long CLOSE_MS = 120_000;
	// Hypixel closes the menu 0.1 to 0.2 s after the chat line
	private static final long MENU_CLOSES_MS = 2_000;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final SackText TEXT = new SackText(PATTERNS);
	private static final SellPlan PLAN = new SellPlan();

	public static volatile Supplier<Market> market;

	private static boolean open;
	private static long seenAt;
	private static long offerSeen;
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

	private record Shown(Screen screen, PanelLayout layout, SellGo.Go go, List<SellGo.Go> links) {
	}

	// item = the one the menu is about: a recipe, a product page or a sell offer, each = the coins that offer asks
	private record Place(SellGo.Where where, String item, Double each) {
		boolean shop() {
			return where == SellGo.Where.SHOP;
		}

		boolean bazaar() {
			return where == SellGo.Where.BAZAAR;
		}
	}

	private record Key(int sacks, int prices, MoneySettings money, SellPlan.Ways ways, int free, Supplier<Market> market) {
	}

	record View(Plan plan, SellAdvice.Step next, Market market, double tax, boolean priced) {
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
		AbstractContainerScreen<?> container = GameText.container(screen);
		if (container == null) return;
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

	static boolean click(Screen screen, double x, double y, int button) {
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
			if (screen instanceof SellNextScreen) screen.onClose();
			return false;
		}
		Surveyor.SETTINGS.change(s -> {
			MoneySettings money = s.money();
			return s.withMoney(hit.equals("npc") ? money.withSellTo(!money.npcOn(), money.offerOn()) : money.withSellTo(money.npcOn(), !money.offerOn()));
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
		String item = null;
		SellGo.Where where = null;
		if (TEXT.bazaar(slots)) {
			where = SellGo.Where.BAZAAR;
			item = TEXT.product(slots);
		} else if (TEXT.offerPrice(title)) {
			where = SellGo.Where.OFFER_PRICE;
			item = TEXT.offered(slots);
		} else if (TEXT.offerConfirm(title)) {
			where = SellGo.Where.OFFER_CONFIRM;
			item = TEXT.offered(slots);
		} else if ((item = TEXT.recipe(title, slots)) != null) where = SellGo.Where.RECIPE;
		else if (TEXT.shop(slots)) where = SellGo.Where.SHOP;
		else if (TEXT.gemSack(title)) where = SellGo.Where.GEM_SACK;
		else if (slots.stream().anyMatch(slot -> TEXT.sackItem(slot.name()))) where = SellGo.Where.SACKS;
		place = where == null ? null : new Place(where, item, where == SellGo.Where.OFFER_PRICE || where == SellGo.Where.OFFER_CONFIRM ? TEXT.offerEach(slots) : null);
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
		if (!money.sellPlan() || market == null && !Surveyor.EFFECTS.onSkyblock()) return;
		Place at = place(screen);
		if (at == null || money.isIronman() && !at.shop()) return;
		long now = System.currentTimeMillis();
		if (now - seenAt > CLOSE_MS) open = false;
		seenAt = now;
		// with another menu open, an older offer may not bring the plan back
		if (at.where() != SellGo.Where.OFFER_CONFIRM) offerSeen = Surveyor.SACKS.offeredAt();
		AbstractContainerScreenAccessor a = (AbstractContainerScreenAccessor) screen;
		Font font = Minecraft.getInstance().font;
		if ((!open || money.isIronman()) && !button(screen, a, graphics, money, mouseX, mouseY)) return;
		if (!money.isIronman()) refreshPrices(screen, now);
		View view = view(money);
		SellPaint.Look look;
		if (at.shop()) {
			look = shop(screen, graphics, view, money);
			if (money.isIronman()) return;
		} else {
			look = marked(screen, graphics, at, view);
			if (at.where() == SellGo.Where.RECIPE) look = recipe(screen, graphics, at, view, look);
		}
		PanelLayout layout = layout(screen, a, font, look.go() != null, !view.priced() || look.step().kind() == SellAdvice.Kind.DONE);
		if (layout == null) return;
		paint(screen, graphics, layout, view, money, look, mouseX, mouseY);
	}

	private static void paint(Screen screen, GuiGraphicsExtractor graphics, PanelLayout layout, View view, MoneySettings money, SellPaint.Look look, int mouseX, int mouseY) {
		SellPaint paint = new SellPaint(graphics, Minecraft.getInstance().font, layout, mouseX, mouseY);
		paint.paint(view, money, look);
		tip = paint.tip();
		shown = new Shown(screen, layout, look.go(), paint.links());
	}

	// Hypixel closes its menu after a sell offer, so the plan comes back, but opening the next menu stays a click
	public static void onTick(Minecraft client) {
		long offered = Surveyor.SACKS.offeredAt();
		if (offered == offerSeen) return;
		boolean late = System.currentTimeMillis() - offered > MENU_CLOSES_MS;
		if (client.gui.screen() != null && !late) return;
		offerSeen = offered;
		MoneySettings money = Surveyor.MONEY.settings();
		if (late || !open || !money.sellPlan() || money.isIronman()) return;
		if (nextMenu(view(money)) != null) client.gui.setScreen(new SellNextScreen());
	}

	private static SellGo.Go nextMenu(View view) {
		return view.priced() ? SellGo.go(view.plan(), view.next(), null, null) : null;
	}

	// false = nothing left to go to
	static boolean drawAlone(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		MoneySettings money = Surveyor.MONEY.settings();
		View view = view(money);
		SellGo.Go go = nextMenu(view);
		if (go == null) return false;
		seenAt = System.currentTimeMillis();
		Font font = Minecraft.getInstance().font;
		PanelLayout layout = PanelLayout.alone(screen.width, screen.height, SellPaint.switchWidth(font, "NPC"), SellPaint.switchWidth(font, "Offer"),
				view.plan().rows().size() + 1);
		paint(screen, graphics, layout, view, money, new SellPaint.Look(null, false, view.next(), null, go), mouseX, mouseY);
		rowTip(screen, graphics, mouseX, mouseY);
		return true;
	}

	private static void refreshPrices(Screen screen, long now) {
		if (screen == refreshed) return;
		refreshed = screen;
		if (market == null && now - Surveyor.MONEY.book().bazaarAt() > LiveMoney.BAZAAR_MAX_AGE) Surveyor.MONEY.refresh();
	}

	// false = only the button. Ironman never gets a panel, there it turns the shop edges on and off
	private static boolean button(Screen screen, AbstractContainerScreenAccessor a, GuiGraphicsExtractor graphics, MoneySettings money, int mouseX, int mouseY) {
		PanelLayout button = layout(screen, a, Minecraft.getInstance().font, false, false);
		if (button == null) return false;
		SellPaint.toggle(graphics, button.toggle(), open || !money.isIronman(), mouseX, mouseY);
		if (button.contains(mouseX, mouseY)) tip = List.of(new SellAdvice.Tip("Sell plan", null));
		shown = new Shown(screen, button, null, List.of());
		return open;
	}

	private static SellGo.Go go(View view, Place at) {
		return view.priced() ? SellGo.go(view.plan(), view.next(), at.where(), at.item()) : null;
	}

	private static boolean offerPays(Place at, View view) {
		return at.each() == null || view.plan().rows().stream().filter(row -> at.item() != null && at.item().equals(row.best().item())).allMatch(row -> row.offerPays(at.each(), view.tax()));
	}

	// a green edge on the menu button the next step needs
	private static SellPaint.Look marked(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, Place at, View view) {
		SellGo.Mark mark = view.priced() && offerPays(at, view) ? SellGo.mark(view.next(), at.where(), at.item()) : null;
		if (mark == null) return new SellPaint.Look(null, false, view.next(), null, go(view, at));
		boolean item = mark == SellGo.Mark.ITEM;
		List<Slot> buttons = find(screen, item ? view.next().item() : mark, item,
				name -> item ? SackText.item(name).equals(view.next().item()) : isButton(mark, name));
		// any of your gems opens the page, one edge is enough
		for (Slot slot : item ? buttons.subList(0, Math.min(1, buttons.size())) : buttons) SlotEdge.draw(graphics, screen, slot, SlotEdge.GREEN);
		// this menu doesn't have the button, so Open goes to one that does
		SellGo.Go go = !buttons.isEmpty() || !mark.opens() ? go(view, at) : nextMenu(view);
		return new SellPaint.Look(null, false, view.next(), mark == SellGo.Mark.GEM_SACK && !buttons.isEmpty() ? "Right-click a Gemstone Sack" : null, go);
	}

	private static SellPaint.Look recipe(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, Place at, View view, SellPaint.Look look) {
		SellAdvice.Recipe recipe = SellAdvice.recipe(view.plan(), at.item(), freeSlots());
		if (recipe == null) return look;
		boolean crafting = crafting(view.next());
		if (recipe.edge() && crafting) {
			for (Slot slot : find(screen, at.item(), false, TEXT::supercraft)) SlotEdge.draw(graphics, screen, slot, SlotEdge.GREEN);
		}
		return new SellPaint.Look(recipe.row(), false, view.next(), crafting ? recipe.text() : null, look.go());
	}

	private static SellPaint.Look shop(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, View view, MoneySettings money) {
		long green = 0;
		Map<Integer, SellAdvice.Shop> edges = shopEdges(screen, view, money);
		for (Slot slot : screen.getMenu().slots) {
			SellAdvice.Shop edge = edges.get(slot.index);
			if (edge == null || slot.getItem().isEmpty()) continue;
			SlotEdge.draw(graphics, screen, slot, edge.sell() ? SlotEdge.GREEN : SlotEdge.RED);
			marks.put(slot.index, edge.sell());
			if (edge.sell()) green += slot.getItem().getCount();
		}
		SellGo.Go go = view.priced() ? SellGo.go(view.plan(), view.next(), SellGo.Where.SHOP, null) : null;
		return green > 0 ? new SellPaint.Look(null, true, SellAdvice.shopStep(green), null, null) : new SellPaint.Look(null, true, view.next(), null, go);
	}

	private static PanelLayout layout(Screen screen, AbstractContainerScreenAccessor a, Font font, boolean go, boolean small) {
		return PanelLayout.of(a.skysurveyor$getLeftPos(), a.skysurveyor$getTopPos(), a.skysurveyor$getImageWidth(), a.skysurveyor$getImageHeight(),
				screen.width, !open || Surveyor.MONEY.settings().isIronman(), SellPaint.switchWidth(font, "NPC"), SellPaint.switchWidth(font, "Offer"), go, small);
	}

	private static boolean crafting(SellAdvice.Step step) {
		return switch (step.kind()) {
			case SUPERCRAFT, CRAFT_IN_SACKS, FREE_SLOTS -> true;
			default -> false;
		};
	}

	private static boolean isButton(SellGo.Mark mark, String name) {
		return switch (mark) {
			case GEM_SACK -> TEXT.sackItem(name);
			case SELL_INVENTORY -> TEXT.button(name) == SackText.Button.SELL_INVENTORY;
			case SELL_SACKS -> TEXT.button(name) == SackText.Button.SELL_SACKS;
			case MANAGE_ORDERS -> TEXT.manageOrders(name);
			case CREATE_OFFER -> TEXT.createOffer(name);
			case BEST_OFFER -> TEXT.bestOffer(name);
			case SUBMIT_OFFER -> TEXT.submitOffer(name);
			case SELL_INSTANTLY -> TEXT.button(name) == SackText.Button.SELL_INSTANTLY;
			case ITEM -> false;
		};
	}

	// reading every item's name took up to 0.14 ms a frame
	private static List<Slot> find(AbstractContainerScreen<?> screen, Object what, boolean mine, Predicate<String> named) {
		long now = System.currentTimeMillis();
		if (found != null && found.screen() == screen && found.state() == screen.getMenu().getStateId() && found.what().equals(what) && now - found.at() < RECHECK_MS) return found.slots();
		List<Slot> slots = screen.getMenu().slots.stream()
				.filter(slot -> slot.container instanceof Inventory == mine && !slot.getItem().isEmpty() && named.test(TextUtil.toLegacy(slot.getItem().getHoverName())))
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

	public static void tooltip(ItemStack stack, List<Component> lines) {
		Minecraft mc = Minecraft.getInstance();
		MoneySettings money = Surveyor.MONEY.settings();
		AbstractContainerScreen<?> screen = GameText.container(mc.gui.screen());
		if (stack.isEmpty() || !open || !money.sellPlan() || screen == null) return;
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
			SellAdvice.Line line = button == null ? null : warning(button, GameText.lore(stack), money);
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
