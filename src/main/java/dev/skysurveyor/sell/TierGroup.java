package dev.skysurveyor.sell;

import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.money.ItemRules;

// what the plan crafts up before it sells it, another sack also needs its patterns and a recipe id in SellGo
// Supercraft puts the top tier in the inventory, the ones under it stay in the sacks
public record TierGroup(Ladder ladder, int top, String pattern, String material, String idEnd, UnaryOperator<String> rule) {
	public static final TierGroup GEMS = new TierGroup(Ladder.gem(), 3, "gem.any_tier", "gem", "_GEM", ItemRules::gem);
	private static final List<TierGroup> ALL = List.of(GEMS);

	public record Material(TierGroup group, String name) {
		String item(int tier) {
			return group.ladder().name(tier, name);
		}

		String id(int tier) {
			return group.id(item(tier), name);
		}

		String rule() {
			return group.rule().apply(name);
		}
	}

	// tier -1 = above what a Supercraft makes, like Perfect gems
	public record Part(Material of, int tier, String id) {
		public boolean top() {
			return tier == of.group().top();
		}

		public boolean crafts() {
			return tier >= 0;
		}
	}

	public static Part of(String item) {
		for (TierGroup group : ALL) {
			Matcher m = TextPatterns.defaults().match(group.pattern(), item);
			if (m == null) continue;
			String name = m.group(group.material());
			Integer tier = group.ladder().anyTier(item, name);
			return new Part(new Material(group, name), tier == null ? -1 : tier, group.id(item, name));
		}
		return null;
	}

	public static boolean top(String item) {
		Part part = of(item);
		return part != null && part.top();
	}

	private String id(String item, String name) {
		return (item.split(" ")[0] + "_" + name + idEnd).toUpperCase(Locale.ROOT);
	}
}
