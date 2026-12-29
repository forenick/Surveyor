package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.settings.MoneySettings;

public final class Sales {
	public static final Sales NONE = new Sales(Map.of());

	private final Map<Long, List<Sale>> bySession;

	private Sales(Map<Long, List<Sale>> bySession) {
		this.bySession = bySession;
	}

	public static Sales of(List<Sale> sales, MoneySettings settings) {
		if (sales.isEmpty() || !settings.vanguardSalesOn()) return NONE;
		Map<Long, List<Sale>> bySession = new HashMap<>();
		for (Sale sale : sales) bySession.computeIfAbsent(sale.session(), id -> new ArrayList<>()).add(sale);
		bySession.replaceAll((id, list) -> List.copyOf(list));
		return new Sales(Map.copyOf(bySession));
	}

	Sales without(Excluded excluded) {
		if (bySession.isEmpty() || excluded.isEmpty()) return this;
		Map<Long, List<Sale>> kept = new HashMap<>();
		bySession.forEach((id, list) -> kept.put(id, list.stream().filter(sale -> !excluded.shafts().contains(sale.shaft())).toList()));
		return new Sales(Map.copyOf(kept));
	}

	public List<Sale> sales(long session) {
		return bySession.getOrDefault(session, List.of());
	}

	public Double coins(long session) {
		return coins(sales(session));
	}

	public Double coins(Collection<Long> sessions) {
		Double coins = null;
		for (long session : sessions) coins = MoneyStats.plus(coins, coins(session));
		return coins;
	}

	public static Double coins(List<Sale> sales) {
		Double coins = null;
		for (Sale sale : sales) coins = MoneyStats.plus(coins, sale.coins());
		return coins;
	}
}
