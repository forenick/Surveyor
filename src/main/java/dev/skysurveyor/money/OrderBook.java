package dev.skysurveyor.money;

import java.util.List;

public record OrderBook(List<Order> orders, Double offer) {
	public static final int DEPTH = 12;

	public record Order(long amount, double price) {
	}

	public OrderBook {
		orders = List.copyOf(orders);
	}

	public static OrderBook top(ItemPrice price) {
		if (price == null) return null;
		return new OrderBook(price.buyOrder() == null ? List.of() : List.of(new Order(Long.MAX_VALUE, price.buyOrder())), price.sellOffer());
	}

	public Double top() {
		return orders.isEmpty() ? null : orders.getFirst().price();
	}

	public Double walk(long count) {
		if (orders.isEmpty()) return null;
		double coins = 0;
		long left = count;
		for (Order order : orders) {
			long take = Math.min(order.amount(), left);
			coins += take * order.price();
			left -= take;
			if (left == 0) return coins;
		}
		return coins + left * orders.getLast().price();
	}
}
