package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.OrderBook;
import dev.skysurveyor.money.PriceBook;
import dev.skysurveyor.sell.SackText.SellLine;
import dev.skysurveyor.sell.SackText.SellSacks;
import dev.skysurveyor.sell.SackText.Tier;
import dev.skysurveyor.sell.SellAdvice.Kind;
import dev.skysurveyor.sell.SellAdvice.Step;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Ways;

// a player who does exactly what the plan says, against a made up Hypixel
class SellBotTest {
	private static final double TAX = 0.98875;
	private static final List<String> GEMS = List.of("Onyx", "Peridot", "Jade", "Amber", "Topaz", "Aquamarine", "Sapphire");
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final SellAdvice ADVICE = new SellAdvice(PATTERNS);
	private static final SellGo GO = new SellGo(ADVICE);
	private static final SellPlan PLAN = new SellPlan(PATTERNS);
	private static final JsonObject PRICES = SellPlanTest.load();
	private static final PriceBook BOOK = SellPlanTest.book(PRICES, true);
	private static final Map<String, Double> WEEKLY = SellPlanTest.weekly(PRICES);

	private static final class World {
		final Map<String, Long> sacks = new TreeMap<>();
		final Map<String, Long> inventory = new TreeMap<>();
		final Map<String, OrderBook> orders = new HashMap<>();
		final Map<String, Long> listed = new TreeMap<>();
		final SackBook book = new SackBook();
		final Ways ways;
		int slots;
		boolean rough = true;
		long now = 1_000_000;
		double coins;
		final List<String> did = new ArrayList<>();
		final Map<Kind, Integer> kinds = new EnumMap<>(Kind.class);

		World(Ways ways) {
			this.ways = ways;
		}

		static String id(String item) {
			return ADVICE.gemId(item);
		}

		OrderBook orders(String id) {
			return orders.computeIfAbsent(id, i -> i.startsWith("ROUGH_") ? rough ? rough(BOOK.orders(i.replace("ROUGH", "FLAWED"))) : null : BOOK.orders(i));
		}

		// the price file has no Rough: about half of what 80 of them are worth as one Flawed
		static OrderBook rough(OrderBook flawed) {
			return new OrderBook(flawed.orders().stream().map(o -> new OrderBook.Order(o.amount() * 80, o.price() / 160)).toList(), null, flawed.ends());
		}

		int free() {
			return slots - (int) inventory.values().stream().mapToLong(Long::longValue).sum();
		}

		double bazaar(String item, long count) {
			OrderBook book = orders(id(item));
			if (book == null) return 0;
			double paid = book.walk(count);
			List<OrderBook.Order> left = new ArrayList<>();
			long take = count;
			for (OrderBook.Order o : book.orders()) {
				long used = Math.min(take, o.amount());
				take -= used;
				if (o.amount() > used) left.add(new OrderBook.Order(o.amount() - used, o.price()));
			}
			if (left.isEmpty() && !book.ends()) left.add(book.orders().getLast());
			orders.put(id(item), new OrderBook(left, book.offer(), book.ends()));
			return paid;
		}

		SellSacks lore() {
			List<SellLine> lines = new ArrayList<>();
			double sum = 0;
			boolean isShort = false;
			for (Map.Entry<String, Long> e : sacks.entrySet()) {
				if (e.getValue() <= 0) continue;
				OrderBook book = orders(id(e.getKey()));
				long buyers = book == null ? 0 : book.buyers();
				long count = Math.min(SackBook.SELL_SACKS_CAP, Math.min(buyers, e.getValue()));
				isShort |= buyers < Math.min(SackBook.SELL_SACKS_CAP, e.getValue());
				lines.add(new SellLine(e.getKey(), count, count == 0 ? 0 : book.walk(count)));
				sum += lines.getLast().coins();
			}
			lines.sort((a, b) -> Double.compare(b.coins(), a.coins()));
			List<SellLine> top = lines.size() > 10 ? lines.subList(0, 10) : lines;
			double other = lines.stream().skip(10).mapToDouble(SellLine::coins).sum();
			return new SellSacks(List.copyOf(top), lines.stream().skip(10).mapToLong(SellLine::count).sum(), other, sum * TAX, isShort);
		}

		void sacksMessage(Map<String, Long> delta) {
			List<ItemCount> added = new ArrayList<>();
			List<ItemCount> removed = new ArrayList<>();
			delta.forEach((item, d) -> {
				if (d > 0) added.add(new ItemCount(item, d.intValue()));
				if (d < 0) removed.add(new ItemCount(item, (int) -d));
			});
			book.sacksMessage(5, added, removed, now);
		}

		Plan plan() {
			Market market = new Market(this::orders, BOOK::npc, WEEKLY::get, World::id);
			return PLAN.plan(book.sackCounts(), book.inventory(), book.started(), book.sellSacks(), book.atLore(), true, market,
					SellPlan.tax(book.sellSacks(), TAX), ways, ItemRules.NONE);
		}

		Step next(Plan plan) {
			return SellAdvice.next(plan, book::inventory, free(), book.counted(), book.toClaim() ? book.offers() : Map.of(), i -> false, book.round());
		}

		void look() {
			now += 11_000;
			book.sellSacks(lore(), now);
			book.inventory(inventory, now);
		}

		boolean step() {
			Plan plan = plan();
			Step step = next(plan);
			did.add(step.text() + " (free " + free() + ")");
			kinds.merge(step.kind(), 1, Integer::sum);
			now += 2_000;
			switch (step.kind()) {
				case OPEN_SACK -> book.gemSack(sacks.entrySet().stream().map(e -> new Tier(e.getKey(), e.getValue())).toList(), now);
				case SUPERCRAFT, CRAFT_IN_SACKS -> craft(plan, step);
				case SELL_NPC -> npc(plan);
				case SELL_INVENTORY -> sellInventory();
				case SELL_OFFER -> offer(step);
				case SELL_SACKS -> sellSacks();
				case FREE_SLOTS -> slots += 5;
				case CLAIM -> {
					book.offers().forEach((item, count) -> {
						book.offer(new SackText.Offer(SackText.OfferChange.CLAIMED, item, count));
					});
				}
				case DONE -> {
					return false;
				}
				default -> throw new AssertionError(step.text());
			}
			look();
			return true;
		}

		void craft(Plan plan, Step step) {
			SellGo.Go go = GO.go(plan, step, SellGo.Where.BAZAAR, null);
			if (go == null) throw new AssertionError("nowhere to go for " + step.text());
			String item = go.gem() + " Gemstone";
			SellAdvice.Recipe recipe = ADVICE.recipe(plan, item, free());
			if (recipe == null || !recipe.edge()) throw new AssertionError("no edge on " + item + " " + recipe);
			SellPlan.Craft craft = recipe.row().best().crafts().getFirst();
			if (!craft.item().equals(item)) throw new AssertionError(craft + " on " + item);
			boolean flawless = item.startsWith("Flawless ");
			long count = flawless ? Math.min(free(), recipe.row().toCraft()) : craft.count();
			SackText.Crafted done = (SackText.Crafted) new SackText(PATTERNS).chat("You Supercrafted " + item + (count > 1 ? " x" + count : "") + "!");
			long have = sacks.getOrDefault(done.from(), 0L);
			if (count <= 0 || have < count * done.per()) throw new AssertionError("Missing ingredients: " + count + " " + item + " from " + have);
			Map<String, Long> delta = new HashMap<>(Map.of(done.from(), -count * done.per()));
			sacks.merge(done.from(), -count * done.per(), Long::sum);
			if (flawless) {
				inventory.merge(item, count, Long::sum);
				for (int i = 0; i < count; i++) book.crafted(new SackText.Crafted(item, 1, done.from(), done.per(), true), now);
			} else {
				sacks.merge(item, count, Long::sum);
				delta.put(item, count);
				book.crafted(done, now);
			}
			now += 3_000;
			sacksMessage(delta);
		}

		void npc(Plan plan) {
			Market market = new Market(this::orders, BOOK::npc, WEEKLY::get, World::id);
			long sold = 0;
			for (String item : List.copyOf(inventory.keySet())) {
				long count = inventory.get(item);
				SellAdvice.Shop shop = ADVICE.shop(plan, item, count, TAX, market, ways);
				if (shop == null || !shop.sell()) continue;
				inventory.remove(item);
				sold += count;
				coins += count * BOOK.npc(id(item));
				for (int i = 0; i < count; i++) book.npcSold(item, 1);
			}
			if (sold == 0) throw new AssertionError("nothing green in the shop, holding " + inventory);
		}

		void sellInventory() {
			if (inventory.isEmpty()) throw new AssertionError("nothing to sell");
			for (String item : List.copyOf(inventory.keySet())) {
				long count = Math.min(inventory.get(item), orders(id(item)).buyers());
				if (count == 0) continue;
				coins += bazaar(item, count) * TAX;
				inventory.merge(item, -count, Long::sum);
				if (inventory.get(item) == 0) inventory.remove(item);
				book.bazaarSold(item, count, now);
			}
		}

		void offer(Step step) {
			coins += step.count() * (orders(id(step.item())).offer() - 0.1) * TAX;
			inventory.merge(step.item(), -step.count(), Long::sum);
			if (inventory.get(step.item()) == 0) inventory.remove(step.item());
			book.offer(new SackText.Offer(SackText.OfferChange.SETUP, step.item(), step.count()));
			book.offer(new SackText.Offer(SackText.OfferChange.FILLED, step.item(), step.count()));
		}

		void sellSacks() {
			Map<String, Long> delta = new HashMap<>();
			SellSacks lore = lore();
			for (Map.Entry<String, Long> e : new LinkedHashMap<>(sacks).entrySet()) {
				OrderBook orders = orders(id(e.getKey()));
				long count = Math.min(SackBook.SELL_SACKS_CAP, Math.min(e.getValue(), orders == null ? 0 : orders.buyers()));
				if (count <= 0) continue;
				coins += bazaar(e.getKey(), count) * TAX;
				sacks.merge(e.getKey(), -count, Long::sum);
				delta.put(e.getKey(), -count);
				book.bazaarSold(e.getKey(), count, now);
			}
			if (delta.isEmpty()) did.add("  nothing sold, lore " + lore.lines().size());
			now += 3_000;
			sacksMessage(delta);
		}
	}

	@Test
	void followingThePlanAlwaysEndsAndNeverLoses() {
		int runs = Integer.getInteger("sellBot", 4000);
		Map<String, Integer> wrong = new TreeMap<>();
		Map<String, String> example = new TreeMap<>();
		Map<Integer, Integer> lengths = new TreeMap<>();
		for (int seed = 0; seed < runs; seed++) {
			Random r = new Random(seed);
			World w = new World(new Ways(r.nextInt(4) > 0, r.nextInt(3) == 0, 24, 100_000));
			w.rough = r.nextInt(5) > 0;
			w.slots = r.nextInt(6) == 0 ? r.nextInt(3) : 1 + r.nextInt(35);
			for (String gem : GEMS) {
				if (r.nextInt(5) == 0) continue;
				Ladder ladder = Ladder.gem();
				if (r.nextBoolean()) w.sacks.put(ladder.name(0, gem), (long) r.nextInt(600_000));
				w.sacks.put(ladder.name(1, gem), (long) (r.nextInt(4) == 0 ? r.nextInt(150_000) : r.nextInt(40_000)));
				w.sacks.put(ladder.name(2, gem), (long) r.nextInt(1_200));
				if (r.nextInt(6) == 0 && w.free() > 3) w.inventory.put(ladder.name(3, gem), (long) 1 + r.nextInt(3));
			}
			Map<String, Long> sacks = new TreeMap<>(w.sacks);
			Map<String, Long> inventory = new TreeMap<>(w.inventory);
			String error = null;
			double promised = 0;
			int steps = 0;
			try {
				w.look();
				if (r.nextBoolean()) w.book.gemSack(w.sacks.entrySet().stream().map(e -> new Tier(e.getKey(), e.getValue())).toList(), w.now);
				while (true) {
					if (steps == 1) promised = w.coins + w.plan().total();
					if (++steps > 1000) {
						error = "never ends: " + w.did.subList(w.did.size() - 4, w.did.size());
						break;
					}
					if (!w.step()) break;
				}
			} catch (AssertionError e) {
				error = e.getMessage();
			}
			World first = new World(w.ways);
			first.rough = w.rough;
			first.sacks.putAll(sacks);
			first.inventory.putAll(inventory);
			first.look();
			first.book.gemSack(first.sacks.entrySet().stream().map(e -> new Tier(e.getKey(), e.getValue())).toList(), first.now);
			Plan start = first.plan();
			World dumb = new World(w.ways);
			dumb.rough = w.rough;
			dumb.sacks.putAll(sacks);
			dumb.inventory.putAll(inventory);
			for (int i = 0; i < 12; i++) dumb.sellSacks();
			if (!dumb.inventory.isEmpty()) dumb.sellInventory();
			if (error == null && w.coins < dumb.coins - 100_000) error = "lost coins";
			if (error == null && w.coins < promised * 0.995 - 200_000) error = "less than promised";
			if (error == null && w.sacks.entrySet().stream().anyMatch(e -> e.getValue() > 0 && w.orders(World.id(e.getKey())) != null && w.orders(World.id(e.getKey())).buyers() > 0)) error = "left in the sacks";
			if (error == null && !w.inventory.isEmpty()) error = "left in the inventory";
			lengths.merge(steps / 50 * 50, 1, Integer::sum);
			if (error == null) continue;
			String key = error.replaceAll("\\d[\\d,.]*", "#").replaceAll("Onyx|Peridot|Jade|Amber|Topaz|Aquamarine|Sapphire", "Gem");
			key = key.length() > 90 ? key.substring(0, 90) : key;
			wrong.merge(key, 1, Integer::sum);
			example.putIfAbsent(key, "seed " + seed + " ways " + w.ways + "\n   " + error + "\n   coins " + Math.round(w.coins) + " promised " + Math.round(promised) + " sell all " + Math.round(dumb.coins) + " baseline " + Math.round(start.sacks()) + "+" + Math.round(start.inventory()) + " gain " + Math.round(start.gain())
					+ "\n   sacks " + sacks + " inv " + inventory + "\n   left " + w.sacks + " " + w.inventory + "\n   " + String.join("\n   ", w.did.subList(0, Math.min(40, w.did.size()))));
		}
		System.out.println("BOT lengths " + lengths);
		wrong.forEach((k, n) -> System.out.println("BOT " + n + "x " + k + "\n" + example.get(k)));
		if (!wrong.isEmpty()) throw new AssertionError(wrong.toString());
	}
}
