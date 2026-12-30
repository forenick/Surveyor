package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.List;

public record OrderBook(List<Order> orders, Double offer, boolean ends) {
	public static final int DEPTH = 12;

	public record Order(long amount, double price) {
	}

	public OrderBook {
		orders = List.copyOf(orders);
	}

	public OrderBook(List<Order> orders, Double offer) {
		this(orders, offer, false);
	}

	public static OrderBook top(ItemPrice price) {
		if (price == null) return null;
		return new OrderBook(price.buyOrder() == null ? List.of() : List.of(new Order(Long.MAX_VALUE, price.buyOrder())), price.sellOffer());
	}

	public long buyers() {
		return ends || orders.isEmpty() ? orders.stream().mapToLong(Order::amount).sum() : Long.MAX_VALUE;
	}

	// how many are sold once each order is full, and then as many as they buy at all
	public List<Long> steps() {
		List<Long> steps = new ArrayList<>();
		long sold = 0;
		for (Order order : orders) {
			if (order.amount() >= Long.MAX_VALUE - sold) break;
			steps.add(sold += order.amount());
		}
		if (!ends && !orders.isEmpty()) steps.add(Long.MAX_VALUE);
		return steps;
	}

	// the best orders go first, a book that goes on past what's listed keeps its last price
	public OrderBook without(long sold) {
		List<Order> open = new ArrayList<>();
		long left = sold;
		for (Order order : orders) {
			long take = Math.min(order.amount(), left);
			left -= take;
			if (order.amount() > take) open.add(new Order(order.amount() - take, order.price()));
		}
		if (open.isEmpty() && !ends && !orders.isEmpty()) open.add(new Order(1, orders.getLast().price()));
		return new OrderBook(open, offer, ends);
	}

	public double walk(long count) {
		double coins = 0;
		long left = count;
		for (Order order : orders) {
			long take = Math.min(order.amount(), left);
			coins += take * order.price();
			left -= take;
			if (left == 0) return coins;
		}
		return ends || orders.isEmpty() ? coins : coins + left * orders.getLast().price();
	}
}
