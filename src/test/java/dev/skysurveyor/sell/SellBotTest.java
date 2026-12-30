package dev.skysurveyor.sell;

import java.util.ArrayList;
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
import dev.skysurveyor.sell.SellAdvice.Step;
import dev.skysurveyor.sell.SellPlan.Market;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Ways;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// a player who does exactly what the plan says, against a made up Hypixel
class SellBotTest {
	private static final int RUNS = 500;
	private static final int MOST_STEPS = 1_000;
	private static final double TAX = 0.98875;
	private static final List<String> GEMS = List.of("Onyx", "Peridot", "Jade", "Amber", "Topaz", "Aquamarine", "Sapphire");
	private static final TextPatterns PATTERNS = TextPatterns.defaults();
	private static final SellPlan PLAN = new SellPlan();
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

		World(Ways ways) {
			this.ways = ways;
		}

		World copy() {
			World other = new World(ways);
			other.rough = rough;
			other.sacks.putAll(sacks);
			other.inventory.putAll(inventory);
			return other;
		}

		long buyers(String item) {
			OrderBook book = orders(id(item));
			return most(book);
		}

		static String id(String item) {
			return SellAdvice.id(item);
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
				long buyers = most(book);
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
			now += 2_000;
			switch (step.kind()) {
				case OPEN_SACK -> book.gemSack(sacks.entrySet().stream().map(e -> new Tier(e.getKey(), e.getValue())).toList(), now);
				case SUPERCRAFT, CRAFT_IN_SACKS -> craft(plan, step);
				case SELL_NPC -> npc(plan);
				case SELL_INVENTORY -> sellInventory();
				case SELL_OFFER -> offer(step);
				case SELL_SACKS -> sellSacks();
				case FREE_SLOTS -> slots += 5;
				case CLAIM -> book.offers().forEach((item, count) -> book.offer(new SackText.Offer(SackText.OfferChange.CLAIMED, item, count)));
				case DONE -> {
					return false;
				}
				default -> throw new AssertionError(step.text());
			}
			look();
			return true;
		}

		void craft(Plan plan, Step step) {
			SellGo.Go go = SellGo.go(plan, step, SellGo.Where.BAZAAR, null);
			if (go == null) throw new AssertionError("nowhere to go for " + step.text());
			String item = go.gem() + " Gemstone";
			SellAdvice.Recipe recipe = SellAdvice.recipe(plan, item, free());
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
				SellAdvice.Shop shop = SellAdvice.shop(plan, item, count, TAX, market, ways);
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
				long count = Math.min(inventory.get(item), most(orders(id(item))));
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
			for (Map.Entry<String, Long> e : new LinkedHashMap<>(sacks).entrySet()) {
				long count = Math.min(SackBook.SELL_SACKS_CAP, Math.min(e.getValue(), buyers(e.getKey())));
				if (count <= 0) continue;
				coins += bazaar(e.getKey(), count) * TAX;
				sacks.merge(e.getKey(), -count, Long::sum);
				delta.put(e.getKey(), -count);
				book.bazaarSold(e.getKey(), count, now);
			}
			now += 3_000;
			sacksMessage(delta);
		}
	}

	@Test
	void followingThePlanAlwaysEndsAndNeverLoses() {
		for (int seed = 0; seed < RUNS; seed++) {
			World world = random(new Random(seed));
			World sellAll = world.copy();
			String run = "seed " + seed + " " + world.ways + " " + world.sacks + " " + world.inventory;
			world.look();
			if (!world.step()) continue;
			double promised = world.coins + world.plan().total();
			int steps = 1;
			while (world.step()) assertTrue(++steps < MOST_STEPS, "never ends, " + run + "\n" + world.next(world.plan()).text());
			for (int i = 0; i < 12; i++) sellAll.sellSacks();
			if (!sellAll.inventory.isEmpty()) sellAll.sellInventory();
			assertTrue(world.coins >= sellAll.coins - 100_000, "less than Sell Sacks Now, " + run);
			assertTrue(world.coins >= promised * 0.995 - 200_000, "less than promised, " + run);
			assertTrue(world.sacks.entrySet().stream().allMatch(e -> e.getValue() == 0 || world.buyers(e.getKey()) == 0), "left in the sacks, " + run);
			assertEquals(Map.of(), world.inventory, run);
		}
	}

	private static World random(Random r) {
		World world = new World(new Ways(r.nextInt(4) > 0, r.nextInt(3) == 0, 24, r.nextInt(40_000)));
		world.rough = r.nextInt(5) > 0;
		world.slots = r.nextInt(6) == 0 ? r.nextInt(3) : 1 + r.nextInt(35);
		Ladder ladder = Ladder.gem();
		for (String gem : GEMS) {
			if (r.nextInt(5) == 0) continue;
			if (r.nextBoolean()) world.sacks.put(ladder.name(0, gem), (long) r.nextInt(600_000));
			world.sacks.put(ladder.name(1, gem), (long) (r.nextInt(4) == 0 ? r.nextInt(150_000) : r.nextInt(40_000)));
			world.sacks.put(ladder.name(2, gem), (long) r.nextInt(1_200));
			if (r.nextInt(6) == 0 && world.free() > 3) world.inventory.put(ladder.name(3, gem), 1L + r.nextInt(3));
		}
		return world;
	}

	private static long most(OrderBook book) {
		return book == null || book.steps().isEmpty() ? 0 : book.steps().getLast();
	}
}
