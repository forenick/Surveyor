package dev.skysurveyor.progression;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.skysurveyor.money.ItemPrice;

final class ProgressionInputBuilder {
	private final Valued.Player player;
	private final Upgrades all;
	private final Map<String, Owned.Answer> shaft;
	private final Map<String, Owned.Answer> tunnels;
	private Map<String, Owned.Base> base = Map.of();
	private UpgradePrices prices;
	private Map<String, String> owned = Map.of();
	private Goal goal;
	private Set<String> running = Set.of();
	private Map<String, String> other = Map.of();
	private Map<String, Double> shares = Map.of();
	private Map<String, String> pets = Map.of();

	private ProgressionInputBuilder(Valued.Player player, Upgrades all, Map<String, Owned.Answer> shaft, Map<String, Owned.Answer> tunnels) {
		this.player = player;
		this.all = all;
		this.shaft = shaft;
		this.tunnels = tunnels;
	}

	static ProgressionInputBuilder input(Valued.Player player, Upgrades all, Owned owned, long now) {
		return new ProgressionInputBuilder(player, all, owned.all(Owned.Place.SHAFT, now), owned.all(Owned.Place.TUNNELS, now));
	}

	ProgressionList.Input build() {
		return new ProgressionList.Input(player, all, shaft, tunnels, base, prices, id -> null, id -> null, owned, goal, running, Gear.Trees.NONE,
				other, shares, pets, !prices.isEmpty());
	}

	ProgressionInputBuilder book(Function<String, ItemPrice> book) {
		prices = UpgradePrices.of(all, book, UpgradePrices.Side.INSTA_BUY);
		return this;
	}

	ProgressionInputBuilder base(Map<String, Owned.Base> value) {
		base = value;
		return this;
	}

	ProgressionInputBuilder owned(Map<String, String> value) {
		owned = value;
		return this;
	}

	ProgressionInputBuilder goal(Goal value) {
		goal = value;
		return this;
	}

	ProgressionInputBuilder running(Set<String> value) {
		running = value;
		return this;
	}

	ProgressionInputBuilder other(Map<String, String> value) {
		other = value;
		return this;
	}

	ProgressionInputBuilder shares(Map<String, Double> value) {
		shares = value;
		return this;
	}

	ProgressionInputBuilder pets(Map<String, String> value) {
		pets = value;
		return this;
	}
}
