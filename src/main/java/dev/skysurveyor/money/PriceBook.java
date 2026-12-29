package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;

public final class PriceBook {
	public static final PriceBook EMPTY = new PriceBook(Map.of(), Map.of(), Map.of(), 0, Map.of(), 0, Map.of());

	private final Map<String, ItemPrice> bazaar;
	private final Map<String, OrderBook> depth;
	private final Map<String, Double> weekly;
	private final long bazaarAt;
	private final Map<String, Double> bins;
	private final long binsAt;
	private final Map<String, Double> npc;

	PriceBook(Map<String, ItemPrice> bazaar, Map<String, OrderBook> depth, Map<String, Double> weekly, long bazaarAt, Map<String, Double> bins, long binsAt,
			Map<String, Double> npc) {
		this.bazaar = bazaar;
		this.depth = depth;
		this.weekly = weekly;
		this.bazaarAt = bazaarAt;
		this.bins = bins;
		this.binsAt = binsAt;
		this.npc = npc;
	}

	public ItemPrice get(String id) {
		ItemPrice bz = bazaar.get(id);
		Double bin = bins.get(id);
		Double npcSell = npc.get(id);
		if (bz == null && bin == null && npcSell == null) return null;
		return new ItemPrice(bz == null ? null : bz.buyOrder(), bz == null ? null : bz.sellOffer(), bin, npcSell);
	}

	public OrderBook orders(String id) {
		OrderBook book = depth.get(id);
		return book != null ? book : OrderBook.top(bazaar.get(id));
	}

	public Double npc(String id) {
		return npc.get(id);
	}

	public Double weekly(String id) {
		return weekly.get(id);
	}

	public boolean isEmpty() {
		return bazaar.isEmpty() && bins.isEmpty();
	}

	public boolean hasBazaar() {
		return !bazaar.isEmpty();
	}

	public long bazaarAt() {
		return bazaarAt;
	}

	public long binsAt() {
		return binsAt;
	}

	public PriceBook withBazaar(Map<String, ItemPrice> prices, long at) {
		return withBazaar(prices, Map.of(), at);
	}

	public PriceBook withBazaar(Map<String, ItemPrice> prices, Map<String, OrderBook> orders, long at) {
		return withBazaar(prices, orders, Map.of(), at);
	}

	public PriceBook withBazaar(Map<String, ItemPrice> prices, Map<String, OrderBook> orders, Map<String, Double> weekly, long at) {
		return new PriceBook(Map.copyOf(prices), Map.copyOf(orders), Map.copyOf(weekly), at, bins, binsAt, npc);
	}

	public PriceBook withBins(Map<String, Double> prices, long at) {
		return new PriceBook(bazaar, depth, weekly, bazaarAt, Map.copyOf(prices), at, npc);
	}

	public PriceBook withNpc(Map<String, Double> prices) {
		return new PriceBook(bazaar, depth, weekly, bazaarAt, bins, binsAt, Map.copyOf(prices));
	}

	// Hypixel names these from the other side: sell_summary holds the buy orders, buy_summary the sell offers
	public static Map<String, ItemPrice> parseBazaar(JsonObject json) {
		if (!json.has("success") || !json.get("success").getAsBoolean()) throw new JsonParseException("bazaar: no success");
		Map<String, ItemPrice> prices = new HashMap<>();
		for (Map.Entry<String, JsonElement> product : json.getAsJsonObject("products").entrySet()) {
			JsonObject p = product.getValue().getAsJsonObject();
			ItemPrice price = new ItemPrice(top(p, "sell_summary"), top(p, "buy_summary"), null);
			if (price.onBazaar()) prices.put(product.getKey(), price);
		}
		return prices;
	}

	public static Map<String, OrderBook> parseDepth(JsonObject json) {
		Map<String, OrderBook> books = new HashMap<>();
		for (Map.Entry<String, JsonElement> product : json.getAsJsonObject("products").entrySet()) {
			JsonObject p = product.getValue().getAsJsonObject();
			JsonArray summary = p.has("sell_summary") ? p.getAsJsonArray("sell_summary") : new JsonArray();
			List<OrderBook.Order> orders = new ArrayList<>();
			for (JsonElement element : summary) {
				if (orders.size() == OrderBook.DEPTH) break;
				JsonObject order = element.getAsJsonObject();
				if (!order.has("pricePerUnit") || !order.has("amount")) break;
				double price = order.get("pricePerUnit").getAsDouble();
				long amount = order.get("amount").getAsLong();
				if (price > 0 && amount > 0) orders.add(new OrderBook.Order(amount, price));
			}
			if (!orders.isEmpty()) books.put(product.getKey(), new OrderBook(orders, top(p, "buy_summary"), summary.size() < OrderBook.DEPTH));
		}
		return books;
	}

	// what players insta-buy in a week, so what sell offers fill from
	public static Map<String, Double> parseWeekly(JsonObject json) {
		Map<String, Double> weekly = new HashMap<>();
		for (Map.Entry<String, JsonElement> product : json.getAsJsonObject("products").entrySet()) {
			JsonObject p = product.getValue().getAsJsonObject();
			if (!(p.get("quick_status") instanceof JsonObject status) || !(status.get("buyMovingWeek") instanceof JsonPrimitive moving) || !moving.isNumber()) continue;
			if (moving.getAsDouble() > 0) weekly.put(product.getKey(), moving.getAsDouble());
		}
		return weekly;
	}

	private static Double top(JsonObject product, String side) {
		JsonArray orders = product.has(side) ? product.getAsJsonArray(side) : null;
		if (orders == null || orders.isEmpty()) return null;
		double price = orders.get(0).getAsJsonObject().get("pricePerUnit").getAsDouble();
		return price > 0 ? price : null;
	}

	public static Map<String, Double> parseBins(JsonObject json) {
		Map<String, Double> prices = new HashMap<>();
		for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
			if (entry.getValue() instanceof JsonPrimitive p && p.isNumber() && p.getAsDouble() > 0) {
				prices.put(entry.getKey(), p.getAsDouble());
			}
		}
		return prices;
	}

	// NPC prices are missing here on purpose, they are cached with the item names
	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("bazaarAt", bazaarAt);
		json.addProperty("binsAt", binsAt);
		JsonObject bz = new JsonObject();
		bazaar.forEach((id, price) -> {
			JsonArray pair = new JsonArray();
			pair.add(price.buyOrder() == null ? JsonNull.INSTANCE : new JsonPrimitive(price.buyOrder()));
			pair.add(price.sellOffer() == null ? JsonNull.INSTANCE : new JsonPrimitive(price.sellOffer()));
			bz.add(id, pair);
		});
		json.add("bazaar", bz);
		JsonObject bin = new JsonObject();
		bins.forEach(bin::addProperty);
		json.add("bins", bin);
		JsonObject week = new JsonObject();
		weekly.forEach(week::addProperty);
		json.add("weekly", week);
		return json;
	}

	public static PriceBook fromJson(JsonObject json) {
		Map<String, ItemPrice> bazaar = new HashMap<>();
		if (json.has("bazaar")) {
			for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("bazaar").entrySet()) {
				JsonArray pair = entry.getValue().getAsJsonArray();
				ItemPrice price = new ItemPrice(number(pair.get(0)), number(pair.get(1)), null);
				if (price.onBazaar()) bazaar.put(entry.getKey(), price);
			}
		}
		Map<String, Double> bins = json.has("bins") ? parseBins(json.getAsJsonObject("bins")) : Map.of();
		long bazaarAt = json.has("bazaarAt") ? json.get("bazaarAt").getAsLong() : 0;
		long binsAt = json.has("binsAt") ? json.get("binsAt").getAsLong() : 0;
		Map<String, Double> weekly = json.get("weekly") instanceof JsonObject week ? parseBins(week) : Map.of();
		return new PriceBook(Map.copyOf(bazaar), Map.of(), Map.copyOf(weekly), bazaarAt, Map.copyOf(bins), binsAt, Map.of());
	}

	private static Double number(JsonElement element) {
		return element == null || element.isJsonNull() ? null : element.getAsDouble();
	}
}
