package dev.skysurveyor.money;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.settings.MoneySettings.SellPrice;

@JsonAdapter(ItemRules.Json.class)
public record ItemRules(Map<String, Rule> rules) {
	public static final ItemRules NONE = new ItemRules(Map.of());
	private static final String PART = "part:";
	private static final String GEM = "gem:";
	private static final String METAL = "metal:";

	// saved in config, never rename
	public enum Sell {
		INSTA_SELL("insta_sell"),
		SELL_OFFER("sell_offer"),
		BEST("insta_sell_or_npc"),
		NPC("npc"),
		NPC_AND_OFFER("npc_and_sell_offer");

		private final String json;

		Sell(String json) {
			this.json = json;
		}

		public String json() {
			return json;
		}

		public boolean npc() {
			return this == BEST || this == NPC || this == NPC_AND_OFFER;
		}

		public boolean offer() {
			return this == SELL_OFFER || this == NPC_AND_OFFER;
		}

		static Sell of(String json) {
			for (Sell sell : values()) {
				if (sell.json.equals(json)) return sell;
			}
			return null;
		}

		public static Sell of(SellPrice price) {
			return switch (price) {
				case INSTA_SELL -> INSTA_SELL;
				case SELL_OFFER -> SELL_OFFER;
				case BEST -> BEST;
				case NPC_AND_OFFER -> NPC_AND_OFFER;
			};
		}
	}

	// null = follow: an item its part, a part the main setting
	public record Rule(Sell sell, Boolean count) {
		public static final Rule FOLLOW = new Rule(null, null);

		public boolean follows() {
			return sell == null && count == null;
		}

		public Rule withSell(Sell value) {
			return new Rule(value, count);
		}

		public Rule withCount(Boolean value) {
			return new Rule(sell, value);
		}
	}

	public ItemRules {
		rules = Collections.unmodifiableMap(new LinkedHashMap<>(rules));
	}

	public static String part(Part part) {
		return PART + part.name().toLowerCase(Locale.ROOT);
	}

	public static String gem(String gem) {
		return GEM + gem.toLowerCase(Locale.ROOT);
	}

	public static String metal(String metal) {
		return METAL + metal.toLowerCase(Locale.ROOT);
	}

	public boolean isEmpty() {
		return rules.isEmpty();
	}

	public Rule get(String key) {
		Rule rule = key == null ? null : rules.get(key);
		return rule == null ? Rule.FOLLOW : rule;
	}

	public ItemRules with(String key, Rule rule) {
		Map<String, Rule> next = new LinkedHashMap<>(rules);
		if (rule == null || rule.follows()) next.remove(key);
		else next.put(key, rule);
		return new ItemRules(next);
	}

	public ItemRules withSell(String key, Sell sell) {
		return with(key, get(key).withSell(sell));
	}

	public ItemRules withCount(String key, Boolean count) {
		return with(key, get(key).withCount(count));
	}

	public Sell sell(Part part, String key) {
		Sell own = get(key).sell();
		return own != null ? own : part == null ? null : get(part(part)).sell();
	}

	public boolean counts(Part part, String key) {
		Boolean own = get(key).count();
		if (own != null) return own;
		Boolean byPart = part == null ? null : get(part(part)).count();
		return byPart == null || byPart;
	}

	public boolean picks(Sell sell) {
		return rules.values().stream().anyMatch(rule -> rule.sell() == sell);
	}

	static final class Json extends TypeAdapter<ItemRules> {
		@Override
		public void write(JsonWriter out, ItemRules value) throws IOException {
			if (value == null || value.isEmpty()) {
				out.nullValue();
				return;
			}
			out.beginObject();
			for (Map.Entry<String, Rule> e : value.rules.entrySet()) {
				out.name(e.getKey());
				out.beginObject();
				if (e.getValue().sell() != null) out.name("sell").value(e.getValue().sell().json());
				if (e.getValue().count() != null) out.name("count").value(e.getValue().count());
				out.endObject();
			}
			out.endObject();
		}

		@Override
		public ItemRules read(JsonReader in) throws IOException {
			if (in.peek() != JsonToken.BEGIN_OBJECT) {
				in.skipValue();
				return null;
			}
			Map<String, Rule> rules = new LinkedHashMap<>();
			in.beginObject();
			while (in.hasNext()) {
				String key = in.nextName();
				Rule rule = rule(in);
				if (!rule.follows()) rules.put(key, rule);
			}
			in.endObject();
			return new ItemRules(rules);
		}

		private static Rule rule(JsonReader in) throws IOException {
			if (in.peek() != JsonToken.BEGIN_OBJECT) {
				in.skipValue();
				return Rule.FOLLOW;
			}
			Sell sell = null;
			Boolean count = null;
			in.beginObject();
			while (in.hasNext()) {
				String name = in.nextName();
				JsonToken token = in.peek();
				if (name.equals("sell") && token == JsonToken.STRING) sell = Sell.of(in.nextString());
				else if (name.equals("count") && token == JsonToken.BOOLEAN) count = in.nextBoolean();
				else in.skipValue();
			}
			in.endObject();
			return new Rule(sell, count);
		}
	}
}
