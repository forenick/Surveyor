package dev.skysurveyor.sell;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;

public final class SackText {
	public record Slot(String name, List<String> lore) {
	}

	public record Tier(String item, long count) {
	}

	public record SellLine(String item, long count, double coins) {
	}

	public record SellSacks(List<SellLine> lines, long otherCount, double otherCoins, double earn, boolean shortOfOrders) {
		public double before() {
			double sum = otherCoins;
			for (SellLine line : lines) sum += line.coins();
			return sum;
		}

		public Double tax() {
			double before = before();
			return before > 0 && earn > 0 ? earn / before : null;
		}
	}

	public record Ignore(String item, boolean ignored) {
	}

	public record Instantly(String item, long count, Double total) {
	}

	public sealed interface Chat permits Crafted, NpcSold, BazaarSold, Profile, Offer {
	}

	public record Crafted(String item, long count, String from, long per, boolean toInventory) implements Chat {
	}

	public record NpcSold(String item, long count) implements Chat {
	}

	public record BazaarSold(String item, long count) implements Chat {
	}

	public record Profile(String id) implements Chat {
	}

	public enum OfferChange {
		SETUP, FILLED, CLAIMED, CANCELLED
	}

	public record Offer(OfferChange change, String item, long count) implements Chat {
	}

	public enum Button {
		SELL_SACKS, SELL_INVENTORY, SELL_INSTANTLY
	}

	// every slot of an open menu goes through these a few times a second
	private static final Pattern ICONS = Pattern.compile("[\\ue000-\\uf8ff]");
	private static final Pattern SPACES = Pattern.compile("\\s+");
	private static final Pattern COUNT = Pattern.compile(" x[\\d,]+$");

	private final TextPatterns patterns;

	public SackText(TextPatterns patterns) {
		this.patterns = patterns;
	}

	public static String item(String legacy) {
		String plain = SPACES.matcher(ICONS.matcher(TextPatterns.strip(legacy)).replaceAll("")).replaceAll(" ").strip();
		return COUNT.matcher(plain).replaceFirst("");
	}

	public boolean gemSack(String title) {
		return patterns.matches("sell.gem_sack", TextPatterns.clean(title));
	}

	public boolean otherSack(String title) {
		return !gemSack(title) && patterns.matches("sell.sack_screen", TextPatterns.clean(title));
	}

	public List<Tier> gemSack(List<Slot> slots) {
		List<Tier> tiers = new ArrayList<>();
		for (Slot slot : slots) {
			Matcher gem = patterns.match("sell.gem_sack_gem", item(slot.name()));
			if (gem == null) continue;
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.gem_sack_tier", TextPatterns.clean(line));
				if (m != null) tiers.add(new Tier(m.group("tier") + " " + gem.group("gem") + " Gemstone", TextPatterns.number(m.group("count"))));
			}
		}
		return tiers;
	}

	public boolean bazaar(List<Slot> slots) {
		boolean orders = false;
		boolean sell = false;
		for (Slot slot : slots) {
			orders |= patterns.matches("sell.bazaar", item(slot.name()));
			sell |= button(slot.name()) != null;
		}
		return orders && sell;
	}

	public Button button(String name) {
		String plain = item(name);
		if (patterns.matches("sell.sell_sacks", plain)) return Button.SELL_SACKS;
		if (patterns.matches("sell.sell_inventory", plain)) return Button.SELL_INVENTORY;
		if (patterns.matches("sell.sell_instantly", plain)) return Button.SELL_INSTANTLY;
		return null;
	}

	public SellSacks sellSacks(List<Slot> slots) {
		for (Slot slot : slots) {
			if (button(slot.name()) != Button.SELL_SACKS) continue;
			return sellLore(slot.lore());
		}
		return null;
	}

	public SellSacks sellLore(List<String> lore) {
		List<SellLine> lines = new ArrayList<>();
		long otherCount = 0;
		double otherCoins = 0;
		Double earn = null;
		boolean shortOfOrders = false;
		for (String raw : lore) {
			String line = TextPatterns.clean(raw);
			Matcher m;
			if ((m = patterns.match("sell.sell_sacks_other", line)) != null) {
				otherCount = TextPatterns.number(m.group("count"));
				otherCoins = coins(m.group("coins"));
			} else if ((m = patterns.match("sell.sell_sacks_line", line)) != null) {
				lines.add(new SellLine(item(m.group("item")), TextPatterns.number(m.group("count")), coins(m.group("coins"))));
			} else if ((m = patterns.match("sell.sell_sacks_earn", line)) != null) {
				earn = coins(m.group("coins"));
			} else if (patterns.matches("sell.sell_sacks_short", line)) {
				shortOfOrders = true;
			}
		}
		return earn == null ? null : new SellSacks(List.copyOf(lines), otherCount, otherCoins, earn, shortOfOrders);
	}

	public Chat chat(String legacy) {
		String line = TextPatterns.clean(legacy);
		Matcher m;
		if ((m = patterns.match("sell.crafted", line)) != null) {
			String item = item(m.group("item"));
			long count = m.group("count") == null ? 1 : TextPatterns.number(m.group("count"));
			TierGroup.Part part = TierGroup.of(item);
			if (part == null || part.tier() < 1) return new Crafted(item, count, null, 0, false);
			Ladder ladder = part.of().group().ladder();
			return new Crafted(item, count, part.of().item(part.tier() - 1), ladder.base(part.tier()) / ladder.base(part.tier() - 1), part.top());
		}
		if ((m = patterns.match("sell.npc_sold", line)) != null) return new NpcSold(item(m.group("item")), TextPatterns.number(m.group("count")));
		if ((m = patterns.match("sell.bazaar_sold", line)) != null) return new BazaarSold(item(m.group("item")), TextPatterns.number(m.group("count")));
		if ((m = patterns.match("sell.profile", line)) != null) return new Profile(m.group("id"));
		if ((m = patterns.match("sell.offer_setup", line)) != null) return offer(OfferChange.SETUP, m);
		if ((m = patterns.match("sell.offer_filled", line)) != null) return offer(OfferChange.FILLED, m);
		if ((m = patterns.match("sell.offer_claimed", line)) != null) return offer(OfferChange.CLAIMED, m);
		if ((m = patterns.match("sell.offer_cancelled", line)) != null) return offer(OfferChange.CANCELLED, m);
		return null;
	}

	private static Offer offer(OfferChange change, Matcher m) {
		return new Offer(change, item(m.group("item")), TextPatterns.number(m.group("count")));
	}

	public String recipe(String title, List<Slot> slots) {
		String item = item(title);
		if (TierGroup.of(item) == null) return null;
		for (Slot slot : slots) if (supercraft(slot.name()) || patterns.matches("sell.recipe_table", item(slot.name()))) return item;
		return null;
	}

	public Tier ingredient(List<Slot> slots) {
		for (Slot slot : slots) {
			if (!supercraft(slot.name())) continue;
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.recipe_have", TextPatterns.clean(line));
				if (m != null) return new Tier(item(m.group("item")), TextPatterns.number(m.group("have")));
			}
		}
		return null;
	}

	public Boolean toClaim(List<Slot> slots) {
		for (Slot slot : slots) {
			if (!manageOrders(slot.name())) continue;
			List<String> lines = slot.lore().stream().map(TextPatterns::clean).toList();
			if (lines.stream().anyMatch(line -> patterns.matches("sell.orders_claim", line))) return true;
			return lines.stream().anyMatch(line -> patterns.matches("sell.orders_seen", line)) ? false : null;
		}
		return null;
	}

	public boolean sackItem(String name) {
		return patterns.matches("sell.sack_item", item(name));
	}

	public boolean manageOrders(String name) {
		return patterns.matches("sell.bazaar", item(name));
	}

	public boolean createOffer(String name) {
		return patterns.matches("sell.offer_create", item(name));
	}

	public boolean bestOffer(String name) {
		return patterns.matches("sell.offer_best", item(name));
	}

	public boolean submitOffer(String name) {
		return patterns.matches("sell.offer_submit", item(name));
	}

	public boolean offerPrice(String title) {
		return patterns.matches("sell.offer_price", TextPatterns.clean(title));
	}

	public boolean offerConfirm(String title) {
		return patterns.matches("sell.offer_confirm", TextPatterns.clean(title));
	}

	// null = this menu doesn't have the button of the plan's own price
	public Double offerEach(List<Slot> slots) {
		for (Slot slot : slots) {
			if (!bestOffer(slot.name()) && !submitOffer(slot.name())) continue;
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.offer_each", TextPatterns.clean(line));
				if (m != null) return Double.valueOf(m.group("coins").replace(",", ""));
			}
		}
		return null;
	}

	// the gem a sell offer is being made for, the menu only names it in its lore
	public String offered(List<Slot> slots) {
		for (Slot slot : slots) {
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.offer_item", item(line));
				if (m != null && TierGroup.of(m.group("item")) != null) return m.group("item");
			}
		}
		return null;
	}

	// what a product page is about, its title gets cut off
	public String product(List<Slot> slots) {
		for (Slot slot : slots) {
			if (!slot.lore().isEmpty() && patterns.matches("sell.product", item(slot.name()))) return item(slot.lore().getFirst());
		}
		return null;
	}

	public boolean supercraft(String name) {
		return patterns.matches("sell.recipe_supercraft", item(name));
	}

	public boolean shop(List<Slot> slots) {
		for (Slot slot : slots) {
			if (!slot.lore().isEmpty() && patterns.matches("sell.shop_buyback", TextPatterns.clean(slot.lore().getLast()))) return true;
			if (!patterns.matches("sell.shop_sell", item(slot.name()))) continue;
			StringBuilder lore = new StringBuilder();
			for (String line : slot.lore()) lore.append(lore.isEmpty() ? "" : " ").append(TextPatterns.clean(line));
			if (patterns.matches("sell.shop_lore", lore.toString())) return true;
		}
		return false;
	}

	public Instantly instantly(List<String> lore) {
		if (lore.isEmpty()) return null;
		long count = 0;
		Double total = null;
		for (String raw : lore) {
			String line = TextPatterns.clean(raw);
			Matcher m;
			if ((m = patterns.match("sell.instantly_count", line)) != null) count = TextPatterns.number(m.group("count"));
			else if ((m = patterns.match("sell.instantly_total", line)) != null) total = coins(m.group("coins"));
		}
		return new Instantly(item(lore.getFirst()), count, total);
	}

	public Ignore ignore(List<Slot> slots) {
		Boolean ignored = null;
		for (Slot slot : slots) {
			if (!patterns.matches("sell.ignore", item(slot.name()))) continue;
			for (String line : slot.lore()) {
				Matcher m = patterns.match("sell.ignore_state", TextPatterns.clean(line));
				if (m != null) ignored = m.group("state").equals("Ignored");
			}
		}
		String product = product(slots);
		return ignored == null || product == null || product.isEmpty() ? null : new Ignore(product, ignored);
	}

	private static double coins(String text) {
		return Double.parseDouble(text.replace(",", ""));
	}
}
